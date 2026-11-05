package ru.eyebreak202020.app

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ru.eyebreak202020.app.alarm.ReminderScheduler
import ru.eyebreak202020.app.alarm.SignalPlayer

class EyeBreakApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        // Инициализация канала уведомлений и актуализация следующего будильника без лишнего сигнала
        SignalPlayer.ensureNotificationChannel(this)
        appScope.launch {
            ReminderScheduler.reschedule(this@EyeBreakApp)
        }
    }
}
