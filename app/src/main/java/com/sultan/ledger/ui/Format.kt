package com.sultan.ledger.ui

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatMoney(value: Long, currency: String): String {
    val number = NumberFormat.getInstance(Locale.US).format(value)
    return "$number $currency"
}

fun formatDate(ts: Long): String =
    SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date(ts))

fun daysAgoText(ts: Long?): String {
    if (ts == null) return "لا توجد حركات"
    val days = ((System.currentTimeMillis() - ts) / 86_400_000L).toInt()
    return when {
        days <= 0 -> "آخر حركة: اليوم"
        days == 1 -> "آخر حركة: أمس"
        days == 2 -> "آخر حركة: قبل يومين"
        days <= 10 -> "آخر حركة: قبل $days أيام"
        else -> "آخر حركة: قبل $days يومًا"
    }
}

// Turns Arabic-Indic digits into western digits and keeps digits only
fun normalizeDigits(input: String): String {
    val sb = StringBuilder()
    for (c in input) {
        when (c) {
            in '0'..'9' -> sb.append(c)
            in '\u0660'..'\u0669' -> sb.append('0' + (c - '\u0660'))
            in '\u06F0'..'\u06F9' -> sb.append('0' + (c - '\u06F0'))
        }
    }
    return sb.toString()
}
