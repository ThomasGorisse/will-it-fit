package com.gorisse.thomas.willitfit.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.gorisse.thomas.willitfit.MainActivity
import com.gorisse.thomas.willitfit.R
import com.gorisse.thomas.willitfit.ui.label
import com.gorisse.thomas.willitfit.fit.Space
import com.gorisse.thomas.willitfit.fit.movingDayReminderAt
import com.gorisse.thomas.willitfit.fit.movingDayReminderText
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** An independent, local reminder: choosing a date never opts into news. */
object MovingDayReminder {
    private const val WORK = "moving_day_reminder"
    private const val CLEANUP = "moving_day_cleanup"
    private const val CHANNEL = "moving_day"
    private const val ID = 3
    const val OPEN_MY_HOME = "moving_day_home"

    fun allowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        val manager = NotificationManagerCompat.from(context)
        return manager.areNotificationsEnabled() && (Build.VERSION.SDK_INT < 26 ||
            manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE)
    }

    @Synchronized
    fun choose(context: Context, date: LocalDate?) {
        Prefs(context).movingDayDate = date
        NotificationManagerCompat.from(context).cancel(ID)
        schedule(context, replace = true)
    }

    /** KEEP preserves the original late-choice time across app resumes. Work survives reboot. */
    fun schedule(context: Context, replace: Boolean = false) {
        val prefs = Prefs(context)
        val date = prefs.movingDayDate
        val work = WorkManager.getInstance(context)
        if (date == null) {
            work.cancelUniqueWork(WORK)
            work.cancelUniqueWork(CLEANUP)
            NotificationManagerCompat.from(context).cancel(ID)
            return
        }
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        val policy = if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP
        val cleanup = OneTimeWorkRequestBuilder<MovingDayWorker>()
            .setInputData(workDataOf("date" to date.toString(), "cleanup" to true))
            .setInitialDelay(Duration.between(now, date.plusDays(1).atStartOfDay(zone).toInstant())
                .toMillis().coerceAtLeast(0), TimeUnit.MILLISECONDS).build()
        work.enqueueUniqueWork(CLEANUP, policy, cleanup)
        val at = movingDayReminderAt(date, now, zone)
        if (at == null || prefs.movingDayReminded == date) {
            work.cancelUniqueWork(WORK)
            return
        }
        val request = OneTimeWorkRequestBuilder<MovingDayWorker>()
            .setInputData(workDataOf("date" to date.toString()))
            .setInitialDelay(Duration.between(now, at).toMillis().coerceAtLeast(0), TimeUnit.MILLISECONDS).build()
        work.enqueueUniqueWork(WORK, policy, request)
    }

    @Synchronized
    fun deliver(context: Context, date: LocalDate) {
        val prefs = Prefs(context)
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        if (prefs.movingDayDate != date || prefs.movingDayReminded == date) return
        val at = movingDayReminderAt(date, now, zone) ?: return
        // The clock or zone may have changed since enqueueing.
        if (at > now) { schedule(context, replace = true); return }
        if (!allowed(context)) return
        val home = prefs.savedHome()
        val measured = buildSet {
            if (prefs.doorTyped) add(Space.DOOR)
            if (prefs.hallTyped) add(Space.HALL)
            if (home.lift != null) add(Space.LIFT)
            if (prefs.stairsTyped) add(Space.STAIRS)
            if (prefs.hasBootMeasurements) add(Space.BOOT)
        }
        val body = movingDayReminderText(prefs.myThings, home, measured,
            allFit = { context.resources.getQuantityString(R.plurals.moving_day_all_fit, it, it) },
            total = { context.resources.getQuantityString(R.plurals.moving_day_things, it, it) },
            verify = { pass -> pass.missing?.let { context.getString(it.label()) + " ?" }
                ?: context.getString(R.string.lift_check_entry) },
            blocked = { count, space ->
                val label = when (space) {
                    Space.DOOR -> R.plurals.moving_day_blocked_door
                    Space.HALL -> R.plurals.moving_day_blocked_hall
                    Space.LIFT -> R.plurals.moving_day_blocked_lift
                    Space.STAIRS -> R.plurals.moving_day_blocked_stairs
                    Space.BOOT -> R.plurals.moving_day_blocked_boot
                }
                context.resources.getQuantityString(label, count, count)
            },
        ) ?: return
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.moving_day_channel), NotificationManager.IMPORTANCE_DEFAULT))
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(News.EXTRA_OPEN, OPEN_MY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val note = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.moving_day_tomorrow))
            .setContentText(body).setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(PendingIntent.getActivity(context, 30, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            .setAutoCancel(true).setOnlyAlertOnce(true).setCategory(NotificationCompat.CATEGORY_REMINDER).build()
        // Claim before posting: retry/process death must not alert a second time.
        prefs.movingDayReminded = date
        runCatching { NotificationManagerCompat.from(context).notify(ID, note) }
    }
}

class MovingDayWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val date = inputData.getString("date")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: return Result.success()
        if (inputData.getBoolean("cleanup", false)) {
            // Reading Prefs expires past dates. A stale cleanup never clears a newly chosen date.
            if (Prefs(applicationContext).movingDayDate == null) MovingDayReminder.schedule(applicationContext)
        } else MovingDayReminder.deliver(applicationContext, date)
        return Result.success()
    }
}

class MovingDayClockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        MovingDayReminder.schedule(context, replace = true)
    }
}
