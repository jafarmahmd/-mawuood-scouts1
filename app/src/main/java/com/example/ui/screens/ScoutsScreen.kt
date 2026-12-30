package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.ActivityEvaluation
import com.example.data.model.AttendanceRecord
import com.example.data.model.CareerEvent
import com.example.data.model.FundPayment
import com.example.data.model.PRESEEDED_GROUPS
import com.example.data.model.SafeUrlUtils
import com.example.data.model.Scout
import com.example.data.model.ScoutActivity
import com.example.data.model.ScoutBadge
import com.example.data.model.ScoutEvaluation
import com.example.data.model.ScoutExperience
import com.example.data.model.ScoutLevel
import com.example.data.model.ScoutResponsibility
import com.example.data.model.UserAccount
import com.example.data.util.ExportUtils
import com.example.data.util.FormatUtils
import com.example.data.util.PdfExportUtils
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusPill
import com.example.ui.components.UnifiedDialogHeader
import com.example.ui.theme.ScoutGold
import com.example.ui.theme.ScoutGreenPrimary
import com.example.ui.theme.StatusAbsent
import com.example.ui.theme.StatusExcused
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPresent

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScoutsScreen(
    user: UserAccount,
    activeGroupId: String,
    scouts: List<Scout>,
    attendanceRecords: List<AttendanceRecord>,
    payments: List<FundPayment>,
    activities: List<ScoutActivity>,
    badges: List<ScoutBadge>,
    evaluations: List<ScoutEvaluation>,
    careerEvents: List<CareerEvent>,
    onAddScout: (Scout) -> Unit,
    onUpdateScout: (existing: Scout, updated: Scout) -> Unit,
    onDeleteScout: (Scout) -> Unit,
    onAddCareerEvent: (CareerEvent) -> Unit,
    onDeleteCareerEvent: (CareerEvent) -> Unit,
    onMessage: (String) -> Unit,
    focusedScoutId: String? = null,
    onClearFocusedScout: () -> Unit = {},
    openAddDialogTrigger: Int = 0,
    onConsumeAddDialogTrigger: () -> Unit = {}
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("active") } // "active", "archived", "all"
    var groupFilterId by remember { mutableStateOf<String?>(null) }
    var sortAsc by remember { mutableStateOf(true) }
    var experienceFilter by remember { mutableStateOf<ScoutExperience?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var editingScout by remember { mutableStateOf<Scout?>(null) }
    var viewingScout by remember { mutableStateOf<Scout?>(null) }
    var transferringScout by remember { mutableStateOf<Scout?>(null) }
    var deletingScout by remember { mutableStateOf<Scout?>(null) }
    var addingCareerForScout by remember { mutableStateOf<Scout?>(null) }

    LaunchedEffect(focusedScoutId, scouts) {
        if (!focusedScoutId.isNullOrBlank()) {
            val match = scouts.firstOrNull { it.id == focusedScoutId }
            if (match != null) {
                if (match.archived && statusFilter == "active") statusFilter = "all"
                viewingScout = match
                onClearFocusedScout()
            }
        }
    }

    LaunchedEffect(openAddDialogTrigger) {
        if (openAddDialogTrigger > 0 && user.parsedRole.canManageScouts) {
            editingScout = null
            showEditor = true
            onConsumeAddDialogTrigger()
        }
    }

    val openSafeLocation: (String) -> Unit = { rawUrl ->
        val safeUrl = SafeUrlUtils.normalizeLocationUrl(rawUrl)
        if (safeUrl.isEmpty()) {
            onMessage("المدخل ليس رابط خريطة صالحاً.")
        } else {
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }.onFailure {
                onMessage("تعذّر فتح رابط الموقع على هذا الجهاز.")
            }
        }
    }

    val filtered = remember(scouts, searchQuery, statusFilter, groupFilterId, experienceFilter, sortAsc) {
        val matches = scouts.filter { s ->
            val matchesStatus = when (statusFilter) {
                "active" -> !s.archived
                "archived" -> s.archived
                else -> true
            }
            val matchesGroup = groupFilterId.isNullOrBlank() || s.groupId == groupFilterId
            val matchesExp = experienceFilter == null || s.parsedExperience == experienceFilter
            val matchesQuery = searchQuery.isBlank() ||
                s.fullName.contains(searchQuery, ignoreCase = true) ||
                s.scoutCode.contains(searchQuery, ignoreCase = true) ||
                s.phone.contains(searchQuery, ignoreCase = true) ||
                s.groupName.contains(searchQuery, ignoreCase = true) ||
                s.specialty.contains(searchQuery, ignoreCase = true) ||
                s.schoolName.contains(searchQuery, ignoreCase = true) ||
                s.schoolGrade.contains(searchQuery, ignoreCase = true) ||
                s.schoolSection.contains(searchQuery, ignoreCase = true) ||
                s.schoolLocation.contains(searchQuery, ignoreCase = true) ||
                s.homeLocation.contains(searchQuery, ignoreCase = true) ||
                s.parsedResponsibility.arabicLabel.contains(searchQuery, ignoreCase = true) ||
                s.parsedExperience.arabicLabel.contains(searchQuery, ignoreCase = true)
            matchesStatus && matchesGroup && matchesExp && matchesQuery
        }
        if (sortAsc) {
            matches.sortedBy { it.fullName.trim().lowercase() }
        } else {
            matches.sortedByDescending { it.fullName.trim().lowercase() }
        }
    }

    Scaffold(
        floatingActionButton = {
            if (user.parsedRole.canManageScouts) {
                FloatingActionButton(
                    onClick = {
                        editingScout = null
                        showEditor = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_scout_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "إضافة كشاف جديد")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("ابحث بالاسم أو الرمز أو المدرسة أو الهاتف...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "بحث") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "مسح")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scout_search_input")
            )
            Spacer(Modifier.height(10.dp))
            // Status Filter + Alphabetical Sort Row
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = statusFilter == "active",
                        onClick = { statusFilter = "active" },
                        label = { Text("النشطون (${scouts.count { !it.archived }})") },
                        modifier = Modifier.testTag("filter_status_active")
                    )
                }
                item {
                    FilterChip(
                        selected = statusFilter == "archived",
                        onClick = { statusFilter = "archived" },
                        label = { Text("الأرشيف (${scouts.count { it.archived }})") },
                        modifier = Modifier.testTag("filter_status_archived")
                    )
                }
                item {
                    FilterChip(
                        selected = statusFilter == "all",
                        onClick = { statusFilter = "all" },
                        label = { Text("الكل (${scouts.size})") },
                        modifier = Modifier.testTag("filter_status_all")
                    )
                }
                item {
                    FilterChip(
                        selected = true,
                        onClick = { sortAsc = !sortAsc },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.SortByAlpha,
                                contentDescription = "الترتيب الأبجدي",
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(if (sortAsc) "أ ← ي" else "ي ← أ") },
                        modifier = Modifier.testTag("toggle_scout_sort_button")
                    )
                }
                item {
                    FilterChip(
                        selected = experienceFilter == ScoutExperience.NEW,
                        onClick = { experienceFilter = if (experienceFilter == ScoutExperience.NEW) null else ScoutExperience.NEW },
                        label = { Text("جديد") },
                        modifier = Modifier.testTag("filter_experience_new")
                    )
                }
                item {
                    FilterChip(
                        selected = experienceFilter == ScoutExperience.EXPERIENCED,
                        onClick = { experienceFilter = if (experienceFilter == ScoutExperience.EXPERIENCED) null else ScoutExperience.EXPERIENCED },
                        label = { Text("متمرس") },
                        modifier = Modifier.testTag("filter_experience_experienced")
                    )
                }
            }
            if (user.parsedRole.canViewAllGroups) {
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = groupFilterId.isNullOrBlank(),
                            onClick = { groupFilterId = null },
                            leadingIcon = { Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("كل الفرق") },
                            modifier = Modifier.testTag("scouts_filter_all_groups")
                        )
                    }
                    items(PRESEEDED_GROUPS) { g ->
                        FilterChip(
                            selected = groupFilterId == g.id,
                            onClick = { groupFilterId = if (groupFilterId == g.id) null else g.id },
                            label = { Text(g.shortName) },
                            modifier = Modifier.testTag("scouts_filter_group_${g.id}")
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.People,
                    title = if (statusFilter == "archived") "لا يوجد كشافون في الأرشيف" else "لا يوجد كشافون مطابقون",
                    subtitle = if (user.parsedRole.canManageScouts) "اضغط على زر (+) لإضافة كشاف جديد إلى الفرقة." else "ستظهر قائمة أفراد فرقتك هنا فور إضافتها من القائد."
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(filtered, key = { it.id }) { scout ->
                        val age = FormatUtils.calculateAge(scout.birthDate)
                        val myAtt = attendanceRecords.filter { it.scoutId == scout.id }
                        val rate = if (myAtt.isNotEmpty()) {
                            (myAtt.count { it.status == "present" } * 100) / myAtt.size
                        } else null

                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewingScout = scout }
                                .testTag("scout_item_card_${scout.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(14.dp)
                            ) {
                                ScoutAvatar(photoUrl = scout.photoUrl, name = scout.fullName, size = 50.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = scout.fullName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        StatusPill(
                                            text = if (scout.archived) "مؤرشف" else "نشط",
                                            color = if (scout.archived) StatusExcused else StatusPresent
                                        )
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Groups,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = PRESEEDED_GROUPS.firstOrNull { it.id == scout.groupId }?.shortName
                                                ?: scout.groupName.ifBlank { "الفرقة" },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "•  ${scout.scoutCode}  •  $age سنة",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.height(5.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        StatusPill(
                                            text = scout.parsedExperience.arabicLabel,
                                            color = if (scout.parsedExperience == ScoutExperience.EXPERIENCED) ScoutGreenPrimary else ScoutGold
                                        )
                                        if (scout.parsedResponsibility != ScoutResponsibility.NONE) {
                                            StatusPill(
                                                text = scout.parsedResponsibility.arabicLabel,
                                                color = StatusPending
                                            )
                                        }
                                        if (rate != null) {
                                            StatusPill(text = "حضور $rate%", color = ScoutGreenPrimary)
                                        }
                                    }
                                }
                                if (user.parsedRole.canManageScouts) {
                                    IconButton(
                                        onClick = {
                                            editingScout = scout
                                            showEditor = true
                                        }
                                    ) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = "تعديل الكشاف",
                                            tint = MaterialTheme.colorScheme.primary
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

    if (showEditor) {
        ScoutEditorDialog(
            initial = editingScout,
            defaultGroupId = activeGroupId,
            allowGroupSelection = user.parsedRole.canViewAllGroups,
            onDismiss = { showEditor = false },
            onSave = { scout ->
                val existing = editingScout
                if (existing == null) onAddScout(scout)
                else onUpdateScout(existing, scout)
                showEditor = false
            },
            onOpenLocation = openSafeLocation
        )
    }

    viewingScout?.let { scout ->
        val sAtt = attendanceRecords.filter { it.scoutId == scout.id }
        val sPay = payments.filter { it.scoutId == scout.id }
        val sAct = activities.filter { scout.id in it.participantIds }
        val sBadges = badges.filter { it.scoutId == scout.id }
        val sEvals = evaluations.filter { it.scoutId == scout.id }
        val sCareer = careerEvents.filter { it.scoutId == scout.id }
        ScoutProfileDialog(
            scout = scout,
            user = user,
            attendance = sAtt,
            payments = sPay,
            activities = sAct,
            badges = sBadges,
            evaluations = sEvals,
            careerEvents = sCareer,
            onDismiss = { viewingScout = null },
            onEdit = {
                viewingScout = null
                editingScout = scout
                showEditor = true
            },
            onToggleArchive = {
                val targetStatus = if (scout.archived) "active" else "archived"
                onUpdateScout(scout, scout.copy(status = targetStatus))
                viewingScout = null
            },
            onTransfer = {
                viewingScout = null
                transferringScout = scout
            },
            onDelete = {
                viewingScout = null
                deletingScout = scout
            },
            onAddCareerEvent = {
                addingCareerForScout = scout
            },
            onDeleteCareerEvent = onDeleteCareerEvent,
            onExportPdf = {
                try {
                    val file = PdfExportUtils.exportScoutStatementPdf(
                        context = context,
                        scout = scout,
                        payments = sPay,
                        attendanceRecords = sAtt,
                        badges = sBadges,
                        evaluations = sEvals,
                        careerEvents = sCareer
                    )
                    ExportUtils.shareFile(context, file, "application/pdf", "مشاركة كشف حساب الكشاف PDF")
                } catch (e: Exception) {
                    onMessage("تعذّر تصدير كشف الحساب: ${e.localizedMessage}")
                }
            },
            onOpenLocation = openSafeLocation
        )
    }

    addingCareerForScout?.let { scout ->
        AddCareerEventDialog(
            scout = scout,
            onDismiss = { addingCareerForScout = null },
            onSave = { ev ->
                onAddCareerEvent(ev)
                addingCareerForScout = null
            }
        )
    }

    deletingScout?.let { scout ->
        AlertDialog(
            onDismissRequest = { deletingScout = null },
            title = { Text("حذف الكشاف") },
            text = {
                Text(
                    "هل أنت متأكد من حذف الكشاف «${scout.fullName}»؟ سيتم توثيق العملية في سجل التدقيق. يُفضَّل استخدام الأرشفة للحفاظ على تاريخه.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteScout(scout)
                        deletingScout = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusAbsent),
                    modifier = Modifier.testTag("confirm_delete_scout_button")
                ) {
                    Text("حذف نهائي")
                }
            },
            dismissButton = { TextButton(onClick = { deletingScout = null }) { Text("إلغاء") } }
        )
    }

    transferringScout?.let { scout ->
        TransferScoutDialog(
            scout = scout,
            onDismiss = { transferringScout = null },
            onConfirm = { newGroupId ->
                onUpdateScout(scout, scout.copy(groupId = newGroupId))
                transferringScout = null
            }
        )
    }
}

@Composable
private fun ScoutAvatar(photoUrl: String, name: String, size: androidx.compose.ui.unit.Dp) {
    if (photoUrl.isNotBlank()) {
        AsyncImage(
            model = photoUrl,
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
        ) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = name,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(size * 0.55f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScoutEditorDialog(
    initial: Scout?,
    defaultGroupId: String,
    allowGroupSelection: Boolean,
    onDismiss: () -> Unit,
    onSave: (Scout) -> Unit,
    onOpenLocation: (String) -> Unit
) {
    var fullName by remember { mutableStateOf(initial?.fullName ?: "") }
    var birthDate by remember { mutableStateOf(initial?.birthDate ?: "2012-01-01") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var guardianName by remember { mutableStateOf(initial?.guardianName ?: "") }
    var guardianPhone by remember { mutableStateOf(initial?.guardianPhone ?: "") }
    var joinDate by remember { mutableStateOf(initial?.joinDate ?: FormatUtils.todayIso()) }
    var groupId by remember { mutableStateOf(initial?.groupId ?: defaultGroupId) }
    val scoutLevel = ScoutLevel.SCOUT
    var specialty by remember { mutableStateOf(initial?.specialty ?: "") }
    var schoolName by remember { mutableStateOf(initial?.schoolName ?: "") }
    var schoolGrade by remember { mutableStateOf(initial?.schoolGrade ?: "") }
    var schoolSection by remember { mutableStateOf(initial?.schoolSection ?: "") }
    var schoolLocation by remember { mutableStateOf(initial?.schoolLocation ?: "") }
    var homeLocation by remember { mutableStateOf(initial?.homeLocation ?: "") }
    var responsibility by remember { mutableStateOf(initial?.parsedResponsibility ?: ScoutResponsibility.NONE) }
    var experience by remember { mutableStateOf(initial?.parsedExperience ?: ScoutExperience.NEW) }
    var responsibilityExpanded by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var photoUrl by remember { mutableStateOf(initial?.photoUrl ?: "") }
    var groupExpanded by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) photoUrl = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            UnifiedDialogHeader(
                title = if (initial == null) "إضافة كشاف جديد" else "تعديل بيانات الكشاف",
                subtitle = if (initial == null) "املأ الحقول الأساسية والاختيارية" else initial.scoutCode,
                onDismiss = onDismiss,
                closeTestTag = "scout_editor_close_button"
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ScoutAvatar(photoUrl = photoUrl, name = fullName, size = 56.dp)
                    OutlinedButton(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                    ) {
                        Icon(Icons.Rounded.AddAPhoto, contentDescription = "اختيار صورة", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("صورة شخصية")
                    }
                }
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("الاسم الكامل *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = birthDate,
                    onValueChange = { birthDate = it },
                    label = { Text("تاريخ الميلاد (YYYY-MM-DD) *") },
                    supportingText = { Text("العمر المحسوب تلقائياً: ${FormatUtils.calculateAge(birthDate)} سنة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("رقم الهاتف") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = guardianName,
                    onValueChange = { guardianName = it },
                    label = { Text("اسم ولي الأمر") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = guardianPhone,
                    onValueChange = { guardianPhone = it },
                    label = { Text("هاتف ولي الأمر") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = joinDate,
                    onValueChange = { joinDate = it },
                    label = { Text("تاريخ الانضمام (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (allowGroupSelection) {
                    ExposedDropdownMenuBox(
                        expanded = groupExpanded,
                        onExpandedChange = { groupExpanded = !groupExpanded }
                    ) {
                        OutlinedTextField(
                            value = PRESEEDED_GROUPS.firstOrNull { it.id == groupId }?.name ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("الفرقة") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = groupExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = groupExpanded, onDismissRequest = { groupExpanded = false }) {
                            PRESEEDED_GROUPS.forEach { g ->
                                DropdownMenuItem(
                                    text = { Text(g.name) },
                                    onClick = { groupId = g.id; groupExpanded = false }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = scoutLevel.arabicLabel,
                    onValueChange = {},
                    readOnly = true,
                    enabled = false,
                    label = { Text("المستوى الكشفي") },
                    modifier = Modifier.fillMaxWidth()
                )
                ExposedDropdownMenuBox(
                    expanded = responsibilityExpanded,
                    onExpandedChange = { responsibilityExpanded = !responsibilityExpanded }
                ) {
                    OutlinedTextField(
                        value = responsibility.arabicLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("المسؤولية داخل الفرقة") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = responsibilityExpanded) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                            .testTag("scout_responsibility_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = responsibilityExpanded,
                        onDismissRequest = { responsibilityExpanded = false }
                    ) {
                        ScoutResponsibility.entries.forEach { role ->
                            DropdownMenuItem(
                                text = { Text(role.arabicLabel) },
                                onClick = {
                                    responsibility = role
                                    responsibilityExpanded = false
                                }
                            )
                        }
                    }
                }
                Text("حالة الفرد:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ScoutExperience.entries.forEach { exp ->
                        FilterChip(
                            selected = experience == exp,
                            onClick = { experience = exp },
                            label = { Text(exp.arabicLabel) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("scout_experience_${exp.raw}")
                        )
                    }
                }
                OutlinedTextField(
                    value = specialty,
                    onValueChange = { specialty = it },
                    label = { Text("النشاط أو التخصص الكشفي") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.School,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "البيانات الدراسية والموقع (اختياري)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                OutlinedTextField(
                    value = schoolName,
                    onValueChange = { schoolName = it },
                    label = { Text("اسم المدرسة (اختياري)") },
                    leadingIcon = { Icon(Icons.Rounded.School, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scout_school_name_input")
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = schoolGrade,
                        onValueChange = { schoolGrade = it },
                        label = { Text("الصف") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("scout_school_grade_input")
                    )
                    OutlinedTextField(
                        value = schoolSection,
                        onValueChange = { schoolSection = it },
                        label = { Text("الشعبة") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("scout_school_section_input")
                    )
                }
                OutlinedTextField(
                    value = schoolLocation,
                    onValueChange = { schoolLocation = it },
                    label = { Text("موقع المدرسة (رابط خريطة أو عنوان)") },
                    leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    supportingText = { Text("يمكنك لصق رابط خرائط Google أو كتابة العنوان يدوياً") },
                    minLines = 1,
                    maxLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scout_school_location_input")
                )
                if (SafeUrlUtils.isSafeLocationUrl(schoolLocation)) {
                    OutlinedButton(
                        onClick = { onOpenLocation(schoolLocation) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("editor_open_school_location_button")
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("فتح الموقع (المدرسة)")
                    }
                }
                OutlinedTextField(
                    value = homeLocation,
                    onValueChange = { homeLocation = it },
                    label = { Text("موقع السكن (رابط خريطة أو عنوان)") },
                    leadingIcon = { Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    supportingText = { Text("يمكنك لصق رابط خرائط Google أو كتابة العنوان يدوياً") },
                    minLines = 1,
                    maxLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scout_home_location_input")
                )
                if (SafeUrlUtils.isSafeLocationUrl(homeLocation)) {
                    OutlinedButton(
                        onClick = { onOpenLocation(homeLocation) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("editor_open_home_location_button")
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("فتح الموقع (السكن)")
                    }
                }
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات إدارية") },
                    minLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!validationError.isNullOrBlank()) {
                    Text(validationError ?: "", color = StatusAbsent, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                shape = RoundedCornerShape(12.dp),
                onClick = {
                    if (fullName.trim().length < 2) {
                        validationError = "يرجى إدخال الاسم الكامل بشكل صحيح."
                        return@Button
                    }
                    if (birthDate.trim().length < 8) {
                        validationError = "يرجى إدخال تاريخ الميلاد بصيغة YYYY-MM-DD."
                        return@Button
                    }
                    onSave(
                        (initial ?: Scout()).copy(
                            fullName = fullName.trim(),
                            birthDate = birthDate.trim(),
                            phone = phone.trim(),
                            guardianName = guardianName.trim(),
                            guardianPhone = guardianPhone.trim(),
                            joinDate = joinDate.trim().ifBlank { FormatUtils.todayIso() },
                            groupId = groupId,
                            scoutLevel = scoutLevel.name,
                            responsibility = responsibility.raw,
                            experienceLevel = experience.raw,
                            specialty = specialty.trim(),
                            schoolName = schoolName.trim(),
                            schoolGrade = schoolGrade.trim(),
                            schoolSection = schoolSection.trim(),
                            schoolLocation = schoolLocation.trim(),
                            homeLocation = homeLocation.trim(),
                            notes = notes.trim(),
                            photoUrl = photoUrl
                        )
                    )
                },
                modifier = Modifier.testTag("save_scout_button")
            ) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScoutProfileDialog(
    scout: Scout,
    user: UserAccount,
    attendance: List<AttendanceRecord>,
    payments: List<FundPayment>,
    activities: List<ScoutActivity>,
    badges: List<ScoutBadge>,
    evaluations: List<ScoutEvaluation>,
    careerEvents: List<CareerEvent>,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onToggleArchive: () -> Unit,
    onTransfer: () -> Unit,
    onDelete: () -> Unit,
    onAddCareerEvent: () -> Unit,
    onDeleteCareerEvent: (CareerEvent) -> Unit,
    onExportPdf: () -> Unit,
    onOpenLocation: (String) -> Unit
) {
    val age = FormatUtils.calculateAge(scout.birthDate)
    val meetingAtt = attendance.filter { it.activityId.isBlank() }
    val activityAtt = attendance.filter { it.activityId.isNotBlank() }
    val meetingRate = if (meetingAtt.isNotEmpty()) (meetingAtt.count { it.status == "present" } * 100) / meetingAtt.size else 0
    val activityRate = if (activityAtt.isNotEmpty()) (activityAtt.count { it.status == "present" } * 100) / activityAtt.size else 0
    val overallRate = if (attendance.isNotEmpty()) (attendance.count { it.status == "present" } * 100) / attendance.size else 0

    val evalRatings = attendance.map { it.parsedRating }.filter { it != ActivityEvaluation.NONE } +
        evaluations.map { it.parsedRating }.filter { it != ActivityEvaluation.NONE }
    val goodCount = evalRatings.count { it == ActivityEvaluation.GOOD }
    val avgCount = evalRatings.count { it == ActivityEvaluation.AVERAGE }
    val poorCount = evalRatings.count { it == ActivityEvaluation.POOR }

    val activePayments = payments.filter { !it.voided }
    val hasSchoolOrLocation = scout.schoolName.isNotBlank() ||
        scout.schoolGrade.isNotBlank() ||
        scout.schoolSection.isNotBlank() ||
        scout.schoolLocation.isNotBlank() ||
        scout.homeLocation.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            UnifiedDialogHeader(
                title = scout.fullName,
                subtitle = "${scout.scoutCode} • ${scout.groupName}",
                onDismiss = onDismiss,
                leading = {
                    ScoutAvatar(photoUrl = scout.photoUrl, name = scout.fullName, size = 44.dp)
                },
                closeTestTag = "scout_profile_close_button"
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text("العمر: $age سنة   |   الميلاد: ${scout.birthDate}", style = MaterialTheme.typography.bodyMedium)
                Text("تاريخ الانضمام: ${scout.joinDate}   |   حالة الفرد: ${scout.parsedExperience.arabicLabel}", style = MaterialTheme.typography.bodyMedium)
                if (scout.parsedResponsibility != ScoutResponsibility.NONE) {
                    Text("المسؤولية: ${scout.parsedResponsibility.arabicLabel}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                if (scout.phone.isNotBlank()) Text("الهاتف: ${scout.phone}", style = MaterialTheme.typography.bodyMedium)
                if (scout.guardianName.isNotBlank()) Text("ولي الأمر: ${scout.guardianName} (${scout.guardianPhone})", style = MaterialTheme.typography.bodyMedium)
                if (scout.specialty.isNotBlank()) Text("التخصص: ${scout.specialty}", style = MaterialTheme.typography.bodyMedium)
                if (scout.notes.isNotBlank()) Text("ملاحظات: ${scout.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text("البيانات الدراسية والموقع", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        if (!hasSchoolOrLocation) {
                            Text(
                                text = "لا توجد بيانات دراسية أو مواقع مسجلة بعد.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            if (scout.schoolName.isNotBlank()) {
                                Text("اسم المدرسة: ${scout.schoolName}", style = MaterialTheme.typography.bodyMedium)
                            }
                            if (scout.schoolGrade.isNotBlank() || scout.schoolSection.isNotBlank()) {
                                val gradeLine = listOfNotNull(
                                    scout.schoolGrade.takeIf { it.isNotBlank() }?.let { "الصف: $it" },
                                    scout.schoolSection.takeIf { it.isNotBlank() }?.let { "الشعبة: $it" }
                                ).joinToString("   |   ")
                                Text(gradeLine, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (scout.schoolLocation.isNotBlank()) {
                                LocationDetailRow(
                                    label = "موقع المدرسة",
                                    value = scout.schoolLocation,
                                    icon = Icons.Rounded.LocationOn,
                                    buttonTestTag = "profile_open_school_location_button",
                                    onOpenLocation = onOpenLocation
                                )
                            }
                            if (scout.homeLocation.isNotBlank()) {
                                LocationDetailRow(
                                    label = "موقع السكن",
                                    value = scout.homeLocation,
                                    icon = Icons.Rounded.Home,
                                    buttonTestTag = "profile_open_home_location_button",
                                    onOpenLocation = onOpenLocation
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                Text("ملخص الترابط والسجل الكشفي", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text("• الحضور العام: ${attendance.size} سجل (نسبة $overallRate%)", style = MaterialTheme.typography.bodySmall)
                Text("• الاجتماعات المستقلة: ${meetingAtt.size} (نسبة $meetingRate%)  |  الأنشطة: ${activityAtt.size} (نسبة $activityRate%)", style = MaterialTheme.typography.bodySmall)
                Text("• الأنشطة المشارك فيها: ${activities.size} نشاط", style = MaterialTheme.typography.bodySmall)
                if (evalRatings.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusPill("جيد: $goodCount", StatusPresent)
                        StatusPill("متوسط: $avgCount", StatusPending)
                        StatusPill("سيء: $poorCount", StatusAbsent)
                    }
                }
                if (user.parsedRole.canManageFund) {
                    val paidSum = activePayments.filter { it.status == "paid" || it.status == "partial" }.sumOf { it.amountIqd }
                    Text("• الاشتراكات المسددة (الفعالة): ${activePayments.size} عملية (${FormatUtils.formatIqd(paidSum)})", style = MaterialTheme.typography.bodySmall)
                }

                if (badges.isNotEmpty()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, tint = ScoutGold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("الشارات المكتسبة (${badges.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        badges.forEach { b ->
                            StatusPill(b.badgeTitle, ScoutGold)
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("المسيرة الكشفية (${careerEvents.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    if (user.parsedRole.canManageScouts) {
                        TextButton(onClick = onAddCareerEvent) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("إضافة حدث")
                        }
                    }
                }
                if (careerEvents.isEmpty()) {
                    Text("لا توجد محطات مسجلة بعد.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    careerEvents.take(8).forEach { ev ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("• ${ev.title} (${ev.eventDate})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                if (ev.description.isNotBlank()) {
                                    Text(ev.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (user.parsedRole.canManageScouts) {
                                IconButton(onClick = { onDeleteCareerEvent(ev) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "حذف الحدث", tint = StatusAbsent, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                if (scout.previousGroups.isNotEmpty()) {
                    Text("• الفرق السابقة: ${scout.previousGroups.joinToString("، ")}", style = MaterialTheme.typography.bodySmall)
                }
                if (scout.transferDates.isNotEmpty()) {
                    Text("• سجل النقل: ${scout.transferDates.joinToString(" | ")}", style = MaterialTheme.typography.bodySmall)
                }

                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onExportPdf,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("scout_statement_pdf_button")
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("تصدير كشف حساب وملف PDF")
                }

                if (user.parsedRole.canManageScouts) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onToggleArchive, modifier = Modifier.weight(1f).height(48.dp)) {
                            Icon(if (scout.archived) Icons.Rounded.Unarchive else Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (scout.archived) "استعادة" else "أرشفة", maxLines = 1)
                        }
                        if (user.parsedRole.canViewAllGroups) {
                            OutlinedButton(onClick = onTransfer, modifier = Modifier.weight(1f).height(48.dp)) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("نقل فرقة", maxLines = 1)
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusAbsent),
                        border = BorderStroke(1.dp, StatusAbsent.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("delete_scout_button")
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("حذف الكشاف")
                    }
                }
            }
        },
        confirmButton = {
            if (user.parsedRole.canManageScouts) {
                Button(onClick = onEdit) { Text("تعديل") }
            } else {
                Button(onClick = onDismiss) { Text("إغلاق") }
            }
        },
        dismissButton = { if (user.parsedRole.canManageScouts) TextButton(onClick = onDismiss) { Text("إغلاق") } }
    )
}

@Composable
private fun AddCareerEventDialog(
    scout: Scout,
    onDismiss: () -> Unit,
    onSave: (CareerEvent) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var eventDate by remember { mutableStateOf(FormatUtils.todayIso()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة محطة للمسيرة: ${scout.fullName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان الحدث *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("التفاصيل") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = eventDate, onValueChange = { eventDate = it }, label = { Text("التاريخ (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (!error.isNullOrBlank()) Text(error!!, color = StatusAbsent, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.trim().length < 2) {
                    error = "يرجى إدخال عنوان الحدث."
                    return@Button
                }
                onSave(
                    CareerEvent(
                        groupId = scout.groupId,
                        scoutId = scout.id,
                        scoutName = scout.fullName,
                        eventType = "milestone",
                        title = title.trim(),
                        description = description.trim(),
                        eventDate = eventDate.trim().ifBlank { FormatUtils.todayIso() }
                    )
                )
            }) { Text("إضافة") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun TransferScoutDialog(
    scout: Scout,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var targetGroup by remember { mutableStateOf(PRESEEDED_GROUPS.firstOrNull { it.id != scout.groupId }?.id ?: scout.groupId) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("نقل الكشاف مع حفظ الأرشيف") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("سيتم نقل «${scout.fullName}» مع الاحتفاظ بكافة سجلاته السابقة في الأرشيف.", style = MaterialTheme.typography.bodySmall)
                PRESEEDED_GROUPS.filter { it.id != scout.groupId }.forEach { g ->
                    FilterChip(
                        selected = targetGroup == g.id,
                        onClick = { targetGroup = g.id },
                        label = { Text(g.name) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = { Button(onClick = { onConfirm(targetGroup) }) { Text("تأكيد النقل") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun LocationDetailRow(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    buttonTestTag: String,
    onOpenLocation: (String) -> Unit
) {
    val isLink = SafeUrlUtils.isSafeLocationUrl(value)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp).padding(top = 2.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isLink) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (isLink) {
            OutlinedButton(
                onClick = { onOpenLocation(value) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag(buttonTestTag)
            ) {
                Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("فتح الموقع")
            }
        }
    }
}
