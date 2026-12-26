package com.example.data.repository

import com.example.data.model.ActivityPhase
import com.example.data.model.AttendanceSessionType
import com.example.data.model.CareerEvent
import com.example.data.model.SafeUrlUtils
import com.example.data.model.Scout
import com.example.data.model.ScoutActivity
import com.example.data.model.ScoutBadge
import com.example.data.model.ScoutCategory
import com.example.data.model.ScoutChallenge
import com.example.data.model.ScoutEvaluation
import com.example.data.model.ScoutTask
import com.example.data.model.UserAccount
import com.example.data.model.UserRole
import com.example.data.util.FormatUtils
import com.example.data.util.OperationType
import com.example.data.util.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class ActivityAttendanceEntry(
    val scout: Scout,
    val statusRaw: String,
    val excuseReason: String = "",
    val rating: String = "",
    val note: String = ""
)

class ScoutsExtendedRepository(
    private val db: FirebaseFirestore,
    private val coreRepo: ScoutsRepository
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول أولاً قبل الوصول للبيانات.")

    private fun scopedQuery(collection: String, actor: UserAccount, selectedGroupId: String?): Query =
        when {
            !actor.parsedRole.canViewAllGroups -> db.collection(collection).whereEqualTo("groupId", actor.groupId)
            !selectedGroupId.isNullOrBlank() -> db.collection(collection).whereEqualTo("groupId", selectedGroupId)
            else -> db.collection(collection)
        }

    private fun <T> Flow<T>.logAndRethrow(op: OperationType, path: String, expectedUid: String): Flow<T> =
        catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val ex = fsError ?: (error as? Exception)
            if (ex != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(ex, op, path)
            }
            throw error
        }

    // --- Linked Activity + Attendance + Ratings ---
    suspend fun saveActivityWithAttendance(
        activity: ScoutActivity,
        entries: List<ActivityAttendanceEntry>,
        actor: UserAccount,
        isNew: Boolean
    ): Result<Unit> {
        if (!SafeUrlUtils.isAllowedPdfUrl(activity.pdfReportUrl)) {
            return Result.failure(IllegalArgumentException("رابط تقرير PDF يجب أن يبدأ بـ https://"))
        }
        val activityId = if (isNew) "act_${UUID.randomUUID().toString().replace("-", "").take(14)}" else activity.id
        val sessionId = activity.linkedSessionId.ifBlank { "att_act_${activityId.removePrefix("act_")}" }
        val path = "activities/$activityId"
        return try {
            val uid = requireUserId()
            val actorName = actor.displayName.ifBlank { "قائد" }

            val present = entries.count { it.statusRaw == "present" }
            val absent = entries.count { it.statusRaw == "absent" }
            val excused = entries.count { it.statusRaw == "excused" }
            val participantIds = if (entries.isNotEmpty()) entries.filter { it.statusRaw == "present" || it.statusRaw == "excused" }.map { it.scout.id } else activity.participantIds
            val participantNames = if (entries.isNotEmpty()) entries.filter { it.statusRaw == "present" || it.statusRaw == "excused" }.map { it.scout.fullName } else activity.participantNames

            val actRef = db.collection("activities").document(activityId)
            val sessRef = db.collection("attendanceSessions").document(sessionId)

            val sessionExists = !isNew && sessRef.get().await().exists()
            val existingRecordIds = if (sessionExists) {
                db.collection("attendanceRecords")
                    .whereEqualTo("sessionId", sessionId)
                    .whereEqualTo("groupId", activity.groupId)
                    .get()
                    .await()
                    .documents
                    .map { it.id }
                    .toSet()
            } else {
                emptySet()
            }

            val batch = db.batch()
            if (isNew) {
                batch.set(
                    actRef,
                    mapOf(
                        "groupId" to activity.groupId,
                        "activityType" to activity.activityType,
                        "title" to activity.title.trim().take(160),
                        "location" to activity.location.trim().take(160),
                        "activityDate" to activity.activityDate,
                        "startTime" to activity.startTime,
                        "endTime" to activity.endTime,
                        "description" to activity.description.trim().take(2000),
                        "notes" to activity.notes.trim().take(1000),
                        "participantIds" to participantIds.take(500),
                        "participantNames" to participantNames.take(500),
                        "photoUrls" to activity.photoUrls.take(10),
                        "status" to "active",
                        "phase" to activity.phase.ifBlank { ActivityPhase.ACTIVE.raw },
                        "plannedMonth" to activity.plannedMonth.coerceIn(0L, 12L),
                        "categoryId" to ScoutCategory.SCOUT.raw,
                        "linkedSessionId" to if (entries.isNotEmpty()) sessionId else "",
                        "presentCount" to present,
                        "absentCount" to absent,
                        "excusedCount" to excused,
                        "pdfReportUrl" to activity.pdfReportUrl.trim().take(500),
                        "pdfReportTitle" to activity.pdfReportTitle.trim().take(160),
                        "createdBy" to uid,
                        "createdByName" to actorName,
                        "version" to 1,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val latest = actRef.get().await()
                val remoteVersion = latest.getLong("version") ?: 1L
                if (remoteVersion != activity.version) {
                    return Result.failure(IllegalStateException("تعارض مزامنة: تم تعديل هذا النشاط من مستخدم آخر."))
                }
                batch.update(
                    actRef,
                    mapOf(
                        "activityType" to activity.activityType,
                        "title" to activity.title.trim().take(160),
                        "location" to activity.location.trim().take(160),
                        "activityDate" to activity.activityDate,
                        "startTime" to activity.startTime,
                        "endTime" to activity.endTime,
                        "description" to activity.description.trim().take(2000),
                        "notes" to activity.notes.trim().take(1000),
                        "participantIds" to participantIds.take(500),
                        "participantNames" to participantNames.take(500),
                        "photoUrls" to activity.photoUrls.take(10),
                        "status" to activity.status,
                        "phase" to activity.phase.ifBlank { ActivityPhase.ACTIVE.raw },
                        "plannedMonth" to activity.plannedMonth.coerceIn(0L, 12L),
                        "categoryId" to ScoutCategory.SCOUT.raw,
                        "linkedSessionId" to if (entries.isNotEmpty() || sessionExists) sessionId else "",
                        "presentCount" to present,
                        "absentCount" to absent,
                        "excusedCount" to excused,
                        "pdfReportUrl" to activity.pdfReportUrl.trim().take(500),
                        "pdfReportTitle" to activity.pdfReportTitle.trim().take(160),
                        "version" to remoteVersion + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (entries.isNotEmpty()) {
                if (!sessionExists) {
                    batch.set(
                        sessRef,
                        mapOf(
                            "groupId" to activity.groupId,
                            "title" to "حضور نشاط: ${activity.title.trim()}".take(160),
                            "sessionDate" to activity.activityDate,
                            "sessionTime" to activity.startTime,
                            "location" to activity.location.trim().take(160),
                            "notes" to activity.notes.trim().take(1000),
                            "presentCount" to present,
                            "absentCount" to absent,
                            "excusedCount" to excused,
                            "sessionType" to AttendanceSessionType.ACTIVITY.raw,
                            "activityId" to activityId,
                            "categoryId" to ScoutCategory.SCOUT.raw,
                            "recordedBy" to uid,
                            "recordedByName" to actorName,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.update(
                        sessRef,
                        mapOf(
                            "title" to "حضور نشاط: ${activity.title.trim()}".take(160),
                            "sessionDate" to activity.activityDate,
                            "sessionTime" to activity.startTime,
                            "location" to activity.location.trim().take(160),
                            "notes" to activity.notes.trim().take(1000),
                            "presentCount" to present,
                            "absentCount" to absent,
                            "excusedCount" to excused,
                            "sessionType" to AttendanceSessionType.ACTIVITY.raw,
                            "activityId" to activityId,
                            "categoryId" to ScoutCategory.SCOUT.raw,
                            "recordedBy" to uid,
                            "recordedByName" to actorName,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                entries.forEach { entry ->
                    val recId = "${sessionId}_${entry.scout.id}"
                    val recRef = db.collection("attendanceRecords").document(recId)
                    val cleanReason = if (entry.statusRaw == "excused") entry.excuseReason.trim().take(300) else ""
                    val cleanRating = if (entry.rating in listOf("good", "average", "poor")) entry.rating else ""
                    if (recId in existingRecordIds) {
                        batch.update(
                            recRef,
                            mapOf(
                                "status" to entry.statusRaw,
                                "notes" to entry.note.trim().take(500),
                                "excuseReason" to cleanReason,
                                "rating" to cleanRating,
                                "activityId" to activityId,
                                "scoutName" to entry.scout.fullName.take(120),
                                "recordedBy" to uid,
                                "recordedByName" to actorName,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        batch.set(
                            recRef,
                            mapOf(
                                "sessionId" to sessionId,
                                "groupId" to activity.groupId,
                                "scoutId" to entry.scout.id,
                                "scoutName" to entry.scout.fullName.take(120),
                                "sessionDate" to activity.activityDate,
                                "status" to entry.statusRaw,
                                "notes" to entry.note.trim().take(500),
                                "excuseReason" to cleanReason,
                                "rating" to cleanRating,
                                "activityId" to activityId,
                                "categoryId" to ScoutCategory.SCOUT.raw,
                                "recordedBy" to uid,
                                "recordedByName" to actorName,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }
            batch.commit().await()

            val total = present + absent + excused
            val rate = if (total > 0) "%.1f%%".format((present * 100.0) / total) else "0%"
            coreRepo.writeAuditLog(
                actor = actor,
                groupId = activity.groupId,
                groupName = ScoutsRepository.groupDisplayName(activity.groupId),
                entityType = "activity",
                entityId = activityId,
                action = if (isNew) "إضافة نشاط مع حضور وتقييم" else "تحديث نشاط مع حضور وتقييم",
                before = "",
                after = "${activity.title} | حاضر: $present | غائب: $absent | مجاز: $excused ($rate)"
            )
            if (isNew) {
                coreRepo.emitNotification(
                    groupId = activity.groupId,
                    title = "نشاط جديد: ${activity.title}",
                    body = "${activity.activityType} في ${activity.location} — نسبة الحضور: $rate",
                    type = "activity",
                    targetRoles = listOf(UserRole.GENERAL_SUPERVISOR.name, UserRole.CATEGORY_LEADER.name, UserRole.GROUP_LEADER.name, UserRole.GROUP_ADMIN.name)
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 1. Badges & Skills ---
    fun observeBadges(actor: UserAccount, selectedGroupId: String?): Flow<List<ScoutBadge>> =
        scopedQuery("scoutBadges", actor, selectedGroupId).snapshots()
            .map { snap ->
                snap.toObjects(ScoutBadge::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.earnedDate }
            }
            .logAndRethrow(OperationType.LIST, "scoutBadges", actor.uid)

    suspend fun saveBadge(badge: ScoutBadge, actor: UserAccount): Result<Unit> {
        val docId = badge.id.ifBlank { "bdg_${UUID.randomUUID().toString().replace("-", "").take(14)}" }
        return try {
            val uid = requireUserId()
            val actorName = actor.displayName.ifBlank { "قائد" }
            db.collection("scoutBadges").document(docId).set(
                mapOf(
                    "groupId" to badge.groupId,
                    "scoutId" to badge.scoutId,
                    "scoutName" to badge.scoutName.take(120),
                    "badgeTitle" to badge.badgeTitle.trim().take(120),
                    "category" to badge.category.trim().ifBlank { "مهارة كشفية" }.take(80),
                    "earnedDate" to badge.earnedDate.ifBlank { FormatUtils.todayIso() },
                    "notes" to badge.notes.trim().take(500),
                    "categoryId" to ScoutCategory.SCOUT.raw,
                    "awardedBy" to uid,
                    "awardedByName" to actorName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            // Automatically record in scout career timeline
            addCareerEvent(
                CareerEvent(
                    groupId = badge.groupId,
                    scoutId = badge.scoutId,
                    scoutName = badge.scoutName,
                    eventType = "badge",
                    title = "منح شارة: ${badge.badgeTitle.trim()}",
                    description = "الفئة: ${badge.category.ifBlank { "مهارة كشفية" }}",
                    eventDate = badge.earnedDate.ifBlank { FormatUtils.todayIso() }
                ),
                actor
            )
            coreRepo.writeAuditLog(
                actor, badge.groupId, ScoutsRepository.groupDisplayName(badge.groupId),
                "badge", docId, "منح شارة كشفية",
                "", "${badge.scoutName} — ${badge.badgeTitle}"
            )
            coreRepo.emitNotification(
                badge.groupId,
                "شارة جديدة للكشاف ${badge.scoutName}",
                "حصل على شارة: ${badge.badgeTitle}",
                "badge",
                listOf(UserRole.GENERAL_SUPERVISOR.name, UserRole.CATEGORY_LEADER.name, UserRole.GROUP_LEADER.name)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "scoutBadges/$docId")
            Result.failure(e)
        }
    }

    suspend fun deleteBadge(badge: ScoutBadge, actor: UserAccount): Result<Unit> = runCatching {
        requireUserId()
        db.collection("scoutBadges").document(badge.id).delete().await()
        coreRepo.writeAuditLog(
            actor, badge.groupId, ScoutsRepository.groupDisplayName(badge.groupId),
            "badge", badge.id, "حذف شارة كشفية",
            "${badge.scoutName} — ${badge.badgeTitle}", "تم الحذف"
        )
    }.onFailure { if (it !is CancellationException) handleFirestoreError(it, OperationType.DELETE, "scoutBadges/${badge.id}") }

    // --- 2. Monthly Evaluations ---
    fun observeEvaluations(actor: UserAccount, selectedGroupId: String?): Flow<List<ScoutEvaluation>> =
        scopedQuery("scoutEvaluations", actor, selectedGroupId).snapshots()
            .map { snap ->
                snap.toObjects(ScoutEvaluation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareByDescending<ScoutEvaluation> { it.year }.thenByDescending { it.month }.thenBy { it.scoutName })
            }
            .logAndRethrow(OperationType.LIST, "scoutEvaluations", actor.uid)

    suspend fun saveEvaluation(evaluation: ScoutEvaluation, actor: UserAccount): Result<Unit> {
        val docId = "eval_${FormatUtils.sanitizeId("${evaluation.groupId}_${evaluation.scoutId}_${evaluation.year}_${evaluation.month}")}"
        return try {
            val uid = requireUserId()
            val actorName = actor.displayName.ifBlank { "قائد" }
            val ref = db.collection("scoutEvaluations").document(docId)
            val existing = ref.get().await()
            val payload = mutableMapOf<String, Any>(
                "groupId" to evaluation.groupId,
                "scoutId" to evaluation.scoutId,
                "scoutName" to evaluation.scoutName.take(120),
                "year" to evaluation.year,
                "month" to evaluation.month,
                "commitmentScore" to evaluation.commitmentScore.coerceIn(1L, 3L),
                "disciplineScore" to evaluation.disciplineScore.coerceIn(1L, 3L),
                "participationScore" to evaluation.participationScore.coerceIn(1L, 3L),
                "overallRating" to evaluation.overallRating.takeIf { it in listOf("good", "average", "poor") }.orEmpty().ifBlank { "good" },
                "notes" to evaluation.notes.trim().take(500),
                "categoryId" to ScoutCategory.SCOUT.raw,
                "evaluatedBy" to uid,
                "evaluatedByName" to actorName,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            payload["createdAt"] = if (existing.exists()) existing.getTimestamp("createdAt") ?: FieldValue.serverTimestamp() else FieldValue.serverTimestamp()
            ref.set(payload).await()
            coreRepo.writeAuditLog(
                actor, evaluation.groupId, ScoutsRepository.groupDisplayName(evaluation.groupId),
                "evaluation", docId,
                if (existing.exists()) "تعديل تقييم شهري" else "إضافة تقييم شهري",
                "", "${evaluation.scoutName} (${evaluation.year}/${evaluation.month}) — ${evaluation.parsedRating.arabicLabel}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "scoutEvaluations/$docId")
            Result.failure(e)
        }
    }

    suspend fun deleteEvaluation(evaluation: ScoutEvaluation, actor: UserAccount): Result<Unit> = runCatching {
        requireUserId()
        db.collection("scoutEvaluations").document(evaluation.id).delete().await()
        coreRepo.writeAuditLog(
            actor, evaluation.groupId, ScoutsRepository.groupDisplayName(evaluation.groupId),
            "evaluation", evaluation.id, "حذف تقييم شهري",
            "${evaluation.scoutName} (${evaluation.year}/${evaluation.month})", "تم الحذف"
        )
    }.onFailure { if (it !is CancellationException) handleFirestoreError(it, OperationType.DELETE, "scoutEvaluations/${evaluation.id}") }

    // --- 3. Career Timeline ---
    fun observeCareerEvents(actor: UserAccount, selectedGroupId: String?): Flow<List<CareerEvent>> =
        scopedQuery("careerEvents", actor, selectedGroupId).snapshots()
            .map { snap ->
                snap.toObjects(CareerEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.eventDate }
            }
            .logAndRethrow(OperationType.LIST, "careerEvents", actor.uid)

    suspend fun addCareerEvent(event: CareerEvent, actor: UserAccount): Result<Unit> {
        val docId = "car_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        return try {
            val uid = requireUserId()
            db.collection("careerEvents").document(docId).set(
                mapOf(
                    "groupId" to event.groupId,
                    "scoutId" to event.scoutId,
                    "scoutName" to event.scoutName.take(120),
                    "eventType" to event.eventType.ifBlank { "milestone" }.take(40),
                    "title" to event.title.trim().take(160),
                    "description" to event.description.trim().take(600),
                    "eventDate" to event.eventDate.ifBlank { FormatUtils.todayIso() },
                    "categoryId" to ScoutCategory.SCOUT.raw,
                    "recordedBy" to uid,
                    "recordedByName" to actor.displayName.ifBlank { "قائد" },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "careerEvents/$docId")
            Result.failure(e)
        }
    }

    suspend fun deleteCareerEvent(event: CareerEvent, actor: UserAccount): Result<Unit> = runCatching {
        requireUserId()
        db.collection("careerEvents").document(event.id).delete().await()
        coreRepo.writeAuditLog(
            actor, event.groupId, ScoutsRepository.groupDisplayName(event.groupId),
            "careerEvent", event.id, "حذف حدث مسيرة", event.title, "تم الحذف"
        )
    }.onFailure { if (it !is CancellationException) handleFirestoreError(it, OperationType.DELETE, "careerEvents/${event.id}") }

    // --- 4. Challenges & Achievements ---
    fun observeChallenges(actor: UserAccount, selectedGroupId: String?): Flow<List<ScoutChallenge>> =
        scopedQuery("scoutChallenges", actor, selectedGroupId).snapshots()
            .map { snap ->
                snap.toObjects(ScoutChallenge::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrow(OperationType.LIST, "scoutChallenges", actor.uid)

    suspend fun saveChallenge(challenge: ScoutChallenge, actor: UserAccount, isNew: Boolean): Result<Unit> {
        val docId = if (isNew) "chl_${UUID.randomUUID().toString().replace("-", "").take(14)}" else challenge.id
        return try {
            val uid = requireUserId()
            val ref = db.collection("scoutChallenges").document(docId)
            val existing = if (isNew) null else ref.get().await()
            val payload = mutableMapOf<String, Any>(
                "groupId" to challenge.groupId,
                "title" to challenge.title.trim().take(160),
                "description" to challenge.description.trim().take(800),
                "points" to challenge.points.coerceIn(1L, 1000L),
                "dueDate" to challenge.dueDate.trim().take(20),
                "completedScoutIds" to challenge.completedScoutIds.distinct().take(500),
                "status" to challenge.status.takeIf { it in listOf("active", "completed", "archived") }.orEmpty().ifBlank { "active" },
                "categoryId" to ScoutCategory.SCOUT.raw,
                "createdBy" to (existing?.getString("createdBy") ?: uid),
                "createdByName" to (existing?.getString("createdByName") ?: actor.displayName.ifBlank { "قائد" }),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            payload["createdAt"] = existing?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
            ref.set(payload).await()
            coreRepo.writeAuditLog(
                actor, challenge.groupId, ScoutsRepository.groupDisplayName(challenge.groupId),
                "challenge", docId, if (isNew) "إضافة تحدٍ جديد" else "تعديل تحدٍ",
                "", "${challenge.title} (${challenge.points} نقطة)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "scoutChallenges/$docId")
            Result.failure(e)
        }
    }

    suspend fun toggleChallengeScout(challenge: ScoutChallenge, scout: Scout, actor: UserAccount): Result<Unit> {
        val current = challenge.completedScoutIds.toMutableList()
        val added = if (scout.id in current) {
            current.remove(scout.id); false
        } else {
            current.add(scout.id); true
        }
        val res = saveChallenge(challenge.copy(completedScoutIds = current), actor, isNew = false)
        if (res.isSuccess && added) {
            addCareerEvent(
                CareerEvent(
                    groupId = challenge.groupId,
                    scoutId = scout.id,
                    scoutName = scout.fullName,
                    eventType = "achievement",
                    title = "إنجاز تحدي: ${challenge.title}",
                    description = "حصل على ${challenge.points} نقطة",
                    eventDate = FormatUtils.todayIso()
                ),
                actor
            )
        }
        return res
    }

    suspend fun deleteChallenge(challenge: ScoutChallenge, actor: UserAccount): Result<Unit> = runCatching {
        requireUserId()
        db.collection("scoutChallenges").document(challenge.id).delete().await()
        coreRepo.writeAuditLog(
            actor, challenge.groupId, ScoutsRepository.groupDisplayName(challenge.groupId),
            "challenge", challenge.id, "حذف تحدٍ", challenge.title, "تم الحذف"
        )
    }.onFailure { if (it !is CancellationException) handleFirestoreError(it, OperationType.DELETE, "scoutChallenges/${challenge.id}") }

    // --- 5. Tasks & Plans ---
    fun observeTasks(actor: UserAccount, selectedGroupId: String?): Flow<List<ScoutTask>> =
        scopedQuery("scoutTasks", actor, selectedGroupId).snapshots()
            .map { snap ->
                snap.toObjects(ScoutTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.dueDate.ifBlank { "9999-12-31" } }
            }
            .logAndRethrow(OperationType.LIST, "scoutTasks", actor.uid)

    suspend fun saveTask(task: ScoutTask, actor: UserAccount, isNew: Boolean): Result<Unit> {
        val docId = if (isNew) "tsk_${UUID.randomUUID().toString().replace("-", "").take(14)}" else task.id
        return try {
            val uid = requireUserId()
            val ref = db.collection("scoutTasks").document(docId)
            val existing = if (isNew) null else ref.get().await()
            val payload = mutableMapOf<String, Any>(
                "groupId" to task.groupId,
                "title" to task.title.trim().take(160),
                "description" to task.description.trim().take(800),
                "assigneeName" to task.assigneeName.trim().take(120),
                "dueDate" to task.dueDate.trim().take(20),
                "priority" to task.priority.takeIf { it in listOf("low", "medium", "high") }.orEmpty().ifBlank { "medium" },
                "phase" to task.phase.takeIf { it in listOf("planning", "active", "completed", "cancelled") }.orEmpty().ifBlank { "planning" },
                "linkedActivityId" to task.linkedActivityId.trim().take(128),
                "notes" to task.notes.trim().take(500),
                "categoryId" to ScoutCategory.SCOUT.raw,
                "createdBy" to (existing?.getString("createdBy") ?: uid),
                "createdByName" to (existing?.getString("createdByName") ?: actor.displayName.ifBlank { "قائد" }),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            payload["createdAt"] = existing?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
            ref.set(payload).await()
            coreRepo.writeAuditLog(
                actor, task.groupId, ScoutsRepository.groupDisplayName(task.groupId),
                "task", docId, if (isNew) "إضافة مهمة/خطة" else "تعديل مهمة/خطة",
                "", "${task.title} (${task.parsedPhase.arabicLabel})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "scoutTasks/$docId")
            Result.failure(e)
        }
    }

    suspend fun deleteTask(task: ScoutTask, actor: UserAccount): Result<Unit> = runCatching {
        requireUserId()
        db.collection("scoutTasks").document(task.id).delete().await()
        coreRepo.writeAuditLog(
            actor, task.groupId, ScoutsRepository.groupDisplayName(task.groupId),
            "task", task.id, "حذف مهمة/خطة", task.title, "تم الحذف"
        )
    }.onFailure { if (it !is CancellationException) handleFirestoreError(it, OperationType.DELETE, "scoutTasks/${task.id}") }
}
