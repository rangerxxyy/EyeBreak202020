package ru.eyebreak202020.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import ru.eyebreak202020.app.data.SettingsRepository
import ru.eyebreak202020.app.domain.ScheduleCalculator
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

object ReminderScheduler {

    const val ACTION_FIRE_REMINDER = "ru.eyebreak202020.app.ACTION_FIRE_REMINDER"
    const val EXTRA_SCHEDULED_MILLIS = "extra_scheduled_millis"
    private const val ALARM_REQUEST_CODE = 2020

    fun canScheduleExactAlarms(context: Context): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    /**
     * Пересчитывает и регистрирует ровно один ближайший будильник в AlarmManager.
     * Работает через setExactAndAllowWhileIdle для точного срабатывания даже в режиме Doze
     * без постоянно висящего фонового процесса.
     */
    suspend fun reschedule(
        context: Context,
        afterTriggerMillis: Long? = null
    ): ZonedDateTime? {
        val appContext = context.applicationContext
        val repo = SettingsRepository(appContext)
        val settings = repo.getSnapshot()

        val nowMillis = System.currentTimeMillis()
        // Автоматическая очистка истёкшей временной паузы
        if (settings.pauseUntilMillis != null && settings.pauseUntilMillis <= nowMillis) {
            repo.setPauseUntil(null)
        }

        val referenceMillis = if (afterTriggerMillis != null) {
            maxOf(nowMillis, afterTriggerMillis) + 1_000L
        } else {
            nowMillis
        }

        val nextTrigger = ScheduleCalculator.findNextTrigger(
            settings = settings,
            nowInstant = Instant.ofEpochMilli(referenceMillis),
            zoneId = ZoneId.systemDefault()
        )

        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        if (nextTrigger == null) {
            cancelExistingAlarm(appContext, alarmManager)
            return null
        }

        val triggerMillis = nextTrigger.toInstant().toEpochMilli()
        val pendingIntent = buildAlarmPendingIntent(appContext, triggerMillis)

        try {
            if (canScheduleExactAlarms(appContext)) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pendingIntent
                )
            } else {
                // Безопасный резервный режим, если пользователь ещё не выдал разрешение точных будильников
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerMillis,
                pendingIntent
            )
        }

        return nextTrigger
    }

    private fun cancelExistingAlarm(context: Context, alarmManager: AlarmManager) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_FIRE_REMINDER
        }
        val existing = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (existing != null) {
            alarmManager.cancel(existing)
            existing.cancel()
        }
    }

    private fun buildAlarmPendingIntent(context: Context, triggerMillis: Long): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_FIRE_REMINDER
            putExtra(EXTRA_SCHEDULED_MILLIS, triggerMillis)
        }
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
