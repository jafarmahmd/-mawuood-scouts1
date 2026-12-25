package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AccountStatus
import com.example.data.model.AppNotification
import com.example.data.model.AppSettings
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceSession
import com.example.data.model.AuditLog
import com.example.data.model.AuthorizedEmail
import com.example.data.model.FundExpense
import com.example.data.model.FundPayment
import com.example.data.model.MonthlyReport
import com.example.data.model.Scout
import com.example.data.model.ScoutActivity
import com.example.data.model.ScoutGroup
import com.example.data.model.UserAccount
import com.example.data.model.UserRole
import com.example.data.repository.ScoutsRepository
import com.example.data.util.ConnectivityMonitor
import com.example.data.util.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: ScoutsRepository,
    private val connectivityMonitor: ConnectivityMonitor,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedGroupId = MutableStateFlow<String?>(null)
    val selectedGroupId: StateFlow<String?> = _selectedGroupId.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _profileSyncComplete = MutableStateFlow(false)
    val profileSyncComplete: StateFlow<Boolean> = _profileSyncComplete.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private var seededOnce = false

    val isOnline: StateFlow<Boolean> = connectivityMonitor.observeOnline()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val userState: StateFlow<UiState<UserAccount?>> = repository.observeCurrentUser(currentUserId)
        .map<UserAccount?, UiState<UserAccount?>> { UiState.Success(it) }
        .safeCatch("userProfile")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val approvedUser: Flow<UserAccount?> = userState.map { state ->
        val user = (state as? UiState.Success)?.data
        if (user != null && user.parsedStatus == AccountStatus.APPROVED) user else null
    }

    val groups: StateFlow<List<ScoutGroup>> = approvedUser
        .flatMapLatest { user -> if (user == null) flowOf(emptyList()) else repository.observeGroups(user) }
        .safeCatchList("groups")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val usersList: StateFlow<List<UserAccount>> = approvedUser
        .flatMapLatest { user ->
            if (user == null || (!user.parsedRole.canViewAllGroups && user.parsedRole != UserRole.GROUP_LEADER)) {
                flowOf(emptyList())
            } else {
                repository.observeUsers(user)
            }
        }
        .safeCatchList("users")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val authorizedEmails: StateFlow<List<AuthorizedEmail>> = approvedUser
        .flatMapLatest { user ->
            if (user == null || user.parsedRole != UserRole.GENERAL_SUPERVISOR) {
                flowOf(emptyList())
            } else {
                repository.observeAuthorizedEmails(user)
            }
        }
        .safeCatchList("authorizedEmails")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val scouts: StateFlow<List<Scout>> = combine(approvedUser, _selectedGroupId) { u, g -> u to g }
        .flatMapLatest { (user, gid) ->
            if (user == null) flowOf(emptyList()) else repository.observeScouts(user, gid)
        }
        .safeCatchList("scouts")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val attendanceSessions: StateFlow<List<AttendanceSession>> = combine(approvedUser, _selectedGroupId) { u, g -> u to g }
        .flatMapLatest { (user, gid) ->
            if (user == null) flowOf(emptyList()) else repository.observeAttendanceSessions(user, gid)
        }
        .safeCatchList("attendanceSessions")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val attendanceRecords: StateFlow<List<AttendanceRecord>> = combine(approvedUser, _selectedGroupId) { u, g -> u to g }
        .flatMapLatest { (user, gid) ->
            if (user == null) flowOf(emptyList()) else repository.observeAttendanceRecords(user, gid)
        }
        .safeCatchList("attendanceRecords")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val activities: StateFlow<List<ScoutActivity>> = combine(approvedUser, _selectedGroupId) { u, g -> u to g }
        .flatMapLatest { (user, gid) ->
            if (user == null) flowOf(emptyList()) else repository.observeActivities(user, gid)
        }
        .safeCatchList("activities")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val fundPayments: StateFlow<List<FundPayment>> = combine(approvedUser, _selectedGroupId) { u, g -> u to g }
        .flatMapLatest { (user, gid) ->
            if (user == null || !user.parsedRole.canManageFund) emptyFlow()
            else repository.observeFundPayments(user, gid)
        }
        .safeCatchList("fundPayments")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val fundExpenses: StateFlow<List<FundExpense>> = combine(approvedUser, _selectedGroupId) { u, g -> u to g }
        .flatMapLatest { (user, gid) ->
            if (user == null || !user.parsedRole.canManageFund) emptyFlow()
            else repository.observeFundExpenses(user, gid)
        }
        .safeCatchList("fundExpenses")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val reports: StateFlow<List<MonthlyReport>> = combine(approvedUser, _selectedGroupId) { u, g -> u to g }
        .flatMapLatest { (user, gid) ->
            if (user == null || !user.parsedRole.canManageFund) emptyFlow()
            else repository.observeReports(user, gid)
        }
        .safeCatchList("reports")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val notifications: StateFlow<List<AppNotification>> = approvedUser
        .flatMapLatest { user -> if (user == null) flowOf(emptyList()) else repository.observeNotifications(user) }
        .safeCatchList("notifications")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val auditLogs: StateFlow<List<AuditLog>> = combine(approvedUser, _selectedGroupId) { u, g -> u to g }
        .flatMapLatest { (user, gid) ->
            if (user == null || !user.parsedRole.canViewAuditLogs) emptyFlow()
            else repository.observeAuditLogs(user, gid)
        }
        .safeCatchList("auditLogs")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val settings: StateFlow<AppSettings?> = approvedUser
        .flatMapLatest { user -> if (user == null) flowOf(null) else repository.observeSettings(user.uid) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    init {
        viewModelScope.launch {
            try {
                repository.ensureUserProfileExists()
            } finally {
                _profileSyncComplete.value = true
            }
        }
        viewModelScope.launch {
            approvedUser.collect { user ->
                if (user != null) {
                    if (!user.parsedRole.canViewAllGroups) {
                        _selectedGroupId.value = user.groupId
                    }
                    if (!seededOnce && user.parsedRole == UserRole.GENERAL_SUPERVISOR) {
                        seededOnce = true
                        repository.ensureSeededGroupsAndSettings(user)
                    }
                }
            }
        }
    }

    fun selectGroup(groupId: String?) {
        val current = (userState.value as? UiState.Success)?.data ?: return
        if (current.parsedRole.canViewAllGroups) {
            _selectedGroupId.value = groupId
        }
    }

    fun activeGroupIdFor(user: UserAccount): String {
        return if (user.parsedRole.canViewAllGroups) {
            _selectedGroupId.value?.takeIf { it.isNotBlank() } ?: "liwa_al_hamd"
        } else {
            user.groupId
        }
    }

    fun approveOrUpdateUser(
        targetUid: String,
        newStatus: AccountStatus,
        newRole: UserRole,
        newGroupId: String
    ) = launchAction("تم تحديث حالة الحساب بنجاح") { actor ->
        repository.updateUserApproval(targetUid, newStatus, newRole, newGroupId, actor)
    }

    fun saveAuthorizedEmail(
        email: String,
        displayName: String,
        role: UserRole,
        groupId: String,
        notes: String
    ) = launchAction("تم حفظ البريد المرخّص به بنجاح") { actor ->
        repository.saveAuthorizedEmail(email, displayName, role, groupId, notes, actor)
    }

    fun deleteAuthorizedEmail(emailKey: String) =
        launchAction("تمت إزالة البريد من قائمة الترخيص المسبق") { actor ->
            repository.deleteAuthorizedEmail(emailKey, actor)
        }

    fun addScout(scout: Scout) = launchAction("تمت إضافة الكشاف ومزامنته فوراً") { actor ->
        repository.addScout(scout, actor)
    }

    fun updateScout(existing: Scout, updated: Scout) = launchAction("تم حفظ تعديلات الكشاف بنجاح") { actor ->
        repository.updateScoutWithConflictCheck(existing, updated, actor)
    }

    fun saveAttendance(
        groupId: String,
        title: String,
        sessionDate: String,
        sessionTime: String,
        location: String,
        notes: String,
        records: List<Triple<Scout, String, String>>,
        existingSessionId: String? = null
    ) = launchAction("تم حفظ سجل الحضور ومزامنته فوراً") { actor ->
        repository.saveAttendanceSessionWithRecords(
            groupId, title, sessionDate, sessionTime, location, notes, records, actor, existingSessionId
        )
    }

    fun saveActivity(activity: ScoutActivity, isNew: Boolean) =
        launchAction(if (isNew) "تمت إضافة النشاط بنجاح" else "تم تحديث النشاط بنجاح") { actor ->
            repository.saveActivity(activity, actor, isNew)
        }

    fun recordPayment(payment: FundPayment) =
        launchAction("تم تسجيل الدفعة في صندوق الفرقة وتوثيقها") { actor ->
            repository.recordFundPayment(payment, actor)
        }

    fun recordExpense(expense: FundExpense) =
        launchAction("تم تسجيل المصروف في صندوق الفرقة وتوثيقه") { actor ->
            repository.recordFundExpense(expense, actor)
        }

    fun saveReport(report: MonthlyReport) =
        launchAction("تم حفظ التقرير وإرسال إشعار لأصحاب الصلاحية") { actor ->
            repository.saveReport(report, actor)
        }

    fun updateSettings(newSettings: AppSettings) =
        launchAction("تم حفظ إعدادات الجمعية") { actor ->
            repository.updateSettings(newSettings, actor)
        }

    fun updateGroupDetails(
        groupId: String,
        description: String,
        meetingDay: String,
        leaderName: String
    ) = launchAction("تم تحديث بيانات الفرقة بنجاح") { actor ->
        repository.updateGroupDetails(groupId, description, meetingDay, leaderName, actor)
    }

    fun restoreBackupJson(jsonText: String) {
        val actor = (userState.value as? UiState.Success)?.data
        if (actor == null || actor.parsedStatus != AccountStatus.APPROVED) {
            _messages.tryEmit("ليس لديك صلاحية لتنفيذ هذه العملية.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.restoreBackupJson(jsonText, actor)
            _isBusy.value = false
            result.onSuccess { summary ->
                _messages.tryEmit(summary)
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "تعذّرت استعادة النسخة الاحتياطية.")
            }
        }
    }

    fun emitMessage(text: String) {
        _messages.tryEmit(text)
    }

    private fun launchAction(successMsg: String, block: suspend (UserAccount) -> Result<Unit>) {
        val actor = (userState.value as? UiState.Success)?.data
        if (actor == null || actor.parsedStatus != AccountStatus.APPROVED) {
            _messages.tryEmit("ليس لديك صلاحية لتنفيذ هذه العملية.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = block(actor)
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit(successMsg)
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "تعذّر تنفيذ العملية، تحقق من الاتصال والصلاحيات.")
            }
        }
    }

    private fun <T> Flow<UiState<T>>.safeCatch(tag: String): Flow<UiState<T>> = catch { error ->
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val root = fsError ?: error
        Log.w(TAG, "Error observing $tag", root)
        emit(UiState.Error(root.message ?: "تعذّر تحميل البيانات"))
    }

    private fun <T> Flow<List<T>>.safeCatchList(tag: String): Flow<List<T>> = catch { error ->
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val root = fsError ?: error
        Log.w(TAG, "Error observing $tag", root)
        emit(emptyList())
    }

    private companion object {
        const val TAG = "MainVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
