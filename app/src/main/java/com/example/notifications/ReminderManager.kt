package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.ReminderEntity
import com.example.data.preferences.UserPreferencesRepository
import com.example.widgets.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    private const val REMINDER_REQ_CODE = 5101
    private const val TASK_REQ_CODE_BASE = 6000
    private const val DAILY_WORK_NAME = "mc_daily_widget_refresh"

    const val EXTRA_TASK_ID = "extra_task_id"
    const val EXTRA_TASK_TITLE = "extra_task_title"
    const val EXTRA_TASK_NOTES = "extra_task_notes"

    fun scheduleDailyReminder(context: Context, enabled: Boolean, hour: Int, minute: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            REMINDER_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        alarmManager.cancel(pi)
        if (!enabled) return

        val now = LocalDateTime.now()
        var target = now.withHour(hour.coerceIn(0, 23)).withMinute(minute.coerceIn(0, 59)).withSecond(0)
        if (!target.isAfter(now)) {
            target = target.plusDays(1)
        }
        val triggerMs = target.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        scheduleAlarmAt(alarmManager, triggerMs, pi)
    }

    fun scheduleTaskReminder(context: Context, reminder: ReminderEntity) {
        if (reminder.id <= 0L) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val reqCode = TASK_REQ_CODE_BASE + (reminder.id % 1_000_000L).toInt()
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_TASK_ID, reminder.id)
            putExtra(EXTRA_TASK_TITLE, reminder.title)
            putExtra(EXTRA_TASK_NOTES, reminder.notes)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi)
        if (!reminder.notifyEnabled || reminder.isDone) return

        val now = LocalDateTime.now()
        val hour = reminder.notifyHour.coerceIn(0, 23)
        val minute = reminder.notifyMinute.coerceIn(0, 59)
        var target = if (reminder.dueEpochDay != null) {
            LocalDate.ofEpochDay(reminder.dueEpochDay).atTime(hour, minute)
        } else {
            now.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        }
        if (!target.isAfter(now)) {
            if (reminder.dueEpochDay != null && reminder.dueEpochDay < LocalDate.now().toEpochDay()) {
                return
            }
            target = now.plusDays(1).withHour(hour).withMinute(minute).withSecond(0).withNano(0)
        }
        val triggerMs = target.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        scheduleAlarmAt(alarmManager, triggerMs, pi)
    }

    fun cancelTaskReminder(context: Context, reminderId: Long) {
        if (reminderId <= 0L) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val reqCode = TASK_REQ_CODE_BASE + (reminderId % 1_000_000L).toInt()
        val intent = Intent(context, ReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi)
    }

    private fun scheduleAlarmAt(alarmManager: AlarmManager, triggerMs: Long, pi: PendingIntent) {
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { alarmManager.canScheduleExactAlarms() }.getOrDefault(false)
        } else {
            true
        }

        if (canExact) {
            runCatching {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
            }.onFailure {
                runCatching { alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi) }
            }
        } else {
            runCatching { alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi) }
        }
    }

    fun schedulePeriodicWidgetRefresh(context: Context) {
        runCatching {
            val request = PeriodicWorkRequestBuilder<DailyWidgetRefreshWorker>(6, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                DAILY_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = UserPreferencesRepository(context)
                val settings = prefs.notificationSettingsFlow.first()
                val taskId = intent?.getLongExtra(ReminderScheduler.EXTRA_TASK_ID, -1L) ?: -1L
                if (taskId > 0L) {
                    val taskTitle = intent?.getStringExtra(ReminderScheduler.EXTRA_TASK_TITLE).orEmpty()
                        .ifBlank { "Напоминание о задаче" }
                    val taskNotes = intent?.getStringExtra(ReminderScheduler.EXTRA_TASK_NOTES).orEmpty()
                        .ifBlank { "Откройте раздел «Напоминания», чтобы отметить выполнение" }
                    showNotification(
                        context = context,
                        soundUriString = settings.soundUri,
                        notifId = 6200 + (taskId % 10_000L).toInt(),
                        title = taskTitle,
                        body = taskNotes,
                        route = "reminders"
                    )
                } else if (settings.enabled) {
                    val nowHour = LocalTime.now().hour
                    val inQuietHours = isHourInRange(nowHour, settings.quietStartHour, settings.quietEndHour)
                    if (!inQuietHours) {
                        showNotification(
                            context = context,
                            soundUriString = settings.soundUri,
                            notifId = 5103,
                            title = "MAIN CHARACTER · Командный центр",
                            body = "Проверь фокус, привычки и вызов дня",
                            route = "home"
                        )
                    }
                    ReminderScheduler.scheduleDailyReminder(
                        context = context,
                        enabled = true,
                        hour = settings.reminderHour,
                        minute = settings.reminderMinute
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun isHourInRange(hour: Int, start: Int, end: Int): Boolean {
        return if (start <= end) {
            hour in start until end
        } else {
            hour >= start || hour < end
        }
    }

    private fun showNotification(
        context: Context,
        soundUriString: String?,
        notifId: Int,
        title: String,
        body: String,
        route: String
    ) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = if (soundUriString.isNullOrBlank()) "mc_reminders_default" else "mc_reminders_custom"
        val channel = NotificationChannel(
            channelId,
            "Напоминания и задачи",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            if (!soundUriString.isNullOrBlank()) {
                val audioAttr = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                setSound(Uri.parse(soundUriString), audioAttr)
            }
        }
        nm.createNotificationChannel(channel)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_ROUTE, route)
        }
        val pi = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        runCatching { nm.notify(notifId, notif) }
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = UserPreferencesRepository(context)
                val settings = prefs.notificationSettingsFlow.first()
                ReminderScheduler.scheduleDailyReminder(
                    context = context,
                    enabled = settings.enabled,
                    hour = settings.reminderHour,
                    minute = settings.reminderMinute
                )
                runCatching {
                    val reminders = AppDatabase.getInstance(context).reminderDao().getAllOnce()
                    reminders.filter { it.notifyEnabled && !it.isDone }.forEach { reminder ->
                        ReminderScheduler.scheduleTaskReminder(context, reminder)
                    }
                }
                ReminderScheduler.schedulePeriodicWidgetRefresh(context)
                WidgetUpdater.updateAllNow(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class DailyWidgetRefreshWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        WidgetUpdater.updateAllNow(applicationContext)
        return Result.success()
    }
}
