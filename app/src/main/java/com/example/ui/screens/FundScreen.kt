package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.FundExpense
import com.example.data.model.FundPayment
import com.example.data.model.PaymentStatus
import com.example.data.model.Scout
import com.example.data.model.UserAccount
import com.example.data.util.FormatUtils
import com.example.ui.components.EmptyStateView
import com.example.ui.components.StatKpiCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.ScoutGold
import com.example.ui.theme.ScoutGreenPrimary
import com.example.ui.theme.StatusAbsent
import com.example.ui.theme.StatusExcused
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPresent

@Composable
fun FundScreen(
    user: UserAccount,
    activeGroupId: String,
    scouts: List<Scout>,
    payments: List<FundPayment>,
    expenses: List<FundExpense>,
    onRecordPayment: (FundPayment) -> Unit,
    onRecordExpense: (FundExpense) -> Unit
) {
    if (!user.parsedRole.canManageFund) {
        EmptyStateView(
            icon = Icons.Rounded.Lock,
            title = "صندوق الفرقة محمي",
            subtitle = "ليس لدى رتبة «${user.parsedRole.arabicLabel}» صلاحية الاطلاع على المعاملات المالية أو إدارتها."
        )
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedYear by remember { mutableIntStateOf(FormatUtils.currentYear()) }
    var selectedMonth by remember { mutableIntStateOf(0) } // 0 = All year statement
    var showAddPayment by remember { mutableStateOf(false) }
    var showAddExpense by remember { mutableStateOf(false) }
    var correctingPayment by remember { mutableStateOf<FundPayment?>(null) }

    val groupScouts = remember(scouts, activeGroupId) {
        scouts.filter { !it.archived && it.groupId == activeGroupId }
    }
    val filteredPayments = remember(payments, selectedYear, selectedMonth) {
        payments.filter { p -> p.year.toInt() == selectedYear && (selectedMonth == 0 || p.month.toInt() == selectedMonth) }
    }
    val filteredExpenses = remember(expenses, selectedYear, selectedMonth) {
        val monthPrefix = if (selectedMonth > 0) "$selectedYear-${selectedMonth.toString().padStart(2, '0')}" else "$selectedYear-"
        expenses.filter { it.expenseDate.startsWith(monthPrefix) }
    }

    val totalIncome = filteredPayments
        .filter { it.parsedStatus == PaymentStatus.PAID || it.parsedStatus == PaymentStatus.PARTIAL }
        .sumOf { it.amountIqd }
    val totalExpense = filteredExpenses.sumOf { it.amountIqd }
    val balance = totalIncome - totalExpense
    val paidScoutIds = filteredPayments.filter { it.parsedStatus == PaymentStatus.PAID }.map { it.scoutId }.toSet()
    val unpaidCount = (groupScouts.size - paidScoutIds.size).coerceAtLeast(0)

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("الاشتراكات") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("المصروفات") })
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Balance Hero Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.linearGradient(listOf(Color(0xFF073B22), ScoutGreenPrimary)))
                            .padding(18.dp)
                    ) {
                        Column {
                            Text(
                                text = if (selectedMonth == 0) "كشف حساب صندوق الفرقة ($selectedYear)" else "كشف شهر ${FormatUtils.arabicMonths[selectedMonth - 1]} - $selectedYear",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = FormatUtils.formatIqd(balance),
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "الرصيد = مجموع الإيرادات − مجموع المصروفات (سجلات غير قابلة للحذف)",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatKpiCard("الإيرادات", FormatUtils.formatIqd(totalIncome), Icons.Rounded.ArrowDownward, StatusPresent, Modifier.weight(1f), subtitle = "مسدد: ${paidScoutIds.size}")
                    StatKpiCard("المصروفات", FormatUtils.formatIqd(totalExpense), Icons.Rounded.ArrowUpward, StatusAbsent, Modifier.weight(1f), subtitle = "غير مسدد: $unpaidCount")
                }
            }

            // Month Filter Row
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedMonth == 0,
                            onClick = { selectedMonth = 0 },
                            label = { Text("كشف سنوي $selectedYear") }
                        )
                    }
                    items(12) { idx ->
                        val m = idx + 1
                        FilterChip(
                            selected = selectedMonth == m,
                            onClick = { selectedMonth = m },
                            label = { Text("شهر $m") }
                        )
                    }
                }
            }

            // Action Buttons
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { correctingPayment = null; showAddPayment = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("add_payment_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تسجيل اشتراك")
                    }
                    OutlinedButton(
                        onClick = { showAddExpense = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("add_expense_button")
                    ) {
                        Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تسجيل مصروف")
                    }
                }
            }

            if (selectedTab == 0) {
                if (filteredPayments.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            title = "لا توجد اشتراكات مسجلة في هذه الفترة",
                            subtitle = "استخدم زر «تسجيل اشتراك» لتوثيق تسديدات الكشافين من 1,000 إلى 30,000 د.ع."
                        )
                    }
                } else {
                    items(filteredPayments, key = { it.id }) { p ->
                        val stColor = when (p.parsedStatus) {
                            PaymentStatus.PAID -> StatusPresent
                            PaymentStatus.PARTIAL -> StatusExcused
                            PaymentStatus.EXEMPT -> StatusPending
                            PaymentStatus.UNPAID -> StatusAbsent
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
                                    Text(p.scoutName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    val periodDesc = if (p.week == 0L) "شهري كامل (${p.month}/${p.year})" else "الأسبوع ${p.week} (${p.month}/${p.year})"
                                    Text("$periodDesc  •  ${p.paymentDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (p.correctionOfId.isNotBlank()) {
                                        Text("سجل تصحيح موثق للسجل: ${p.correctionOfId}", style = MaterialTheme.typography.labelSmall, color = ScoutGold)
                                    }
                                    if (p.notes.isNotBlank()) {
                                        Text(p.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        StatusPill(p.parsedStatus.arabicLabel, stColor)
                                        StatusPill(FormatUtils.formatIqd(p.amountIqd), ScoutGreenPrimary)
                                    }
                                }
                                TextButton(onClick = { correctingPayment = p; showAddPayment = true }) {
                                    Text("تصحيح")
                                }
                            }
                        }
                    }
                }
            } else {
                if (filteredExpenses.isEmpty()) {
                    item {
                        EmptyStateView(
                            icon = Icons.Rounded.ReceiptLong,
                            title = "لا توجد مصروفات في هذه الفترة",
                            subtitle = "جميع السحوبات والمصروفات تُحفظ دائماً في سجل التدقيق ولا تُحذف."
                        )
                    }
                } else {
                    items(filteredExpenses, key = { it.id }) { e ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(e.reason, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    StatusPill(FormatUtils.formatIqd(e.amountIqd), StatusAbsent)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text("المسؤول: ${e.responsibleName}  •  التاريخ: ${e.expenseDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (e.notes.isNotBlank()) {
                                    Text(e.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddPayment) {
        RecordPaymentDialog(
            groupId = activeGroupId,
            scouts = groupScouts,
            existingPayments = payments,
            correctionOf = correctingPayment,
            onDismiss = { showAddPayment = false; correctingPayment = null },
            onSave = { payment ->
                onRecordPayment(payment)
                showAddPayment = false
                correctingPayment = null
            }
        )
    }

    if (showAddExpense) {
        RecordExpenseDialog(
            groupId = activeGroupId,
            defaultResponsible = user.displayName,
            onDismiss = { showAddExpense = false },
            onSave = { exp ->
                onRecordExpense(exp)
                showAddExpense = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordPaymentDialog(
    groupId: String,
    scouts: List<Scout>,
    existingPayments: List<FundPayment>,
    correctionOf: FundPayment?,
    onDismiss: () -> Unit,
    onSave: (FundPayment) -> Unit
) {
    var selectedScout by remember { mutableStateOf(scouts.firstOrNull { it.id == correctionOf?.scoutId } ?: scouts.firstOrNull()) }
    var yearText by remember { mutableStateOf((correctionOf?.year ?: FormatUtils.currentYear().toLong()).toString()) }
    var month by remember { mutableIntStateOf((correctionOf?.month ?: FormatUtils.currentMonth().toLong()).toInt()) }
    var week by remember { mutableIntStateOf((correctionOf?.week ?: 0L).toInt()) } // 0 = Monthly full
    var amountText by remember { mutableStateOf((correctionOf?.amountIqd ?: 5000L).toString()) }
    var status by remember { mutableStateOf(correctionOf?.parsedStatus ?: PaymentStatus.PAID) }
    var notes by remember { mutableStateOf("") }
    var scoutExpanded by remember { mutableStateOf(false) }
    var monthExpanded by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val yearVal = yearText.toLongOrNull() ?: FormatUtils.currentYear().toLong()
    val candidateKey = selectedScout?.let { "${groupId}_${it.id}_${yearVal}_${month}_${week}" } ?: ""
    val hasDuplicate = correctionOf == null && existingPayments.any { it.periodKey == candidateKey }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (correctionOf != null) "إنشاء سجل تصحيح مالي" else "تسجيل اشتراك كشفي (د.ع)") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                if (scouts.isEmpty()) {
                    Text("لا يوجد كشافون نشطون في هذه الفرقة.", color = StatusExcused)
                } else {
                    ExposedDropdownMenuBox(expanded = scoutExpanded, onExpandedChange = { scoutExpanded = !scoutExpanded }) {
                        OutlinedTextField(
                            value = selectedScout?.fullName ?: "اختر كشافاً",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("اسم الكشاف") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = scoutExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = scoutExpanded, onDismissRequest = { scoutExpanded = false }) {
                            scouts.forEach { s ->
                                DropdownMenuItem(text = { Text(s.fullName) }, onClick = { selectedScout = s; scoutExpanded = false })
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = yearText,
                        onValueChange = { yearText = it },
                        label = { Text("السنة") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    ExposedDropdownMenuBox(expanded = monthExpanded, onExpandedChange = { monthExpanded = !monthExpanded }, modifier = Modifier.weight(1.3f)) {
                        OutlinedTextField(
                            value = "شهر $month",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("الشهر") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = monthExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = monthExpanded, onDismissRequest = { monthExpanded = false }) {
                            (1..12).forEach { m ->
                                DropdownMenuItem(text = { Text(FormatUtils.arabicMonths[m - 1]) }, onClick = { month = m; monthExpanded = false })
                            }
                        }
                    }
                }
                Text("الفترة:", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item { FilterChip(selected = week == 0, onClick = { week = 0 }, label = { Text("شهري كامل") }) }
                    items(4) { i ->
                        val w = i + 1
                        FilterChip(selected = week == w, onClick = { week = w }, label = { Text("أسبوع $w") })
                    }
                }
                if (hasDuplicate) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = StatusExcused, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تنبيه: يوجد اشتراك مسجل مسبقاً لنفس الكشاف والفترة!", style = MaterialTheme.typography.labelSmall, color = StatusExcused)
                    }
                }
                Text("الحالة:", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PaymentStatus.entries) { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.arabicLabel) })
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("المبلغ (1,000 - 30,000 د.ع)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = status != PaymentStatus.EXEMPT && status != PaymentStatus.UNPAID,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات / سبب التصحيح") }, modifier = Modifier.fillMaxWidth())
                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg ?: "", color = StatusAbsent, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedScout != null,
                onClick = {
                    val scout = selectedScout ?: return@Button
                    val amount = if (status == PaymentStatus.EXEMPT || status == PaymentStatus.UNPAID) 0L else (amountText.toLongOrNull() ?: 0L)
                    if ((status == PaymentStatus.PAID || status == PaymentStatus.PARTIAL) && amount !in 1000L..30000L) {
                        errorMsg = "المبلغ يجب أن يكون بين 1,000 و 30,000 دينار عراقي."
                        return@Button
                    }
                    onSave(
                        FundPayment(
                            groupId = groupId,
                            scoutId = scout.id,
                            scoutName = scout.fullName,
                            year = yearVal,
                            month = month.toLong(),
                            week = week.toLong(),
                            amountIqd = amount,
                            status = status.raw,
                            paymentDate = FormatUtils.todayIso(),
                            correctionOfId = correctionOf?.id ?: "",
                            notes = notes.trim()
                        )
                    )
                }
            ) { Text("حفظ العملية") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun RecordExpenseDialog(
    groupId: String,
    defaultResponsible: String,
    onDismiss: () -> Unit,
    onSave: (FundExpense) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var responsible by remember { mutableStateOf(defaultResponsible) }
    var receiptUrl by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) receiptUrl = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تسجيل مصروف / سحب مالي") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("سبب الصرف *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("المبلغ (د.ع) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = responsible, onValueChange = { responsible = it }, label = { Text("اسم المسؤول") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (receiptUrl.isBlank()) "إرفاق صورة إيصال (اختياري)" else "تم اختيار صورة الإيصال ✓")
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("ملاحظات") }, modifier = Modifier.fillMaxWidth())
                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg ?: "", color = StatusAbsent, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toLongOrNull() ?: 0L
                    if (reason.trim().length < 2) {
                        errorMsg = "يرجى ذكر سبب الصرف."
                        return@Button
                    }
                    if (amount < 100L) {
                        errorMsg = "أدخل مبلغاً صحيحاً."
                        return@Button
                    }
                    onSave(
                        FundExpense(
                            groupId = groupId,
                            reason = reason.trim(),
                            amountIqd = amount,
                            expenseDate = FormatUtils.todayIso(),
                            responsibleName = responsible.trim().ifBlank { defaultResponsible },
                            receiptUrl = receiptUrl,
                            notes = notes.trim()
                        )
                    )
                }
            ) { Text("تسجيل المصروف") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
