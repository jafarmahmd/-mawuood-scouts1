package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.SCOUT_ACTIVITY_TYPES
import com.example.data.model.Scout
import com.example.data.model.ScoutActivity
import com.example.data.model.UserAccount
import com.example.data.util.FormatUtils
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatusPill
import com.example.ui.theme.ScoutGreenPrimary
import com.example.ui.theme.StatusAbsent
import com.example.ui.theme.StatusExcused
import com.example.ui.theme.StatusPending

@Composable
fun ActivitiesScreen(
    user: UserAccount,
    activeGroupId: String,
    scouts: List<Scout>,
    activities: List<ScoutActivity>,
    onSaveActivity: (ScoutActivity, Boolean) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(false) }
    var editingActivity by remember { mutableStateOf<ScoutActivity?>(null) }
    var viewingActivity by remember { mutableStateOf<ScoutActivity?>(null) }

    val groupScouts = remember(scouts, activeGroupId) {
        scouts.filter { !it.archived && it.groupId == activeGroupId }
    }
    val filtered = remember(activities, search) {
        activities.filter { a ->
            search.isBlank() ||
                a.title.contains(search, ignoreCase = true) ||
                a.activityType.contains(search, ignoreCase = true) ||
                a.location.contains(search, ignoreCase = true)
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingActivity = null; showEditor = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_activity_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "إضافة نشاط كشفي")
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
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("ابحث عن نشاط بالاسم أو النوع أو المكان...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "بحث") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.EventAvailable,
                    title = "لا توجد أنشطة مسجلة",
                    subtitle = "أضف أول نشاط وحدّد أسماء الكشافين المشاركين مباشرة عبر مربعات الاختيار."
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(filtered, key = { it.id }) { act ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewingActivity = act }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(act.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    StatusPill(
                                        text = if (act.archived) "مؤرشف" else act.activityType,
                                        color = if (act.archived) StatusExcused else ScoutGreenPrimary
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("${act.location}  •  ${act.activityDate} (${act.startTime} - ${act.endTime})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.People, contentDescription = null, tint = StatusPending, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("المشاركون: ${act.participantIds.size} كشاف", style = MaterialTheme.typography.labelMedium, color = StatusPending)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        ActivityEditorDialog(
            initial = editingActivity,
            groupId = activeGroupId,
            groupScouts = groupScouts,
            onDismiss = { showEditor = false },
            onSave = { act ->
                onSaveActivity(act, editingActivity == null)
                showEditor = false
            }
        )
    }

    viewingActivity?.let { act ->
        AlertDialog(
            onDismissRequest = { viewingActivity = null },
            title = { Text(act.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text("النوع: ${act.activityType}", style = MaterialTheme.typography.bodyMedium)
                    Text("المكان: ${act.location}", style = MaterialTheme.typography.bodyMedium)
                    Text("التاريخ: ${act.activityDate}  |  الوقت: ${act.startTime} - ${act.endTime}", style = MaterialTheme.typography.bodyMedium)
                    if (act.description.isNotBlank()) Text("الوصف: ${act.description}", style = MaterialTheme.typography.bodySmall)
                    if (act.notes.isNotBlank()) Text("ملاحظات: ${act.notes}", style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("قائمة المشاركين (${act.participantNames.size}):", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (act.participantNames.isEmpty()) {
                        Text("لم يُحدَّد مشاركون بعد.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text(act.participantNames.joinToString(" • "), style = MaterialTheme.typography.bodySmall)
                    }
                    if (user.parsedRole.canManageScouts && !act.archived) {
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = {
                            onSaveActivity(act.copy(status = "archived"), false)
                            viewingActivity = null
                        }) {
                            Icon(Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("أرشفة النشاط")
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    editingActivity = act
                    viewingActivity = null
                    showEditor = true
                }) { Text("تعديل") }
            },
            dismissButton = { TextButton(onClick = { viewingActivity = null }) { Text("إغلاق") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActivityEditorDialog(
    initial: ScoutActivity?,
    groupId: String,
    groupScouts: List<Scout>,
    onDismiss: () -> Unit,
    onSave: (ScoutActivity) -> Unit
) {
    var activityType by remember { mutableStateOf(initial?.activityType ?: SCOUT_ACTIVITY_TYPES.first()) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var location by remember { mutableStateOf(initial?.location ?: "") }
    var date by remember { mutableStateOf(initial?.activityDate ?: FormatUtils.todayIso()) }
    var startTime by remember { mutableStateOf(initial?.startTime ?: "15:00") }
    var endTime by remember { mutableStateOf(initial?.endTime ?: "18:00") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var typeExpanded by remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateListOf<String>().apply { addAll(initial?.participantIds ?: emptyList()) } }
    val photos = remember { mutableStateListOf<String>().apply { addAll(initial?.photoUrls ?: emptyList()) } }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(5)) { uris: List<Uri> ->
        uris.forEach { if (photos.size < 10) photos.add(it.toString()) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "إضافة نشاط كشفي" else "تعديل النشاط") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                ExposedDropdownMenuBox(expanded = typeExpanded, onExpandedChange = { typeExpanded = !typeExpanded }) {
                    OutlinedTextField(
                        value = activityType,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("نوع النشاط") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                        SCOUT_ACTIVITY_TYPES.forEach { t ->
                            DropdownMenuItem(text = { Text(t) }, onClick = { activityType = t; typeExpanded = false })
                        }
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("اسم النشاط *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("مكان النشاط *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("تاريخ النشاط") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = startTime, onValueChange = { startTime = it }, label = { Text("البداية") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = endTime, onValueChange = { endTime = it }, label = { Text("النهاية") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("وصف النشاط") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات إضافية") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("إرفاق صور النشاط (${photos.size})")
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("المشاركون (${selectedIds.size}):", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (groupScouts.isNotEmpty()) {
                        TextButton(onClick = {
                            if (selectedIds.size == groupScouts.size) selectedIds.clear()
                            else {
                                selectedIds.clear()
                                selectedIds.addAll(groupScouts.map { it.id })
                            }
                        }) {
                            Text(if (selectedIds.size == groupScouts.size) "إلغاء الكل" else "تحديد الكل")
                        }
                    }
                }
                if (groupScouts.isEmpty()) {
                    Text("لا يوجد كشافون نشطون في الفرقة حالياً.", style = MaterialTheme.typography.bodySmall, color = StatusExcused)
                } else {
                    groupScouts.forEach { scout ->
                        val checked = scout.id in selectedIds
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (checked) selectedIds.remove(scout.id) else selectedIds.add(scout.id)
                                }
                                .padding(vertical = 2.dp)
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    if (isChecked && scout.id !in selectedIds) selectedIds.add(scout.id)
                                    if (!isChecked) selectedIds.remove(scout.id)
                                }
                            )
                            Text(scout.fullName, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg ?: "", color = StatusAbsent, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().length < 2 || location.trim().isEmpty()) {
                        errorMsg = "يرجى إدخال اسم ومكان النشاط."
                        return@Button
                    }
                    val selectedScouts = groupScouts.filter { it.id in selectedIds }
                    onSave(
                        (initial ?: ScoutActivity()).copy(
                            groupId = groupId,
                            activityType = activityType,
                            title = title.trim(),
                            location = location.trim(),
                            activityDate = date.trim(),
                            startTime = startTime.trim(),
                            endTime = endTime.trim(),
                            description = description.trim(),
                            notes = notes.trim(),
                            participantIds = selectedScouts.map { it.id },
                            participantNames = selectedScouts.map { it.fullName },
                            photoUrls = photos.toList()
                        )
                    )
                }
            ) { Text("حفظ النشاط") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
