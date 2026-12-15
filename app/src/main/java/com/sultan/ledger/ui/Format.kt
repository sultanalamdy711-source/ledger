package com.sultan.ledger.ui

import com.sultan.ledger.data.DueInfo
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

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

// Date picker works in UTC midnight; our transactions use local time.
fun toUtcMidnight(localTs: Long): Long {
    val local = Calendar.getInstance()
    local.timeInMillis = localTs
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    utc.clear()
    utc.set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    return utc.timeInMillis
}

fun fromUtcMidnightToLocalNoon(utcTs: Long): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    utc.timeInMillis = utcTs
    val local = Calendar.getInstance()
    local.clear()
    local.set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), 12, 0, 0)
    return local.timeInMillis
}

// Start of a month, `offset` months from the current one (0 = this month, -1 = previous)
fun monthStart(offset: Int): Long {
    val cal = Calendar.getInstance()
    cal.set(Calendar.DAY_OF_MONTH, 1)
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    cal.add(Calendar.MONTH, offset)
    return cal.timeInMillis
}

fun monthTitle(offset: Int): String =
    SimpleDateFormat("MMMM yyyy", Locale("ar")).format(Date(monthStart(offset)))

fun monthShort(offset: Int): String =
    SimpleDateFormat("MMM", Locale("ar")).format(Date(monthStart(offset)))

fun addDays(ts: Long, days: Int): Long {
    val cal = Calendar.getInstance()
    cal.timeInMillis = ts
    cal.add(Calendar.DAY_OF_YEAR, days)
    return cal.timeInMillis
}

// "متأخر 3 يوم" / "يستحق اليوم" / "يستحق 2026/12/20", or null when there is nothing due
fun dueLabel(info: DueInfo?, balance: Long, todayStart: Long): String? {
    if (balance <= 0 || info == null) return null
    val due = info.nextDue ?: return null
    return when {
        due < todayStart -> "متأخر " + ((todayStart - due) / 86_400_000L + 1) + " يوم"
        due < todayStart + 86_400_000L -> "يستحق اليوم"
        else -> "يستحق " + formatDate(due)
    }
}
