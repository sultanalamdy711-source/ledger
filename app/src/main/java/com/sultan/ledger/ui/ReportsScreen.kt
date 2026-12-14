package com.sultan.ledger.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sultan.ledger.LedgerViewModel
import com.sultan.ledger.data.LedgerTxn

private class MonthStat(val offset: Int, val debts: Long, val payments: Long)

private fun statFor(txns: List<LedgerTxn>, offset: Int): MonthStat {
    val from = monthStart(offset)
    val to = monthStart(offset + 1)
    var debts = 0L
    var payments = 0L
    for (t in txns) {
        if (t.date >= from && t.date < to) {
            if (t.isDebt) debts += t.amount else payments += t.amount
        }
    }
    return MonthStat(offset, debts, payments)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(vm: LedgerViewModel) {
    val txns by vm.allTxns.collectAsStateWithLifecycle()
    val summaries by vm.summaries.collectAsStateWithLifecycle()
    val currency by vm.currency.collectAsStateWithLifecycle()

    var offset by rememberSaveable { mutableIntStateOf(0) }

    val current = remember(txns, offset) { statFor(txns, offset) }
    val months = remember(txns, offset) { (-5..0).map { statFor(txns, offset + it) } }
    val topDebtors = summaries.filter { it.balance > 0 }.sortedByDescending { it.balance }.take(5)
    val rate = if (current.debts > 0) {
        minOf(100, (current.payments * 100 / current.debts).toInt())
    } else if (current.payments > 0) {
        100
    } else {
        0
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp),
        topBar = {
            TopAppBar(
                title = { Text("التقارير", fontWeight = FontWeight.Bold) },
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
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp, end = 16.dp, bottom = 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { offset -= 1 }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "الشهر السابق")
                    }
                    Text(monthTitle(offset), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    IconButton(onClick = { if (offset < 0) offset += 1 }, enabled = offset < 0) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "الشهر التالي")
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MiniStat("ديون جديدة", formatMoney(current.debts, currency), DebtRed, Modifier.weight(1f))
                    MiniStat("دفعات مستلمة", formatMoney(current.payments, currency), PaidGreen, Modifier.weight(1f))
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("نسبة التحصيل", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.height(12.dp))
                        Donut(current.payments, current.debts, rate)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            LegendDot(PaidGreen, "المحصّل")
                            LegendDot(DebtRed, "ديون الشهر")
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("آخر 6 أشهر", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.height(12.dp))
                        BarChart(months)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally)
                        ) {
                            LegendDot(DebtRed, "ديون")
                            LegendDot(PaidGreen, "دفعات")
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("أكثر العملاء مديونية", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        if (topDebtors.isEmpty()) {
                            Text("لا توجد ديون مستحقة", color = Dim)
                        } else {
                            val max = topDebtors[0].balance.toFloat()
                            for (c in topDebtors) {
                                Column {
                                    Row(Modifier.fillMaxWidth()) {
                                        Text(c.name, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                                        Text(formatMoney(c.balance, currency), color = DebtRed, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { c.balance.toFloat() / max },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp),
                                        color = DebtRed,
                                        trackColor = Color(0xFFFEE2E2)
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

@Composable
private fun MiniStat(label: String, value: String, color: Color, modifier: Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(label, color = Dim, fontSize = 12.sp)
            Spacer(Modifier.height(4.dp))
            Text(value, color = color, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(10.dp)) { drawCircle(color) }
        Spacer(Modifier.width(6.dp))
        Text(label, color = Dim, fontSize = 13.sp)
    }
}

@Composable
private fun Donut(paid: Long, debts: Long, rate: Int) {
    Box(Modifier.size(160.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(160.dp)) {
            val stroke = 20.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = Color(0xFFE5E7EB),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke)
            )
            val total = paid + debts
            if (total > 0) {
                val paidFrac = if (debts > 0) minOf(1f, paid.toFloat() / debts.toFloat()) else 1f
                // red ring = the month's debts, green arc on top = share already collected
                drawArc(
                    color = DebtRed,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke)
                )
                if (paidFrac > 0f) {
                    drawArc(
                        color = PaidGreen,
                        startAngle = -90f,
                        sweepAngle = 360f * paidFrac,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Butt)
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$rate%", fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("تحصيل", color = Dim, fontSize = 12.sp)
        }
    }
}

@Composable
private fun BarChart(months: List<MonthStat>) {
    val maxValue = maxOf(1L, months.maxOf { maxOf(it.debts, it.payments) })
    Column {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            val slot = size.width / months.size
            val barW = minOf(slot * 0.28f, 18.dp.toPx())
            val gap = 4.dp.toPx()
            val bottom = size.height
            for (i in months.indices) {
                val m = months[i]
                val cx = slot * i + slot / 2
                val debtH = size.height * m.debts / maxValue
                val payH = size.height * m.payments / maxValue
                val radius = CornerRadius(barW / 2, barW / 2)
                if (m.debts > 0) {
                    drawRoundRect(
                        color = DebtRed,
                        topLeft = Offset(cx - gap / 2 - barW, bottom - maxOf(debtH, barW)),
                        size = Size(barW, maxOf(debtH, barW)),
                        cornerRadius = radius
                    )
                }
                if (m.payments > 0) {
                    drawRoundRect(
                        color = PaidGreen,
                        topLeft = Offset(cx + gap / 2, bottom - maxOf(payH, barW)),
                        size = Size(barW, maxOf(payH, barW)),
                        cornerRadius = radius
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            for (m in months) {
                Text(
                    monthShort(m.offset),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    color = Dim,
                    fontSize = 11.sp
                )
            }
        }
    }
}
