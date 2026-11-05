package ru.eyebreak202020.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.eyebreak202020.app.data.SettingsRepository
import ru.eyebreak202020.app.domain.ScheduleCalculator
import java.time.Instant
import java.time.ZoneId

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ReminderScheduler.ACTION_FIRE_REMINDER) return

        val appContext = context.applicationContext
        val scheduledMillis = intent.getLongExtra(
            ReminderScheduler.EXTRA_SCHEDULED_MILLIS,
            System.currentTimeMillis()
        )

        val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager
        val wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "EyeBreak202020:ReminderWakeLock"
        ).apply {
            setReferenceCounted(false)
            acquire(4_000L)
        }

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = SettingsRepository(appContext)
                val settings = repo.getSnapshot()
                val nowInstant = Instant.now()

                val shouldFire = ScheduleCalculator.shouldFireAtMoment(
                    settings = settings,
                    nowInstant = nowInstant,
                    zoneId = ZoneId.systemDefault()
                )

                // Планируем следующий слот сразу, чтобы цепочка никогда не прерывалась
                ReminderScheduler.reschedule(
                    context = appContext,
                    afterTriggerMillis = scheduledMillis
                )

                if (shouldFire) {
                    SignalPlayer.showReminderNotification(appContext)
                    SignalPlayer.playConfiguredSignal(appContext, settings)
                    // Даём звуковому сигналу и вибрации полностью завершиться при выключенном экране
                    delay(1_600L)
                }
            } finally {
                if (wakeLock.isHeld) {
                    runCatching { wakeLock.release() }
                }
                pendingResult.finish()
            }
        }
    }
}
