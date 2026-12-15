package com.sultan.ledger.data

import java.util.Calendar

data class DueInfo(
    val nextDue: Long?,       // earliest due date among debts that are still unpaid
    val overdueAmount: Long   // unpaid amount whose due date is before today
)

fun startOfToday(): Long {
    val cal = Calendar.getInstance()
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

// Payments are applied to the oldest debts first (FIFO).
fun computeDue(txns: List<LedgerTxn>, todayStart: Long): DueInfo {
    var payments = 0L
    for (t in txns) {
        if (!t.isDebt) payments += t.amount
    }
    var nextDue: Long? = null
    var overdue = 0L
    val debts = txns.filter { it.isDebt }.sortedWith(compareBy({ it.date }, { it.id }))
    for (d in debts) {
        var outstanding = d.amount
        if (payments > 0) {
            val used = minOf(payments, outstanding)
            outstanding -= used
            payments -= used
        }
        if (outstanding > 0) {
            val due = d.dueDate
            if (due != null) {
                if (nextDue == null || due < nextDue) {
                    nextDue = due
                }
                if (due < todayStart) {
                    overdue += outstanding
                }
            }
        }
    }
    return DueInfo(nextDue, overdue)
}
