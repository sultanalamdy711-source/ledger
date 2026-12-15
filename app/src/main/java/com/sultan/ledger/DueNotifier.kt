package com.sultan.ledger

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sultan.ledger.data.LedgerDb
import com.sultan.ledger.data.computeDue
import com.sultan.ledger.data.startOfToday
import java.util.Calendar
import java.util.concurrent.TimeUnit

object DueScheduler {
    private const val WORK = "due-check"
    const val CHANNEL = "due"

    // Runs once a day around 9:00. replace = true restarts the schedule (used when the user toggles it).
    fun schedule(context: Context, replace: Boolean) {
        val now = Calendar.getInstance()
        val next = Calendar.getInstance()
        next.set(Calendar.HOUR_OF_DAY, 9)
        next.set(Calendar.MINUTE, 0)
        next.set(Calendar.SECOND, 0)
        next.set(Calendar.MILLISECOND, 0)
        if (next.before(now)) {
            next.add(Calendar.DAY_OF_YEAR, 1)
        }
        val delay = next.timeInMillis - now.timeInMillis
        val request = PeriodicWorkRequestBuilder<DueWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK,
            if (replace) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
    }
}

class DueWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val txns = LedgerDb.get(ctx).dao().allTxns()
        val today = startOfToday()
        var dueToday = 0
        var overdue = 0
        for (entry in txns.groupBy { it.customerId }) {
            val info = computeDue(entry.value, today)
            if (info.overdueAmount > 0) {
                overdue++
            } else {
                val next = info.nextDue
                if (next != null && next < today + 86_400_000L) {
                    dueToday++
                }
            }
        }
        if (dueToday + overdue == 0) return Result.success()

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return Result.success()
        }

        val manager = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(DueScheduler.CHANNEL, "تنبيهات الاستحقاق", NotificationManager.IMPORTANCE_DEFAULT)
        )

        val parts = ArrayList<String>()
        if (dueToday > 0) parts.add("$dueToday عميل يستحق سداده اليوم")
        if (overdue > 0) parts.add("$overdue عميل متأخر")
        val text = parts.joinToString("  ·  ")

        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(ctx, DueScheduler.CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("دفتر الديون")
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(ctx).notify(1, notification)
        return Result.success()
    }
}
