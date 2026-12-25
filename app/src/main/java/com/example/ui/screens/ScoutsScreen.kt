package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Unarchive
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.AttendanceRecord
import com.example.data.model.FundPayment
import com.example.data.model.PRESEEDED_GROUPS
import com.example.data.model.Scout
import com.example.data.model.ScoutActivity
import com.example.data.model.ScoutLevel
import com.example.data.model.UserAccount
import com.example.data.util.FormatUtils
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusPill
import com.example.ui.theme.ScoutGold
import com.example.ui.theme.ScoutGreenPrimary
import com.example.ui.theme.StatusAbsent
import com.example.ui.theme.StatusExcused
import com.example.ui.theme.StatusPresent

@Composable
fun ScoutsScreen(
    user: UserAccount,
    activeGroupId: String,
    scouts: List<Scout>,
    attendanceRecords: List<AttendanceRecord>,
    payments: List<FundPayment>,
    activities: List<ScoutActivity>,
    onAddScout: (Scout) -> Unit,
    onUpdateScout: (existing: Scout, updated: Scout) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    var editingScout by remember { mutableStateOf<Scout?>(null) }
    var viewingScout by remember { mutableStateOf<Scout?>(null) }
    var transferringScout by remember { mutableStateOf<Scout?>(null) }

    val filtered = remember(scouts, searchQuery, showArchived) {
        scouts.filter { s ->
            (if (showArchived) s.archived else !s.archived) &&
                (searchQuery.isBlank() ||
                    s.fullName.contains(searchQuery, ignoreCase = true) ||
                    s.scoutCode.contains(searchQuery, ignoreCase = true) ||
                    s.specialty.contains(searchQuery, ignoreCase = true))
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
                placeholder = { Text("ابحث بالاسم أو الرقم الكشفي أو التخصص...") },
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
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = !showArchived,
                        onClick = { showArchived = false },
                        label = { Text("النشطون (${scouts.count { !it.archived }})") }
                    )
                }
                item {
                    FilterChip(
                        selected = showArchived,
                        onClick = { showArchived = true },
                        label = { Text("الأرشيف (${scouts.count { it.archived }})") }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.People,
                    title = if (showArchived) "لا يوجد كشافون في الأرشيف" else "لا يوجد كشافون مطابقون",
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
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewingScout = scout }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(14.dp)
                            ) {
                                ScoutAvatar(photoUrl = scout.photoUrl, name = scout.fullName, size = 50.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = scout.fullName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${scout.scoutCode}  •  ${scout.parsedLevel.arabicLabel}  •  $age سنة",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(
                                            text = if (scout.archived) "مؤرشف" else "نشط",
                                            color = if (scout.archived) StatusExcused else StatusPresent
                                        )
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
            }
        )
    }

    viewingScout?.let { scout ->
        ScoutProfileDialog(
            scout = scout,
            user = user,
            attendance = attendanceRecords.filter { it.scoutId == scout.id },
            payments = payments.filter { it.scoutId == scout.id },
            activities = activities.filter { scout.id in it.participantIds },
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
            }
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
    onSave: (Scout) -> Unit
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
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var photoUrl by remember { mutableStateOf(initial?.photoUrl ?: "") }
    var groupExpanded by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) photoUrl = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "إضافة كشاف جديد" else "تعديل بيانات الكشاف") },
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
                OutlinedTextField(
                    value = specialty,
                    onValueChange = { specialty = it },
                    label = { Text("النشاط أو التخصص الكشفي") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات إدارية") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!validationError.isNullOrBlank()) {
                    Text(validationError ?: "", color = StatusAbsent, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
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
                            specialty = specialty.trim(),
                            notes = notes.trim(),
                            photoUrl = photoUrl
                        )
                    )
                }
            ) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun ScoutProfileDialog(
    scout: Scout,
    user: UserAccount,
    attendance: List<AttendanceRecord>,
    payments: List<FundPayment>,
    activities: List<ScoutActivity>,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onToggleArchive: () -> Unit,
    onTransfer: () -> Unit
) {
    val age = FormatUtils.calculateAge(scout.birthDate)
    val presentCount = attendance.count { it.status == "present" }
    val rate = if (attendance.isNotEmpty()) (presentCount * 100) / attendance.size else 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScoutAvatar(photoUrl = scout.photoUrl, name = scout.fullName, size = 44.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(scout.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("${scout.scoutCode} • ${scout.groupName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text("العمر: $age سنة   |   الميلاد: ${scout.birthDate}", style = MaterialTheme.typography.bodyMedium)
                Text("تاريخ الانضمام: ${scout.joinDate}   |   المستوى: ${scout.parsedLevel.arabicLabel}", style = MaterialTheme.typography.bodyMedium)
                if (scout.phone.isNotBlank()) Text("الهاتف: ${scout.phone}", style = MaterialTheme.typography.bodyMedium)
                if (scout.guardianName.isNotBlank()) Text("ولي الأمر: ${scout.guardianName} (${scout.guardianPhone})", style = MaterialTheme.typography.bodyMedium)
                if (scout.specialty.isNotBlank()) Text("التخصص: ${scout.specialty}", style = MaterialTheme.typography.bodyMedium)
                if (scout.notes.isNotBlank()) Text("ملاحظات: ${scout.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("ملخص السجل والأرشيف الكشفي", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text("• الحضور والغياب: ${attendance.size} اجتماع (نسبة الالتزام $rate%)", style = MaterialTheme.typography.bodySmall)
                Text("• الأنشطة المشارك فيها: ${activities.size} نشاط", style = MaterialTheme.typography.bodySmall)
                if (user.parsedRole.canManageFund) {
                    val paidSum = payments.filter { it.status == "paid" || it.status == "partial" }.sumOf { it.amountIqd }
                    Text("• الاشتراكات المسددة: ${payments.size} سجل (${FormatUtils.formatIqd(paidSum)})", style = MaterialTheme.typography.bodySmall)
                }
                if (scout.previousGroups.isNotEmpty()) {
                    Text("• الفرق السابقة: ${scout.previousGroups.joinToString("، ")}", style = MaterialTheme.typography.bodySmall)
                }
                if (scout.transferDates.isNotEmpty()) {
                    Text("• سجل النقل: ${scout.transferDates.joinToString(" | ")}", style = MaterialTheme.typography.bodySmall)
                }
                if (scout.previousLevels.isNotEmpty()) {
                    Text("• المستويات السابقة: ${scout.previousLevels.joinToString("، ")}", style = MaterialTheme.typography.bodySmall)
                }

                if (user.parsedRole.canManageScouts) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onToggleArchive, modifier = Modifier.weight(1f)) {
                            Icon(if (scout.archived) Icons.Rounded.Unarchive else Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (scout.archived) "استعادة" else "أرشفة", maxLines = 1)
                        }
                        if (user.parsedRole.canViewAllGroups) {
                            OutlinedButton(onClick = onTransfer, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("نقل فرقة", maxLines = 1)
                            }
                        }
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
