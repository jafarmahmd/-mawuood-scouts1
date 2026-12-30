package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AttendanceSession
import com.example.data.model.FundExpense
import com.example.data.model.FundPayment
import com.example.data.model.ORG_NAME_AR
import com.example.data.model.PRESEEDED_GROUPS
import com.example.data.model.PaymentStatus
import com.example.data.model.Scout
import com.example.data.model.ScoutActivity
import com.example.data.model.ScoutGroup
import com.example.data.model.UserAccount
import com.example.data.util.FormatUtils
import com.example.ui.components.MawuoodLogo
import com.example.ui.components.OnlinePill
import com.example.ui.components.RoleBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatKpiCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.ScoutGold
import com.example.ui.theme.ScoutGreenPrimary
import com.example.ui.theme.ScoutGreenVibrant
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPresent

@Composable
fun DashboardScreen(
    user: UserAccount,
    selectedGroupId: String?,
    isOnline: Boolean,
    groups: List<ScoutGroup>,
    scouts: List<Scout>,
    sessions: List<AttendanceSession>,
    activities: List<ScoutActivity>,
    payments: List<FundPayment>,
    expenses: List<FundExpense>,
    pendingUsersCount: Int,
    onSelectGroup: (String?) -> Unit,
    onUpdateGroupDetails: (groupId: String, description: String, meetingDay: String, leaderName: String) -> Unit,
    onNavigateToScouts: () -> Unit,
    onNavigateToAttendance: () -> Unit,
    onNavigateToFund: () -> Unit,
    onNavigateToActivities: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToGrowth: () -> Unit,
    onNavigateToAdmin: () -> Unit,
    onOpenQuickSearch: () -> Unit = {},
    onQuickAddScout: () -> Unit = {}
) {
    var editingGroup by remember { mutableStateOf<GroupRowModel?>(null) }

    val activeScouts = scouts.filter { !it.archived }
    val totalPresent = sessions.sumOf { it.presentCount }
    val totalMarked = sessions.sumOf { it.presentCount + it.absentCount + it.excusedCount }
    val attendanceRate = if (totalMarked > 0) (totalPresent * 100.0 / totalMarked) else 0.0

    val actPresent = activities.filter { !it.archived }.sumOf { it.presentCount }
    val actMarked = activities.filter { !it.archived }.sumOf { it.totalAttendanceMarked }
    val actAttendanceRate = if (actMarked > 0) (actPresent * 100.0 / actMarked) else 0.0

    val totalIncome = payments
        .filter { !it.voided && (it.parsedStatus == PaymentStatus.PAID || it.parsedStatus == PaymentStatus.PARTIAL) }
        .sumOf { it.amountIqd }
    val totalExpense = expenses.filter { !it.voided }.sumOf { it.amountIqd }
    val balance = totalIncome - totalExpense

    val mergedGroups = remember(groups) {
        val remoteById = groups.associateBy { it.id }
        PRESEEDED_GROUPS.map { preset ->
            val remote = remoteById[preset.id]
            GroupRowModel(
                id = preset.id,
                name = remote?.name?.takeIf { it.isNotBlank() } ?: preset.name,
                shortName = remote?.shortName?.takeIf { it.isNotBlank() } ?: preset.shortName,
                description = remote?.description ?: preset.description,
                meetingDay = remote?.meetingDay ?: "الجمعة",
                leaderName = remote?.leaderName ?: "",
                headquarters = remote?.headquarters ?: preset.headquarters,
                existsInCloud = remote != null
            )
        }
    }

    val visibleGroups = if (user.parsedRole.canViewAllGroups) {
        mergedGroups
    } else {
        mergedGroups.filter { it.id == user.groupId }
    }

    val currentScopeLabel = when {
        !selectedGroupId.isNullOrBlank() -> mergedGroups.firstOrNull { it.id == selectedGroupId }?.name ?: ORG_NAME_AR
        user.parsedRole.canViewAllGroups -> "جميع فرق الجمعية (5 فرق)"
        else -> mergedGroups.firstOrNull { it.id == user.groupId }?.name ?: "فرقتي"
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Executive Hero Banner
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF073B22), ScoutGreenPrimary, ScoutGreenVibrant)
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                MawuoodLogo(size = 56.dp, elevated = false)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "مرحباً، ${user.displayName.ifBlank { "القائد" }}",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = currentScopeLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            OnlinePill(isOnline = isOnline)
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RoleBadge(role = user.parsedRole)
                            if (pendingUsersCount > 0 && user.parsedRole.canManageUsers) {
                                Surface(
                                    color = ScoutGold,
                                    shape = CircleShape,
                                    modifier = Modifier.clickable { onNavigateToAdmin() }
                                ) {
                                    Text(
                                        text = "$pendingUsersCount طلب اعتماد جديد",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Prominent Quick Scout Search Bar (1 tap from Home)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 1.5.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clickable(onClick = onOpenQuickSearch)
                    .testTag("dashboard_quick_search_bar")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "بحث سريع عن فرد",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "بحث سريع عن أي فرد بالاسم أو الرمز أو المدرسة...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Group Filter Chips (for General Supervisor & Category Leader)
        if (user.parsedRole.canViewAllGroups) {
            item {
                SectionHeader(title = "نطاق العرض")
                Spacer(Modifier.height(8.dp))
                androidx.compose.foundation.lazy.LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedGroupId.isNullOrBlank(),
                            onClick = { onSelectGroup(null) },
                            label = { Text("كل الفرق") },
                            modifier = Modifier.testTag("filter_all_groups")
                        )
                    }
                    items(PRESEEDED_GROUPS) { group ->
                        FilterChip(
                            selected = selectedGroupId == group.id,
                            onClick = { onSelectGroup(group.id) },
                            label = { Text(group.shortName) }
                        )
                    }
                }
            }
        }

        // KPI Grid
        item {
            SectionHeader(title = "المؤشرات الرئيسية")
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StatKpiCard(
                    title = "الكشافون النشطون",
                    value = activeScouts.size.toString(),
                    icon = Icons.Rounded.People,
                    accent = ScoutGreenPrimary,
                    subtitle = "مؤرشف: ${scouts.count { it.archived }}",
                    modifier = Modifier.weight(1f)
                )
                StatKpiCard(
                    title = "نسبة الحضور",
                    value = "${"%.0f".format(attendanceRate)}%",
                    icon = Icons.Rounded.CheckCircle,
                    accent = StatusPresent,
                    subtitle = "${sessions.size} اجتماع",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StatKpiCard(
                    title = "الأنشطة الكشفية",
                    value = activities.count { !it.archived }.toString(),
                    icon = Icons.Rounded.EventAvailable,
                    accent = StatusPending,
                    subtitle = if (actMarked > 0) "حضور الأنشطة ${"%.0f".format(actAttendanceRate)}%" else "مسجل وموثق",
                    modifier = Modifier.weight(1f)
                )
                if (user.parsedRole.canManageFund) {
                    StatKpiCard(
                        title = "رصيد الصندوق",
                        value = FormatUtils.formatIqd(balance),
                        icon = Icons.Rounded.AccountBalanceWallet,
                        accent = ScoutGold,
                        subtitle = "إيراد: ${FormatUtils.formatIqd(totalIncome)}",
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    StatKpiCard(
                        title = "الإداري",
                        value = "صلاحيات مقيّدة",
                        icon = Icons.Rounded.Flag,
                        accent = ScoutGold,
                        subtitle = "الحضور والأنشطة",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Large Quick Action Shortcuts for Most-Used Tasks
        item {
            SectionHeader(title = "الاختصارات السريعة")
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (user.parsedRole.canManageScouts) {
                    QuickActionTile(
                        label = "إضافة فرد",
                        subtitle = "تسجيل سريع",
                        icon = Icons.Rounded.PersonAdd,
                        color = ScoutGreenPrimary,
                        onClick = onQuickAddScout,
                        modifier = Modifier.weight(1f).testTag("shortcut_add_scout")
                    )
                } else {
                    QuickActionTile(
                        label = "بحث سريع",
                        subtitle = "الوصول لفرد",
                        icon = Icons.Rounded.Search,
                        color = ScoutGreenPrimary,
                        onClick = onOpenQuickSearch,
                        modifier = Modifier.weight(1f).testTag("shortcut_quick_search")
                    )
                }
                QuickActionTile(
                    label = "الأفراد",
                    subtitle = "${activeScouts.size} نشط",
                    icon = Icons.Rounded.People,
                    color = ScoutGreenVibrant,
                    onClick = onNavigateToScouts,
                    modifier = Modifier.weight(1f).testTag("shortcut_scouts")
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                QuickActionTile(
                    label = "الحضور",
                    subtitle = "تسجيل الاجتماع",
                    icon = Icons.Rounded.CheckCircle,
                    color = StatusPresent,
                    onClick = onNavigateToAttendance,
                    modifier = Modifier.weight(1f).testTag("shortcut_attendance")
                )
                QuickActionTile(
                    label = "الأنشطة",
                    subtitle = "${activities.count { !it.archived }} نشاط",
                    icon = Icons.Rounded.EventAvailable,
                    color = StatusPending,
                    onClick = onNavigateToActivities,
                    modifier = Modifier.weight(1f).testTag("shortcut_activities")
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (user.parsedRole.canManageFund) {
                    QuickActionTile(
                        label = "الصندوق",
                        subtitle = "اشتراكات ومصروف",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        color = ScoutGold,
                        onClick = onNavigateToFund,
                        modifier = Modifier.weight(1f).testTag("shortcut_fund")
                    )
                    QuickActionTile(
                        label = "التقارير",
                        subtitle = "ملفات PDF",
                        icon = Icons.Rounded.Assessment,
                        color = ScoutGreenVibrant,
                        onClick = onNavigateToReports,
                        modifier = Modifier.weight(1f).testTag("shortcut_reports")
                    )
                } else {
                    QuickActionTile(
                        label = "التطوير",
                        subtitle = "الشارات والتقييم",
                        icon = Icons.Rounded.WorkspacePremium,
                        color = ScoutGold,
                        onClick = onNavigateToGrowth,
                        modifier = Modifier.weight(1f).testTag("shortcut_growth")
                    )
                    QuickActionTile(
                        label = "الإدارة",
                        subtitle = "الحساب والإعدادات",
                        icon = Icons.Rounded.History,
                        color = MaterialTheme.colorScheme.primary,
                        onClick = onNavigateToAdmin,
                        modifier = Modifier.weight(1f).testTag("shortcut_admin")
                    )
                }
            }
            if (user.parsedRole.canManageFund) {
                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QuickActionTile(
                        label = "التطوير",
                        subtitle = "الشارات والتقييم",
                        icon = Icons.Rounded.WorkspacePremium,
                        color = ScoutGold,
                        onClick = onNavigateToGrowth,
                        modifier = Modifier.weight(1f).testTag("shortcut_growth")
                    )
                    QuickActionTile(
                        label = "الإدارة",
                        subtitle = "الأعضاء والنسخ",
                        icon = Icons.Rounded.History,
                        color = MaterialTheme.colorScheme.primary,
                        onClick = onNavigateToAdmin,
                        modifier = Modifier.weight(1f).testTag("shortcut_admin")
                    )
                }
            }
        }

        // Groups List (All 5 or isolated single group)
        item {
            SectionHeader(
                title = if (user.parsedRole.canViewAllGroups) "الفرق الكشفية (5 فرق)" else "فرقتي الكشفية"
            )
        }

        items(visibleGroups, key = { it.id }) { group ->
            val groupScoutsCount = scouts.count { it.groupId == group.id && !it.archived }
            val groupActivitiesCount = activities.count { it.groupId == group.id && !it.archived }
            val isSelected = selectedGroupId == group.id

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 2.dp else 1.dp),
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onSelectGroup(group.id)
                    }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (group.headquarters) ScoutGold.copy(alpha = 0.16f)
                                else MaterialTheme.colorScheme.primaryContainer
                            )
                    ) {
                        Icon(
                            imageVector = if (group.headquarters) Icons.Rounded.Star else Icons.Rounded.Groups,
                            contentDescription = group.name,
                            tint = if (group.headquarters) ScoutGold else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = group.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (group.headquarters) {
                                Spacer(Modifier.width(6.dp))
                                StatusPill(text = "المقر", color = ScoutGold)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (user.parsedRole.canViewAllGroups || user.groupId == group.id) {
                                "الأفراد: $groupScoutsCount  •  الأنشطة: $groupActivitiesCount"
                            } else {
                                group.description
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val metaLine = buildList {
                            if (group.leaderName.isNotBlank()) add("القائد: ${group.leaderName}")
                            if (group.meetingDay.isNotBlank()) add("الاجتماع: ${group.meetingDay}")
                        }.joinToString("  •  ")
                        if (metaLine.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = metaLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (user.parsedRole.canViewAllGroups && group.existsInCloud) {
                        IconButton(
                            onClick = { editingGroup = group },
                            modifier = Modifier.testTag("edit_group_${group.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "تعديل بيانات ${group.name}",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronLeft,
                        contentDescription = "عرض الفرقة",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    editingGroup?.let { target ->
        EditGroupDetailsDialog(
            group = target,
            onDismiss = { editingGroup = null },
            onSave = { desc, day, leader ->
                onUpdateGroupDetails(target.id, desc, day, leader)
                editingGroup = null
            }
        )
    }
}

private data class GroupRowModel(
    val id: String,
    val name: String,
    val shortName: String,
    val description: String,
    val meetingDay: String,
    val leaderName: String,
    val headquarters: Boolean,
    val existsInCloud: Boolean
)

@Composable
private fun EditGroupDetailsDialog(
    group: GroupRowModel,
    onDismiss: () -> Unit,
    onSave: (description: String, meetingDay: String, leaderName: String) -> Unit
) {
    var leaderName by remember { mutableStateOf(group.leaderName) }
    var meetingDay by remember { mutableStateOf(group.meetingDay) }
    var description by remember { mutableStateOf(group.description) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل بيانات ${group.shortName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = leaderName,
                    onValueChange = { leaderName = it },
                    label = { Text("اسم قائد الفرقة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = meetingDay,
                    onValueChange = { meetingDay = it },
                    label = { Text("يوم الاجتماع الأسبوعي") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("وصف الفرقة") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(description, meetingDay, leaderName) },
                modifier = Modifier.testTag("save_group_details_button")
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun QuickActionTile(
    label: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
            .height(84.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(color.copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = color,
                    modifier = Modifier.size(23.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
