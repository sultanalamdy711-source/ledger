package com.sultan.ledger.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sultan.ledger.LedgerViewModel
import com.sultan.ledger.data.Customer
import com.sultan.ledger.data.LedgerTxn
import com.sultan.ledger.data.startOfToday
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerScreen(vm: LedgerViewModel, id: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val customerFlow = remember(id) { vm.customer(id) }
    val txnFlow = remember(id) { vm.txns(id) }
    val customer by customerFlow.collectAsStateWithLifecycle(initialValue = null)
    val txns by txnFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val currency by vm.currency.collectAsStateWithLifecycle()
    val countryCode by vm.countryCode.collectAsStateWithLifecycle()
    val shopName by vm.shopName.collectAsStateWithLifecycle()
    val dueMap by vm.dueInfo.collectAsStateWithLifecycle()

    var sheet by remember { mutableStateOf<Boolean?>(null) } // null = closed, true = debt, false = payment
    var showReminder by remember { mutableStateOf(false) }
    var confirmDeleteCustomer by remember { mutableStateOf(false) }
    var showEdit by remember { mutableStateOf(false) }
    var txnToDelete by remember { mutableStateOf<LedgerTxn?>(null) }
    var receiptFor by remember { mutableStateOf<LedgerTxn?>(null) }

    val balance = txns.sumOf { if (it.isDebt) it.amount else -it.amount }
    val c = customer
    val name = c?.name ?: ""
    val phone = c?.phone ?: ""

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(name, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    if (phone.isNotBlank()) {
                        IconButton(onClick = {
                            safeStart(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone.trim())))
                        }) {
                            Icon(Icons.Default.Call, contentDescription = "اتصال")
                        }
                    }
                    IconButton(onClick = { showEdit = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "تعديل العميل")
                    }
                    IconButton(onClick = { confirmDeleteCustomer = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "حذف العميل")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                BalanceCard(
                    dueText = dueLabel(dueMap[id], balance, startOfToday()),
                    overdue = (dueMap[id]?.overdueAmount ?: 0L) > 0,
                    balance = balance,
                    currency = currency,
                    canRemind = balance > 0 && phone.isNotBlank(),
                    onRemind = { showReminder = true }
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = { sheet = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        border = BorderStroke(1.dp, DebtRed),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DebtRed)
                    ) { Text("تسجيل دين", fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = { sheet = false },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PaidGreen)
                    ) { Text("تسجيل دفعة", fontWeight = FontWeight.Bold) }
                }
            }
            if (txns.isEmpty()) {
                item {
                    Text(
                        "لا توجد حركات بعد",
                        color = Dim,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            } else {
                item { Text("الحركات", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                items(txns, key = { it.id }) { t ->
                    TxnRow(
                        t = t,
                        currency = currency,
                        onDelete = { txnToDelete = t },
                        onReceipt = if (t.isDebt) null else ({ receiptFor = t })
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (c != null) {
                                    scope.launch {
                                        val file = withContext(Dispatchers.IO) {
                                            PdfExporter.createStatement(context, c, txns, balance, currency, shopName)
                                        }
                                        sharePdf(context, file)
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("كشف PDF")
                        }
                        OutlinedButton(
                            onClick = {
                                if (c != null) {
                                    shareText(context, statementText(c, txns, balance, currency))
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                        ) { Text("مشاركة نصية") }
                    }
                }
            }
        }
    }

    sheet?.let { isDebt ->
        TxnSheet(
            isDebt = isDebt,
            currency = currency,
            onDismiss = { sheet = null },
            onSave = { amount, note, date, dueDate ->
                vm.addTxn(id, amount, isDebt, note, date, dueDate) { saved ->
                    if (!saved.isDebt) {
                        receiptFor = saved
                    }
                }
                sheet = null
            }
        )
    }

    receiptFor?.let { t ->
        AlertDialog(
            onDismissRequest = { receiptFor = null },
            title = { Text("سند قبض") },
            text = { Text("دفعة بمبلغ " + formatMoney(t.amount, currency) + ". هل تريد إنشاء سند قبض ومشاركته مع العميل؟") },
            confirmButton = {
                TextButton(onClick = {
                    receiptFor = null
                    if (c != null) {
                        scope.launch {
                            val all = if (txns.any { it.id == t.id }) txns else txns + t
                            val after = all
                                .filter { it.date < t.date || (it.date == t.date && it.id <= t.id) }
                                .sumOf { if (it.isDebt) it.amount else -it.amount }
                            val file = withContext(Dispatchers.IO) {
                                PdfExporter.createReceipt(context, c, t, after, currency, shopName)
                            }
                            sharePdf(context, file)
                        }
                    }
                }) { Text("مشاركة السند") }
            },
            dismissButton = { TextButton(onClick = { receiptFor = null }) { Text("لاحقًا") } }
        )
    }

    if (showEdit && c != null) {
        CustomerDialog(
            title = "تعديل العميل",
            initialName = c.name,
            initialPhone = c.phone,
            onDismiss = { showEdit = false },
            onSave = { newName, newPhone ->
                showEdit = false
                vm.updateCustomer(id, newName, newPhone)
            }
        )
    }

    if (showReminder) {
        val message = reminderText(name, balance, currency)
        AlertDialog(
            onDismissRequest = { showReminder = false },
            title = { Text("إرسال تذكير") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = {
                    showReminder = false
                    val number = whatsappNumber(phone, countryCode)
                    safeStart(
                        context,
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://wa.me/" + number + "?text=" + Uri.encode(message))
                        )
                    )
                }) { Text("واتساب") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showReminder = false
                        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + phone.trim()))
                        intent.putExtra("sms_body", message)
                        safeStart(context, intent)
                    }) { Text("رسالة نصية") }
                    TextButton(onClick = { showReminder = false }) { Text("إلغاء") }
                }
            }
        )
    }

    if (confirmDeleteCustomer) {
        AlertDialog(
            onDismissRequest = { confirmDeleteCustomer = false },
            title = { Text("حذف العميل؟") },
            text = { Text("سيتم حذف العميل وكل حركاته نهائيًا.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteCustomer = false
                    vm.deleteCustomer(id)
                    onBack()
                }) { Text("حذف", color = DebtRed) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteCustomer = false }) { Text("إلغاء") } }
        )
    }

    txnToDelete?.let { t ->
        AlertDialog(
            onDismissRequest = { txnToDelete = null },
            title = { Text("حذف الحركة؟") },
            text = { Text(formatMoney(t.amount, currency) + "  " + formatDate(t.date)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteTxn(t)
                    txnToDelete = null
                }) { Text("حذف", color = DebtRed) }
            },
            dismissButton = { TextButton(onClick = { txnToDelete = null }) { Text("إلغاء") } }
        )
    }
}

@Composable
private fun BalanceCard(
    dueText: String?,
    overdue: Boolean,
    balance: Long,
    currency: String,
    canRemind: Boolean,
    onRemind: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                when {
                    balance > 0 -> "الرصيد المستحق عليه"
                    balance < 0 -> "له رصيد عندك"
                    else -> "الحساب مسدد"
                },
                color = Dim,
                fontSize = 14.sp
            )
            Spacer(Modifier.height(4.dp))
            val shown = if (balance < 0) -balance else balance
            Text(
                formatMoney(shown, currency),
                color = if (balance > 0) DebtRed else if (balance < 0) PaidGreen else Dim,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold
            )
            if (dueText != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    dueText,
                    color = if (overdue) DebtRed else Color(0xFFB45309),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            if (canRemind) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = onRemind) { Text("إرسال تذكير") }
            }
        }
    }
}

@Composable
private fun TxnRow(
    t: LedgerTxn,
    currency: String,
    onDelete: () -> Unit,
    onReceipt: (() -> Unit)?
) {
    val color = if (t.isDebt) DebtRed else PaidGreen
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(color.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(if (t.isDebt) "+" else "−", color = color, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    t.note.ifBlank { if (t.isDebt) "دين" else "دفعة" },
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Text(formatDate(t.date), color = Dim, fontSize = 12.sp)
                val due = t.dueDate
                if (t.isDebt && due != null) {
                    Text("يستحق " + formatDate(due), color = Color(0xFFB45309), fontSize = 12.sp)
                }
            }
            Text(formatMoney(t.amount, currency), color = color, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            if (onReceipt != null) {
                IconButton(onClick = onReceipt) {
                    Icon(Icons.Default.Share, contentDescription = "سند قبض", tint = Emerald)
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = Dim)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TxnSheet(
    isDebt: Boolean,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (Long, String, Long, Long?) -> Unit
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var picker by remember { mutableIntStateOf(0) } // 0 = closed, 1 = transaction date, 2 = due date
    var dueChoice by remember { mutableIntStateOf(0) } // 0 none, 1 week, 2 two weeks, 3 month, 4 custom
    var customDue by remember { mutableLongStateOf(0L) }
    val dueDate: Long? = when (dueChoice) {
        1 -> addDays(dateMillis, 7)
        2 -> addDays(dateMillis, 14)
        3 -> addDays(dateMillis, 30)
        4 -> customDue
        else -> null
    }
    val amount = amountText.toLongOrNull() ?: 0L

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                if (isDebt) "تسجيل دين" else "تسجيل دفعة",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = normalizeDigits(it).take(12) },
                label = { Text("المبلغ ($currency)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            if (amount > 0) {
                Text(
                    formatMoney(amount, currency),
                    color = if (isDebt) DebtRed else PaidGreen,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp
                )
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("ملاحظة (اختياري)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                "التاريخ: " + formatDate(dateMillis) + "   (اضغط للتغيير)",
                color = Emerald,
                fontSize = 14.sp,
                modifier = Modifier.clickable { picker = 1 }
            )
            if (isDebt) {
                Text("تاريخ الاستحقاق (اختياري)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val labels = listOf(
                        "بدون",
                        "بعد أسبوع",
                        "بعد أسبوعين",
                        "بعد شهر",
                        if (dueChoice == 4) formatDate(customDue) else "تاريخ محدد"
                    )
                    labels.forEachIndexed { index, label ->
                        FilterChip(
                            selected = dueChoice == index,
                            onClick = {
                                if (index == 4) {
                                    picker = 2
                                } else {
                                    dueChoice = index
                                }
                            },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Emerald,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }
            Button(
                onClick = { onSave(amount, note, dateMillis, dueDate) },
                enabled = amount > 0,
                colors = ButtonDefaults.buttonColors(containerColor = Emerald),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) { Text("حفظ", fontWeight = FontWeight.Bold) }
        }
    }

    if (picker != 0) {
        val initial = if (picker == 1) dateMillis else (if (customDue > 0L) customDue else addDays(dateMillis, 7))
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = toUtcMidnight(initial))
        DatePickerDialog(
            onDismissRequest = { picker = 0 },
            confirmButton = {
                TextButton(onClick = {
                    val picked = pickerState.selectedDateMillis
                    if (picked != null) {
                        val local = fromUtcMidnightToLocalNoon(picked)
                        if (picker == 1) {
                            dateMillis = local
                        } else {
                            customDue = local
                            dueChoice = 4
                        }
                    }
                    picker = 0
                }) { Text("تم") }
            },
            dismissButton = { TextButton(onClick = { picker = 0 }) { Text("إلغاء") } }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

private fun safeStart(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        // no app can handle it
    }
}

private fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND)
    send.type = "text/plain"
    send.putExtra(Intent.EXTRA_TEXT, text)
    safeStart(context, Intent.createChooser(send, "مشاركة كشف الحساب"))
}

private fun sharePdf(context: Context, file: java.io.File) {
    val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
    val send = Intent(Intent.ACTION_SEND)
    send.type = "application/pdf"
    send.putExtra(Intent.EXTRA_STREAM, uri)
    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    safeStart(context, Intent.createChooser(send, "مشاركة كشف الحساب"))
}

private fun reminderText(name: String, balance: Long, currency: String): String =
    "السلام عليكم " + name + "، نذكّرك بأن عليك مبلغ " + formatMoney(balance, currency) +
        ". نرجو السداد في أقرب وقت. شكرًا لك."

private fun whatsappNumber(phone: String, countryCode: String): String {
    var p = normalizeDigits(phone)
    if (p.startsWith("00")) {
        p = p.drop(2)
    } else if (p.startsWith("0")) {
        p = countryCode + p.drop(1)
    } else if (p.length <= 9 && countryCode.isNotEmpty()) {
        p = countryCode + p
    }
    return p
}

private fun statementText(c: Customer, txns: List<LedgerTxn>, balance: Long, currency: String): String {
    val sb = StringBuilder()
    sb.append("كشف حساب: ").append(c.name).append('\n')
    sb.append("التاريخ: ").append(formatDate(System.currentTimeMillis())).append('\n')
    sb.append("الرصيد: ").append(formatMoney(balance, currency)).append('\n')
    sb.append("------------------\n")
    for (t in txns.sortedBy { it.date }) {
        val kind = if (t.isDebt) "دين" else "دفعة"
        sb.append(formatDate(t.date)).append("  ").append(kind).append("  ")
            .append(formatMoney(t.amount, currency))
        if (t.note.isNotBlank()) {
            sb.append("  (").append(t.note).append(")")
        }
        sb.append('\n')
    }
    return sb.toString()
}
