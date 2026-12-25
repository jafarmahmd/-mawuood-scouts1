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

enum class AttendanceStatus(val raw: String, val arabicLabel: String) {
    PRESENT("present", "حاضر"),
    ABSENT("absent", "غائب"),
    EXCUSED("excused", "معتذر");

    companion object {
        fun fromRaw(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.raw == raw } ?: ABSENT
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
    val specialty: String = "",
    val notes: String = "",
    val photoUrl: String = "",
    val status: String = "active",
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
    val recordedBy: String = "",
    val recordedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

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
    val recordedBy: String = "",
    val recordedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: AttendanceStatus get() = AttendanceStatus.fromRaw(status)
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
    val createdBy: String = "",
    val createdByName: String = "",
    val version: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val archived: Boolean get() = status == "archived"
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
    val correctionOfId: String = "",
    val notes: String = "",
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

