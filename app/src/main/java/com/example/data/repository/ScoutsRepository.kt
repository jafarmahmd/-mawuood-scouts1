package com.example.data.repository

import com.example.data.model.AccountStatus
import com.example.data.model.AppNotification
import com.example.data.model.AppSettings
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceSession
import com.example.data.model.AuditLog
import com.example.data.model.AuthorizedEmail
import com.example.data.model.BOOTSTRAPPED_ADMIN_EMAILS
import com.example.data.model.EmailAuthUtils
import com.example.data.model.FundExpense
import com.example.data.model.FundPayment
import com.example.data.model.MonthlyReport
import com.example.data.model.ORG_MOTTO_AR
import com.example.data.model.ORG_NAME_AR
import com.example.data.model.PRESEEDED_GROUPS
import com.example.data.model.PaymentStatus
import com.example.data.model.SafeUrlUtils
import com.example.data.model.Scout
import com.example.data.model.ScoutActivity
import com.example.data.model.ScoutCategory
import com.example.data.model.ScoutGroup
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
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

class ScoutsRepository(
    internal val db: FirebaseFirestore
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول أولاً قبل الوصول للبيانات.")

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

    // --- User Profile & Approval Workflow ---
    fun observeCurrentUser(uid: String): Flow<UserAccount?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .logAndRethrow(OperationType.GET, "users/$uid", uid)

    suspend fun ensureUserProfileExists(): Result<Unit> {
        val current = auth.currentUser ?: return Result.failure(IllegalStateException("غير مسجل الدخول"))
        val path = "users/${current.uid}"
        return try {
            val docRef = db.collection("users").document(current.uid)
            val snap = docRef.get().await()
            val normalizedEmail = EmailAuthUtils.normalize(current.email.orEmpty())
            val isAdmin = current.isEmailVerified && normalizedEmail in BOOTSTRAPPED_ADMIN_EMAILS
            val preAuthSnap = if (!isAdmin && current.isEmailVerified && EmailAuthUtils.isValid(normalizedEmail)) {
                try {
                    db.collection("authorizedEmails").document(normalizedEmail).get().await()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            } else {
                null
            }
            val isPreAuthorized = preAuthSnap != null && preAuthSnap.exists()
            val preAuthRoleRaw = preAuthSnap?.getString("role")
            val preAuthRole = UserRole.fromRaw(preAuthRoleRaw).takeIf { it != UserRole.UNASSIGNED }
            val preAuthGroupId = if (preAuthRole?.canViewAllGroups == true) "" else preAuthSnap?.getString("groupId").orEmpty()
            val preAuthDisplayName = preAuthSnap?.getString("displayName").orEmpty()
            val preAuthAddedBy = preAuthSnap?.getString("addedBy").orEmpty()
            val validPreAuth = isPreAuthorized && preAuthRole != null

            if (!snap.exists()) {
                val targetRole = when {
                    isAdmin -> UserRole.GENERAL_SUPERVISOR.name
                    validPreAuth -> preAuthRole!!.name
                    else -> UserRole.UNASSIGNED.name
                }
                val targetStatus = if (isAdmin || validPreAuth) AccountStatus.APPROVED.raw else AccountStatus.PENDING.raw
                val targetGroupId = if (validPreAuth) preAuthGroupId else ""
                val resolvedName = current.displayName?.takeIf { it.isNotBlank() }
                    ?: preAuthDisplayName.takeIf { it.isNotBlank() }
                    ?: "قائد كشفي"
                val payload = mapOf(
                    "uid" to current.uid,
                    "email" to (current.email ?: "user@example.com"),
                    "displayName" to resolvedName,
                    "photoUrl" to (current.photoUrl?.toString()),
                    "role" to targetRole,
                    "status" to targetStatus,
                    "groupId" to targetGroupId,
                    "approvedBy" to (if (validPreAuth && preAuthAddedBy.isNotBlank()) preAuthAddedBy else null),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else if (isAdmin) {
                val existingStatus = snap.getString("status")
                val existingRole = snap.getString("role")
                if (existingStatus != AccountStatus.APPROVED.raw || existingRole != UserRole.GENERAL_SUPERVISOR.name) {
                    docRef.update(
                        mapOf(
                            "role" to UserRole.GENERAL_SUPERVISOR.name,
                            "status" to AccountStatus.APPROVED.raw,
                            "groupId" to "",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else if (validPreAuth && snap.getString("status") == AccountStatus.PENDING.raw) {
                docRef.update(
                    mapOf(
                        "role" to preAuthRole!!.name,
                        "status" to AccountStatus.APPROVED.raw,
                        "groupId" to preAuthGroupId,
                        "approvedBy" to preAuthAddedBy,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureSeededGroupsAndSettings(actor: UserAccount): Result<Unit> {
        if (actor.parsedRole != UserRole.GENERAL_SUPERVISOR) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            val existingGroups = db.collection("groups").get().await()
            val existingIds = existingGroups.documents.map { it.id }.toSet()
            PRESEEDED_GROUPS.forEach { preset ->
                if (preset.id !in existingIds) {
                    val data = mapOf(
                        "groupId" to preset.id,
                        "name" to preset.name,
                        "shortName" to preset.shortName,
                        "description" to preset.description,
                        "headquarters" to preset.headquarters,
                        "meetingDay" to "الجمعة",
                        "leaderName" to "",
                        "orderIndex" to preset.orderIndex,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    db.collection("groups").document(preset.id).set(data).await()
                }
            }
            val settingsRef = db.collection("settings").document("app_config")
            if (!settingsRef.get().await().exists()) {
                settingsRef.set(
                    mapOf(
                        "orgName" to ORG_NAME_AR,
                        "motto" to ORG_MOTTO_AR,
                        "defaultMonthlyFeeIqd" to 5000,
                        "minFeeIqd" to 1000,
                        "maxFeeIqd" to 30000,
                        "activeYear" to FormatUtils.currentYear(),
                        "githubRepo" to "",
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "groups")
            Result.failure(e)
        }
    }

    fun observeUsers(actor: UserAccount): Flow<List<UserAccount>> {
        val uid = actor.uid
        val query: Query = if (actor.parsedRole.canViewAllGroups) {
            db.collection("users")
        } else {
            db.collection("users").whereEqualTo("groupId", actor.groupId)
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.parsedStatus.ordinal }
            }
            .logAndRethrow(OperationType.LIST, "users", uid)
    }

    suspend fun updateUserApproval(
        targetUid: String,
        newStatus: AccountStatus,
        newRole: UserRole,
        newGroupId: String,
        actor: UserAccount
    ): Result<Unit> {
        val path = "users/$targetUid"
        return try {
            val uid = requireUserId()
            db.collection("users").document(targetUid).update(
                mapOf(
                    "status" to newStatus.raw,
                    "role" to newRole.name,
                    "groupId" to if (newRole.canViewAllGroups) "" else newGroupId,
                    "approvedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(
                actor = actor,
                groupId = if (newGroupId.isBlank()) "all" else newGroupId,
                groupName = groupDisplayName(newGroupId),
                entityType = "user",
                entityId = targetUid,
                action = "تحديث صلاحية/حالة حساب",
                before = "",
                after = "${newStatus.arabicLabel} - ${newRole.arabicLabel}"
            )
            emitNotification(
                groupId = if (newGroupId.isBlank()) "admin_only" else newGroupId,
                title = "تحديث حالة حساب قائد",
                body = "تم تغيير حالة الحساب إلى ${newStatus.arabicLabel} برتبة ${newRole.arabicLabel}",
                type = "account",
                targetRoles = listOf(UserRole.GENERAL_SUPERVISOR.name)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOwnDisplayName(actor: UserAccount, newDisplayName: String): Result<Unit> {
        val clean = newDisplayName.trim()
        if (clean.length !in 2..120) {
            return Result.failure(IllegalArgumentException("يرجى إدخال اسم ظاهر بين حرفين و120 حرفاً."))
        }
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to clean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val updatedActor = actor.copy(displayName = clean)
            runCatching {
                writeAuditLog(
                    actor = updatedActor,
                    groupId = if (actor.parsedRole.canViewAllGroups) "all" else actor.groupId.ifBlank { "all" },
                    groupName = groupDisplayName(actor.groupId),
                    entityType = "user",
                    entityId = uid,
                    action = "تعديل الاسم الظاهر للحساب",
                    before = actor.displayName,
                    after = clean
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteUserAccount(target: UserAccount, actor: UserAccount): Result<Unit> {
        val targetUid = target.uid.ifBlank { target.id }
        if (targetUid == actor.uid) {
            return Result.failure(IllegalArgumentException("لا يمكن حذف حسابك الشخصي الحالي."))
        }
        if (actor.parsedRole != UserRole.GENERAL_SUPERVISOR) {
            return Result.failure(IllegalStateException("حذف الحسابات متاح للمشرف العام فقط."))
        }
        return try {
            requireUserId()
            db.collection("users").document(targetUid).delete().await()
            writeAuditLog(
                actor = actor,
                groupId = target.groupId.ifBlank { "all" },
                groupName = groupDisplayName(target.groupId),
                entityType = "user",
                entityId = targetUid,
                action = "حذف حساب مستخدم",
                before = "${target.displayName} (${target.email}) - ${target.parsedRole.arabicLabel}",
                after = "تم الحذف نهائياً"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$targetUid")
            Result.failure(e)
        }
    }

    // --- Pre-Authorized Emails (Allowlist) ---
    fun observeAuthorizedEmails(actor: UserAccount): Flow<List<AuthorizedEmail>> {
        val uid = actor.uid
        return db.collection("authorizedEmails")
            .snapshots()
            .map { snap ->
                snap.toObjects(AuthorizedEmail::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.email.ifBlank { it.id } }
            }
            .logAndRethrow(OperationType.LIST, "authorizedEmails", uid)
    }

    suspend fun saveAuthorizedEmail(
        rawEmail: String,
        displayName: String,
        role: UserRole,
        groupId: String,
        notes: String,
        actor: UserAccount
    ): Result<Unit> {
        val emailKey = EmailAuthUtils.normalize(rawEmail)
        if (!EmailAuthUtils.isValid(emailKey)) {
            return Result.failure(IllegalArgumentException("صيغة البريد الإلكتروني غير صحيحة."))
        }
        if (role == UserRole.UNASSIGNED) {
            return Result.failure(IllegalArgumentException("يرجى اختيار رتبة صالحة."))
        }
        val cleanGroupId = if (role.canViewAllGroups) "" else groupId.trim()
        if (!role.canViewAllGroups && cleanGroupId.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى اختيار الفرقة لهذه الرتبة."))
        }
        val path = "authorizedEmails/$emailKey"
        return try {
            val uid = requireUserId()
            val ref = db.collection("authorizedEmails").document(emailKey)
            val existing = ref.get().await()
            val basePayload = mutableMapOf<String, Any>(
                "email" to emailKey,
                "displayName" to displayName.trim().take(120),
                "role" to role.name,
                "groupId" to cleanGroupId,
                "notes" to notes.trim().take(200),
                "addedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.exists()) {
                basePayload["createdAt"] = existing.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
            } else {
                basePayload["createdAt"] = FieldValue.serverTimestamp()
            }
            ref.set(basePayload).await()
            writeAuditLog(
                actor = actor,
                groupId = if (cleanGroupId.isBlank()) "all" else cleanGroupId,
                groupName = groupDisplayName(cleanGroupId),
                entityType = "authorized_email",
                entityId = emailKey,
                action = if (existing.exists()) "تعديل بريد مرخّص به" else "إضافة بريد مرخّص به",
                before = "",
                after = "$emailKey - ${role.arabicLabel}"
            )
            emitNotification(
                groupId = if (cleanGroupId.isBlank()) "admin_only" else cleanGroupId,
                title = if (existing.exists()) "تحديث صلاحية بريد معتمد" else "إضافة بريد مرخّص به",
                body = "البريد $emailKey مُرخّص برتبة ${role.arabicLabel}",
                type = "account",
                targetRoles = listOf(UserRole.GENERAL_SUPERVISOR.name)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAuthorizedEmail(emailKey: String, actor: UserAccount): Result<Unit> {
        val clean = EmailAuthUtils.normalize(emailKey)
        val path = "authorizedEmails/$clean"
        return try {
            requireUserId()
            db.collection("authorizedEmails").document(clean).delete().await()
            writeAuditLog(
                actor = actor,
                groupId = "all",
                groupName = ORG_NAME_AR,
                entityType = "authorized_email",
                entityId = clean,
                action = "إزالة بريد مرخّص به",
                before = clean,
                after = "تمت الإزالة من قائمة الترخيص المسبق"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Groups ---
    fun observeGroups(actor: UserAccount): Flow<List<ScoutGroup>> {
        val uid = actor.uid
        val query: Query = if (actor.parsedRole.canViewAllGroups) {
            db.collection("groups")
        } else {
            db.collection("groups").whereEqualTo("groupId", actor.groupId)
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(ScoutGroup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.orderIndex }
            }
            .logAndRethrow(OperationType.LIST, "groups", uid)
    }

    suspend fun updateGroupDetails(
        groupId: String,
        description: String,
        meetingDay: String,
        leaderName: String,
        actor: UserAccount
    ): Result<Unit> {
        val path = "groups/$groupId"
        return try {
            requireUserId()
            if (!actor.parsedRole.canViewAllGroups) {
                return Result.failure(IllegalStateException("تعديل بيانات الفرقة متاح للمشرف العام وقائد الفئة فقط."))
            }
            val cleanDesc = description.trim().take(500)
            val cleanDay = meetingDay.trim().take(60)
            val cleanLeader = leaderName.trim().take(120)
            db.collection("groups").document(groupId).update(
                mapOf(
                    "description" to cleanDesc,
                    "meetingDay" to cleanDay,
                    "leaderName" to cleanLeader,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(
                actor = actor,
                groupId = groupId,
                groupName = groupDisplayName(groupId),
                entityType = "group",
                entityId = groupId,
                action = "تعديل بيانات الفرقة",
                before = "",
                after = "القائد: ${cleanLeader.ifBlank { "-" }} | اليوم: ${cleanDay.ifBlank { "-" }}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveGroupDriveFolders(
        groupId: String,
        folderId: String,
        mediaFolderId: String,
        fundFolderId: String,
        actor: UserAccount
    ): Result<Unit> {
        val path = "groups/$groupId"
        return try {
            requireUserId()
            if (!actor.parsedRole.canViewAllGroups) {
                return Result.failure(IllegalStateException("تحديث مجلدات Google Drive متاح للمشرف العام وقائد الفئة فقط."))
            }
            db.collection("groups").document(groupId).update(
                mapOf(
                    "driveFolderId" to folderId.trim().take(128),
                    "driveMediaFolderId" to mediaFolderId.trim().take(128),
                    "driveFundFolderId" to fundFolderId.trim().take(128),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Scouts ---
    fun observeScouts(actor: UserAccount, selectedGroupId: String?): Flow<List<Scout>> {
        val uid = actor.uid
        val query: Query = when {
            !actor.parsedRole.canViewAllGroups -> db.collection("scouts").whereEqualTo("groupId", actor.groupId)
            !selectedGroupId.isNullOrBlank() -> db.collection("scouts").whereEqualTo("groupId", selectedGroupId)
            else -> db.collection("scouts")
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(Scout::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.fullName }
            }
            .logAndRethrow(OperationType.LIST, "scouts", uid)
    }

    suspend fun addScout(scout: Scout, actor: UserAccount): Result<Unit> {
        val docId = "sc_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val path = "scouts/$docId"
        return try {
            val uid = requireUserId()
            // Collision check for unique scoutCode within the group
            val existingCodes = try {
                db.collection("scouts").whereEqualTo("groupId", scout.groupId).get().await()
                    .documents.mapNotNull { it.getString("scoutCode") }.toSet()
            } catch (_: Exception) { emptySet() }
            var code = "MW-${(1000..9999).random()}"
            repeat(8) {
                if (code in existingCodes) code = "MW-${(10000..99999).random()}"
            }
            val joinDate = scout.joinDate.ifBlank { FormatUtils.todayIso() }
            val payload = mapOf(
                "scoutCode" to code,
                "fullName" to scout.fullName.trim(),
                "birthDate" to scout.birthDate.trim(),
                "phone" to scout.phone.trim(),
                "guardianName" to scout.guardianName.trim(),
                "guardianPhone" to scout.guardianPhone.trim(),
                "joinDate" to joinDate,
                "groupId" to scout.groupId,
                "groupName" to groupDisplayName(scout.groupId),
                "scoutLevel" to scout.scoutLevel,
                "responsibility" to scout.parsedResponsibility.raw,
                "experienceLevel" to scout.parsedExperience.raw,
                "categoryId" to ScoutCategory.SCOUT.raw,
                "specialty" to scout.specialty.trim(),
                "schoolName" to scout.schoolName.trim().take(160),
                "schoolGrade" to scout.schoolGrade.trim().take(80),
                "schoolSection" to scout.schoolSection.trim().take(40),
                "schoolLocation" to scout.schoolLocation.trim().take(500),
                "homeLocation" to scout.homeLocation.trim().take(500),
                "notes" to scout.notes.trim(),
                "photoUrl" to scout.photoUrl.trim(),
                "status" to "active",
                "previousGroups" to emptyList<String>(),
                "previousLevels" to emptyList<String>(),
                "transferDates" to emptyList<String>(),
                "createdBy" to uid,
                "createdByName" to actor.displayName.ifBlank { "قائد" },
                "version" to 1,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("scouts").document(docId).set(payload).await()
            // Auto-record join event in scout career timeline
            runCatching {
                db.collection("careerEvents").document("car_join_$docId").set(
                    mapOf(
                        "groupId" to scout.groupId,
                        "scoutId" to docId,
                        "scoutName" to scout.fullName.trim().take(120),
                        "eventType" to "join",
                        "title" to "انضمام إلى ${groupDisplayName(scout.groupId)}",
                        "description" to "الرمز الكشفي: $code",
                        "eventDate" to joinDate,
                        "categoryId" to ScoutCategory.SCOUT.raw,
                        "recordedBy" to uid,
                        "recordedByName" to actor.displayName.ifBlank { "قائد" },
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            writeAuditLog(
                actor, scout.groupId, groupDisplayName(scout.groupId),
                "scout", docId, "إضافة كشاف جديد",
                "", "${scout.fullName} ($code)"
            )
            emitNotification(
                scout.groupId,
                "كشاف جديد في ${groupDisplayName(scout.groupId)}",
                "تم تسجيل الكشاف ${scout.fullName} برقم $code",
                "scout",
                listOf(UserRole.GENERAL_SUPERVISOR.name, UserRole.CATEGORY_LEADER.name, UserRole.GROUP_LEADER.name, UserRole.GROUP_ADMIN.name)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteScout(scout: Scout, actor: UserAccount): Result<Unit> {
        val path = "scouts/${scout.id}"
        return try {
            requireUserId()
            db.collection("scouts").document(scout.id).delete().await()
            writeAuditLog(
                actor, scout.groupId, groupDisplayName(scout.groupId),
                "scout", scout.id, "حذف فرد (كشاف)",
                "${scout.fullName} (${scout.scoutCode}) — ${scout.groupName}",
                "تم الحذف"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateScoutWithConflictCheck(
        existingScout: Scout,
        updated: Scout,
        actor: UserAccount
    ): Result<Unit> {
        val path = "scouts/${existingScout.id}"
        return try {
            requireUserId()
            val ref = db.collection("scouts").document(existingScout.id)
            val latest = ref.get().await()
            val remoteVersion = latest.getLong("version") ?: 1L
            if (remoteVersion != existingScout.version) {
                return Result.failure(
                    IllegalStateException("تعارض مزامنة: تم تعديل بيانات هذا الكشاف من مستخدم آخر. يرجى التحديث وإعادة المحاولة.")
                )
            }
            val prevGroups = existingScout.previousGroups.toMutableList()
            val prevLevels = existingScout.previousLevels.toMutableList()
            val transferDates = existingScout.transferDates.toMutableList()
            if (updated.groupId != existingScout.groupId) {
                prevGroups.add(existingScout.groupName.ifBlank { groupDisplayName(existingScout.groupId) })
                transferDates.add("${FormatUtils.todayIso()}: إلى ${groupDisplayName(updated.groupId)}")
            }
            if (updated.scoutLevel != existingScout.scoutLevel) {
                prevLevels.add(existingScout.parsedLevel.arabicLabel)
            }
            ref.update(
                mapOf(
                    "fullName" to updated.fullName.trim(),
                    "birthDate" to updated.birthDate.trim(),
                    "phone" to updated.phone.trim(),
                    "guardianName" to updated.guardianName.trim(),
                    "guardianPhone" to updated.guardianPhone.trim(),
                    "joinDate" to updated.joinDate.trim(),
                    "groupId" to updated.groupId,
                    "groupName" to groupDisplayName(updated.groupId),
                    "scoutLevel" to updated.scoutLevel,
                    "responsibility" to updated.parsedResponsibility.raw,
                    "experienceLevel" to updated.parsedExperience.raw,
                    "specialty" to updated.specialty.trim(),
                    "schoolName" to updated.schoolName.trim().take(160),
                    "schoolGrade" to updated.schoolGrade.trim().take(80),
                    "schoolSection" to updated.schoolSection.trim().take(40),
                    "schoolLocation" to updated.schoolLocation.trim().take(500),
                    "homeLocation" to updated.homeLocation.trim().take(500),
                    "notes" to updated.notes.trim(),
                    "photoUrl" to updated.photoUrl.trim(),
                    "status" to updated.status,
                    "previousGroups" to prevGroups.takeLast(30),
                    "previousLevels" to prevLevels.takeLast(30),
                    "transferDates" to transferDates.takeLast(30),
                    "version" to remoteVersion + 1L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val action = when {
                updated.groupId != existingScout.groupId -> "نقل كشاف إلى فرقة أخرى"
                updated.status != existingScout.status -> if (updated.status == "archived") "أرشفة كشاف" else "استعادة كشاف"
                else -> "تعديل بيانات كشاف"
            }
            if (updated.groupId != existingScout.groupId) {
                runCatching {
                    val uid = auth.currentUser?.uid ?: actor.uid
                    db.collection("careerEvents").document("car_tr_${java.util.UUID.randomUUID().toString().replace("-", "").take(10)}").set(
                        mapOf(
                            "groupId" to updated.groupId,
                            "scoutId" to existingScout.id,
                            "scoutName" to updated.fullName.trim().take(120),
                            "eventType" to "transfer",
                            "title" to "نقل من ${existingScout.groupName} إلى ${groupDisplayName(updated.groupId)}",
                            "description" to "توثيق انتقال تلقائي",
                            "eventDate" to FormatUtils.todayIso(),
                            "categoryId" to ScoutCategory.SCOUT.raw,
                            "recordedBy" to uid,
                            "recordedByName" to actor.displayName.ifBlank { "قائد" },
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            writeAuditLog(
                actor, updated.groupId, groupDisplayName(updated.groupId),
                "scout", existingScout.id, action,
                "${existingScout.fullName} | ${existingScout.groupName} | ${existingScout.status}",
                "${updated.fullName} | ${groupDisplayName(updated.groupId)} | ${updated.status}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Attendance ---
    fun observeAttendanceSessions(actor: UserAccount, selectedGroupId: String?): Flow<List<AttendanceSession>> {
        val uid = actor.uid
        val query: Query = when {
            !actor.parsedRole.canViewAllGroups -> db.collection("attendanceSessions").whereEqualTo("groupId", actor.groupId)
            !selectedGroupId.isNullOrBlank() -> db.collection("attendanceSessions").whereEqualTo("groupId", selectedGroupId)
            else -> db.collection("attendanceSessions")
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(AttendanceSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.sessionDate }
            }
            .logAndRethrow(OperationType.LIST, "attendanceSessions", uid)
    }

    fun observeAttendanceRecords(actor: UserAccount, selectedGroupId: String?): Flow<List<AttendanceRecord>> {
        val uid = actor.uid
        val query: Query = when {
            !actor.parsedRole.canViewAllGroups -> db.collection("attendanceRecords").whereEqualTo("groupId", actor.groupId)
            !selectedGroupId.isNullOrBlank() -> db.collection("attendanceRecords").whereEqualTo("groupId", selectedGroupId)
            else -> db.collection("attendanceRecords")
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.sessionDate }
            }
            .logAndRethrow(OperationType.LIST, "attendanceRecords", uid)
    }

    suspend fun saveAttendanceSessionWithRecords(
        groupId: String,
        title: String,
        sessionDate: String,
        sessionTime: String,
        location: String,
        notes: String,
        records: List<Triple<Scout, String, String>>, // Scout, statusRaw, note/excuseReason
        actor: UserAccount,
        existingSessionId: String? = null,
        sessionType: String = "meeting",
        activityId: String = "",
        excuseReasons: Map<String, String> = emptyMap(),
        ratings: Map<String, String> = emptyMap()
    ): Result<Unit> {
        val sessionId = existingSessionId ?: "att_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        return try {
            val uid = requireUserId()
            val present = records.count { it.second == "present" }
            val absent = records.count { it.second == "absent" }
            val excused = records.count { it.second == "excused" }
            val actorName = actor.displayName.ifBlank { "قائد" }

            val batch = db.batch()
            val sessionRef = db.collection("attendanceSessions").document(sessionId)
            if (existingSessionId == null) {
                batch.set(
                    sessionRef,
                    mapOf(
                        "groupId" to groupId,
                        "title" to title.trim(),
                        "sessionDate" to sessionDate,
                        "sessionTime" to sessionTime,
                        "location" to location.trim(),
                        "notes" to notes.trim(),
                        "sessionType" to sessionType.takeIf { it in listOf("meeting", "activity") }.orEmpty().ifBlank { "meeting" },
                        "activityId" to activityId.trim(),
                        "categoryId" to ScoutCategory.SCOUT.raw,
                        "presentCount" to present,
                        "absentCount" to absent,
                        "excusedCount" to excused,
                        "recordedBy" to uid,
                        "recordedByName" to actorName,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    sessionRef,
                    mapOf(
                        "title" to title.trim(),
                        "sessionDate" to sessionDate,
                        "sessionTime" to sessionTime,
                        "location" to location.trim(),
                        "notes" to notes.trim(),
                        "sessionType" to sessionType.takeIf { it in listOf("meeting", "activity") }.orEmpty().ifBlank { "meeting" },
                        "activityId" to activityId.trim(),
                        "categoryId" to ScoutCategory.SCOUT.raw,
                        "presentCount" to present,
                        "absentCount" to absent,
                        "excusedCount" to excused,
                        "recordedBy" to uid,
                        "recordedByName" to actorName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val existingRecordIds = if (existingSessionId != null) {
                db.collection("attendanceRecords")
                    .whereEqualTo("sessionId", existingSessionId)
                    .whereEqualTo("groupId", groupId)
                    .get()
                    .await()
                    .documents
                    .map { it.id }
                    .toSet()
            } else {
                emptySet()
            }

            records.forEach { (scout, statusRaw, note) ->
                val recId = "${sessionId}_${scout.id}"
                val recRef = db.collection("attendanceRecords").document(recId)
                val excuseReason = if (statusRaw == "excused") {
                    (excuseReasons[scout.id] ?: note).trim().take(300)
                } else ""
                val rating = ratings[scout.id]?.takeIf { it in listOf("good", "average", "poor") } ?: ""
                if (recId in existingRecordIds) {
                    batch.update(
                        recRef,
                        mapOf(
                            "status" to statusRaw,
                            "notes" to note.trim(),
                            "excuseReason" to excuseReason,
                            "rating" to rating,
                            "activityId" to activityId.trim(),
                            "scoutName" to scout.fullName,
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
                            "groupId" to groupId,
                            "scoutId" to scout.id,
                            "scoutName" to scout.fullName,
                            "sessionDate" to sessionDate,
                            "status" to statusRaw,
                            "notes" to note.trim(),
                            "excuseReason" to excuseReason,
                            "rating" to rating,
                            "activityId" to activityId.trim(),
                            "categoryId" to ScoutCategory.SCOUT.raw,
                            "recordedBy" to uid,
                            "recordedByName" to actorName,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()

            writeAuditLog(
                actor, groupId, groupDisplayName(groupId),
                "attendance", sessionId,
                if (existingSessionId == null) "تسجيل حضور وغياب" else "تعديل سجل حضور وغياب",
                "", "$title — حاضر: $present | غائب: $absent | مجاز/معتذر: $excused"
            )
            emitNotification(
                groupId,
                "ملخص حضور: $title",
                "حاضر: $present | غائب: $absent | مجاز/معتذر: $excused (${groupDisplayName(groupId)})",
                "attendance",
                listOf(UserRole.GENERAL_SUPERVISOR.name, UserRole.CATEGORY_LEADER.name, UserRole.GROUP_LEADER.name)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "attendanceSessions/$sessionId")
            Result.failure(e)
        }
    }

    suspend fun deleteAttendanceSession(session: AttendanceSession, actor: UserAccount): Result<Unit> {
        return try {
            requireUserId()
            val recordsSnap = db.collection("attendanceRecords")
                .whereEqualTo("sessionId", session.id)
                .whereEqualTo("groupId", session.groupId)
                .get()
                .await()
            val batch = db.batch()
            recordsSnap.documents.forEach { batch.delete(it.reference) }
            batch.delete(db.collection("attendanceSessions").document(session.id))
            batch.commit().await()
            writeAuditLog(
                actor, session.groupId, groupDisplayName(session.groupId),
                "attendance", session.id, "حذف جلسة حضور",
                "${session.title} (${session.sessionDate})", "تم الحذف مع ${recordsSnap.size()} سجل"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "attendanceSessions/${session.id}")
            Result.failure(e)
        }
    }

    // --- Activities ---
    fun observeActivities(actor: UserAccount, selectedGroupId: String?): Flow<List<ScoutActivity>> {
        val uid = actor.uid
        val query: Query = when {
            !actor.parsedRole.canViewAllGroups -> db.collection("activities").whereEqualTo("groupId", actor.groupId)
            !selectedGroupId.isNullOrBlank() -> db.collection("activities").whereEqualTo("groupId", selectedGroupId)
            else -> db.collection("activities")
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(ScoutActivity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.activityDate }
            }
            .logAndRethrow(OperationType.LIST, "activities", uid)
    }

    suspend fun saveActivity(activity: ScoutActivity, actor: UserAccount, isNew: Boolean): Result<Unit> {
        val docId = if (isNew) "act_${UUID.randomUUID().toString().replace("-", "").take(14)}" else activity.id
        val path = "activities/$docId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("activities").document(docId)
            if (isNew) {
                ref.set(
                    mapOf(
                        "groupId" to activity.groupId,
                        "activityType" to activity.activityType,
                        "title" to activity.title.trim(),
                        "location" to activity.location.trim(),
                        "activityDate" to activity.activityDate,
                        "startTime" to activity.startTime,
                        "endTime" to activity.endTime,
                        "description" to activity.description.trim(),
                        "notes" to activity.notes.trim(),
                        "participantIds" to activity.participantIds.take(500),
                        "participantNames" to activity.participantNames.take(500),
                        "photoUrls" to activity.photoUrls.take(10),
                        "status" to "active",
                        "phase" to activity.phase.ifBlank { "active" },
                        "plannedMonth" to activity.plannedMonth.coerceIn(0L, 12L),
                        "createdBy" to uid,
                        "createdByName" to actor.displayName.ifBlank { "قائد" },
                        "version" to 1,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                writeAuditLog(
                    actor, activity.groupId, groupDisplayName(activity.groupId),
                    "activity", docId, "إضافة نشاط كشفي",
                    "", "${activity.title} (${activity.participantIds.size} مشارك)"
                )
                emitNotification(
                    activity.groupId,
                    "نشاط جديد: ${activity.title}",
                    "${activity.activityType} في ${activity.location} بتاريخ ${activity.activityDate}",
                    "activity",
                    listOf(UserRole.GENERAL_SUPERVISOR.name, UserRole.CATEGORY_LEADER.name, UserRole.GROUP_LEADER.name, UserRole.GROUP_ADMIN.name)
                )
            } else {
                val latest = ref.get().await()
                val remoteVersion = latest.getLong("version") ?: 1L
                if (remoteVersion != activity.version) {
                    return Result.failure(IllegalStateException("تعارض مزامنة: تم تعديل هذا النشاط من مستخدم آخر."))
                }
                ref.update(
                    mapOf(
                        "activityType" to activity.activityType,
                        "title" to activity.title.trim(),
                        "location" to activity.location.trim(),
                        "activityDate" to activity.activityDate,
                        "startTime" to activity.startTime,
                        "endTime" to activity.endTime,
                        "description" to activity.description.trim(),
                        "notes" to activity.notes.trim(),
                        "participantIds" to activity.participantIds.take(500),
                        "participantNames" to activity.participantNames.take(500),
                        "photoUrls" to activity.photoUrls.take(10),
                        "status" to activity.status,
                        "phase" to activity.phase.ifBlank { "active" },
                        "plannedMonth" to activity.plannedMonth.coerceIn(0L, 12L),
                        "pdfReportUrl" to activity.pdfReportUrl.trim().take(500),
                        "pdfReportTitle" to activity.pdfReportTitle.trim().take(160),
                        "version" to remoteVersion + 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                writeAuditLog(
                    actor, activity.groupId, groupDisplayName(activity.groupId),
                    "activity", docId,
                    if (activity.status == "archived") "أرشفة نشاط" else "تعديل نشاط",
                    "", activity.title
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

    suspend fun deleteActivity(activity: ScoutActivity, actor: UserAccount): Result<Unit> {
        return try {
            requireUserId()
            if (activity.linkedSessionId.isNotBlank()) {
                val recordsSnap = db.collection("attendanceRecords")
                    .whereEqualTo("sessionId", activity.linkedSessionId)
                    .whereEqualTo("groupId", activity.groupId)
                    .get()
                    .await()
                val batch = db.batch()
                recordsSnap.documents.forEach { batch.delete(it.reference) }
                batch.delete(db.collection("attendanceSessions").document(activity.linkedSessionId))
                batch.delete(db.collection("activities").document(activity.id))
                batch.commit().await()
            } else {
                db.collection("activities").document(activity.id).delete().await()
            }
            writeAuditLog(
                actor, activity.groupId, groupDisplayName(activity.groupId),
                "activity", activity.id, "حذف نشاط كشفي",
                "${activity.title} (${activity.activityDate})", "تم الحذف"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "activities/${activity.id}")
            Result.failure(e)
        }
    }

    private fun ensureCanResetGroup(groupId: String, actor: UserAccount) {
        val allowed = actor.parsedRole.canViewAllGroups ||
            (actor.parsedRole == UserRole.GROUP_LEADER && actor.groupId == groupId)
        if (!allowed) {
            throw SecurityException("ليس لديك صلاحية تصفير هذه الفرقة.")
        }
        if (groupId.isBlank()) {
            throw IllegalArgumentException("معرّف الفرقة غير صالح.")
        }
    }

    private suspend fun deleteDocumentRefsInChunks(refs: List<com.google.firebase.firestore.DocumentReference>) {
        refs.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it) }
            batch.commit().await()
        }
    }

    /** Deletes ALL activities (and activity-linked attendance sessions/records) strictly for the given groupId. */
    suspend fun resetGroupActivities(groupId: String, actor: UserAccount): Result<Int> {
        return try {
            requireUserId()
            ensureCanResetGroup(groupId, actor)
            val activitiesSnap = db.collection("activities").whereEqualTo("groupId", groupId).get().await()
            val sessionsSnap = db.collection("attendanceSessions").whereEqualTo("groupId", groupId).get().await()
            val recordsSnap = db.collection("attendanceRecords").whereEqualTo("groupId", groupId).get().await()

            val activitySessionIds = activitiesSnap.documents
                .mapNotNull { it.getString("linkedSessionId")?.takeIf(String::isNotBlank) }
                .toSet()
            val sessionsToDelete = sessionsSnap.documents.filter { doc ->
                doc.id in activitySessionIds ||
                    doc.getString("sessionType") == "activity" ||
                    !doc.getString("activityId").isNullOrBlank()
            }
            val sessionIdSet = sessionsToDelete.map { it.id }.toSet()
            val recordsToDelete = recordsSnap.documents.filter { doc ->
                doc.getString("sessionId") in sessionIdSet || !doc.getString("activityId").isNullOrBlank()
            }

            val refs = activitiesSnap.documents.map { it.reference } +
                sessionsToDelete.map { it.reference } +
                recordsToDelete.map { it.reference }
            deleteDocumentRefsInChunks(refs)

            val deletedActivitiesCount = activitiesSnap.size()
            writeAuditLog(
                actor, groupId, groupDisplayName(groupId),
                "groupReset", "activities_$groupId", "تصفير جميع نشاطات الفرقة",
                "نشاطات: $deletedActivitiesCount، جلسات مرتبطة: ${sessionsToDelete.size}، سجلات: ${recordsToDelete.size}",
                "تم حذف جميع نشاطات الفرقة فقط دون التأثير على الفرق الأخرى"
            )
            emitNotification(
                groupId,
                "تصفير نشاطات ${groupDisplayName(groupId)}",
                "تم حذف $deletedActivitiesCount نشاط مع سجلات الحضور المرتبطة بالأنشطة بواسطة ${actor.displayName.ifBlank { "قائد" }}.",
                "reset",
                listOf(UserRole.GENERAL_SUPERVISOR.name, UserRole.CATEGORY_LEADER.name, UserRole.GROUP_LEADER.name)
            )
            Result.success(deletedActivitiesCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "activities?groupId=$groupId")
            Result.failure(e)
        }
    }

    /** Deletes ALL fundPayments and fundExpenses strictly for the given groupId. */
    suspend fun resetGroupFund(groupId: String, actor: UserAccount): Result<Int> {
        return try {
            requireUserId()
            ensureCanResetGroup(groupId, actor)
            val paymentsSnap = db.collection("fundPayments").whereEqualTo("groupId", groupId).get().await()
            val expensesSnap = db.collection("fundExpenses").whereEqualTo("groupId", groupId).get().await()
            val refs = paymentsSnap.documents.map { it.reference } + expensesSnap.documents.map { it.reference }
            deleteDocumentRefsInChunks(refs)

            val totalDeleted = paymentsSnap.size() + expensesSnap.size()
            writeAuditLog(
                actor, groupId, groupDisplayName(groupId),
                "groupReset", "fund_$groupId", "تصفير جميع بيانات صندوق الفرقة",
                "اشتراكات: ${paymentsSnap.size()}، مصروفات: ${expensesSnap.size()}",
                "تم حذف جميع بيانات صندوق الفرقة فقط دون التأثير على الفرق الأخرى"
            )
            emitNotification(
                groupId,
                "تصفير صندوق ${groupDisplayName(groupId)}",
                "تم حذف ${paymentsSnap.size()} اشتراك و${expensesSnap.size()} مصروف بواسطة ${actor.displayName.ifBlank { "قائد" }}.",
                "reset",
                listOf(UserRole.GENERAL_SUPERVISOR.name, UserRole.CATEGORY_LEADER.name, UserRole.GROUP_LEADER.name)
            )
            Result.success(totalDeleted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "fund?groupId=$groupId")
            Result.failure(e)
        }
    }

    // --- Group Fund (STRICT: non-deletable; blocked for GROUP_ADMIN) ---
    fun observeFundPayments(actor: UserAccount, selectedGroupId: String?): Flow<List<FundPayment>> {
        val uid = actor.uid
        val query: Query = when {
            !actor.parsedRole.canViewAllGroups -> db.collection("fundPayments").whereEqualTo("groupId", actor.groupId)
            !selectedGroupId.isNullOrBlank() -> db.collection("fundPayments").whereEqualTo("groupId", selectedGroupId)
            else -> db.collection("fundPayments")
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(FundPayment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.paymentDate }
            }
            .logAndRethrow(OperationType.LIST, "fundPayments", uid)
    }

    fun observeFundExpenses(actor: UserAccount, selectedGroupId: String?): Flow<List<FundExpense>> {
        val uid = actor.uid
        val query: Query = when {
            !actor.parsedRole.canViewAllGroups -> db.collection("fundExpenses").whereEqualTo("groupId", actor.groupId)
            !selectedGroupId.isNullOrBlank() -> db.collection("fundExpenses").whereEqualTo("groupId", selectedGroupId)
            else -> db.collection("fundExpenses")
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(FundExpense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.expenseDate }
            }
            .logAndRethrow(OperationType.LIST, "fundExpenses", uid)
    }

    suspend fun recordFundPayment(payment: FundPayment, actor: UserAccount): Result<Unit> {
        if (!SafeUrlUtils.isAllowedPdfUrl(payment.pdfReportUrl)) {
            return Result.failure(IllegalArgumentException("رابط PDF يجب أن يبدأ بـ https://"))
        }
        val periodKey = "${payment.groupId}_${payment.scoutId}_${payment.year}_${payment.month}_${payment.week}"
        val isCorrection = payment.correctionOfId.isNotBlank()
        val docId = if (isCorrection) {
            "pay_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        } else {
            "pay_${FormatUtils.sanitizeId(periodKey)}"
        }
        val path = "fundPayments/$docId"
        return try {
            val uid = requireUserId()
            val status = PaymentStatus.fromRaw(payment.status)
            if ((status == PaymentStatus.PAID || status == PaymentStatus.PARTIAL) && payment.amountIqd !in 1000L..30000L) {
                return Result.failure(IllegalArgumentException("المبلغ يجب أن يكون بين 1,000 و 30,000 دينار عراقي."))
            }
            // Deterministic duplicate guard for non-correction payments
            if (!isCorrection) {
                val existing = db.collection("fundPayments").document(docId).get().await()
                if (existing.exists() && existing.getBoolean("voided") != true) {
                    return Result.failure(IllegalStateException("يوجد اشتراك مسجّل مسبقاً لهذا الكشاف في نفس الفترة. يرجى إلغاؤه أولاً أو تسجيل سجل تصحيح."))
                }
            }
            val receiptNo = payment.receiptNumber.ifBlank {
                "MW-${payment.year}${payment.month.toString().padStart(2, '0')}-${docId.takeLast(5).uppercase(Locale.US)}"
            }
            val payload = mapOf(
                "groupId" to payment.groupId,
                "scoutId" to payment.scoutId,
                "scoutName" to payment.scoutName,
                "year" to payment.year,
                "month" to payment.month,
                "week" to payment.week,
                "amountIqd" to payment.amountIqd,
                "status" to payment.status,
                "paymentDate" to payment.paymentDate.ifBlank { FormatUtils.todayIso() },
                "periodKey" to periodKey,
                "correctionOfId" to payment.correctionOfId,
                "notes" to payment.notes.trim(),
                "voided" to false,
                "voidReason" to "",
                "receiptNumber" to receiptNo,
                "pdfReportUrl" to payment.pdfReportUrl.trim().take(500),
                "categoryId" to ScoutCategory.SCOUT.raw,
                "recordedBy" to uid,
                "recordedByName" to actor.displayName.ifBlank { "قائد" },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("fundPayments").document(docId).set(payload).await()
            writeAuditLog(
                actor, payment.groupId, groupDisplayName(payment.groupId),
                "fundPayment", docId,
                if (isCorrection) "سجل تصحيح مالي" else "تسجيل اشتراك مالي",
                payment.correctionOfId,
                "${payment.scoutName} | ${FormatUtils.formatIqd(payment.amountIqd)} | ${status.arabicLabel}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordFundExpense(expense: FundExpense, actor: UserAccount): Result<Unit> {
        if (!SafeUrlUtils.isAllowedPdfUrl(expense.pdfReportUrl)) {
            return Result.failure(IllegalArgumentException("رابط تقرير PDF يجب أن يبدأ بـ https://"))
        }
        val docId = "exp_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val path = "fundExpenses/$docId"
        return try {
            val uid = requireUserId()
            if (expense.amountIqd < 100L) {
                return Result.failure(IllegalArgumentException("مبلغ المصروف يجب أن يكون أكبر من 100 دينار عراقي."))
            }
            val payload = mapOf(
                "groupId" to expense.groupId,
                "reason" to expense.reason.trim(),
                "amountIqd" to expense.amountIqd,
                "expenseDate" to expense.expenseDate.ifBlank { FormatUtils.todayIso() },
                "responsibleName" to expense.responsibleName.trim().ifBlank { actor.displayName },
                "receiptUrl" to expense.receiptUrl.trim(),
                "pdfReportUrl" to expense.pdfReportUrl.trim().take(500),
                "pdfReportTitle" to expense.pdfReportTitle.trim().take(160),
                "correctionOfId" to expense.correctionOfId,
                "notes" to expense.notes.trim(),
                "voided" to false,
                "voidReason" to "",
                "categoryId" to ScoutCategory.SCOUT.raw,
                "recordedBy" to uid,
                "recordedByName" to actor.displayName.ifBlank { "قائد" },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("fundExpenses").document(docId).set(payload).await()
            writeAuditLog(
                actor, expense.groupId, groupDisplayName(expense.groupId),
                "fundExpense", docId,
                if (expense.correctionOfId.isNotBlank()) "سجل تصحيح مصروف" else "تسجيل مصروف مالي",
                expense.correctionOfId,
                "${expense.reason} | ${FormatUtils.formatIqd(expense.amountIqd)}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun voidFundPayment(payment: FundPayment, reason: String, actor: UserAccount): Result<Unit> {
        val cleanReason = reason.trim().ifBlank { "إلغاء إداري" }.take(300)
        return try {
            requireUserId()
            db.collection("fundPayments").document(payment.id).update(
                mapOf(
                    "voided" to true,
                    "voidReason" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(
                actor, payment.groupId, groupDisplayName(payment.groupId),
                "fundPayment", payment.id, "إلغاء وصل اشتراك مالي",
                "${payment.scoutName} | ${FormatUtils.formatIqd(payment.amountIqd)}",
                "ملغي — السبب: $cleanReason"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "fundPayments/${payment.id}")
            Result.failure(e)
        }
    }

    suspend fun voidFundExpense(expense: FundExpense, reason: String, actor: UserAccount): Result<Unit> {
        val cleanReason = reason.trim().ifBlank { "إلغاء إداري" }.take(300)
        return try {
            requireUserId()
            db.collection("fundExpenses").document(expense.id).update(
                mapOf(
                    "voided" to true,
                    "voidReason" to cleanReason,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(
                actor, expense.groupId, groupDisplayName(expense.groupId),
                "fundExpense", expense.id, "إلغاء مصروف مالي",
                "${expense.reason} | ${FormatUtils.formatIqd(expense.amountIqd)}",
                "ملغي — السبب: $cleanReason"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "fundExpenses/${expense.id}")
            Result.failure(e)
        }
    }

    suspend fun hardDeleteVoidedPayment(payment: FundPayment, actor: UserAccount): Result<Unit> {
        if (!payment.voided || actor.parsedRole != UserRole.GENERAL_SUPERVISOR) {
            return Result.failure(IllegalStateException("الحذف النهائي متاح للمشرف العام فقط وللسجلات الملغاة مسبقاً."))
        }
        return try {
            requireUserId()
            db.collection("fundPayments").document(payment.id).delete().await()
            writeAuditLog(
                actor, payment.groupId, groupDisplayName(payment.groupId),
                "fundPayment", payment.id, "حذف نهائي لسجل مالي ملغى",
                "${payment.scoutName} | ${FormatUtils.formatIqd(payment.amountIqd)}", "تم الحذف النهائي"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "fundPayments/${payment.id}")
            Result.failure(e)
        }
    }

    suspend fun hardDeleteVoidedExpense(expense: FundExpense, actor: UserAccount): Result<Unit> {
        if (!expense.voided || actor.parsedRole != UserRole.GENERAL_SUPERVISOR) {
            return Result.failure(IllegalStateException("الحذف النهائي متاح للمشرف العام فقط وللسجلات الملغاة مسبقاً."))
        }
        return try {
            requireUserId()
            db.collection("fundExpenses").document(expense.id).delete().await()
            writeAuditLog(
                actor, expense.groupId, groupDisplayName(expense.groupId),
                "fundExpense", expense.id, "حذف نهائي لمصروف ملغى",
                "${expense.reason} | ${FormatUtils.formatIqd(expense.amountIqd)}", "تم الحذف النهائي"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "fundExpenses/${expense.id}")
            Result.failure(e)
        }
    }

    // --- Reports ---
    fun observeReports(actor: UserAccount, selectedGroupId: String?): Flow<List<MonthlyReport>> {
        val uid = actor.uid
        val query: Query = when {
            !actor.parsedRole.canViewAllGroups -> db.collection("monthlyReports").whereEqualTo("groupId", actor.groupId)
            !selectedGroupId.isNullOrBlank() -> db.collection("monthlyReports").whereEqualTo("groupId", selectedGroupId)
            else -> db.collection("monthlyReports")
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(MonthlyReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .logAndRethrow(OperationType.LIST, "monthlyReports", uid)
    }

    suspend fun saveReport(report: MonthlyReport, actor: UserAccount): Result<Unit> {
        val docId = "rep_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        return try {
            val uid = requireUserId()
            db.collection("monthlyReports").document(docId).set(
                mapOf(
                    "groupId" to report.groupId,
                    "groupName" to report.groupName,
                    "periodType" to report.periodType,
                    "year" to report.year,
                    "month" to report.month,
                    "half" to report.half,
                    "totalScouts" to report.totalScouts,
                    "activeScouts" to report.activeScouts,
                    "archivedScouts" to report.archivedScouts,
                    "totalMeetings" to report.totalMeetings,
                    "attendanceRate" to report.attendanceRate,
                    "totalActivities" to report.totalActivities,
                    "totalIncomeIqd" to report.totalIncomeIqd,
                    "totalExpenseIqd" to report.totalExpenseIqd,
                    "balanceIqd" to report.balanceIqd,
                    "paidCount" to report.paidCount,
                    "unpaidCount" to report.unpaidCount,
                    "generatedBy" to uid,
                    "generatedByName" to actor.displayName.ifBlank { "قائد" },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            emitNotification(
                report.groupId,
                "تقرير جديد: ${report.groupName}",
                "الإيرادات: ${FormatUtils.formatIqd(report.totalIncomeIqd)} | المصروفات: ${FormatUtils.formatIqd(report.totalExpenseIqd)} | الرصيد: ${FormatUtils.formatIqd(report.balanceIqd)} | المسددون: ${report.paidCount} | غير المسددين: ${report.unpaidCount}",
                "report",
                listOf(UserRole.GENERAL_SUPERVISOR.name, UserRole.CATEGORY_LEADER.name, UserRole.GROUP_LEADER.name)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "monthlyReports/$docId")
            Result.failure(e)
        }
    }

    // --- Notifications ---
    fun observeNotifications(actor: UserAccount): Flow<List<AppNotification>> {
        val uid = actor.uid
        val query: Query = if (actor.parsedRole.canViewAllGroups) {
            db.collection("notifications")
        } else {
            db.collection("notifications").whereIn("groupId", listOf(actor.groupId, "all"))
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                    .take(100)
            }
            .logAndRethrow(OperationType.LIST, "notifications", uid)
    }

    // --- Audit Logs (Immutable) ---
    fun observeAuditLogs(actor: UserAccount, selectedGroupId: String?): Flow<List<AuditLog>> {
        val uid = actor.uid
        val query: Query = when {
            !actor.parsedRole.canViewAllGroups -> db.collection("auditLogs").whereEqualTo("groupId", actor.groupId)
            !selectedGroupId.isNullOrBlank() -> db.collection("auditLogs").whereEqualTo("groupId", selectedGroupId)
            else -> db.collection("auditLogs")
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                    .take(150)
            }
            .logAndRethrow(OperationType.LIST, "auditLogs", uid)
    }

    // --- Settings ---
    fun observeSettings(uid: String): Flow<AppSettings?> =
        db.collection("settings").document("app_config")
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(AppSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .logAndRethrow(OperationType.GET, "settings/app_config", uid)

    suspend fun updateSettings(settings: AppSettings, actor: UserAccount): Result<Unit> {
        return try {
            val uid = requireUserId()
            val ref = db.collection("settings").document("app_config")
            val existing = ref.get().await()
            val driveEnabled = settings.driveEnabled || (existing.getBoolean("driveEnabled") ?: false)
            val driveRoot = settings.driveRootFolderId.ifBlank { existing.getString("driveRootFolderId").orEmpty() }.take(128)
            val driveBackup = settings.driveBackupFolderId.ifBlank { existing.getString("driveBackupFolderId").orEmpty() }.take(128)
            val driveOwner = settings.driveOwnerEmail.ifBlank { existing.getString("driveOwnerEmail").orEmpty() }.take(200)
            ref.set(
                mapOf(
                    "orgName" to settings.orgName.trim().ifBlank { ORG_NAME_AR },
                    "motto" to settings.motto.trim().ifBlank { ORG_MOTTO_AR },
                    "defaultMonthlyFeeIqd" to settings.defaultMonthlyFeeIqd.coerceIn(1000L, 30000L),
                    "minFeeIqd" to settings.minFeeIqd.coerceIn(0L, 30000L),
                    "maxFeeIqd" to settings.maxFeeIqd.coerceIn(1000L, 100000L),
                    "activeYear" to settings.activeYear.coerceIn(2020L, 2100L),
                    "githubRepo" to settings.githubRepo.trim().take(160),
                    "driveEnabled" to driveEnabled,
                    "driveRootFolderId" to driveRoot,
                    "driveBackupFolderId" to driveBackup,
                    "driveOwnerEmail" to driveOwner,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(
                actor, "all", ORG_NAME_AR,
                "settings", "app_config", "تحديث إعدادات الجمعية",
                "", "الاشتراك الافتراضي: ${FormatUtils.formatIqd(settings.defaultMonthlyFeeIqd)}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "settings/app_config")
            Result.failure(e)
        }
    }

    suspend fun saveDriveSettings(
        driveEnabled: Boolean,
        rootFolderId: String,
        backupFolderId: String,
        ownerEmail: String,
        actor: UserAccount
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (actor.parsedRole != UserRole.GENERAL_SUPERVISOR) {
                return Result.failure(IllegalStateException("إعداد التخزين السحابي Google Drive متاح للمشرف العام فقط."))
            }
            val ref = db.collection("settings").document("app_config")
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "driveEnabled" to driveEnabled,
                        "driveRootFolderId" to rootFolderId.trim().take(128),
                        "driveBackupFolderId" to backupFolderId.trim().take(128),
                        "driveOwnerEmail" to ownerEmail.trim().take(200),
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "orgName" to ORG_NAME_AR,
                        "motto" to ORG_MOTTO_AR,
                        "defaultMonthlyFeeIqd" to 5000,
                        "minFeeIqd" to 1000,
                        "maxFeeIqd" to 30000,
                        "activeYear" to FormatUtils.currentYear(),
                        "githubRepo" to "",
                        "driveEnabled" to driveEnabled,
                        "driveRootFolderId" to rootFolderId.trim().take(128),
                        "driveBackupFolderId" to backupFolderId.trim().take(128),
                        "driveOwnerEmail" to ownerEmail.trim().take(200),
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            writeAuditLog(
                actor, "all", ORG_NAME_AR,
                "settings", "drive_config", "تحديث ربط Google Drive السحابي",
                "", "الحالة: ${if (driveEnabled) "مفعّل" else "معطّل"} | المالك: ${ownerEmail.ifBlank { "-" }}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "settings/app_config")
            Result.failure(e)
        }
    }

    // --- Backup Restore (General Supervisor only) ---
    suspend fun restoreBackupJson(jsonText: String, actor: UserAccount): Result<String> {
        return try {
            val uid = requireUserId()
            if (actor.parsedRole != UserRole.GENERAL_SUPERVISOR) {
                return Result.failure(IllegalStateException("استعادة النسخة الاحتياطية متاحة للمشرف العام فقط."))
            }
            val root = JSONObject(jsonText)
            val validGroupIds = PRESEEDED_GROUPS.map { it.id }.toSet()
            val actorName = actor.displayName.ifBlank { "المشرف العام" }
            val idRegex = Regex("^[a-zA-Z0-9_\\-]+$")

            val operations = mutableListOf<Pair<String, Map<String, Any>>>()
            var scoutsCount = 0
            var sessionsCount = 0
            var recordsCount = 0
            var activitiesCount = 0
            var paymentsCount = 0
            var expensesCount = 0
            var growthCount = 0
            var skippedCount = 0

            fun strList(o: JSONObject, key: String, max: Int): List<String> =
                o.optJSONArray(key)?.let { arr ->
                    (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }.take(max)
                } ?: emptyList()

            fun safeDocId(o: JSONObject, fallback: String): String {
                val raw = o.optString("id").trim()
                return if (raw.isNotBlank() && raw.length <= 128 && idRegex.matches(raw)) raw else FormatUtils.sanitizeId(fallback)
            }

            root.optJSONArray("scouts")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val fullName = o.optString("fullName").trim()
                    val gid = o.optString("groupId").trim()
                    if (fullName.length < 2 || gid !in validGroupIds) { skippedCount++; continue }
                    val code = o.optString("scoutCode").trim().takeIf { it.length in 2..40 }
                        ?: "MW-${(1000..9999).random()}"
                    val birthDate = o.optString("birthDate").trim().takeIf { it.length in 8..20 } ?: "2012-01-01"
                    val joinDate = o.optString("joinDate").trim().takeIf { it.length in 8..20 } ?: FormatUtils.todayIso()
                    val status = o.optString("status").trim().takeIf { it == "active" || it == "archived" } ?: "active"
                    val docId = safeDocId(o, "sc_rst_${gid}_${code}")
                    operations.add(
                        "scouts/$docId" to mapOf(
                            "scoutCode" to code,
                            "fullName" to fullName.take(120),
                            "birthDate" to birthDate,
                            "phone" to o.optString("phone").trim().take(40),
                            "guardianName" to o.optString("guardianName").trim().take(120),
                            "guardianPhone" to o.optString("guardianPhone").trim().take(40),
                            "joinDate" to joinDate,
                            "groupId" to gid,
                            "groupName" to groupDisplayName(gid),
                            "scoutLevel" to "SCOUT",
                            "responsibility" to o.optString("responsibility").takeIf {
                                it in listOf("", "first_corporal", "patrol_leader", "quartermaster", "treasurer", "activities_officer", "media_officer")
                            }.orEmpty(),
                            "experienceLevel" to o.optString("experienceLevel").takeIf {
                                it in listOf("new", "experienced")
                            }.orEmpty().ifBlank { "new" },
                            "categoryId" to ScoutCategory.SCOUT.raw,
                            "specialty" to o.optString("specialty").trim().take(120),
                            "schoolName" to o.optString("schoolName").trim().take(160),
                            "schoolGrade" to o.optString("schoolGrade").trim().take(80),
                            "schoolSection" to o.optString("schoolSection").trim().take(40),
                            "schoolLocation" to o.optString("schoolLocation").trim().take(500),
                            "homeLocation" to o.optString("homeLocation").trim().take(500),
                            "notes" to o.optString("notes").trim().take(1000),
                            "photoUrl" to "",
                            "status" to status,
                            "previousGroups" to strList(o, "previousGroups", 30),
                            "previousLevels" to strList(o, "previousLevels", 30),
                            "transferDates" to strList(o, "transferDates", 30),
                            "createdBy" to uid,
                            "createdByName" to actorName,
                            "version" to 1,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    scoutsCount++
                }
            }

            root.optJSONArray("attendanceSessions")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("title").trim()
                    val gid = o.optString("groupId").trim()
                    val date = o.optString("sessionDate").trim()
                    if (title.length < 2 || gid !in validGroupIds || date.length !in 8..20) { skippedCount++; continue }
                    val docId = safeDocId(o, "att_rst_${gid}_${date}_${title.hashCode()}")
                    operations.add(
                        "attendanceSessions/$docId" to mapOf(
                            "groupId" to gid,
                            "title" to title.take(160),
                            "sessionDate" to date,
                            "sessionTime" to o.optString("sessionTime").trim().ifBlank { "16:00" }.take(20),
                            "location" to o.optString("location").trim().take(160),
                            "notes" to o.optString("notes").trim().take(1000),
                            "sessionType" to o.optString("sessionType").takeIf { it in listOf("meeting", "activity") }.orEmpty().ifBlank { "meeting" },
                            "activityId" to o.optString("activityId").trim().take(128),
                            "categoryId" to ScoutCategory.SCOUT.raw,
                            "presentCount" to o.optInt("presentCount", 0).coerceIn(0, 2000),
                            "absentCount" to o.optInt("absentCount", 0).coerceIn(0, 2000),
                            "excusedCount" to o.optInt("excusedCount", 0).coerceIn(0, 2000),
                            "recordedBy" to uid,
                            "recordedByName" to actorName,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    sessionsCount++
                }
            }

            root.optJSONArray("attendanceRecords")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val gid = o.optString("groupId").trim()
                    val sessionId = o.optString("sessionId").trim()
                    val scoutId = o.optString("scoutId").trim()
                    val date = o.optString("sessionDate").trim()
                    val statusRaw = o.optString("status").takeIf { it in listOf("present", "absent", "excused") } ?: "absent"
                    if (gid !in validGroupIds || !idRegex.matches(sessionId) || !idRegex.matches(scoutId) || date.length !in 8..20) { skippedCount++; continue }
                    val docId = safeDocId(o, "${sessionId}_${scoutId}")
                    operations.add(
                        "attendanceRecords/$docId" to mapOf(
                            "sessionId" to sessionId,
                            "groupId" to gid,
                            "scoutId" to scoutId,
                            "scoutName" to o.optString("scoutName").trim().ifBlank { "كشاف" }.take(120),
                            "sessionDate" to date,
                            "status" to statusRaw,
                            "notes" to o.optString("notes").trim().take(500),
                            "excuseReason" to o.optString("excuseReason").trim().take(300),
                            "rating" to o.optString("rating").takeIf { it in listOf("", "good", "average", "poor") }.orEmpty(),
                            "activityId" to o.optString("activityId").trim().take(128),
                            "categoryId" to ScoutCategory.SCOUT.raw,
                            "recordedBy" to uid,
                            "recordedByName" to actorName,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    recordsCount++
                }
            }

            root.optJSONArray("activities")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = o.optString("title").trim()
                    val gid = o.optString("groupId").trim()
                    val date = o.optString("activityDate").trim()
                    if (title.length < 2 || gid !in validGroupIds || date.length !in 8..20) { skippedCount++; continue }
                    val status = o.optString("status").trim().takeIf { it == "active" || it == "archived" } ?: "active"
                    val pdfUrl = o.optString("pdfReportUrl").trim().takeIf { SafeUrlUtils.isAllowedPdfUrl(it) }.orEmpty()
                    val docId = safeDocId(o, "act_rst_${gid}_${date}_${title.hashCode()}")
                    operations.add(
                        "activities/$docId" to mapOf(
                            "groupId" to gid,
                            "activityType" to o.optString("activityType").trim().ifBlank { "اجتماع كشفي" }.take(80),
                            "title" to title.take(160),
                            "location" to o.optString("location").trim().ifBlank { "المقر" }.take(160),
                            "activityDate" to date,
                            "startTime" to o.optString("startTime").trim().ifBlank { "16:00" }.take(20),
                            "endTime" to o.optString("endTime").trim().ifBlank { "18:00" }.take(20),
                            "description" to o.optString("description").trim().take(2000),
                            "notes" to o.optString("notes").trim().take(1000),
                            "participantIds" to strList(o, "participantIds", 500),
                            "participantNames" to strList(o, "participantNames", 500),
                            "photoUrls" to emptyList<String>(),
                            "status" to status,
                            "phase" to o.optString("phase").takeIf { it in listOf("planning", "active", "completed", "cancelled") }.orEmpty().ifBlank { "active" },
                            "plannedMonth" to o.optInt("plannedMonth", 0).coerceIn(0, 12),
                            "categoryId" to ScoutCategory.SCOUT.raw,
                            "linkedSessionId" to o.optString("linkedSessionId").trim().take(128),
                            "presentCount" to o.optInt("presentCount", 0).coerceIn(0, 2000),
                            "absentCount" to o.optInt("absentCount", 0).coerceIn(0, 2000),
                            "excusedCount" to o.optInt("excusedCount", 0).coerceIn(0, 2000),
                            "pdfReportUrl" to pdfUrl,
                            "pdfReportTitle" to o.optString("pdfReportTitle").trim().take(160),
                            "createdBy" to uid,
                            "createdByName" to actorName,
                            "version" to 1,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    activitiesCount++
                }
            }

            root.optJSONArray("fundPayments")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val gid = o.optString("groupId").trim()
                    val scoutId = o.optString("scoutId").trim()
                    val scoutName = o.optString("scoutName").trim()
                    val statusRaw = o.optString("status").trim().takeIf { it in listOf("paid", "unpaid", "partial", "exempt") } ?: "paid"
                    val amount = o.optLong("amountIqd", 0L)
                    val year = o.optInt("year", FormatUtils.currentYear())
                    val month = o.optInt("month", FormatUtils.currentMonth())
                    val week = o.optInt("week", 0)
                    val payDate = o.optString("paymentDate").trim()
                    val validAmount = if (statusRaw == "paid" || statusRaw == "partial") amount in 1000L..30000L else amount in 0L..30000L
                    if (gid !in validGroupIds || !idRegex.matches(scoutId) || scoutName.isBlank() ||
                        !validAmount || year !in 2020..2100 || month !in 1..12 || week !in 0..4 || payDate.length !in 8..20
                    ) { skippedCount++; continue }
                    val periodKey = "${gid}_${scoutId}_${year}_${month}_${week}"
                    val docId = safeDocId(o, "pay_${periodKey}")
                    operations.add(
                        "fundPayments/$docId" to mapOf(
                            "groupId" to gid,
                            "scoutId" to scoutId,
                            "scoutName" to scoutName.take(120),
                            "year" to year,
                            "month" to month,
                            "week" to week,
                            "amountIqd" to amount,
                            "status" to statusRaw,
                            "paymentDate" to payDate,
                            "periodKey" to periodKey.take(180),
                            "correctionOfId" to o.optString("correctionOfId").trim().take(128),
                            "notes" to o.optString("notes").trim().take(500),
                            "voided" to o.optBoolean("voided", false),
                            "voidReason" to o.optString("voidReason").trim().take(300),
                            "receiptNumber" to o.optString("receiptNumber").trim().take(80),
                            "pdfReportUrl" to o.optString("pdfReportUrl").trim().takeIf { SafeUrlUtils.isAllowedPdfUrl(it) }.orEmpty(),
                            "categoryId" to ScoutCategory.SCOUT.raw,
                            "recordedBy" to uid,
                            "recordedByName" to actorName,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    paymentsCount++
                }
            }

            root.optJSONArray("fundExpenses")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val gid = o.optString("groupId").trim()
                    val reason = o.optString("reason").trim()
                    val amount = o.optLong("amountIqd", 0L)
                    val expDate = o.optString("expenseDate").trim()
                    if (gid !in validGroupIds || reason.length < 2 || amount !in 100L..100000000L || expDate.length !in 8..20) { skippedCount++; continue }
                    val docId = safeDocId(o, "exp_rst_${gid}_${expDate}_${reason.hashCode()}")
                    operations.add(
                        "fundExpenses/$docId" to mapOf(
                            "groupId" to gid,
                            "reason" to reason.take(200),
                            "amountIqd" to amount,
                            "expenseDate" to expDate,
                            "responsibleName" to o.optString("responsibleName").trim().ifBlank { actorName }.take(120),
                            "receiptUrl" to "",
                            "pdfReportUrl" to o.optString("pdfReportUrl").trim().takeIf { SafeUrlUtils.isAllowedPdfUrl(it) }.orEmpty(),
                            "pdfReportTitle" to o.optString("pdfReportTitle").trim().take(160),
                            "correctionOfId" to o.optString("correctionOfId").trim().take(128),
                            "notes" to o.optString("notes").trim().take(500),
                            "voided" to o.optBoolean("voided", false),
                            "voidReason" to o.optString("voidReason").trim().take(300),
                            "categoryId" to ScoutCategory.SCOUT.raw,
                            "recordedBy" to uid,
                            "recordedByName" to actorName,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    expensesCount++
                }
            }

            root.optJSONArray("scoutBadges")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val gid = o.optString("groupId").trim()
                    val scoutId = o.optString("scoutId").trim()
                    val title = o.optString("badgeTitle").trim()
                    if (gid !in validGroupIds || !idRegex.matches(scoutId) || title.length < 2) continue
                    val docId = safeDocId(o, "bdg_rst_${scoutId}_${title.hashCode()}")
                    operations.add(
                        "scoutBadges/$docId" to mapOf(
                            "groupId" to gid,
                            "scoutId" to scoutId,
                            "scoutName" to o.optString("scoutName").ifBlank { "كشاف" }.take(120),
                            "badgeTitle" to title.take(120),
                            "category" to o.optString("category").ifBlank { "مهارة كشفية" }.take(80),
                            "earnedDate" to (o.optString("earnedDate").takeIf { it.length in 8..20 } ?: FormatUtils.todayIso()),
                            "notes" to o.optString("notes").take(500),
                            "categoryId" to ScoutCategory.SCOUT.raw,
                            "awardedBy" to uid,
                            "awardedByName" to actorName,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    growthCount++
                }
            }

            root.optJSONArray("scoutEvaluations")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val gid = o.optString("groupId").trim()
                    val scoutId = o.optString("scoutId").trim()
                    val year = o.optInt("year", FormatUtils.currentYear())
                    val month = o.optInt("month", FormatUtils.currentMonth())
                    if (gid !in validGroupIds || !idRegex.matches(scoutId) || year !in 2020..2100 || month !in 1..12) continue
                    val docId = safeDocId(o, "eval_${gid}_${scoutId}_${year}_${month}")
                    operations.add(
                        "scoutEvaluations/$docId" to mapOf(
                            "groupId" to gid,
                            "scoutId" to scoutId,
                            "scoutName" to o.optString("scoutName").ifBlank { "كشاف" }.take(120),
                            "year" to year,
                            "month" to month,
                            "commitmentScore" to o.optInt("commitmentScore", 3).coerceIn(1, 3),
                            "disciplineScore" to o.optInt("disciplineScore", 3).coerceIn(1, 3),
                            "participationScore" to o.optInt("participationScore", 3).coerceIn(1, 3),
                            "overallRating" to o.optString("overallRating").takeIf { it in listOf("good", "average", "poor") }.orEmpty().ifBlank { "good" },
                            "notes" to o.optString("notes").take(500),
                            "categoryId" to ScoutCategory.SCOUT.raw,
                            "evaluatedBy" to uid,
                            "evaluatedByName" to actorName,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    growthCount++
                }
            }

            root.optJSONArray("careerEvents")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val gid = o.optString("groupId").trim()
                    val scoutId = o.optString("scoutId").trim()
                    val title = o.optString("title").trim()
                    if (gid !in validGroupIds || !idRegex.matches(scoutId) || title.length < 2) continue
                    val docId = safeDocId(o, "car_rst_${scoutId}_${title.hashCode()}")
                    operations.add(
                        "careerEvents/$docId" to mapOf(
                            "groupId" to gid,
                            "scoutId" to scoutId,
                            "scoutName" to o.optString("scoutName").ifBlank { "كشاف" }.take(120),
                            "eventType" to o.optString("eventType").ifBlank { "milestone" }.take(40),
                            "title" to title.take(160),
                            "description" to o.optString("description").take(600),
                            "eventDate" to (o.optString("eventDate").takeIf { it.length in 8..20 } ?: FormatUtils.todayIso()),
                            "categoryId" to ScoutCategory.SCOUT.raw,
                            "recordedBy" to uid,
                            "recordedByName" to actorName,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    growthCount++
                }
            }

            root.optJSONArray("scoutChallenges")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val gid = o.optString("groupId").trim()
                    val title = o.optString("title").trim()
                    if (gid !in validGroupIds || title.length < 2) continue
                    val docId = safeDocId(o, "chl_rst_${gid}_${title.hashCode()}")
                    operations.add(
                        "scoutChallenges/$docId" to mapOf(
                            "groupId" to gid,
                            "title" to title.take(160),
                            "description" to o.optString("description").take(800),
                            "points" to o.optInt("points", 10).coerceIn(1, 1000),
                            "dueDate" to o.optString("dueDate").take(20),
                            "completedScoutIds" to strList(o, "completedScoutIds", 500),
                            "status" to o.optString("status").takeIf { it in listOf("active", "completed", "archived") }.orEmpty().ifBlank { "active" },
                            "categoryId" to ScoutCategory.SCOUT.raw,
                            "createdBy" to uid,
                            "createdByName" to actorName,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    growthCount++
                }
            }

            root.optJSONArray("scoutTasks")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val gid = o.optString("groupId").trim()
                    val title = o.optString("title").trim()
                    if (gid !in validGroupIds || title.length < 2) continue
                    val docId = safeDocId(o, "tsk_rst_${gid}_${title.hashCode()}")
                    operations.add(
                        "scoutTasks/$docId" to mapOf(
                            "groupId" to gid,
                            "title" to title.take(160),
                            "description" to o.optString("description").take(800),
                            "assigneeName" to o.optString("assigneeName").take(120),
                            "dueDate" to o.optString("dueDate").take(20),
                            "priority" to o.optString("priority").takeIf { it in listOf("low", "medium", "high") }.orEmpty().ifBlank { "medium" },
                            "phase" to o.optString("phase").takeIf { it in listOf("planning", "active", "completed", "cancelled") }.orEmpty().ifBlank { "planning" },
                            "linkedActivityId" to o.optString("linkedActivityId").take(128),
                            "notes" to o.optString("notes").take(500),
                            "categoryId" to ScoutCategory.SCOUT.raw,
                            "createdBy" to uid,
                            "createdByName" to actorName,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    growthCount++
                }
            }

            if (operations.isEmpty()) {
                return Result.failure(IllegalArgumentException("لم يتم العثور على سجلات صالحة للاستعادة في الملف."))
            }

            operations.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (path, data) ->
                    batch.set(db.document(path), data)
                }
                batch.commit().await()
            }

            val summary = "كشافون: $scoutsCount | جلسات: $sessionsCount | حضور: $recordsCount | أنشطة: $activitiesCount | دفعات: $paymentsCount | مصروفات: $expensesCount | إضافية: $growthCount" +
                if (skippedCount > 0) " | متخطى: $skippedCount" else ""
            writeAuditLog(
                actor = actor,
                groupId = "all",
                groupName = ORG_NAME_AR,
                entityType = "backup",
                entityId = "restore_${FormatUtils.todayIso()}",
                action = "استعادة نسخة احتياطية JSON",
                before = "",
                after = summary
            )
            Result.success("تمت الاستعادة بنجاح — $summary")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "backup/restore")
            Result.failure(e)
        }
    }

    internal suspend fun writeAuditLog(
        actor: UserAccount,
        groupId: String,
        groupName: String,
        entityType: String,
        entityId: String,
        action: String,
        before: String,
        after: String
    ) {
        val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        try {
            db.collection("auditLogs").document(logId).set(
                mapOf(
                    "groupId" to groupId.ifBlank { "all" },
                    "groupName" to groupName.ifBlank { ORG_NAME_AR },
                    "entityType" to entityType,
                    "entityId" to entityId,
                    "action" to action,
                    "actorId" to actor.uid,
                    "actorName" to actor.displayName.ifBlank { actor.email },
                    "actorRole" to actor.role,
                    "beforeSummary" to before.take(1000),
                    "afterSummary" to after.take(1000),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "auditLogs/$logId")
        }
    }

    internal suspend fun emitNotification(
        groupId: String,
        title: String,
        body: String,
        type: String,
        targetRoles: List<String>
    ) {
        val uid = auth.currentUser?.uid ?: return
        val notifId = "ntf_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        try {
            db.collection("notifications").document(notifId).set(
                mapOf(
                    "groupId" to groupId.ifBlank { "all" },
                    "title" to title.take(160),
                    "body" to body.take(1000),
                    "type" to type.take(60),
                    "targetRoles" to targetRoles.take(5),
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "notifications/$notifId")
        }
    }

    companion object {
        fun groupDisplayName(groupId: String): String =
            PRESEEDED_GROUPS.firstOrNull { it.id == groupId }?.name ?: "جمعية كشافة الموعود"
    }
}
