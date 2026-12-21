package ru.eyebreak202020.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ru.eyebreak202020.app.data.SettingsRepository
import ru.eyebreak202020.app.domain.ScheduleCalculator
import ru.eyebreak202020.app.model.SignalMode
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
            acquire(3_500L)
        }

        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val repo = SettingsRepository(appContext)
                val settings = repo.getSnapshot()
                val nowInstant = Instant.now()

                val screenSkipped = settings.skipWhenScreenOff && !powerManager.isInteractive
                val shouldFire = !screenSkipped && ScheduleCalculator.shouldFireAtMoment(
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
                    if (settings.signalMode != SignalMode.NOTIFICATION_ONLY) {
                        val done = CompletableDeferred<Unit>()
                        SignalPlayer.playConfiguredSignal(appContext, settings) {
                            done.complete(Unit)
                        }
                        // Освобождаем WakeLock сразу после окончания сигнала (с защитным таймаутом)
                        withTimeoutOrNull(2_600L) {
                            done.await()
                        }
                    }
                }
            } finally {
                if (wakeLock.isHeld) {
                    runCatching { wakeLock.release() }
                }
                pendingResult.finish()
                scope.cancel()
            }
        }
    }
}
