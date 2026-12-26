package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.ActivityEvaluation
import com.example.data.model.ActivityPhase
import com.example.data.model.SCOUT_BADGE_CATALOG
import com.example.data.model.Scout
import com.example.data.model.ScoutActivity
import com.example.data.model.ScoutBadge
import com.example.data.model.ScoutBadgeTemplate
import com.example.data.model.ScoutChallenge
import com.example.data.model.ScoutEvaluation
import com.example.data.model.ScoutTask
import com.example.data.model.UserAccount
import com.example.data.util.FormatUtils
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusPill
import com.example.ui.theme.ScoutGold
import com.example.ui.theme.ScoutGreenPrimary
import com.example.ui.theme.StatusAbsent
import com.example.ui.theme.StatusExcused
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPresent

@Composable
fun GrowthScreen(
    user: UserAccount,
    activeGroupId: String,
    scouts: List<Scout>,
    activities: List<ScoutActivity>,
    badges: List<ScoutBadge>,
    evaluations: List<ScoutEvaluation>,
    challenges: List<ScoutChallenge>,
    tasks: List<ScoutTask>,
    onSaveBadge: (ScoutBadge) -> Unit,
    onDeleteBadge: (ScoutBadge) -> Unit,
    onSaveEvaluation: (ScoutEvaluation) -> Unit,
    onDeleteEvaluation: (ScoutEvaluation) -> Unit,
    onSaveChallenge: (ScoutChallenge, Boolean) -> Unit,
    onToggleChallengeScout: (ScoutChallenge, Scout) -> Unit,
    onDeleteChallenge: (ScoutChallenge) -> Unit,
    onSaveTask: (ScoutTask, Boolean) -> Unit,
    onDeleteTask: (ScoutTask) -> Unit
) {
    val canManage = user.parsedRole.canManageScouts
    var tabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf("الشارات والمهارات", "التقييم الشهري", "التحديات والإنجازات", "المهام والخطط")

    val groupScouts = remember(scouts, activeGroupId) {
        scouts.filter { !it.archived && it.groupId == activeGroupId }
    }
    val groupActivities = remember(activities, activeGroupId) {
        activities.filter { !it.archived && it.groupId == activeGroupId }
    }

    var showBadgeDialog by remember { mutableStateOf(false) }
    var selectedBadgeTemplate by remember { mutableStateOf<ScoutBadgeTemplate?>(null) }
    var showEvalDialog by remember { mutableStateOf(false) }
    var editingEval by remember { mutableStateOf<ScoutEvaluation?>(null) }
    var showChallengeDialog by remember { mutableStateOf(false) }
    var editingChallenge by remember { mutableStateOf<ScoutChallenge?>(null) }
    var managingChallenge by remember { mutableStateOf<ScoutChallenge?>(null) }
    var showTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<ScoutTask?>(null) }

    var pendingDeleteBadge by remember { mutableStateOf<ScoutBadge?>(null) }
    var pendingDeleteEval by remember { mutableStateOf<ScoutEvaluation?>(null) }
    var pendingDeleteChallenge by remember { mutableStateOf<ScoutChallenge?>(null) }
    var pendingDeleteTask by remember { mutableStateOf<ScoutTask?>(null) }

    Scaffold(
        floatingActionButton = {
            if (canManage) {
                FloatingActionButton(
                    onClick = {
                        when (tabIndex) {
                            0 -> {
                                selectedBadgeTemplate = null
                                showBadgeDialog = true
                            }
                            1 -> {
                                editingEval = null
                                showEvalDialog = true
                            }
                            2 -> {
                                editingChallenge = null
                                showChallengeDialog = true
                            }
                            3 -> {
                                editingTask = null
                                showTaskDialog = true
                            }
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("growth_add_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "إضافة جديدة")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ScrollableTabRow(selectedTabIndex = tabIndex, edgePadding = 12.dp) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = tabIndex == idx,
                        onClick = { tabIndex = idx },
                        text = { Text(label) }
                    )
                }
            }

            when (tabIndex) {
                0 -> BadgesTab(
                    badges = badges.filter { it.groupId == activeGroupId },
                    canManage = canManage,
                    onAwardTemplate = { tpl ->
                        selectedBadgeTemplate = tpl
                        showBadgeDialog = true
                    },
                    onDelete = { pendingDeleteBadge = it }
                )
                1 -> EvaluationsTab(
                    evaluations = evaluations.filter { it.groupId == activeGroupId },
                    canManage = canManage,
                    onEdit = {
                        editingEval = it
                        showEvalDialog = true
                    },
                    onDelete = { pendingDeleteEval = it }
                )
                2 -> ChallengesTab(
                    challenges = challenges.filter { it.groupId == activeGroupId },
                    scouts = groupScouts,
                    canManage = canManage,
                    onEdit = {
                        editingChallenge = it
                        showChallengeDialog = true
                    },
                    onManageScouts = { managingChallenge = it },
                    onDelete = { pendingDeleteChallenge = it }
                )
                3 -> TasksTab(
                    tasks = tasks.filter { it.groupId == activeGroupId },
                    activities = groupActivities,
                    canManage = canManage,
                    onEdit = {
                        editingTask = it
                        showTaskDialog = true
                    },
                    onDelete = { pendingDeleteTask = it }
                )
            }
        }
    }

    if (showBadgeDialog) {
        BadgeEditorDialog(
            groupId = activeGroupId,
            scouts = groupScouts,
            existingBadges = badges.filter { it.groupId == activeGroupId },
            initialTemplate = selectedBadgeTemplate,
            onDismiss = {
                showBadgeDialog = false
                selectedBadgeTemplate = null
            },
            onSave = {
                onSaveBadge(it)
                showBadgeDialog = false
                selectedBadgeTemplate = null
            }
        )
    }

    if (showEvalDialog) {
        EvaluationEditorDialog(
            groupId = activeGroupId,
            scouts = groupScouts,
            initial = editingEval,
            onDismiss = { showEvalDialog = false },
            onSave = {
                onSaveEvaluation(it)
                showEvalDialog = false
            }
        )
    }

    if (showChallengeDialog) {
        ChallengeEditorDialog(
            groupId = activeGroupId,
            initial = editingChallenge,
            onDismiss = { showChallengeDialog = false },
            onSave = { ch, isNew ->
                onSaveChallenge(ch, isNew)
                showChallengeDialog = false
            }
        )
    }

    managingChallenge?.let { target ->
        val latestChallenge = challenges.firstOrNull { it.id == target.id } ?: target
        ChallengeParticipantsDialog(
            challenge = latestChallenge,
            scouts = groupScouts,
            onToggle = { scout -> onToggleChallengeScout(latestChallenge, scout) },
            onDismiss = { managingChallenge = null }
        )
    }

    if (showTaskDialog) {
        TaskEditorDialog(
            groupId = activeGroupId,
            activities = groupActivities,
            initial = editingTask,
            onDismiss = { showTaskDialog = false },
            onSave = { task, isNew ->
                onSaveTask(task, isNew)
                showTaskDialog = false
            }
        )
    }

    pendingDeleteBadge?.let { badge ->
        ConfirmDeleteGrowthDialog(
            title = "حذف الشارة",
            message = "هل تريد حذف شارة «${badge.badgeTitle}» الممنوحة للكشاف ${badge.scoutName}؟",
            onDismiss = { pendingDeleteBadge = null },
            onConfirm = {
                onDeleteBadge(badge)
                pendingDeleteBadge = null
            }
        )
    }

    pendingDeleteEval?.let { ev ->
        ConfirmDeleteGrowthDialog(
            title = "حذف التقييم الشهري",
            message = "هل تريد حذف تقييم «${ev.scoutName}» لشهر ${ev.month}/${ev.year}؟",
            onDismiss = { pendingDeleteEval = null },
            onConfirm = {
                onDeleteEvaluation(ev)
                pendingDeleteEval = null
            }
        )
    }

    pendingDeleteChallenge?.let { ch ->
        ConfirmDeleteGrowthDialog(
            title = "حذف التحدي",
            message = "هل تريد حذف تحدي «${ch.title}»؟",
            onDismiss = { pendingDeleteChallenge = null },
            onConfirm = {
                onDeleteChallenge(ch)
                pendingDeleteChallenge = null
            }
        )
    }

    pendingDeleteTask?.let { task ->
        ConfirmDeleteGrowthDialog(
            title = "حذف المهمة",
            message = "هل تريد حذف المهمة «${task.title}»؟",
            onDismiss = { pendingDeleteTask = null },
            onConfirm = {
                onDeleteTask(task)
                pendingDeleteTask = null
            }
        )
    }
}

@Composable
private fun BadgesTab(
    badges: List<ScoutBadge>,
    canManage: Boolean,
    onAwardTemplate: (ScoutBadgeTemplate) -> Unit,
    onDelete: (ScoutBadge) -> Unit
) {
    val categories = remember {
        listOf("الكل") + SCOUT_BADGE_CATALOG.map { it.category }.distinct()
    }
    var selectedCategory by remember { mutableStateOf("الكل") }
    val filteredCatalog = remember(selectedCategory) {
        SCOUT_BADGE_CATALOG.filter { selectedCategory == "الكل" || it.category == selectedCategory }
    }
    val filteredAwarded = remember(badges, selectedCategory) {
        badges.filter { selectedCategory == "الكل" || it.category == selectedCategory }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "badge_catalog_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "دليل الشارات الكشفية الجاهزة (${SCOUT_BADGE_CATALOG.size} شارة)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "اختر أي شارة لمنحها لكشاف مباشرةً، أو اضغط (+) لإضافة شارة مخصصة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories, key = { it }) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }
        }

        items(filteredCatalog, key = { "tpl_${it.id}" }) { tpl ->
            val earnedCount = badges.count { it.badgeTitle.trim() == tpl.title.trim() }
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = tpl.title,
                        tint = ScoutGold,
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(tpl.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(tpl.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(tpl.category, ScoutGreenPrimary)
                            if (earnedCount > 0) {
                                StatusPill("حصل عليها: $earnedCount", ScoutGold)
                            }
                        }
                    }
                    if (canManage) {
                        Spacer(Modifier.width(6.dp))
                        OutlinedButton(
                            onClick = { onAwardTemplate(tpl) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("منح")
                        }
                    }
                }
            }
        }

        item(key = "awarded_badges_header") {
            Spacer(Modifier.height(6.dp))
            Text(
                "الشارات الممنوحة في الفرقة (${filteredAwarded.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (filteredAwarded.isEmpty()) {
            item(key = "awarded_badges_empty") {
                EmptyStateView(
                    icon = Icons.Rounded.WorkspacePremium,
                    title = "لا توجد شارات ممنوحة بعد",
                    subtitle = "اضغط على زر «منح» بجانب أي شارة من الدليل أعلاه لتوثيقها في ملف الكشاف ومسيرته."
                )
            }
        } else {
            items(filteredAwarded, key = { it.id }) { badge ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = badge.badgeTitle,
                            tint = ScoutGold,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(badge.badgeTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${badge.scoutName}  •  ${badge.earnedDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            StatusPill(badge.category, ScoutGreenPrimary)
                            if (badge.notes.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(badge.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (canManage) {
                            IconButton(onClick = { onDelete(badge) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "حذف الشارة", tint = StatusAbsent)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EvaluationsTab(
    evaluations: List<ScoutEvaluation>,
    canManage: Boolean,
    onEdit: (ScoutEvaluation) -> Unit,
    onDelete: (ScoutEvaluation) -> Unit
) {
    var ratingFilter by remember { mutableStateOf("الكل") }
    val filtered = remember(evaluations, ratingFilter) {
        evaluations.filter { ratingFilter == "الكل" || it.parsedRating.arabicLabel == ratingFilter }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            listOf("الكل", "جيد", "متوسط", "سيء").forEach { label ->
                FilterChip(
                    selected = ratingFilter == label,
                    onClick = { ratingFilter = label },
                    label = { Text(label) }
                )
            }
        }
        if (filtered.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.Star,
                title = "لا توجد تقييمات شهرية مطابقة",
                subtitle = "أضف التقييم الشهري لكل كشاف مع درجات الالتزام والانضباط والمشاركة."
            )
            return@Column
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.id }) { ev ->
                val ratingColor = when (ev.parsedRating) {
                    ActivityEvaluation.GOOD -> StatusPresent
                    ActivityEvaluation.AVERAGE -> StatusPending
                    ActivityEvaluation.POOR -> StatusAbsent
                    ActivityEvaluation.NONE -> StatusExcused
                }
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ev.scoutName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("شهر ${ev.month} / ${ev.year}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusPill(ev.parsedRating.arabicLabel, ratingColor)
                            if (canManage) {
                                IconButton(onClick = { onEdit(ev) }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "تعديل التقييم", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onDelete(ev) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "حذف التقييم", tint = StatusAbsent)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill("التزام ${ev.commitmentScore}/3", ScoutGreenPrimary)
                            StatusPill("انضباط ${ev.disciplineScore}/3", ScoutGold)
                            StatusPill("مشاركة ${ev.participationScore}/3", StatusPresent)
                        }
                        if (ev.notes.isNotBlank()) {
                            Text(ev.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChallengesTab(
    challenges: List<ScoutChallenge>,
    scouts: List<Scout>,
    canManage: Boolean,
    onEdit: (ScoutChallenge) -> Unit,
    onManageScouts: (ScoutChallenge) -> Unit,
    onDelete: (ScoutChallenge) -> Unit
) {
    if (challenges.isEmpty()) {
        EmptyStateView(
            icon = Icons.Rounded.EmojiEvents,
            title = "لا توجد تحديات كشفية بعد",
            subtitle = "أنشئ تحديات تحفيزية وحدد الكشافين المنجزين لتسجيلها تلقائياً في إنجازاتهم."
        )
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(challenges, key = { it.id }) { ch ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = ScoutGold)
                            Spacer(Modifier.width(8.dp))
                            Text(ch.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        StatusPill("${ch.points} نقطة", ScoutGold)
                    }
                    if (ch.description.isNotBlank()) {
                        Text(ch.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill("المنجزون: ${ch.completedScoutIds.size}/${scouts.size}", StatusPresent)
                        if (ch.dueDate.isNotBlank()) StatusPill("الموعد: ${ch.dueDate}", ScoutGreenPrimary)
                    }
                    if (canManage) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { onManageScouts(ch) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("تحديد المنجزين")
                            }
                            IconButton(onClick = { onEdit(ch) }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "تعديل التحدي", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { onDelete(ch) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "حذف التحدي", tint = StatusAbsent)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TasksTab(
    tasks: List<ScoutTask>,
    activities: List<ScoutActivity>,
    canManage: Boolean,
    onEdit: (ScoutTask) -> Unit,
    onDelete: (ScoutTask) -> Unit
) {
    var phaseFilter by remember { mutableStateOf("الكل") }
    val filtered = remember(tasks, phaseFilter) {
        tasks.filter { phaseFilter == "الكل" || it.parsedPhase.arabicLabel == phaseFilter }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            listOf("الكل", "تخطيط", "قيد التنفيذ", "مكتمل").forEach { label ->
                FilterChip(
                    selected = phaseFilter == label,
                    onClick = { phaseFilter = label },
                    label = { Text(label) }
                )
            }
        }
        if (filtered.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.TaskAlt,
                title = "لا توجد مهام أو خطط",
                subtitle = "نظّم مهام القادة والخطط الكشفية واربطها بالأنشطة والمراحل الزمنية."
            )
            return@Column
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(filtered, key = { it.id }) { task ->
                val phaseColor = when (task.parsedPhase) {
                    ActivityPhase.PLANNING -> StatusPending
                    ActivityPhase.ACTIVE -> ScoutGreenPrimary
                    ActivityPhase.COMPLETED -> StatusPresent
                    ActivityPhase.CANCELLED -> StatusAbsent
                }
                val priorityLabel = when (task.priority) {
                    "high" -> "أولوية عالية"
                    "low" -> "أولوية منخفضة"
                    else -> "أولوية متوسطة"
                }
                val linkedTitle = activities.firstOrNull { it.id == task.linkedActivityId }?.title.orEmpty()
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Flag, contentDescription = null, tint = phaseColor)
                                Spacer(Modifier.width(8.dp))
                                Text(task.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            StatusPill(task.parsedPhase.arabicLabel, phaseColor)
                        }
                        if (task.description.isNotBlank()) {
                            Text(task.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(priorityLabel, ScoutGold)
                            if (task.assigneeName.isNotBlank()) StatusPill("المسؤول: ${task.assigneeName}", ScoutGreenPrimary)
                            if (task.dueDate.isNotBlank()) StatusPill(task.dueDate, StatusExcused)
                        }
                        if (linkedTitle.isNotBlank()) {
                            Text("مرتبط بنشاط: $linkedTitle", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        if (canManage) {
                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                IconButton(onClick = { onEdit(task) }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "تعديل المهمة", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onDelete(task) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "حذف المهمة", tint = StatusAbsent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun BadgeEditorDialog(
    groupId: String,
    scouts: List<Scout>,
    existingBadges: List<ScoutBadge>,
    initialTemplate: ScoutBadgeTemplate?,
    onDismiss: () -> Unit,
    onSave: (ScoutBadge) -> Unit
) {
    var selectedScout by remember { mutableStateOf(scouts.firstOrNull()) }
    var expanded by remember { mutableStateOf(false) }
    var title by remember(initialTemplate) { mutableStateOf(initialTemplate?.title ?: "") }
    var category by remember(initialTemplate) { mutableStateOf(initialTemplate?.category ?: "شارة كشفية") }
    var earnedDate by remember { mutableStateOf(FormatUtils.todayIso()) }
    var notes by remember(initialTemplate) { mutableStateOf(initialTemplate?.description ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    val alreadyHasBadge = remember(selectedScout, title, existingBadges) {
        val scId = selectedScout?.id
        val cleanTitle = title.trim()
        scId != null && cleanTitle.isNotEmpty() &&
            existingBadges.any { it.scoutId == scId && it.badgeTitle.trim() == cleanTitle }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("منح شارة أو مهارة جديدة") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (scouts.isEmpty()) {
                    Text("لا يوجد كشافون نشطون في هذه الفرقة حالياً.", color = StatusAbsent)
                } else {
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                        OutlinedTextField(
                            value = selectedScout?.fullName ?: "اختر كشافاً",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("الكشاف *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            scouts.forEach { s ->
                                DropdownMenuItem(
                                    text = { Text(s.fullName) },
                                    onClick = {
                                        selectedScout = s
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                Text("اختيار سريع من الشارات الجاهزة:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SCOUT_BADGE_CATALOG.take(8).forEach { tpl ->
                        FilterChip(
                            selected = title.trim() == tpl.title,
                            onClick = {
                                title = tpl.title
                                category = tpl.category
                                notes = tpl.description
                                error = null
                            },
                            label = { Text(tpl.title, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; error = null },
                    label = { Text("عنوان الشارة / المهارة *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("التصنيف") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = earnedDate,
                    onValueChange = { earnedDate = it },
                    label = { Text("تاريخ المنح (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("الوصف / ملاحظات") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (alreadyHasBadge) {
                    Text(
                        "تنبيه: هذا الكشاف حاصل مسبقاً على شارة «${title.trim()}».",
                        color = StatusPending,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (!error.isNullOrBlank()) Text(error!!, color = StatusAbsent, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                val sc = selectedScout
                if (sc == null || title.trim().length < 2) {
                    error = "اختر كشافاً وأدخل اسم الشارة."
                    return@Button
                }
                onSave(
                    ScoutBadge(
                        groupId = groupId,
                        scoutId = sc.id,
                        scoutName = sc.fullName,
                        badgeTitle = title.trim(),
                        category = category.trim().ifBlank { "شارة كشفية" },
                        earnedDate = earnedDate.trim().ifBlank { FormatUtils.todayIso() },
                        notes = notes.trim()
                    )
                )
            }) { Text("حفظ ومنح") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EvaluationEditorDialog(
    groupId: String,
    scouts: List<Scout>,
    initial: ScoutEvaluation?,
    onDismiss: () -> Unit,
    onSave: (ScoutEvaluation) -> Unit
) {
    var selectedScout by remember {
        mutableStateOf(
            initial?.let { ev -> scouts.firstOrNull { it.id == ev.scoutId } } ?: scouts.firstOrNull()
        )
    }
    var expanded by remember { mutableStateOf(false) }
    var year by remember { mutableStateOf((initial?.year ?: FormatUtils.currentYear().toLong()).toString()) }
    var month by remember { mutableStateOf((initial?.month ?: FormatUtils.currentMonth().toLong()).toString()) }
    var commitment by remember { mutableIntStateOf((initial?.commitmentScore ?: 3L).toInt()) }
    var discipline by remember { mutableIntStateOf((initial?.disciplineScore ?: 3L).toInt()) }
    var participation by remember { mutableIntStateOf((initial?.participationScore ?: 3L).toInt()) }
    var overall by remember { mutableStateOf(initial?.parsedRating ?: ActivityEvaluation.GOOD) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "إضافة تقييم شهري" else "تعديل التقييم الشهري") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (initial == null) {
                    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                        OutlinedTextField(
                            value = selectedScout?.fullName ?: "اختر كشافاً",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("الكشاف *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            scouts.forEach { s ->
                                DropdownMenuItem(
                                    text = { Text(s.fullName) },
                                    onClick = {
                                        selectedScout = s
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                } else {
                    Text("الكشاف: ${initial.scoutName}", fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = year,
                        onValueChange = { year = it.filter(Char::isDigit) },
                        label = { Text("السنة") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = month,
                        onValueChange = { month = it.filter(Char::isDigit) },
                        label = { Text("الشهر (1-12)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                ScoreChipRow("الالتزام", commitment) { commitment = it }
                ScoreChipRow("الانضباط", discipline) { discipline = it }
                ScoreChipRow("المشاركة", participation) { participation = it }
                Text("التقييم العام:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(ActivityEvaluation.GOOD, ActivityEvaluation.AVERAGE, ActivityEvaluation.POOR).forEach { r ->
                        FilterChip(
                            selected = overall == r,
                            onClick = { overall = r },
                            label = { Text(r.arabicLabel) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات القائد") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!error.isNullOrBlank()) Text(error!!, color = StatusAbsent, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                val scId = initial?.scoutId ?: selectedScout?.id.orEmpty()
                val scName = initial?.scoutName ?: selectedScout?.fullName.orEmpty()
                val y = year.toLongOrNull() ?: FormatUtils.currentYear().toLong()
                val m = month.toLongOrNull() ?: FormatUtils.currentMonth().toLong()
                if (scId.isBlank() || m !in 1L..12L || y !in 2020L..2100L) {
                    error = "تحقق من اختيار الكشاف وصحة الشهر والسنة."
                    return@Button
                }
                onSave(
                    (initial ?: ScoutEvaluation()).copy(
                        groupId = groupId,
                        scoutId = scId,
                        scoutName = scName,
                        year = y,
                        month = m,
                        commitmentScore = commitment.toLong(),
                        disciplineScore = discipline.toLong(),
                        participationScore = participation.toLong(),
                        overallRating = overall.raw,
                        notes = notes.trim()
                    )
                )
            }) { Text("حفظ التقييم") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun ScoreChipRow(label: String, value: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("$label:", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(64.dp))
        listOf(1, 2, 3).forEach { score ->
            FilterChip(
                selected = value == score,
                onClick = { onChange(score) },
                label = { Text("$score/3") }
            )
        }
    }
}

@Composable
private fun ChallengeEditorDialog(
    groupId: String,
    initial: ScoutChallenge?,
    onDismiss: () -> Unit,
    onSave: (ScoutChallenge, Boolean) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var points by remember { mutableStateOf((initial?.points ?: 10L).toString()) }
    var dueDate by remember { mutableStateOf(initial?.dueDate ?: FormatUtils.todayIso()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "إنشاء تحدٍ جديد" else "تعديل التحدي") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان التحدي *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("وصف وشروط الإنجاز") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = points, onValueChange = { points = it.filter(Char::isDigit) }, label = { Text("النقاط") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = dueDate, onValueChange = { dueDate = it }, label = { Text("تاريخ الانتهاء (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (!error.isNullOrBlank()) Text(error!!, color = StatusAbsent, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.trim().length < 2) {
                    error = "يرجى إدخال عنوان التحدي."
                    return@Button
                }
                val pts = (points.toLongOrNull() ?: 10L).coerceIn(1L, 1000L)
                onSave(
                    (initial ?: ScoutChallenge()).copy(
                        groupId = groupId,
                        title = title.trim(),
                        description = description.trim(),
                        points = pts,
                        dueDate = dueDate.trim()
                    ),
                    initial == null
                )
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun ChallengeParticipantsDialog(
    challenge: ScoutChallenge,
    scouts: List<Scout>,
    onToggle: (Scout) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("المنجزون: ${challenge.title}") },
        text = {
            if (scouts.isEmpty()) {
                Text("لا يوجد كشافون نشطون في الفرقة.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.height(300.dp)) {
                    items(scouts, key = { it.id }) { scout ->
                        val done = scout.id in challenge.completedScoutIds
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (done) StatusPresent.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(1.dp, if (done) StatusPresent else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                            onClick = { onToggle(scout) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth().padding(12.dp)
                            ) {
                                Text(scout.fullName, style = MaterialTheme.typography.bodyMedium, fontWeight = if (done) FontWeight.Bold else FontWeight.Normal)
                                Icon(
                                    imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = if (done) "منجز" else "غير منجز",
                                    tint = if (done) StatusPresent else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("تم") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TaskEditorDialog(
    groupId: String,
    activities: List<ScoutActivity>,
    initial: ScoutTask?,
    onDismiss: () -> Unit,
    onSave: (ScoutTask, Boolean) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var assigneeName by remember { mutableStateOf(initial?.assigneeName ?: "") }
    var dueDate by remember { mutableStateOf(initial?.dueDate ?: FormatUtils.todayIso()) }
    var priority by remember { mutableStateOf(initial?.priority ?: "medium") }
    var phase by remember { mutableStateOf(initial?.parsedPhase ?: ActivityPhase.PLANNING) }
    var linkedActivityId by remember { mutableStateOf(initial?.linkedActivityId ?: "") }
    var actExpanded by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "إضافة مهمة / خطة" else "تعديل المهمة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان المهمة *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("الوصف") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = assigneeName, onValueChange = { assigneeName = it }, label = { Text("المسؤول") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = dueDate, onValueChange = { dueDate = it }, label = { Text("التاريخ المستهدف (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("المرحلة:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActivityPhase.entries.forEach { p ->
                        FilterChip(selected = phase == p, onClick = { phase = p }, label = { Text(p.arabicLabel) })
                    }
                }
                Text("الأولوية:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("high" to "عالية", "medium" to "متوسطة", "low" to "منخفضة").forEach { (k, lbl) ->
                        FilterChip(selected = priority == k, onClick = { priority = k }, label = { Text(lbl) })
                    }
                }
                if (activities.isNotEmpty()) {
                    ExposedDropdownMenuBox(expanded = actExpanded, onExpandedChange = { actExpanded = !actExpanded }) {
                        val currentTitle = activities.firstOrNull { it.id == linkedActivityId }?.title ?: "بدون ربط بنشاط"
                        OutlinedTextField(
                            value = currentTitle,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("ربط بنشاط (اختياري)") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(actExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = actExpanded, onDismissRequest = { actExpanded = false }) {
                            DropdownMenuItem(text = { Text("بدون ربط بنشاط") }, onClick = { linkedActivityId = ""; actExpanded = false })
                            activities.forEach { a ->
                                DropdownMenuItem(text = { Text(a.title) }, onClick = { linkedActivityId = a.id; actExpanded = false })
                            }
                        }
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                if (!error.isNullOrBlank()) Text(error!!, color = StatusAbsent, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.trim().length < 2) {
                    error = "يرجى إدخال عنوان المهمة."
                    return@Button
                }
                onSave(
                    (initial ?: ScoutTask()).copy(
                        groupId = groupId,
                        title = title.trim(),
                        description = description.trim(),
                        assigneeName = assigneeName.trim(),
                        dueDate = dueDate.trim(),
                        priority = priority,
                        phase = phase.raw,
                        linkedActivityId = linkedActivityId,
                        notes = notes.trim()
                    ),
                    initial == null
                )
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun ConfirmDeleteGrowthDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message, style = MaterialTheme.typography.bodySmall) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = StatusAbsent)
            ) {
                Text("حذف")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
