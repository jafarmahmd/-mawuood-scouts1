package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.data.model.AccountStatus
import com.example.data.model.AppNotification
import com.example.data.model.AppSettings
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceSession
import com.example.data.model.AuditLog
import com.example.data.model.AuthorizedEmail
import com.example.data.model.CareerEvent
import com.example.data.model.EmailAuthUtils
import com.example.data.model.FundExpense
import com.example.data.model.FundPayment
import com.example.data.model.ORG_MOTTO_AR
import com.example.data.model.ORG_NAME_AR
import com.example.data.model.PRESEEDED_GROUPS
import com.example.data.model.Scout
import com.example.data.model.ScoutActivity
import com.example.data.model.ScoutBadge
import com.example.data.model.ScoutChallenge
import com.example.data.model.ScoutEvaluation
import com.example.data.model.ScoutGroup
import com.example.data.model.ScoutTask
import com.example.data.model.UserAccount
import com.example.data.model.UserRole
import com.example.data.repository.DriveAssociationFolders
import com.example.data.repository.ScoutsRepository
import com.example.data.util.AppUpdateChecker
import com.example.data.util.AppUpdateInfo
import com.example.data.util.ExportUtils
import com.example.data.util.FormatUtils
import com.example.ui.components.EmptyStateView
import com.example.ui.components.GoogleDriveSettingsCard
import com.example.ui.components.RoleBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.UnifiedDialogHeader
import com.example.ui.theme.ScoutGold
import com.example.ui.theme.ScoutGreenPrimary
import com.example.ui.theme.StatusAbsent
import com.example.ui.theme.StatusExcused
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPresent
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AdminSubPage(val title: String) {
    HUB("الإدارة والإعدادات"),
    USERS("المستخدمون والصلاحيات"),
    NOTIFICATIONS("الإشعارات والتنبيهات"),
    AUDIT("سجل التدقيق وآخر التحديثات")
}

private enum class GroupResetKind(val title: String, val confirmLabel: String) {
    ACTIVITIES("حذف جميع نشاطات الفرقة", "متابعة لحذف النشاطات"),
    FUND("حذف جميع بيانات صندوق الفرقة", "متابعة لحذف بيانات الصندوق")
}

private data class PendingGroupReset(val groupId: String, val groupName: String, val kind: GroupResetKind, val countSummary: String)

@Composable
fun AdminScreen(
    user: UserAccount,
    activeGroupId: String,
    groups: List<ScoutGroup> = emptyList(),
    isDarkMode: Boolean,
    settings: AppSettings?,
    users: List<UserAccount>,
    authorizedEmails: List<AuthorizedEmail>,
    notifications: List<AppNotification>,
    auditLogs: List<AuditLog>,
    scouts: List<Scout>,
    sessions: List<AttendanceSession>,
    attendanceRecords: List<AttendanceRecord>,
    activities: List<ScoutActivity>,
    payments: List<FundPayment>,
    expenses: List<FundExpense>,
    badges: List<ScoutBadge>,
    evaluations: List<ScoutEvaluation>,
    careerEvents: List<CareerEvent>,
    challenges: List<ScoutChallenge>,
    tasks: List<ScoutTask>,
    onToggleDarkMode: (Boolean) -> Unit,
    onUpdateDisplayName: (String) -> Unit = {},
    onApproveUser: (targetUid: String, status: AccountStatus, role: UserRole, groupId: String) -> Unit,
    onDeleteUser: (UserAccount) -> Unit,
    onSaveAuthorizedEmail: (email: String, displayName: String, role: UserRole, groupId: String, notes: String) -> Unit,
    onDeleteAuthorizedEmail: (emailKey: String) -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onSaveDriveConfig: (DriveAssociationFolders, String) -> Unit = { _, _ -> },
    onRestoreBackup: (String) -> Unit,
    onResetGroupActivities: (String) -> Unit,
    onResetGroupFund: (String) -> Unit,
    onSignOut: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var subPage by remember { mutableStateOf(AdminSubPage.HUB) }
    var showEditDisplayName by remember { mutableStateOf(false) }
    var editingUser by remember { mutableStateOf<UserAccount?>(null) }
    var pendingDeleteUser by remember { mutableStateOf<UserAccount?>(null) }
    var showAddAuthorizedEmail by remember { mutableStateOf(false) }
    var editingAuthorizedEmail by remember { mutableStateOf<AuthorizedEmail?>(null) }
    var pendingDeleteAuthorizedEmail by remember { mutableStateOf<AuthorizedEmail?>(null) }
    var pendingRestore by remember { mutableStateOf<Pair<String, ExportUtils.BackupPreview>?>(null) }
    var pendingResetConfirm by remember { mutableStateOf<PendingGroupReset?>(null) }
    var pendingResetCountdown by remember { mutableStateOf<PendingGroupReset?>(null) }
    val autoBackups = remember(subPage) { ExportUtils.listAutoBackups(context) }

    if (subPage != AdminSubPage.HUB) {
        BackHandler { subPage = AdminSubPage.HUB }
    }

    val backupPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            if (content.isNullOrBlank()) {
                onMessage("الملف المختار فارغ.")
                return@rememberLauncherForActivityResult
            }
            ExportUtils.parseBackupPreview(content)
                .onSuccess { preview ->
                    if (preview.total == 0) {
                        onMessage("لم يتم العثور على بيانات قابلة للاستعادة في هذا الملف.")
                    } else {
                        pendingRestore = content to preview
                    }
                }
                .onFailure {
                    onMessage("صيغة ملف JSON غير صالحة للاستعادة.")
                }
        } catch (e: Exception) {
            onMessage("تعذّرت قراءة ملف النسخة الاحتياطية: ${e.localizedMessage}")
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (subPage != AdminSubPage.HUB) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    IconButton(
                        onClick = { subPage = AdminSubPage.HUB },
                        modifier = Modifier.testTag("admin_subpage_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "العودة لقائمة الإدارة",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = subPage.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        AnimatedContent(
            targetState = subPage,
            transitionSpec = { fadeIn(tween(150)).togetherWith(fadeOut(tween(100))) },
            label = "admin_subpage_transition",
            modifier = Modifier.weight(1f)
        ) { page ->
            when (page) {
                AdminSubPage.NOTIFICATIONS -> NotificationsTab(notifications)
                AdminSubPage.AUDIT -> AuditLogsTab(user, auditLogs)
                AdminSubPage.USERS -> UsersTab(
                    currentUser = user,
                    users = users,
                    authorizedEmails = authorizedEmails,
                    onEditUser = { editingUser = it },
                    onDeleteUser = { pendingDeleteUser = it },
                    onAddAuthorizedEmail = {
                        editingAuthorizedEmail = null
                        showAddAuthorizedEmail = true
                    },
                    onEditAuthorizedEmail = {
                        editingAuthorizedEmail = it
                        showAddAuthorizedEmail = true
                    },
                    onDeleteAuthorizedEmail = { pendingDeleteAuthorizedEmail = it }
                )
                AdminSubPage.HUB -> SettingsAndBackupTab(
                user = user,
                activeGroupId = activeGroupId,
                groups = groups,
                users = users,
                authorizedEmails = authorizedEmails,
                activities = activities,
                payments = payments,
                expenses = expenses,
                isDarkMode = isDarkMode,
                settings = settings,
                autoBackups = autoBackups,
                onToggleDarkMode = onToggleDarkMode,
                onUpdateSettings = onUpdateSettings,
                onSaveDriveConfig = onSaveDriveConfig,
                onCreateBackupFile = {
                    runCatching {
                        ExportUtils.exportFullBackupJson(
                            context = context,
                            scouts = scouts,
                            sessions = sessions,
                            attendanceRecords = attendanceRecords,
                            activities = activities,
                            payments = payments,
                            expenses = expenses,
                            badges = badges,
                            evaluations = evaluations,
                            careerEvents = careerEvents,
                            challenges = challenges,
                            tasks = tasks
                        )
                    }.getOrNull()
                },
                onExportBackup = {
                    try {
                        val file = ExportUtils.exportFullBackupJson(
                            context = context,
                            scouts = scouts,
                            sessions = sessions,
                            attendanceRecords = attendanceRecords,
                            activities = activities,
                            payments = payments,
                            expenses = expenses,
                            badges = badges,
                            evaluations = evaluations,
                            careerEvents = careerEvents,
                            challenges = challenges,
                            tasks = tasks
                        )
                        ExportUtils.shareFile(context, file, "application/json", "تصدير نسخة احتياطية JSON")
                    } catch (e: Exception) {
                        onMessage("تعذّر تصدير النسخة الاحتياطية: ${e.localizedMessage}")
                    }
                },
                onPickRestoreFile = {
                    backupPicker.launch(arrayOf("application/json", "text/*"))
                },
                onShareAutoBackup = { file ->
                    try {
                        ExportUtils.shareFile(context, file, "application/json", "مشاركة النسخة الاحتياطية التلقائية")
                    } catch (e: Exception) {
                        onMessage("تعذّرت مشاركة النسخة: ${e.localizedMessage}")
                    }
                },
                onRestoreAutoBackup = { file ->
                    try {
                        val content = file.readText(Charsets.UTF_8)
                        ExportUtils.parseBackupPreview(content)
                            .onSuccess { preview ->
                                if (preview.total == 0) onMessage("الملف لا يحتوي على بيانات صالحة.")
                                else pendingRestore = content to preview
                            }
                            .onFailure { onMessage("تعذّر قراءة ملف النسخة التلقائية.") }
                    } catch (e: Exception) {
                        onMessage("تعذّر فتح النسخة: ${e.localizedMessage}")
                    }
                },
                onRequestGroupReset = { reset ->
                    pendingResetConfirm = reset
                },
                onOpenUsersPage = { subPage = AdminSubPage.USERS },
                onOpenNotificationsPage = { subPage = AdminSubPage.NOTIFICATIONS },
                onOpenAuditPage = { subPage = AdminSubPage.AUDIT },
                onEditDisplayName = { showEditDisplayName = true },
                onMessage = onMessage,
                onSignOut = onSignOut
            )
            }
        }
    }

    if (showEditDisplayName) {
        EditDisplayNameDialog(
            currentName = user.displayName,
            onDismiss = { showEditDisplayName = false },
            onSave = { newName ->
                onUpdateDisplayName(newName)
                showEditDisplayName = false
            }
        )
    }

    editingUser?.let { target ->
        UserApprovalDialog(
            target = target,
            onDismiss = { editingUser = null },
            onSave = { st, role, gid ->
                onApproveUser(target.uid, st, role, gid)
                editingUser = null
            }
        )
    }

    if (showAddAuthorizedEmail) {
        AuthorizedEmailDialog(
            existing = editingAuthorizedEmail,
            onDismiss = {
                showAddAuthorizedEmail = false
                editingAuthorizedEmail = null
            },
            onSave = { email, displayName, role, groupId, notes ->
                onSaveAuthorizedEmail(email, displayName, role, groupId, notes)
                showAddAuthorizedEmail = false
                editingAuthorizedEmail = null
            }
        )
    }

    pendingDeleteAuthorizedEmail?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteAuthorizedEmail = null },
            title = { Text("إزالة بريد مرخّص به") },
            text = {
                Text(
                    "هل تريد إزالة (${target.email}) من قائمة الدخول المباشر؟\n\nملاحظة: إذا كان هذا البريد قد دخل مسبقاً، يمكنك تعليق حسابه من قائمة الحسابات أدناه.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAuthorizedEmail(target.email.ifBlank { target.id })
                        pendingDeleteAuthorizedEmail = null
                    },
                    modifier = Modifier.testTag("confirm_delete_authorized_email_button")
                ) {
                    Text("إزالة")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteAuthorizedEmail = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    pendingDeleteUser?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteUser = null },
            title = { Text("حذف حساب مستخدم") },
            text = {
                Text(
                    "هل أنت متأكد من حذف حساب «${target.displayName.ifBlank { target.email }}» (${target.email})؟ سيتم توثيق العملية في سجل التدقيق.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteUser(target)
                        pendingDeleteUser = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusAbsent),
                    modifier = Modifier.testTag("confirm_delete_user_button")
                ) {
                    Text("حذف الحساب")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteUser = null }) { Text("إلغاء") }
            }
        )
    }

    pendingRestore?.let { (jsonText, preview) ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("تأكيد استعادة النسخة الاحتياطية (إصدار ${preview.version})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("تاريخ التصدير: ${preview.exportedAt}", style = MaterialTheme.typography.bodySmall)
                    Text("سيتم استيراد السجلات دون حذف أو تكرار البيانات الموجودة:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("• الكشافون: ${preview.scouts}", style = MaterialTheme.typography.bodySmall)
                    Text("• اجتماعات الحضور: ${preview.sessions}", style = MaterialTheme.typography.bodySmall)
                    Text("• سجلات الحضور التفصيلية: ${preview.attendanceRecords}", style = MaterialTheme.typography.bodySmall)
                    Text("• الأنشطة: ${preview.activities}", style = MaterialTheme.typography.bodySmall)
                    Text("• دفعات الصندوق: ${preview.payments}", style = MaterialTheme.typography.bodySmall)
                    Text("• مصروفات الصندوق: ${preview.expenses}", style = MaterialTheme.typography.bodySmall)
                    if (preview.badges > 0 || preview.evaluations > 0 || preview.careerEvents > 0 || preview.challenges > 0 || preview.tasks > 0) {
                        Text("• الشارات: ${preview.badges} | التقييمات: ${preview.evaluations}", style = MaterialTheme.typography.bodySmall)
                        Text("• المسيرة: ${preview.careerEvents} | التحديات: ${preview.challenges} | المهام: ${preview.tasks}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRestoreBackup(jsonText)
                        pendingRestore = null
                    },
                    modifier = Modifier.testTag("confirm_restore_backup_button")
                ) {
                    Text("تأكيد الاستعادة")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    pendingResetConfirm?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingResetConfirm = null },
            icon = { Icon(Icons.Rounded.Warning, contentDescription = null, tint = StatusAbsent) },
            title = { Text("تأكيد: ${target.kind.title}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "الفرقة المستهدفة: ${target.groupName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "سيتم حذف: ${target.countSummary} نهائياً. لن تتأثر أي بيانات تخص الفرق الأخرى أو الأفراد.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "يُنصح بأخذ نسخة احتياطية قبل المتابعة. بعد الضغط على متابعة سيبدأ عد تنازلي لمدة 5 ثوانٍ مع إمكانية الإلغاء.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusAbsent
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingResetCountdown = target
                        pendingResetConfirm = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusAbsent),
                    modifier = Modifier.testTag("confirm_group_reset_step1_button")
                ) {
                    Text(target.kind.confirmLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingResetConfirm = null }) { Text("إلغاء") }
            }
        )
    }

    pendingResetCountdown?.let { target ->
        var secondsLeft by remember(target) { mutableIntStateOf(5) }
        LaunchedEffect(target) {
            for (sec in 5 downTo 1) {
                secondsLeft = sec
                delay(1000L)
            }
            pendingResetCountdown = null
            when (target.kind) {
                GroupResetKind.ACTIVITIES -> onResetGroupActivities(target.groupId)
                GroupResetKind.FUND -> onResetGroupFund(target.groupId)
            }
        }
        AlertDialog(
            onDismissRequest = { pendingResetCountdown = null },
            properties = DialogProperties(dismissOnClickOutside = false, dismissOnBackPress = true),
            icon = { Icon(Icons.Rounded.Warning, contentDescription = null, tint = StatusAbsent) },
            title = { Text("جاري تنفيذ التصفير...") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "${target.kind.title} — ${target.groupName}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "$secondsLeft",
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = StatusAbsent,
                        modifier = Modifier.testTag("group_reset_countdown_seconds")
                    )
                    Text(
                        "ثوانٍ متبقية قبل الحذف النهائي. اضغط إلغاء للتراجع الفوري.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingResetCountdown = null
                        onMessage("تم إلغاء عملية التصفير بنجاح ولم يُحذف أي شيء.")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("cancel_group_reset_countdown_button")
                ) {
                    Text("إلغاء الحذف")
                }
            }
        )
    }
}

@Composable
private fun NotificationsTab(notifications: List<AppNotification>) {
    if (notifications.isEmpty()) {
        EmptyStateView(
            icon = Icons.Rounded.Notifications,
            title = "لا توجد إشعارات حالياً",
            subtitle = "تظهر هنا إشعارات الحسابات، الكشافين، الأنشطة، الحضور، والتقارير فورياً."
        )
        return
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(notifications, key = { it.id }) { n ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(n.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(n.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(FormatUtils.formatTimestamp(n.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun AuditLogsTab(user: UserAccount, logs: List<AuditLog>) {
    if (!user.parsedRole.canViewAuditLogs) {
        EmptyStateView(
            icon = Icons.Rounded.History,
            title = "سجل التدقيق متاح للقادة والمشرفين",
            subtitle = "لا تملك رتبة الإداري صلاحية تعديل أو عرض سجل التدقيق الكامل."
        )
        return
    }
    if (logs.isEmpty()) {
        EmptyStateView(
            icon = Icons.Rounded.History,
            title = "لا توجد تحديثات مسجلة",
            subtitle = "كل عملية إضافة أو تعديل أو حركة مالية تُوثق تلقائياً هنا ولا يمكن حذفها."
        )
        return
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(logs, key = { it.id }) { log ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(log.action, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        StatusPill(log.entityType, ScoutGreenPrimary)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("${log.actorName}  •  ${log.groupName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (log.afterSummary.isNotBlank()) {
                        Text(log.afterSummary, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(FormatUtils.formatTimestamp(log.createdAt), style = MaterialTheme.typography.labelSmall, color = ScoutGold)
                }
            }
        }
    }
}

@Composable
private fun UsersTab(
    currentUser: UserAccount,
    users: List<UserAccount>,
    authorizedEmails: List<AuthorizedEmail>,
    onEditUser: (UserAccount) -> Unit,
    onDeleteUser: (UserAccount) -> Unit,
    onAddAuthorizedEmail: () -> Unit,
    onEditAuthorizedEmail: (AuthorizedEmail) -> Unit,
    onDeleteAuthorizedEmail: (AuthorizedEmail) -> Unit
) {
    if (!currentUser.parsedRole.canManageUsers && currentUser.parsedRole != UserRole.CATEGORY_LEADER) {
        EmptyStateView(
            icon = Icons.Rounded.AdminPanelSettings,
            title = "إدارة الحسابات والصلاحيات",
            subtitle = "اعتماد الحسابات وتحديد الرتب والفرق من صلاحية المشرف العام فقط."
        )
        return
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (currentUser.parsedRole.canManageUsers) {
            item(key = "authorized_emails_header") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    Icons.Rounded.Email,
                                    contentDescription = "البريد المرخّص به",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        "البريد المرخّص به للدخول المباشر",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "أضف بريد القائد مسبقاً ليدخل مباشرةً برتبته وفرقته دون انتظار موافقة.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Button(
                            onClick = onAddAuthorizedEmail,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("add_authorized_email_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("إضافة بريد مرخّص به")
                        }
                    }
                }
            }

            if (authorizedEmails.isEmpty()) {
                item(key = "authorized_emails_empty") {
                    Text(
                        "لا توجد عناوين بريد مرخّصة مسبقاً بعد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            } else {
                items(authorizedEmails, key = { "auth_${it.email.ifBlank { it.id }}" }) { item ->
                    val groupLabel = if (item.parsedRole.canViewAllGroups) {
                        "جميع الفرق"
                    } else {
                        PRESEEDED_GROUPS.firstOrNull { it.id == item.groupId }?.shortName ?: item.groupId
                    }
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                if (item.displayName.isNotBlank()) {
                                    Text(item.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                Text(item.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                if (item.notes.isNotBlank()) {
                                    Text(item.notes, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(item.parsedRole.arabicLabel, ScoutGreenPrimary)
                                    StatusPill(groupLabel, ScoutGold)
                                }
                            }
                            IconButton(
                                onClick = { onEditAuthorizedEmail(item) },
                                modifier = Modifier.testTag("edit_authorized_email_${item.email}")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "تعديل البريد المرخّص به", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(
                                onClick = { onDeleteAuthorizedEmail(item) },
                                modifier = Modifier.testTag("delete_authorized_email_${item.email}")
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "إزالة البريد المرخّص به", tint = StatusAbsent)
                            }
                        }
                    }
                }
            }

            item(key = "registered_users_header") {
                Text(
                    "الحسابات المسجلة",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp)
                )
            }
        }

        items(users, key = { it.uid.ifBlank { it.id } }) { u ->
            val stColor = when (u.parsedStatus) {
                AccountStatus.APPROVED -> StatusPresent
                AccountStatus.PENDING -> StatusPending
                AccountStatus.REJECTED -> StatusAbsent
                AccountStatus.SUSPENDED -> StatusExcused
            }
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(u.displayName.ifBlank { u.email }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(u.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(u.parsedStatus.arabicLabel, stColor)
                            StatusPill(u.parsedRole.arabicLabel, ScoutGold)
                        }
                    }
                    if (currentUser.parsedRole.canManageUsers && u.uid != currentUser.uid) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Button(onClick = { onEditUser(u) }) { Text("إدارة") }
                            IconButton(
                                onClick = { onDeleteUser(u) },
                                modifier = Modifier.testTag("delete_user_${u.uid}")
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "حذف الحساب", tint = StatusAbsent)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsAndBackupTab(
    user: UserAccount,
    activeGroupId: String,
    groups: List<ScoutGroup>,
    users: List<UserAccount>,
    authorizedEmails: List<AuthorizedEmail>,
    activities: List<ScoutActivity>,
    payments: List<FundPayment>,
    expenses: List<FundExpense>,
    isDarkMode: Boolean,
    settings: AppSettings?,
    autoBackups: List<File>,
    onToggleDarkMode: (Boolean) -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onSaveDriveConfig: (DriveAssociationFolders, String) -> Unit,
    onCreateBackupFile: () -> File?,
    onExportBackup: () -> Unit,
    onPickRestoreFile: () -> Unit,
    onShareAutoBackup: (File) -> Unit,
    onRestoreAutoBackup: (File) -> Unit,
    onRequestGroupReset: (PendingGroupReset) -> Unit,
    onOpenUsersPage: () -> Unit,
    onOpenNotificationsPage: () -> Unit,
    onOpenAuditPage: () -> Unit,
    onEditDisplayName: () -> Unit,
    onMessage: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val isSupervisor = user.parsedRole == UserRole.GENERAL_SUPERVISOR
    val canManageUsersOrView = user.parsedRole.canManageUsers || user.parsedRole == UserRole.CATEGORY_LEADER
    val canResetGroup = user.parsedRole.canManageScouts
    val pendingUsersCount = users.count { it.parsedStatus == AccountStatus.PENDING }
    var selectedResetGroupId by remember(activeGroupId, user.groupId, user.parsedRole) {
        val initial = if (user.parsedRole.canViewAllGroups) {
            activeGroupId.ifBlank { PRESEEDED_GROUPS.first().id }
        } else {
            user.groupId.ifBlank { activeGroupId }
        }
        mutableStateOf(initial)
    }
    var resetGroupExpanded by remember { mutableStateOf(false) }
    var orgName by remember(settings?.orgName) { mutableStateOf(settings?.orgName ?: ORG_NAME_AR) }
    var motto by remember(settings?.motto) { mutableStateOf(settings?.motto ?: ORG_MOTTO_AR) }
    var defaultFee by remember(settings?.defaultMonthlyFeeIqd) { mutableStateOf((settings?.defaultMonthlyFeeIqd ?: 5000L).toString()) }
    var minFee by remember(settings?.minFeeIqd) { mutableStateOf((settings?.minFeeIqd ?: 1000L).toString()) }
    var maxFee by remember(settings?.maxFeeIqd) { mutableStateOf((settings?.maxFeeIqd ?: 30000L).toString()) }
    var activeYear by remember(settings?.activeYear) { mutableStateOf((settings?.activeYear ?: FormatUtils.currentYear().toLong()).toString()) }
    var githubRepo by remember(settings?.githubRepo) { mutableStateOf(settings?.githubRepo ?: "") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Group 1: Account & Personal Profile
        item {
            AdminGroupHeader(
                icon = Icons.Rounded.Person,
                title = "حسابي والملف الشخصي",
                description = "بيانات الدخول، الاسم الرسمي الظاهر في التطبيق والتقارير، والمظهر",
                accent = ScoutGreenPrimary
            )
        }
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = user.displayName.ifBlank { "القائد" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("admin_account_display_name")
                            )
                            Text(
                                text = user.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        RoleBadge(user.parsedRole)
                    }
                    OutlinedButton(
                        onClick = onEditDisplayName,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("edit_display_name_button")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("تغيير اسم الحساب الظاهر")
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.DarkMode, contentDescription = "الوضع الداكن", tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("الوضع الداكن", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("يحفظ اختيارك تلقائياً على جميع الشاشات", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Switch(
                            checked = isDarkMode,
                            onCheckedChange = onToggleDarkMode,
                            modifier = Modifier.testTag("dark_mode_switch")
                        )
                    }
                }
            }
        }

        // Group 2: Users, Permissions & Activity Logs
        item {
            AdminGroupHeader(
                icon = Icons.Rounded.AdminPanelSettings,
                title = "المستخدمون والمتابعة الإدارية",
                description = "إدارة الحسابات والصلاحيات، الإشعارات، وسجل التدقيق",
                accent = StatusPending
            )
        }
        if (canManageUsersOrView) {
            item {
                AdminNavCard(
                    icon = Icons.Rounded.AdminPanelSettings,
                    title = "المستخدمون والصلاحيات",
                    description = "اعتماد الحسابات الجديدة، تحديد الرتب والفرق، وإدارة البريد المرخّص به",
                    accent = ScoutGreenPrimary,
                    badge = if (pendingUsersCount > 0) "$pendingUsersCount طلب جديد" else "${users.size} حساب",
                    badgeColor = if (pendingUsersCount > 0) ScoutGold else ScoutGreenPrimary,
                    testTag = "admin_open_users_card",
                    onClick = onOpenUsersPage
                )
            }
        }
        item {
            AdminNavCard(
                icon = Icons.Rounded.Notifications,
                title = "الإشعارات والتنبيهات",
                description = "متابعة تنبيهات الحسابات والأفراد والأنشطة والتقارير الفورية",
                accent = StatusPending,
                badge = "عرض",
                badgeColor = StatusPending,
                testTag = "admin_open_notifications_card",
                onClick = onOpenNotificationsPage
            )
        }
        item {
            AdminNavCard(
                icon = Icons.Rounded.History,
                title = "سجل التدقيق وآخر التحديثات",
                description = "سجل موثّق لجميع الإضافات والتعديلات والحركات المالية دون حذف",
                accent = ScoutGold,
                badge = if (user.parsedRole.canViewAuditLogs) "متاح" else "مقيّد",
                badgeColor = if (user.parsedRole.canViewAuditLogs) ScoutGold else StatusExcused,
                testTag = "admin_open_audit_card",
                onClick = onOpenAuditPage
            )
        }

        // Group 3: Google Drive Cloud Storage (preserved intact)
        item {
            AdminGroupHeader(
                icon = Icons.Rounded.CloudUpload,
                title = "التخزين السحابي (Google Drive)",
                description = "ربط الصور والملفات والتقارير PDF والنسخ الاحتياطية على السحابة",
                accent = ScoutGreenPrimary
            )
        }

        item {
            val activeGroup = remember(groups, activeGroupId) {
                groups.firstOrNull { it.groupId == activeGroupId || it.id == activeGroupId }
            }
            GoogleDriveSettingsCard(
                user = user,
                activeGroup = activeGroup,
                groups = groups,
                users = users,
                authorizedEmails = authorizedEmails,
                settings = settings,
                onSaveDriveConfig = onSaveDriveConfig,
                onCreateBackupFile = onCreateBackupFile,
                onMessage = onMessage
            )
        }

        if (isSupervisor) {
            item {
                AdminGroupHeader(
                    icon = Icons.Rounded.Settings,
                    title = "إعدادات الجمعية العامة",
                    description = "الاسم الرسمي، الشعار، حدود الاشتراك الشهري، ومستودع التحديثات",
                    accent = ScoutGreenPrimary
                )
            }
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Settings, contentDescription = "إعدادات الجمعية", tint = ScoutGreenPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("إعدادات الجمعية العامة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        OutlinedTextField(
                            value = orgName,
                            onValueChange = { orgName = it },
                            label = { Text("اسم الجمعية") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = motto,
                            onValueChange = { motto = it },
                            label = { Text("الشعار التحفيزي") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = defaultFee,
                                onValueChange = { defaultFee = it.filter(Char::isDigit) },
                                label = { Text("الاشتراك (د.ع)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = activeYear,
                                onValueChange = { activeYear = it.filter(Char::isDigit) },
                                label = { Text("السنة الفعالة") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = minFee,
                                onValueChange = { minFee = it.filter(Char::isDigit) },
                                label = { Text("الحد الأدنى (د.ع)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = maxFee,
                                onValueChange = { maxFee = it.filter(Char::isDigit) },
                                label = { Text("الحد الأعلى (د.ع)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = githubRepo,
                            onValueChange = { githubRepo = it },
                            label = { Text("مستودع GitHub للتحديثات (username/repo)") },
                            placeholder = { Text("مثال: myuser/mawuood-scouts") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val defVal = defaultFee.toLongOrNull() ?: 5000L
                                val minVal = minFee.toLongOrNull() ?: 1000L
                                val maxVal = maxFee.toLongOrNull() ?: 30000L
                                val yrVal = activeYear.toLongOrNull() ?: FormatUtils.currentYear().toLong()
                                val normalizedRepo = AppUpdateChecker.normalizeRepo(githubRepo)
                                if (orgName.trim().length < 2 || motto.trim().length < 2) {
                                    onMessage("يرجى إدخال اسم الجمعية والشعار بشكل صحيح.")
                                } else if (minVal > maxVal || defVal !in 1000L..30000L || yrVal !in 2020L..2100L) {
                                    onMessage("تأكد من أن الاشتراك بين 1,000 و30,000 د.ع وأن الحدود والسنة صحيحة.")
                                } else if (!AppUpdateChecker.isValidRepoFormat(normalizedRepo)) {
                                    onMessage("صيغة مستودع GitHub غير صحيحة. استخدم: username/repo")
                                } else {
                                    onUpdateSettings(
                                        AppSettings(
                                            orgName = orgName.trim(),
                                            motto = motto.trim(),
                                            defaultMonthlyFeeIqd = defVal,
                                            minFeeIqd = minVal,
                                            maxFeeIqd = maxVal,
                                            activeYear = yrVal,
                                            githubRepo = normalizedRepo
                                        )
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_org_settings_button")
                        ) {
                            Text("حفظ إعدادات الجمعية")
                        }
                    }
                }
            }
        }

        // Group 4: Backup & Restore
        item {
            AdminGroupHeader(
                icon = Icons.Rounded.Backup,
                title = "النسخ الاحتياطي والاستعادة",
                description = "تصدير واستعادة البيانات بصيغة JSON والنسخ اليومية التلقائية",
                accent = ScoutGold
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Backup, contentDescription = "النسخ الاحتياطي", tint = ScoutGreenPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("النسخ الاحتياطي واستعادة البيانات", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Text("صدّر نسخة JSON شاملة للكشافين والحضور والأنشطة والصندوق لحفظها خارج ذاكرة الهاتف (مثل Google Drive)، أو استعد نسخة سابقة بأمان.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(
                        onClick = onExportBackup,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("export_backup_button")
                    ) {
                        Text("تصدير ومشاركة النسخة الاحتياطية")
                    }
                    if (isSupervisor) {
                        OutlinedButton(
                            onClick = onPickRestoreFile,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("restore_backup_button")
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("استعادة من نسخة احتياطية (JSON)")
                        }
                    }
                    if (autoBackups.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "النسخ الاحتياطية التلقائية اليومية على الجهاز (آخر 7 أيام):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        autoBackups.forEach { file ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = file.name.removePrefix("auto_backup_").removeSuffix(".json"),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { onShareAutoBackup(file) }) {
                                    Icon(Icons.Rounded.Share, contentDescription = "مشاركة النسخة", tint = MaterialTheme.colorScheme.primary)
                                }
                                if (isSupervisor) {
                                    IconButton(onClick = { onRestoreAutoBackup(file) }) {
                                        Icon(Icons.Rounded.Restore, contentDescription = "استعادة النسخة", tint = ScoutGold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (canResetGroup && selectedResetGroupId.isNotBlank()) {
            // Group 6: Sensitive Operations (Isolated Danger Zone)
            item {
                Spacer(Modifier.height(6.dp))
                AdminGroupHeader(
                    icon = Icons.Rounded.Warning,
                    title = "العمليات الحساسة (الحذف والتصفير)",
                    description = "إجراءات نهائية تتطلب رسالة تأكيد وعدّاً تنازلياً قبل التنفيذ",
                    accent = StatusAbsent
                )
            }
            item {
                val targetName = ScoutsRepository.groupDisplayName(selectedResetGroupId)
                val targetActivitiesCount = activities.count { it.groupId == selectedResetGroupId }
                val targetPaymentsCount = payments.count { it.groupId == selectedResetGroupId }
                val targetExpensesCount = expenses.count { it.groupId == selectedResetGroupId }

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = StatusAbsent.copy(alpha = 0.04f)),
                    border = BorderStroke(1.5.dp, StatusAbsent.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Warning, contentDescription = "العمليات الحساسة", tint = StatusAbsent)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "منطقة الحذف والتصفير",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = StatusAbsent
                            )
                        }
                        Text(
                            "متاح فقط للمشرف العام، قائد الفئة، وقائد الفرقة (لفرقته فقط). لا يتأثر أي شيء يخص الفرق الأخرى.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (user.parsedRole.canViewAllGroups) {
                            ExposedDropdownMenuBox(
                                expanded = resetGroupExpanded,
                                onExpandedChange = { resetGroupExpanded = !resetGroupExpanded }
                            ) {
                                OutlinedTextField(
                                    value = targetName,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("الفرقة المستهدفة") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = resetGroupExpanded) },
                                    modifier = Modifier
                                        .menuAnchor()
                                        .fillMaxWidth()
                                        .testTag("reset_target_group_dropdown")
                                )
                                ExposedDropdownMenu(
                                    expanded = resetGroupExpanded,
                                    onDismissRequest = { resetGroupExpanded = false }
                                ) {
                                    PRESEEDED_GROUPS.forEach { g ->
                                        DropdownMenuItem(
                                            text = { Text(g.name) },
                                            onClick = {
                                                selectedResetGroupId = g.id
                                                resetGroupExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = targetName,
                                onValueChange = {},
                                readOnly = true,
                                enabled = false,
                                label = { Text("فرقتك") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Text(
                            "الحالي في الفرقة: $targetActivitiesCount نشاط  •  $targetPaymentsCount دفعة  •  $targetExpensesCount مصروف",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = {
                                onRequestGroupReset(
                                    PendingGroupReset(
                                        groupId = selectedResetGroupId,
                                        groupName = targetName,
                                        kind = GroupResetKind.ACTIVITIES,
                                        countSummary = "$targetActivitiesCount نشاط (مع جلسات وسجلات الحضور المرتبطة بها فقط)"
                                    )
                                )
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusAbsent),
                            border = BorderStroke(1.dp, StatusAbsent.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("reset_group_activities_button")
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("حذف جميع نشاطات الفرقة")
                        }
                        OutlinedButton(
                            onClick = {
                                onRequestGroupReset(
                                    PendingGroupReset(
                                        groupId = selectedResetGroupId,
                                        groupName = targetName,
                                        kind = GroupResetKind.FUND,
                                        countSummary = "$targetPaymentsCount دفعة و$targetExpensesCount مصروف في صندوق الفرقة"
                                    )
                                )
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusAbsent),
                            border = BorderStroke(1.dp, StatusAbsent.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("reset_group_fund_button")
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("حذف جميع بيانات صندوق الفرقة")
                        }
                        if (isSupervisor) {
                            OutlinedButton(
                                onClick = onOpenUsersPage,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusAbsent),
                                border = BorderStroke(1.dp, StatusAbsent.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("danger_zone_manage_user_deletion_button")
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("إدارة أو حذف حساب مستخدم (مع تأكيد)")
                            }
                        }
                    }
                }
            }
        }

        // Group 5: Association Updates
        item {
            AdminGroupHeader(
                icon = Icons.Rounded.SystemUpdate,
                title = "تحديثات التطبيق والمزامنة",
                description = "التحقق من الإصدارات الجديدة وحالة المزامنة الفورية",
                accent = ScoutGreenPrimary
            )
        }
        item {
            val ctx = LocalContext.current
            val scope = rememberCoroutineScope()
            var checkingUpdate by remember { mutableStateOf(false) }
            var foundUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
            val configuredRepo = settings?.githubRepo?.trim().orEmpty()

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = "التحديثات", tint = ScoutGreenPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("التحديثات الهوائية (GitHub Releases)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("الإصدار الحالي: ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium)
                        StatusPill(
                            text = if (configuredRepo.isNotBlank()) "مربوط" else "غير مضبوط",
                            color = if (configuredRepo.isNotBlank()) StatusPresent else StatusPending
                        )
                    }
                    Text(
                        text = if (configuredRepo.isNotBlank()) {
                            "المستودع المرتبط: $configuredRepo — عند نشر إصدار جديد على GitHub سيصل تنبيه التحديث مباشرة لجميع الأجهزة."
                        } else {
                            "يمكن للمشرف العام إدخال اسم مستودع GitHub (username/repo) في إعدادات الجمعية أعلاه لتفعيل تنبيهات التحديث التلقائي لكل القادة."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        enabled = !checkingUpdate && configuredRepo.isNotBlank(),
                        onClick = {
                            checkingUpdate = true
                            scope.launch {
                                AppUpdateChecker.checkLatestRelease(configuredRepo, BuildConfig.VERSION_NAME)
                                    .onSuccess { info ->
                                        checkingUpdate = false
                                        if (info != null) {
                                            foundUpdate = info
                                        } else {
                                            onMessage("أنت تستخدم أحدث إصدار متوفر (${BuildConfig.VERSION_NAME}).")
                                        }
                                    }
                                    .onFailure { err ->
                                        checkingUpdate = false
                                        onMessage(err.localizedMessage ?: "تعذّر التحقق من التحديثات حالياً.")
                                    }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("check_updates_button")
                    ) {
                        if (checkingUpdate) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text("التحقق من التحديثات الآن")
                        }
                    }
                }
            }

            foundUpdate?.let { info ->
                AlertDialog(
                    onDismissRequest = { foundUpdate = null },
                    title = { Text("يتوفر تحديث جديد (${info.latestVersion})") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("الإصدار الحالي: ${info.currentVersion}  ←  الجديد: ${info.latestVersion}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(info.releaseNotes, style = MaterialTheme.typography.bodySmall)
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val opened = AppUpdateChecker.openUpdateUrl(ctx, info.releaseUrl)
                                if (!opened) onMessage("تعذّر فتح رابط التحديث.")
                                foundUpdate = null
                            }
                        ) {
                            Text("فتح وتحميل الإصدار")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { foundUpdate = null }) {
                            Text("لاحقاً")
                        }
                    }
                )
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = "مزامنة فورية", tint = StatusPresent, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "المزامنة السحابية الفورية مفعّلة: أي إضافة أو تعديل يظهر مباشرة لدى جميع المستخدمين المعتمدين في نفس اللحظة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("تسجيل الخروج")
            }
        }
    }
}

@Composable
private fun UserApprovalDialog(
    target: UserAccount,
    onDismiss: () -> Unit,
    onSave: (AccountStatus, UserRole, String) -> Unit
) {
    var status by remember { mutableStateOf(target.parsedStatus) }
    var role by remember { mutableStateOf(if (target.parsedRole == UserRole.UNASSIGNED) UserRole.GROUP_ADMIN else target.parsedRole) }
    var groupId by remember { mutableStateOf(target.groupId.ifBlank { PRESEEDED_GROUPS.first().id }) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("اعتماد وتحديد صلاحية الحساب") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${target.displayName} (${target.email})", style = MaterialTheme.typography.bodySmall)
                Text("حالة الحساب:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(AccountStatus.APPROVED, AccountStatus.PENDING, AccountStatus.SUSPENDED).forEach { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.arabicLabel, style = MaterialTheme.typography.labelSmall) })
                    }
                }
                Text("الرتبة:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                listOf(UserRole.GENERAL_SUPERVISOR, UserRole.CATEGORY_LEADER, UserRole.GROUP_LEADER, UserRole.GROUP_ADMIN).forEach { r ->
                    FilterChip(
                        selected = role == r,
                        onClick = { role = r },
                        label = { Text(r.arabicLabel) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (!role.canViewAllGroups) {
                    Text("الفرقة المعينة:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    PRESEEDED_GROUPS.forEach { g ->
                        FilterChip(
                            selected = groupId == g.id,
                            onClick = { groupId = g.id },
                            label = { Text(g.shortName) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(status, role, if (role.canViewAllGroups) "" else groupId) }) {
                Text("حفظ الصلاحية")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun AuthorizedEmailDialog(
    existing: AuthorizedEmail?,
    onDismiss: () -> Unit,
    onSave: (email: String, displayName: String, role: UserRole, groupId: String, notes: String) -> Unit
) {
    val isEditing = existing != null
    var email by remember { mutableStateOf(existing?.email ?: "") }
    var displayName by remember { mutableStateOf(existing?.displayName ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var role by remember {
        mutableStateOf(
            existing?.parsedRole?.takeIf { it != UserRole.UNASSIGNED } ?: UserRole.GROUP_ADMIN
        )
    }
    var groupId by remember { mutableStateOf(existing?.groupId?.ifBlank { PRESEEDED_GROUPS.first().id } ?: PRESEEDED_GROUPS.first().id) }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEditing) "تعديل بريد مرخّص به" else "إضافة بريد مرخّص به") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            localError = null
                        },
                        label = { Text("البريد الإلكتروني") },
                        placeholder = { Text("leader@gmail.com") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        enabled = !isEditing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("authorized_email_dialog_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("اسم القائد (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Text("الرتبة:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(
                            UserRole.GENERAL_SUPERVISOR,
                            UserRole.CATEGORY_LEADER,
                            UserRole.GROUP_LEADER,
                            UserRole.GROUP_ADMIN
                        ).forEach { r ->
                            FilterChip(
                                selected = role == r,
                                onClick = { role = r },
                                label = { Text(r.arabicLabel) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                if (!role.canViewAllGroups) {
                    item {
                        Text("الفرقة المعينة:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            PRESEEDED_GROUPS.forEach { g ->
                                FilterChip(
                                    selected = groupId == g.id,
                                    onClick = { groupId = g.id },
                                    label = { Text(g.shortName) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("ملاحظة (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (!localError.isNullOrBlank()) {
                    item {
                        Text(localError ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val normalized = EmailAuthUtils.normalize(email)
                    if (!EmailAuthUtils.isValid(normalized)) {
                        localError = "يرجى إدخال بريد إلكتروني صحيح."
                    } else {
                        onSave(
                            normalized,
                            displayName.trim(),
                            role,
                            if (role.canViewAllGroups) "" else groupId,
                            notes.trim()
                        )
                    }
                },
                modifier = Modifier.testTag("save_authorized_email_button")
            ) {
                Text("حفظ")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun AdminGroupHeader(
    icon: ImageVector,
    title: String,
    description: String,
    accent: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, start = 2.dp, end = 2.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.14f))
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = description,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdminNavCard(
    icon: ImageVector,
    title: String,
    description: String,
    accent: Color,
    badge: String,
    badgeColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.14f))
            ) {
                Icon(imageVector = icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                StatusPill(text = badge, color = badgeColor)
            }
            Icon(
                imageVector = Icons.Rounded.ChevronLeft,
                contentDescription = "فتح $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EditDisplayNameDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            UnifiedDialogHeader(
                title = "تغيير اسم الحساب الظاهر",
                subtitle = "يظهر هذا الاسم في التطبيق والتقارير دون تغيير بيانات الدخول",
                onDismiss = onDismiss,
                closeTestTag = "edit_display_name_close_button"
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                    },
                    label = { Text("الاسم الرسمي الظاهر") },
                    placeholder = { Text("مثال: القائد أحمد حسن — قائد فرقة") },
                    supportingText = { Text("يمكنك كتابة الاسم الكامل مع الصفة أو المنصب") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_display_name_input")
                )
                if (!error.isNullOrBlank()) {
                    Text(error ?: "", style = MaterialTheme.typography.bodySmall, color = StatusAbsent)
                }
            }
        },
        confirmButton = {
            Button(
                shape = RoundedCornerShape(12.dp),
                onClick = {
                    val clean = name.trim()
                    if (clean.length !in 2..120) {
                        error = "يرجى إدخال اسم بين حرفين و120 حرفاً."
                    } else {
                        onSave(clean)
                    }
                },
                modifier = Modifier.testTag("save_display_name_button")
            ) {
                Text("حفظ الاسم")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
