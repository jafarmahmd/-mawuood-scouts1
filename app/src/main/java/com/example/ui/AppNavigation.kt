package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.BuildConfig
import com.example.R
import com.example.data.model.AccountStatus
import com.example.data.model.BOOTSTRAPPED_ADMIN_EMAILS
import com.example.data.model.ORG_NAME_AR
import com.example.data.model.UserAccount
import java.util.Locale
import com.example.data.repository.ScoutsRepository
import com.example.data.repository.signOutUser
import com.example.data.util.AppPreferences
import com.example.data.util.AppUpdateChecker
import com.example.data.util.AppUpdateInfo
import com.example.data.util.ConnectivityMonitor
import com.example.data.util.ExportUtils
import com.example.data.util.FormatUtils
import com.example.data.util.LocalNotificationHelper
import com.example.data.util.UiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MawuoodLogo
import com.example.ui.components.QuickScoutSearchDialog
import com.example.ui.components.SyncStatusBanner
import com.example.ui.screens.ActivitiesScreen
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FundScreen
import com.example.ui.screens.GrowthScreen
import com.example.ui.screens.PendingApprovalScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.ScoutsScreen
import com.example.ui.screens.SplashScreen
import kotlinx.coroutines.launch
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class AppTab(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val requiresFundRole: Boolean = false
) {
    HOME("الرئيسية", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    SCOUTS("الأفراد", Icons.Rounded.People, Icons.Outlined.People),
    ATTENDANCE("الحضور", Icons.Rounded.CheckCircle, Icons.Outlined.CheckCircle),
    FUND("الصندوق", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, requiresFundRole = true),
    ACTIVITIES("الأنشطة", Icons.Rounded.EventAvailable, Icons.Outlined.EventAvailable),
    GROWTH("التطوير", Icons.Rounded.WorkspacePremium, Icons.Outlined.WorkspacePremium),
    REPORTS("التقارير", Icons.Rounded.Assessment, Icons.Outlined.Assessment, requiresFundRole = true),
    ADMIN("الإدارة", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

@Composable
fun AppNavigation(
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit
) {
    var showSplash by remember { mutableStateOf(true) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var justSignedOut by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    when {
        showSplash -> SplashScreen(onFinished = { showSplash = false })
        currentUser == null -> AuthScreen(
            onAuthSuccess = {
                justSignedOut = false
                currentUser = Firebase.auth.currentUser
            },
            allowAutoAccountPicker = !justSignedOut
        )
        else -> {
            val uid = currentUser!!.uid
            key(uid) {
                AuthenticatedAppShell(
                    currentUserId = uid,
                    isDarkMode = isDarkMode,
                    onToggleDarkMode = onToggleDarkMode,
                    onSignOutRequested = { justSignedOut = true }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedAppShell(
    currentUserId: String,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onSignOutRequested: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainViewModel(
                    repository = ScoutsRepository(db),
                    connectivityMonitor = ConnectivityMonitor(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val userState by viewModel.userState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val selectedGroupId by viewModel.selectedGroupId.collectAsStateWithLifecycle()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val scouts by viewModel.scouts.collectAsStateWithLifecycle()
    val sessions by viewModel.attendanceSessions.collectAsStateWithLifecycle()
    val records by viewModel.attendanceRecords.collectAsStateWithLifecycle()
    val activities by viewModel.activities.collectAsStateWithLifecycle()
    val payments by viewModel.fundPayments.collectAsStateWithLifecycle()
    val expenses by viewModel.fundExpenses.collectAsStateWithLifecycle()
    val savedReports by viewModel.reports.collectAsStateWithLifecycle()
    val users by viewModel.usersList.collectAsStateWithLifecycle()
    val authorizedEmails by viewModel.authorizedEmails.collectAsStateWithLifecycle()
    val profileSyncComplete by viewModel.profileSyncComplete.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val badges by viewModel.badges.collectAsStateWithLifecycle()
    val evaluations by viewModel.evaluations.collectAsStateWithLifecycle()
    val careerEvents by viewModel.careerEvents.collectAsStateWithLifecycle()
    val challenges by viewModel.challenges.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()

    val appPreferences = remember(context) { AppPreferences(context) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Permission result handled gracefully by LocalNotificationHelper */ }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val handleSignOut: () -> Unit = {
        onSignOutRequested()
        signOutUser(credentialManager, scope)
    }

    when (val st = userState) {
        UiState.Loading -> {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    MawuoodLogo(size = 84.dp)
                    CircularProgressIndicator(modifier = Modifier.padding(top = 20.dp))
                    Text("جاري التحقق من صلاحيات الحساب...", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp))
                }
            }
        }
        is UiState.Error -> {
            EmptyStateView(
                icon = Icons.Rounded.Settings,
                title = "تعذّر الاتصال بقاعدة البيانات",
                subtitle = st.message
            )
        }
        is UiState.Success -> {
            val account: UserAccount? = st.data
            if (account == null) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Text("جاري تجهيز ملف المستخدم...", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 12.dp))
                    }
                }
                return
            }
            if (account.parsedStatus != AccountStatus.APPROVED) {
                val fbUser = Firebase.auth.currentUser
                val isBootstrappedEmail = fbUser != null &&
                    fbUser.isEmailVerified &&
                    fbUser.email?.trim()?.lowercase(Locale.ROOT).orEmpty() in BOOTSTRAPPED_ADMIN_EMAILS
                if (isBootstrappedEmail || !profileSyncComplete) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Text(
                                if (isBootstrappedEmail) "جاري تفعيل صلاحية المشرف العام..."
                                else "جاري التحقق من قائمة البريد المرخّص به...",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 12.dp)
                            )
                        }
                    }
                    return
                }
                PendingApprovalScreen(account = account, onSignOut = handleSignOut)
                return
            }

            var currentTab by remember { mutableStateOf(AppTab.HOME) }
            var showQuickSearch by remember { mutableStateOf(false) }
            var focusedScoutId by remember { mutableStateOf<String?>(null) }
            var addScoutTrigger by remember { mutableStateOf(0) }
            var autoUpdateInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
            var showWhatsNew by remember { mutableStateOf(false) }
            var checkedRepoOnce by remember { mutableStateOf("") }
            var seededNotifications by remember { mutableStateOf(false) }
            val liveOrgName = settings?.orgName?.takeIf { it.isNotBlank() } ?: ORG_NAME_AR
            val configuredRepo = settings?.githubRepo?.trim().orEmpty()

            // Request Android 13+ notification permission once when entering the app
            LaunchedEffect(Unit) {
                LocalNotificationHelper.ensureChannel(context)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !LocalNotificationHelper.hasNotificationPermission(context)
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            // One-time "What's New" dialog after every app versionCode update
            LaunchedEffect(Unit) {
                val lastSeen = appPreferences.getLastSeenVersionCode()
                if (lastSeen < BuildConfig.VERSION_CODE) {
                    showWhatsNew = true
                }
            }

            // Real-time local notifications for new Firestore notification docs
            LaunchedEffect(notifications) {
                if (notifications.isEmpty()) return@LaunchedEffect
                val storedEpoch = appPreferences.getLastNotifiedEpochMs()
                val maxEpoch = notifications.mapNotNull { it.createdAt?.toDate()?.time }.maxOrNull() ?: 0L
                if (!seededNotifications && storedEpoch == 0L) {
                    seededNotifications = true
                    if (maxEpoch > 0L) appPreferences.setLastNotifiedEpochMs(maxEpoch)
                    return@LaunchedEffect
                }
                seededNotifications = true
                val fresh = notifications.filter { (it.createdAt?.toDate()?.time ?: 0L) > storedEpoch }
                if (fresh.isNotEmpty()) {
                    fresh.sortedBy { it.createdAt?.toDate()?.time ?: 0L }.takeLast(3).forEach { n ->
                        LocalNotificationHelper.showNotification(
                            context = context,
                            notificationKey = n.id.ifBlank { n.title + (n.createdAt?.seconds ?: 0L) },
                            title = n.title.ifBlank { liveOrgName },
                            body = n.body
                        )
                    }
                    if (maxEpoch > storedEpoch) appPreferences.setLastNotifiedEpochMs(maxEpoch)
                }
            }

            // Daily local automatic backup inside app-private filesDir/auto_backups/
            LaunchedEffect(account.role, scouts.size, sessions.size, activities.size, payments.size) {
                val canBackup = account.parsedRole.canViewAllGroups || account.parsedRole.canManageFund
                val hasData = scouts.isNotEmpty() || sessions.isNotEmpty() || activities.isNotEmpty()
                if (canBackup && hasData) {
                    val today = FormatUtils.todayIso()
                    if (appPreferences.getLastAutoBackupDate() != today) {
                        runCatching {
                            ExportUtils.saveAutoDailyBackup(
                                context = context,
                                scouts = scouts,
                                sessions = sessions,
                                attendanceRecords = records,
                                activities = activities,
                                payments = payments,
                                expenses = expenses,
                                badges = badges,
                                evaluations = evaluations,
                                careerEvents = careerEvents,
                                challenges = challenges,
                                tasks = tasks
                            )
                            appPreferences.setLastAutoBackupDate(today)
                        }
                    }
                }
            }

            LaunchedEffect(configuredRepo, isOnline) {
                if (isOnline && configuredRepo.isNotBlank() && configuredRepo != checkedRepoOnce) {
                    checkedRepoOnce = configuredRepo
                    AppUpdateChecker.checkLatestRelease(configuredRepo, BuildConfig.VERSION_NAME)
                        .onSuccess { info ->
                            if (info != null) autoUpdateInfo = info
                        }
                }
            }

            if (showWhatsNew) {
                AlertDialog(
                    onDismissRequest = {
                        showWhatsNew = false
                        scope.launch { appPreferences.setLastSeenVersionCode(BuildConfig.VERSION_CODE) }
                    },
                    title = { Text("ما الجديد في الإصدار ${BuildConfig.VERSION_NAME}") },
                    text = {
                        Column {
                            Text("أبرز الإضافات في النظام الإداري الكشفي المتكامل:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text("• ربط الأنشطة بالحضور (حاضر، غائب، مجاز/معتذر مع خانة سبب الإجازة) وتقييم (جيد، متوسط، سيء).", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                            Text("• شاشة التطوير الجديدة: الشارات والمهارات، التقييم الشهري، التحديات والإنجازات، والمهام والخطط.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                            Text("• إصدار وصولات قبض وكشف حساب PDF لكل كشاف وتقارير PDF للأنشطة والصندوق.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                            Text("• تفعيل الاشتراكات الأسبوعية وخاصية الحذف/الإلغاء الموثق بسجل التدقيق.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                            Text("• إشعارات فورية على الهاتف ونسخ احتياطي يومي تلقائي بصيغة v2 دون فقدان أي بيانات.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            showWhatsNew = false
                            scope.launch { appPreferences.setLastSeenVersionCode(BuildConfig.VERSION_CODE) }
                        }) {
                            Text("حسناً، فهمت")
                        }
                    }
                )
            }

            autoUpdateInfo?.let { info ->
                AlertDialog(
                    onDismissRequest = { autoUpdateInfo = null },
                    title = { Text("يتوفر تحديث جديد (${info.latestVersion})") },
                    text = {
                        Column {
                            Text("الإصدار الحالي: ${info.currentVersion}  ←  الجديد: ${info.latestVersion}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(info.releaseNotes, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            if (!AppUpdateChecker.openUpdateUrl(context, info.releaseUrl)) {
                                viewModel.emitMessage("تعذّر فتح رابط التحديث.")
                            }
                            autoUpdateInfo = null
                        }) {
                            Text("فتح وتحميل الإصدار")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { autoUpdateInfo = null }) {
                            Text("لاحقاً")
                        }
                    }
                )
            }

            val visibleTabs = remember(account.role) {
                AppTab.entries.filter { !it.requiresFundRole || account.parsedRole.canManageFund }
            }
            // Keep bottom bar compact (max 5 primary items) on phone width while all modules stay reachable from Home quick actions & Rail
            val bottomNavTabs = remember(visibleTabs) {
                if (visibleTabs.size <= 5) visibleTabs
                else listOf(AppTab.HOME, AppTab.SCOUTS, AppTab.ATTENDANCE, AppTab.FUND, AppTab.ADMIN)
            }
            val activeGroupId = viewModel.activeGroupIdFor(account)
            val activeGroup = remember(groups, activeGroupId) {
                groups.firstOrNull { it.groupId == activeGroupId || it.id == activeGroupId }
            }

            if (currentTab != AppTab.HOME) {
                BackHandler { currentTab = AppTab.HOME }
            }

            if (showQuickSearch) {
                QuickScoutSearchDialog(
                    scouts = scouts,
                    onSelectScout = { selected ->
                        showQuickSearch = false
                        focusedScoutId = selected.id
                        currentTab = AppTab.SCOUTS
                    },
                    onDismiss = { showQuickSearch = false }
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    // Under Arabic RTL, the first child of Row renders cleanly on the RIGHT side
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            header = {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)
                                ) {
                                    MawuoodLogo(size = 42.dp, elevated = false)
                                    Spacer(Modifier.height(8.dp))
                                    HorizontalDivider(
                                        modifier = Modifier.width(48.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant
                                    )
                                }
                            }
                        ) {
                            visibleTabs.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.title
                                        )
                                    },
                                    label = { Text(tab.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }

                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                ),
                                navigationIcon = {
                                    if (currentTab != AppTab.HOME) {
                                        IconButton(
                                            onClick = { currentTab = AppTab.HOME },
                                            modifier = Modifier.testTag("topbar_back_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = "رجوع إلى الرئيسية",
                                                tint = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                },
                                title = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        MawuoodLogo(size = 32.dp, elevated = false)
                                        Text(
                                            text = if (currentTab == AppTab.HOME) liveOrgName else currentTab.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(start = 10.dp)
                                        )
                                    }
                                },
                                actions = {
                                    IconButton(
                                        onClick = { showQuickSearch = true },
                                        modifier = Modifier.testTag("topbar_quick_search_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = "بحث سريع عن فرد",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            )
                        },
                        bottomBar = {
                            if (!useRail) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 2.dp
                                ) {
                                    bottomNavTabs.forEach { tab ->
                                        val selected = currentTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                            ),
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.title,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    tab.title,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { innerPadding ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            SyncStatusBanner(isOnline = isOnline)
                            AnimatedContent(
                                targetState = currentTab,
                                transitionSpec = {
                                    (fadeIn(animationSpec = tween(180)) +
                                        slideInVertically(animationSpec = tween(180)) { it / 28 })
                                        .togetherWith(fadeOut(animationSpec = tween(120)))
                                },
                                label = "tab_transition",
                                modifier = Modifier.weight(1f)
                            ) { tab ->
                                when (tab) {
                                    AppTab.HOME -> DashboardScreen(
                                        user = account,
                                        selectedGroupId = selectedGroupId,
                                        isOnline = isOnline,
                                        groups = groups,
                                        scouts = scouts,
                                        sessions = sessions,
                                        activities = activities,
                                        payments = payments,
                                        expenses = expenses,
                                        pendingUsersCount = users.count { it.parsedStatus == AccountStatus.PENDING },
                                        onSelectGroup = viewModel::selectGroup,
                                        onUpdateGroupDetails = viewModel::updateGroupDetails,
                                        onNavigateToScouts = { currentTab = AppTab.SCOUTS },
                                        onNavigateToAttendance = { currentTab = AppTab.ATTENDANCE },
                                        onNavigateToFund = { currentTab = AppTab.FUND },
                                        onNavigateToActivities = { currentTab = AppTab.ACTIVITIES },
                                        onNavigateToReports = { currentTab = AppTab.REPORTS },
                                        onNavigateToGrowth = { currentTab = AppTab.GROWTH },
                                        onNavigateToAdmin = { currentTab = AppTab.ADMIN },
                                        onOpenQuickSearch = { showQuickSearch = true },
                                        onQuickAddScout = {
                                            addScoutTrigger += 1
                                            currentTab = AppTab.SCOUTS
                                        }
                                    )
                                    AppTab.SCOUTS -> ScoutsScreen(
                                        user = account,
                                        activeGroupId = activeGroupId,
                                        scouts = scouts,
                                        attendanceRecords = records,
                                        payments = payments,
                                        activities = activities,
                                        badges = badges,
                                        evaluations = evaluations,
                                        careerEvents = careerEvents,
                                        onAddScout = viewModel::addScout,
                                        onUpdateScout = viewModel::updateScout,
                                        onDeleteScout = viewModel::deleteScout,
                                        onAddCareerEvent = viewModel::addCareerEvent,
                                        onDeleteCareerEvent = viewModel::deleteCareerEvent,
                                        onMessage = viewModel::emitMessage,
                                        focusedScoutId = focusedScoutId,
                                        onClearFocusedScout = { focusedScoutId = null },
                                        openAddDialogTrigger = addScoutTrigger,
                                        onConsumeAddDialogTrigger = { addScoutTrigger = 0 }
                                    )
                                    AppTab.ATTENDANCE -> AttendanceScreen(
                                        activeGroupId = activeGroupId,
                                        canDelete = account.parsedRole.canManageScouts,
                                        scouts = scouts,
                                        activities = activities,
                                        sessions = sessions,
                                        records = records,
                                        onSaveSession = { gid, title, date, time, loc, notes, entries, existingSessionId, sessionType, activityId, excuseReasons, ratings ->
                                            viewModel.saveAttendance(
                                                groupId = gid,
                                                title = title,
                                                sessionDate = date,
                                                sessionTime = time,
                                                location = loc,
                                                notes = notes,
                                                records = entries,
                                                existingSessionId = existingSessionId,
                                                sessionType = sessionType,
                                                activityId = activityId,
                                                excuseReasons = excuseReasons,
                                                ratings = ratings
                                            )
                                        },
                                        onDeleteSession = viewModel::deleteAttendanceSession
                                    )
                                    AppTab.FUND -> FundScreen(
                                        user = account,
                                        activeGroupId = activeGroupId,
                                        activeGroup = activeGroup,
                                        settings = settings,
                                        scouts = scouts,
                                        payments = payments,
                                        expenses = expenses,
                                        onRecordPayment = viewModel::recordPayment,
                                        onRecordExpense = viewModel::recordExpense,
                                        onVoidPayment = viewModel::voidPayment,
                                        onVoidExpense = viewModel::voidExpense,
                                        onHardDeleteVoidedPayment = viewModel::hardDeleteVoidedPayment,
                                        onHardDeleteVoidedExpense = viewModel::hardDeleteVoidedExpense,
                                        onMessage = viewModel::emitMessage
                                    )
                                    AppTab.ACTIVITIES -> ActivitiesScreen(
                                        user = account,
                                        activeGroupId = activeGroupId,
                                        activeGroup = activeGroup,
                                        scouts = scouts,
                                        activities = activities,
                                        attendanceRecords = records,
                                        onSaveActivityWithAttendance = viewModel::saveActivityWithAttendance,
                                        onDeleteActivity = viewModel::deleteActivity,
                                        onMessage = viewModel::emitMessage
                                    )
                                    AppTab.GROWTH -> GrowthScreen(
                                        user = account,
                                        activeGroupId = activeGroupId,
                                        scouts = scouts,
                                        activities = activities,
                                        badges = badges,
                                        evaluations = evaluations,
                                        challenges = challenges,
                                        tasks = tasks,
                                        onSaveBadge = viewModel::saveBadge,
                                        onDeleteBadge = viewModel::deleteBadge,
                                        onSaveEvaluation = viewModel::saveEvaluation,
                                        onDeleteEvaluation = viewModel::deleteEvaluation,
                                        onSaveChallenge = viewModel::saveChallenge,
                                        onToggleChallengeScout = viewModel::toggleChallengeScout,
                                        onDeleteChallenge = viewModel::deleteChallenge,
                                        onSaveTask = viewModel::saveTask,
                                        onDeleteTask = viewModel::deleteTask
                                    )
                                    AppTab.REPORTS -> ReportsScreen(
                                        user = account,
                                        activeGroupId = activeGroupId,
                                        activeGroup = activeGroup,
                                        scouts = scouts,
                                        sessions = sessions,
                                        attendanceRecords = records,
                                        activities = activities,
                                        payments = payments,
                                        expenses = expenses,
                                        savedReports = savedReports,
                                        onSaveReport = viewModel::saveReport,
                                        onMessage = viewModel::emitMessage
                                    )
                                    AppTab.ADMIN -> AdminScreen(
                                        user = account,
                                        activeGroupId = activeGroupId,
                                        groups = groups,
                                        isDarkMode = isDarkMode,
                                        settings = settings,
                                        users = users,
                                        authorizedEmails = authorizedEmails,
                                        notifications = notifications,
                                        auditLogs = auditLogs,
                                        scouts = scouts,
                                        sessions = sessions,
                                        attendanceRecords = records,
                                        activities = activities,
                                        payments = payments,
                                        expenses = expenses,
                                        badges = badges,
                                        evaluations = evaluations,
                                        careerEvents = careerEvents,
                                        challenges = challenges,
                                        tasks = tasks,
                                        onToggleDarkMode = onToggleDarkMode,
                                        onUpdateDisplayName = viewModel::updateOwnDisplayName,
                                        onApproveUser = viewModel::approveOrUpdateUser,
                                        onDeleteUser = viewModel::deleteUserAccount,
                                        onSaveAuthorizedEmail = viewModel::saveAuthorizedEmail,
                                        onDeleteAuthorizedEmail = viewModel::deleteAuthorizedEmail,
                                        onUpdateSettings = viewModel::updateSettings,
                                        onSaveDriveConfig = { folders, ownerEmail ->
                                            viewModel.saveDriveFolderConfig(folders, ownerEmail)
                                        },
                                        onRestoreBackup = viewModel::restoreBackupJson,
                                        onResetGroupActivities = viewModel::resetGroupActivities,
                                        onResetGroupFund = viewModel::resetGroupFund,
                                        onSignOut = handleSignOut,
                                        onMessage = viewModel::emitMessage
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
