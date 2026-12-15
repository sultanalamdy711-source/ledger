package com.sultan.ledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sultan.ledger.LedgerViewModel
import com.sultan.ledger.data.CustomerSummary
import com.sultan.ledger.data.startOfToday

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: LedgerViewModel, onOpen: (Long) -> Unit) {
    val list by vm.summaries.collectAsStateWithLifecycle()
    val currency by vm.currency.collectAsStateWithLifecycle()
    val due by vm.dueInfo.collectAsStateWithLifecycle()

    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var showAdd by remember { mutableStateOf(false) }
    var sort by rememberSaveable { mutableIntStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }

    val now = System.currentTimeMillis()
    val overdueMs = 30L * 86_400_000L
    val today = startOfToday()
    // Overdue: an unpaid debt is past its due date; without due dates, 30 days of inactivity
    val isOverdue: (CustomerSummary) -> Boolean = { c ->
        val info = due[c.id]
        if (info != null && info.nextDue != null) {
            info.overdueAmount > 0
        } else {
            val last = c.lastActivity
            c.balance > 0 && last != null && now - last > overdueMs
        }
    }

    val total = list.filter { it.balance > 0 }.sumOf { it.balance }
    val overdueCount = list.count { isOverdue(it) }
    val shown = list
        .filter { c ->
            val okFilter = when (filter) {
                1 -> c.balance > 0
                2 -> isOverdue(c)
                3 -> c.balance == 0L
                else -> true
            }
            val q = query.trim()
            okFilter && (q.isEmpty() || c.name.contains(q, ignoreCase = true) || c.phone.contains(q))
        }
        .let { filtered ->
            when (sort) {
                1 -> filtered.sortedBy { it.name.lowercase() }
                2 -> filtered.sortedByDescending { it.lastActivity ?: 0L }
                else -> filtered.sortedByDescending { it.balance }
            }
        }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp),
        topBar = {
            TopAppBar(
                title = {
                    if (searching) {
                        TextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("ابحث عن عميل") },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            )
                        )
                    } else {
                        Text("دفتر الديون", fontWeight = FontWeight.Bold)
                    }
                },
                actions = {
                    IconButton(onClick = {
                        if (searching) {
                            query = ""
                        }
                        searching = !searching
                    }) {
                        Icon(
                            if (searching) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = "بحث"
                        )
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "ترتيب")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            listOf("الأعلى دينًا", "الاسم", "الأحدث حركة").forEachIndexed { index, label ->
                                DropdownMenuItem(
                                    text = { Text(if (sort == index) "$label  ✓" else label) },
                                    onClick = {
                                        sort = index
                                        menuOpen = false
                                    }
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("عميل جديد") },
                containerColor = Emerald,
                contentColor = Color.White
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { SummaryCard(total, list.size, overdueCount, currency) }
            item { FilterRow(filter) { filter = it } }
            if (shown.isEmpty()) {
                item { EmptyState(list.isEmpty()) }
            }
            items(shown, key = { it.id }) { c ->
                CustomerRow(c, currency, dueLabel(due[c.id], c.balance, today), isOverdue(c)) { onOpen(c.id) }
            }
        }
    }

    if (showAdd) {
        CustomerDialog(
            title = "عميل جديد",
            initialName = "",
            initialPhone = "",
            onDismiss = { showAdd = false },
            onSave = { name, phone ->
                showAdd = false
                vm.addCustomer(name, phone) { id -> onOpen(id) }
            }
        )
    }

}

@Composable
private fun SummaryCard(total: Long, count: Int, overdue: Int, currency: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Emerald),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(20.dp)) {
            Text("إجمالي الديون لك", color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Text(
                formatMoney(total, currency),
                color = Color.White,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatBox("عدد العملاء", count.toString(), Modifier.weight(1f))
                StatBox("متأخرون", overdue.toString(), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier) {
    Column(
        modifier
            .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
        Text(value, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun FilterRow(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf("الكل", "عليهم ديون", "متأخرون", "مسددون").forEachIndexed { index, label ->
            FilterChip(
                selected = selected == index,
                onClick = { onSelect(index) },
                label = { Text(label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Emerald,
                    selectedLabelColor = Color.White
                )
            )
        }
    }
}

@Composable
private fun EmptyState(noCustomers: Boolean) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            if (noCustomers) "لا يوجد عملاء بعد" else "لا توجد نتائج",
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (noCustomers) "اضغط \"عميل جديد\" لتبدأ تسجيل الديون" else "جرّب تغيير الفلتر أو البحث",
            color = Dim,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun CustomerRow(
    c: CustomerSummary,
    currency: String,
    dueText: String?,
    overdue: Boolean,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(c.name)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    c.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (dueText != null) {
                    Text(
                        dueText,
                        color = if (overdue) DebtRed else Color(0xFFB45309),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Text(daysAgoText(c.lastActivity), color = Dim, fontSize = 12.sp)
                }
            }
            BalanceText(c.balance, currency)
        }
    }
}

@Composable
fun Avatar(name: String) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.trim().take(1),
            color = Emerald,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )
    }
}

@Composable
fun BalanceText(balance: Long, currency: String) {
    val text: String
    val color: Color
    when {
        balance > 0 -> {
            text = formatMoney(balance, currency)
            color = DebtRed
        }
        balance < 0 -> {
            text = "له " + formatMoney(-balance, currency)
            color = PaidGreen
        }
        else -> {
            text = "مسدد"
            color = Dim
        }
    }
    Text(text, color = color, fontWeight = FontWeight.Bold, fontSize = 16.sp)
}

@Composable
fun CustomerDialog(
    title: String,
    initialName: String,
    initialPhone: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var phone by remember { mutableStateOf(initialPhone) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("الاسم") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("رقم الجوال (اختياري)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, phone) }, enabled = name.isNotBlank()) {
                Text("حفظ")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
