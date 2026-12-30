package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val arabicLabel: String) {
    UNASSIGNED("غير معيّن"),
    GENERAL_SUPERVISOR("المشرف العام"),
    CATEGORY_LEADER("قائد الفئة"),
    GROUP_LEADER("قائد الفرقة"),
    GROUP_ADMIN("إداري الفرقة");

    val canViewAllGroups: Boolean
        get() = this == GENERAL_SUPERVISOR || this == CATEGORY_LEADER

    val canManageUsers: Boolean
        get() = this == GENERAL_SUPERVISOR

    val canManageFund: Boolean
        get() = this == GENERAL_SUPERVISOR || this == CATEGORY_LEADER || this == GROUP_LEADER

    val canManageScouts: Boolean
        get() = this == GENERAL_SUPERVISOR || this == CATEGORY_LEADER || this == GROUP_LEADER

    val canViewAuditLogs: Boolean
        get() = this == GENERAL_SUPERVISOR || this == CATEGORY_LEADER || this == GROUP_LEADER

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: UNASSIGNED
    }
}

enum class AccountStatus(val raw: String, val arabicLabel: String) {
    PENDING("pending", "بانتظار الموافقة"),
    APPROVED("approved", "معتمد"),
    REJECTED("rejected", "مرفوض"),
    SUSPENDED("suspended", "معلّق");

    companion object {
        fun fromRaw(raw: String?): AccountStatus =
            entries.firstOrNull { it.raw == raw } ?: PENDING
    }
}

enum class ScoutLevel(val arabicLabel: String) {
    SCOUT("كشاف");

    companion object {
        fun fromRaw(raw: String?): ScoutLevel = SCOUT
    }
}

enum class ScoutResponsibility(val raw: String, val arabicLabel: String) {
    NONE("", "بدون مسؤولية"),
    FIRST_CORPORAL("first_corporal", "عريف أول"),
    PATROL_LEADER("patrol_leader", "عريف طليعة"),
    QUARTERMASTER("quartermaster", "مسؤول الميرة"),
    TREASURER("treasurer", "مسؤول الصندوق"),
    ACTIVITIES_OFFICER("activities_officer", "مسؤول النشاطات"),
    MEDIA_OFFICER("media_officer", "مسؤول إعلام الفرقة");

    companion object {
        fun fromRaw(raw: String?): ScoutResponsibility =
            entries.firstOrNull { it.raw == raw } ?: NONE

        val selectable: List<ScoutResponsibility>
            get() = entries.filter { it != NONE }
    }
}

enum class ScoutExperience(val raw: String, val arabicLabel: String) {
    NEW("new", "جديد"),
    EXPERIENCED("experienced", "متمرس");

    companion object {
        fun fromRaw(raw: String?): ScoutExperience =
            entries.firstOrNull { it.raw == raw } ?: NEW
    }
}

enum class AttendanceStatus(val raw: String, val arabicLabel: String) {
    PRESENT("present", "حاضر"),
    ABSENT("absent", "غائب"),
    EXCUSED("excused", "مجاز/معتذر");

    companion object {
        fun fromRaw(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.raw == raw } ?: ABSENT
    }
}

enum class ActivityEvaluation(val raw: String, val arabicLabel: String) {
    NONE("", "غير مقيّم"),
    GOOD("good", "جيد"),
    AVERAGE("average", "متوسط"),
    POOR("poor", "سيء");

    companion object {
        fun fromRaw(raw: String?): ActivityEvaluation =
            entries.firstOrNull { it.raw == raw } ?: NONE
    }
}

enum class ActivityPhase(val raw: String, val arabicLabel: String) {
    PLANNING("planning", "تخطيط"),
    ACTIVE("active", "قيد التنفيذ"),
    COMPLETED("completed", "مكتمل"),
    CANCELLED("cancelled", "ملغي");

    companion object {
        fun fromRaw(raw: String?): ActivityPhase =
            entries.firstOrNull { it.raw == raw } ?: ACTIVE
    }
}

enum class AttendanceSessionType(val raw: String, val arabicLabel: String) {
    MEETING("meeting", "اجتماع مستقل"),
    ACTIVITY("activity", "نشاط كشفي");

    companion object {
        fun fromRaw(raw: String?): AttendanceSessionType =
            entries.firstOrNull { it.raw == raw } ?: MEETING
    }
}

enum class ScoutCategory(val raw: String, val arabicLabel: String, val activeInRelease: Boolean) {
    SCOUT("SCOUT", "كشاف", true);

    companion object {
        fun fromRaw(raw: String?): ScoutCategory = SCOUT
    }
}

enum class PaymentStatus(val raw: String, val arabicLabel: String) {
    PAID("paid", "مسدد"),
    UNPAID("unpaid", "غير مسدد"),
    PARTIAL("partial", "مسدد جزئياً"),
    EXEMPT("exempt", "معفى");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.raw == raw } ?: UNPAID
    }
}

enum class ReportPeriodType(val raw: String, val arabicLabel: String) {
    MONTHLY("monthly", "شهري"),
    SEMI_ANNUAL("semi_annual", "نصف سنوي"),
    ANNUAL("annual", "سنوي");

    companion object {
        fun fromRaw(raw: String?): ReportPeriodType =
            entries.firstOrNull { it.raw == raw } ?: MONTHLY
    }
}

data class PreseededGroup(
    val id: String,
    val name: String,
    val shortName: String,
    val description: String,
    val headquarters: Boolean,
    val orderIndex: Int
)

val PRESEEDED_GROUPS = listOf(
    PreseededGroup(
        id = "liwa_al_hamd",
        name = "فرقة لواء الحمد (المقر)",
        shortName = "لواء الحمد",
        description = "الفرقة المركزية ومقر القيادة الكشفية",
        headquarters = true,
        orderIndex = 1
    ),
    PreseededGroup(
        id = "imam_ali",
        name = "فرقة الإمام علي ابن أبي طالب",
        shortName = "الإمام علي",
        description = "فرقة كشفية مستقلة",
        headquarters = false,
        orderIndex = 2
    ),
    PreseededGroup(
        id = "nasser_al_hussein",
        name = "فرقة ناصر الحسين",
        shortName = "ناصر الحسين",
        description = "فرقة كشفية مستقلة",
        headquarters = false,
        orderIndex = 3
    ),
    PreseededGroup(
        id = "al_budur_al_munira",
        name = "فرقة البدور المنيرة",
        shortName = "البدور المنيرة",
        description = "فرقة كشفية مستقلة",
        headquarters = false,
        orderIndex = 4
    ),
    PreseededGroup(
        id = "al_baqir",
        name = "فرقة الباقر",
        shortName = "الباقر",
        description = "فرقة كشفية مستقلة",
        headquarters = false,
        orderIndex = 5
    )
)

val BOOTSTRAPPED_ADMIN_EMAILS = setOf(
    "jafarmahmd2022@gmail.com",
    "jafarmahmd1998@gmail.com"
)
const val ORG_NAME_AR = "جمعية كشافة الموعود الإسلامية"
const val ORG_MOTTO_AR = "كن دائماً مستعداً، فالعطاء يصنع القادة"

val SCOUT_ACTIVITY_TYPES = listOf(
    "اجتماع أسبوعي",
    "مخيم كشفي",
    "رحلة خلوية",
    "خدمة مجتمعية",
    "دورة تدريبية",
    "احتفال ومناسبة",
    "نشاط رياضي",
    "نشاط ثقافي وديني"
)

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val phone: String = "",
    val photoUrl: String = "",
    val role: String = UserRole.UNASSIGNED.name,
    val status: String = AccountStatus.PENDING.raw,
    val groupId: String = "",
    val approvedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole get() = UserRole.fromRaw(role)
    val parsedStatus: AccountStatus get() = AccountStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class ScoutGroup(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val name: String = "",
    val shortName: String = "",
    val description: String = "",
    val headquarters: Boolean = false,
    val meetingDay: String = "الجمعة",
    val leaderName: String = "",
    val orderIndex: Long = 0L,
    val driveFolderId: String = "",
    val driveMediaFolderId: String = "",
    val driveFundFolderId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Scout(
    @DocumentId val id: String = "",
    val scoutCode: String = "",
    val fullName: String = "",
    val birthDate: String = "",
    val phone: String = "",
    val guardianName: String = "",
    val guardianPhone: String = "",
    val joinDate: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val scoutLevel: String = ScoutLevel.SCOUT.name,
    val responsibility: String = ScoutResponsibility.NONE.raw,
    val experienceLevel: String = ScoutExperience.NEW.raw,
    val specialty: String = "",
    val schoolName: String = "",
    val schoolGrade: String = "",
    val schoolSection: String = "",
    val schoolLocation: String = "",
    val homeLocation: String = "",
    val notes: String = "",
    val photoUrl: String = "",
    val status: String = "active",
    val categoryId: String = ScoutCategory.SCOUT.raw,
    val previousGroups: List<String> = emptyList(),
    val previousLevels: List<String> = emptyList(),
    val transferDates: List<String> = emptyList(),
    val createdBy: String = "",
    val createdByName: String = "",
    val version: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedLevel: ScoutLevel get() = ScoutLevel.fromRaw(scoutLevel)
    val parsedResponsibility: ScoutResponsibility get() = ScoutResponsibility.fromRaw(responsibility)
    val parsedExperience: ScoutExperience get() = ScoutExperience.fromRaw(experienceLevel)
    val archived: Boolean get() = status == "archived"
}

@Keep
@IgnoreExtraProperties
data class AttendanceSession(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val title: String = "",
    val sessionDate: String = "",
    val sessionTime: String = "",
    val location: String = "",
    val notes: String = "",
    val presentCount: Long = 0L,
    val absentCount: Long = 0L,
    val excusedCount: Long = 0L,
    val sessionType: String = AttendanceSessionType.MEETING.raw,
    val activityId: String = "",
    val categoryId: String = ScoutCategory.SCOUT.raw,
    val recordedBy: String = "",
    val recordedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedSessionType: AttendanceSessionType get() = AttendanceSessionType.fromRaw(sessionType)
    val attendanceRate: Double
        get() {
            val total = presentCount + absentCount + excusedCount
            return if (total > 0) (presentCount * 100.0) / total else 0.0
        }
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val sessionId: String = "",
    val groupId: String = "",
    val scoutId: String = "",
    val scoutName: String = "",
    val sessionDate: String = "",
    val status: String = AttendanceStatus.ABSENT.raw,
    val notes: String = "",
    val excuseReason: String = "",
    val rating: String = "",
    val activityId: String = "",
    val categoryId: String = ScoutCategory.SCOUT.raw,
    val recordedBy: String = "",
    val recordedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: AttendanceStatus get() = AttendanceStatus.fromRaw(status)
    val parsedRating: ActivityEvaluation get() = ActivityEvaluation.fromRaw(rating)
}

@Keep
@IgnoreExtraProperties
data class ScoutActivity(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val activityType: String = "",
    val title: String = "",
    val location: String = "",
    val activityDate: String = "",
    val startTime: String = "",
    val endTime: String = "",
    val description: String = "",
    val notes: String = "",
    val participantIds: List<String> = emptyList(),
    val participantNames: List<String> = emptyList(),
    val photoUrls: List<String> = emptyList(),
    val status: String = "active",
    val phase: String = ActivityPhase.ACTIVE.raw,
    val plannedMonth: Long = 0L, // 0 = unset/derive from activityDate, 1..12 = explicit planned month
    val categoryId: String = ScoutCategory.SCOUT.raw,
    val linkedSessionId: String = "",
    val presentCount: Long = 0L,
    val absentCount: Long = 0L,
    val excusedCount: Long = 0L,
    val pdfReportUrl: String = "",
    val pdfReportTitle: String = "",
    val createdBy: String = "",
    val createdByName: String = "",
    val version: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val archived: Boolean get() = status == "archived"
    val parsedPhase: ActivityPhase get() = ActivityPhase.fromRaw(phase)
    val effectiveMonth: Int
        get() = if (plannedMonth in 1L..12L) {
            plannedMonth.toInt()
        } else {
            activityDate.split("-").getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..12 } ?: 0
        }
    val effectiveYear: Int
        get() = activityDate.split("-").getOrNull(0)?.toIntOrNull()?.takeIf { it in 2020..2100 } ?: 0
    val totalAttendanceMarked: Long get() = presentCount + absentCount + excusedCount
    val attendanceRate: Double
        get() = if (totalAttendanceMarked > 0) (presentCount * 100.0) / totalAttendanceMarked else 0.0
}

@Keep
@IgnoreExtraProperties
data class FundPayment(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val scoutId: String = "",
    val scoutName: String = "",
    val year: Long = 2026L,
    val month: Long = 1L,
    val week: Long = 0L, // 0 = Monthly full, 1..4 = Week 1..4
    val amountIqd: Long = 0L,
    val status: String = PaymentStatus.PAID.raw,
    val paymentDate: String = "",
    val periodKey: String = "",
    val correctionOfId: String = "",
    val notes: String = "",
    val voided: Boolean = false,
    val voidReason: String = "",
    val receiptNumber: String = "",
    val pdfReportUrl: String = "",
    val categoryId: String = ScoutCategory.SCOUT.raw,
    val recordedBy: String = "",
    val recordedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: PaymentStatus get() = PaymentStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class FundExpense(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val reason: String = "",
    val amountIqd: Long = 0L,
    val expenseDate: String = "",
    val responsibleName: String = "",
    val receiptUrl: String = "",
    val pdfReportUrl: String = "",
    val pdfReportTitle: String = "",
    val correctionOfId: String = "",
    val notes: String = "",
    val voided: Boolean = false,
    val voidReason: String = "",
    val categoryId: String = ScoutCategory.SCOUT.raw,
    val recordedBy: String = "",
    val recordedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MonthlyReport(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val periodType: String = ReportPeriodType.MONTHLY.raw,
    val year: Long = 2026L,
    val month: Long = 0L,
    val half: Long = 0L,
    val totalScouts: Long = 0L,
    val activeScouts: Long = 0L,
    val archivedScouts: Long = 0L,
    val totalMeetings: Long = 0L,
    val attendanceRate: Double = 0.0,
    val totalActivities: Long = 0L,
    val totalIncomeIqd: Long = 0L,
    val totalExpenseIqd: Long = 0L,
    val balanceIqd: Long = 0L,
    val paidCount: Long = 0L,
    val unpaidCount: Long = 0L,
    val generatedBy: String = "",
    val generatedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val groupId: String = "all",
    val title: String = "",
    val body: String = "",
    val type: String = "general",
    val targetRoles: List<String> = emptyList(),
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val groupId: String = "all",
    val groupName: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val action: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    val beforeSummary: String = "",
    val afterSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppSettings(
    @DocumentId val id: String = "",
    val orgName: String = ORG_NAME_AR,
    val motto: String = ORG_MOTTO_AR,
    val defaultMonthlyFeeIqd: Long = 5000L,
    val minFeeIqd: Long = 1000L,
    val maxFeeIqd: Long = 30000L,
    val activeYear: Long = 2026L,
    val githubRepo: String = "",
    val driveEnabled: Boolean = false,
    val driveRootFolderId: String = "",
    val driveBackupFolderId: String = "",
    val driveOwnerEmail: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuthorizedEmail(
    @DocumentId val id: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = UserRole.GROUP_ADMIN.name,
    val groupId: String = "",
    val notes: String = "",
    val addedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole get() = UserRole.fromRaw(role)
}

object EmailAuthUtils {
    private val EMAIL_REGEX = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

    fun normalize(raw: String): String = raw.trim().lowercase(java.util.Locale.ROOT)

    fun isValid(raw: String): Boolean {
        val clean = normalize(raw)
        return clean.length in 5..200 && EMAIL_REGEX.matches(clean)
    }
}

@Keep
@IgnoreExtraProperties
data class ScoutBadge(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val scoutId: String = "",
    val scoutName: String = "",
    val badgeTitle: String = "",
    val category: String = "مهارة كشفية",
    val earnedDate: String = "",
    val notes: String = "",
    val categoryId: String = ScoutCategory.SCOUT.raw,
    val awardedBy: String = "",
    val awardedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ScoutBadgeTemplate(
    val id: String,
    val title: String,
    val category: String,
    val description: String
)

val SCOUT_BADGE_CATALOG: List<ScoutBadgeTemplate> = listOf(
    ScoutBadgeTemplate("useful_scout", "كشاف نافع", "شارة كشفية", "الالتزام بالمبادئ الكشفية والمبادرة في خدمة الفرقة والمجتمع."),
    ScoutBadgeTemplate("distinguished_scout", "كشاف متميز", "شارة تميّز", "التفوق في الحضور والانضباط والمشاركة الفاعلة في الأنشطة."),
    ScoutBadgeTemplate("first_aid_trainee", "متدرب إسعافات أولية", "الإسعاف والسلامة", "إتقان مبادئ الإسعافات الأولية والتعامل مع الإصابات الطارئة."),
    ScoutBadgeTemplate("ideal_scout", "كشاف مثالي", "شارة تميّز", "قدوة حسنة في الأخلاق والانضباط والعمل الجماعي طوال الموسم."),
    ScoutBadgeTemplate("young_leader", "القائد الصغير", "شارة قيادة", "قيادة الطليعة ومساعدة القائد في تنظيم الاجتماعات والأنشطة."),
    ScoutBadgeTemplate("civil_defense", "الدفاع المدني والسلامة", "الإسعاف والسلامة", "معرفة إجراءات السلامة والوقاية من الحرائق والإخلاء الآمن."),
    ScoutBadgeTemplate("scout_pioneer", "الرائد الكشفي", "مهارة خلوية", "إتقان الربطات والعقد الكشفية ونصب الخيام والأعمال الريادية."),
    ScoutBadgeTemplate("pathfinder", "راصد ومستكشف", "مهارة خلوية", "مهارة قراءة الخرائط واستخدام البوصلة وتحديد الاتجاهات."),
    ScoutBadgeTemplate("camp_cook", "الطاهي الخلوي", "مهارة خلوية", "إعداد الطعام الصحي بأمان في المخيمات والرحلات الخلوية."),
    ScoutBadgeTemplate("community_service", "خدمة المجتمع", "الخدمة والبيئة", "المشاركة الفاعلة في الحملات التطوعية وخدمة الناس."),
    ScoutBadgeTemplate("eco_friend", "صديق البيئة", "الخدمة والبيئة", "المساهمة في التشجير والنظافة وحماية البيئة والمحافظة عليها."),
    ScoutBadgeTemplate("religious_awareness", "الوعي الديني والأخلاقي", "ثقافية ودينية", "الالتزام بالقيم الإسلامية وحفظ الأذكار والأدعية الكشفية."),
    ScoutBadgeTemplate("chanter_speaker", "المنشد والخطيب", "ثقافية ودينية", "إجادة الإنشاد الكشفي أو الإلقاء والخطابة في المحافل."),
    ScoutBadgeTemplate("reader", "القارئ المثقف", "ثقافية ودينية", "المداومة على المطالعة وتلخيص الكتب النافعة ومشاركتها."),
    ScoutBadgeTemplate("creative_artist", "الفنان والمبدع", "ثقافية ودينية", "التميز في الأعمال اليدوية أو الرسم أو التصوير الكشفي."),
    ScoutBadgeTemplate("athlete", "الرياضي", "رياضية وصحية", "الالتزام باللياقة البدنية والمشاركة الإيجابية في الأنشطة الرياضية."),
    ScoutBadgeTemplate("swimmer", "السبّاح", "رياضية وصحية", "إجادة أساسيات السباحة وقواعد السلامة المائية."),
    ScoutBadgeTemplate("media_tech", "الإعلامي والتقني", "مهارة تقنية", "توثيق الأنشطة بالتصوير والتقارير والمهارات التقنية النافعة.")
)

@Keep
@IgnoreExtraProperties
data class ScoutEvaluation(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val scoutId: String = "",
    val scoutName: String = "",
    val year: Long = 2026L,
    val month: Long = 1L,
    val commitmentScore: Long = 3L,
    val disciplineScore: Long = 3L,
    val participationScore: Long = 3L,
    val overallRating: String = ActivityEvaluation.GOOD.raw,
    val notes: String = "",
    val categoryId: String = ScoutCategory.SCOUT.raw,
    val evaluatedBy: String = "",
    val evaluatedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRating: ActivityEvaluation get() = ActivityEvaluation.fromRaw(overallRating)
}

@Keep
@IgnoreExtraProperties
data class CareerEvent(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val scoutId: String = "",
    val scoutName: String = "",
    val eventType: String = "milestone",
    val title: String = "",
    val description: String = "",
    val eventDate: String = "",
    val categoryId: String = ScoutCategory.SCOUT.raw,
    val recordedBy: String = "",
    val recordedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ScoutChallenge(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val title: String = "",
    val description: String = "",
    val points: Long = 10L,
    val dueDate: String = "",
    val completedScoutIds: List<String> = emptyList(),
    val status: String = "active",
    val categoryId: String = ScoutCategory.SCOUT.raw,
    val createdBy: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ScoutTask(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val title: String = "",
    val description: String = "",
    val assigneeName: String = "",
    val dueDate: String = "",
    val priority: String = "medium",
    val phase: String = ActivityPhase.PLANNING.raw,
    val linkedActivityId: String = "",
    val notes: String = "",
    val categoryId: String = ScoutCategory.SCOUT.raw,
    val createdBy: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedPhase: ActivityPhase get() = ActivityPhase.fromRaw(phase)
}

object SafeUrlUtils {
    fun isAllowedPdfUrl(raw: String): Boolean {
        val clean = raw.trim()
        return clean.isEmpty() || clean.startsWith("https://", ignoreCase = true)
    }

    /**
     * Strictly accepts only safe map/web location links: https://, http:// (with non-empty host),
     * or geo: coordinates/queries. Plain addresses return false so no button is shown.
     * Rejects javascript:, file:, content:, data:, intent:, etc.
     */
    fun isSafeLocationUrl(raw: String): Boolean {
        val clean = raw.trim()
        if (clean.isEmpty() || clean.any { it.isWhitespace() && it != ' ' }) return false
        val lower = clean.lowercase()
        return when {
            lower.startsWith("https://") -> {
                val rest = clean.substring(8).trimStart('/')
                rest.isNotEmpty() && !rest.contains(" ") && rest.substringBefore('/').substringBefore('?').contains('.')
            }
            lower.startsWith("http://") -> {
                val rest = clean.substring(7).trimStart('/')
                rest.isNotEmpty() && !rest.contains(" ") && rest.substringBefore('/').substringBefore('?').contains('.')
            }
            lower.startsWith("geo:") -> {
                val rest = clean.substring(4).trim()
                rest.isNotEmpty() && !rest.contains("javascript:", ignoreCase = true)
            }
            else -> false
        }
    }

    fun normalizeLocationUrl(raw: String): String {
        val clean = raw.trim()
        return if (isSafeLocationUrl(clean)) clean else ""
    }
}


