package ru.eyebreak202020.app.alarm

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ru.eyebreak202020.app.R
import ru.eyebreak202020.app.model.AppSettings
import ru.eyebreak202020.app.model.SignalMode
import ru.eyebreak202020.app.model.SoundOption
import ru.eyebreak202020.app.model.VibrationOption
import ru.eyebreak202020.app.ui.MainActivity

object SignalPlayer {

    const val CHANNEL_ID = "eye_break_202020_heads_up_channel"
    const val NOTIFICATION_ID = 202001
    const val EXTRA_OPEN_COUNTDOWN = "extra_open_countdown_20s"

    private val playerLock = Any()
    private var activeMediaPlayer: MediaPlayer? = null

    /**
     * Создаёт высокоприоритетный визуальный канал уведомлений (IMPORTANCE_HIGH для всплывающего баннера
     * поверх других приложений и на экране блокировки) без системного рингтона канала.
     * Звук и вибрация управляются программно в SignalPlayer, чтобы переключение между
     * «Звук + вибрация» и «Только вибрация» работало мгновенно на всех версиях Android.
     */
    fun ensureNotificationChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_desc)
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun showReminderNotification(context: Context) {
        ensureNotificationChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val openTimerIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_COUNTDOWN, true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            202010,
            openTimerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_eye_notification)
            .setContentTitle(context.getString(R.string.notification_title))
            .setContentText(context.getString(R.string.notification_body))
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(context.getString(R.string.notification_body))
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(0)
            .setSound(null)
            .setVibrate(null)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .addAction(
                R.drawable.ic_eye_notification,
                context.getString(R.string.notification_action_timer),
                contentPendingIntent
            )
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    /**
     * Воспроизводит сигнал строго согласно текущим настройкам:
     * - SOUND_AND_VIBRATION: выбранный звук + выбранная вибрация;
     * - VIBRATION_ONLY: исключительно вибрация (звук никогда не воспроизводится).
     */
    fun playConfiguredSignal(context: Context, settings: AppSettings) {
        triggerVibration(context, settings.vibrationOption)
        when (settings.signalMode) {
            SignalMode.SOUND_AND_VIBRATION -> playSoundResource(context, settings.soundOption)
            SignalMode.VIBRATION_ONLY -> stopAnySound()
        }
    }

    fun previewSoundOnly(context: Context, soundOption: SoundOption) {
        playSoundResource(context, soundOption)
    }

    fun playCompletionPulse(context: Context, settings: AppSettings) {
        triggerVibration(context, VibrationOption.SHORT)
        if (settings.signalMode == SignalMode.SOUND_AND_VIBRATION) {
            playSoundResource(context, SoundOption.CRYSTAL_DROP)
        }
    }

    fun stopAnySound() {
        synchronized(playerLock) {
            runCatching {
                activeMediaPlayer?.let { mp ->
                    if (mp.isPlaying) mp.stop()
                    mp.release()
                }
            }
            activeMediaPlayer = null
        }
    }

    private fun playSoundResource(context: Context, soundOption: SoundOption) {
        synchronized(playerLock) {
            stopAnySound()
            runCatching {
                val afd = context.resources.openRawResourceFd(soundOption.rawResId) ?: return
                val mp = MediaPlayer()
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                mp.setOnCompletionListener { player ->
                    synchronized(playerLock) {
                        runCatching { player.release() }
                        if (activeMediaPlayer === player) {
                            activeMediaPlayer = null
                        }
                    }
                }
                mp.setOnErrorListener { player, _, _ ->
                    synchronized(playerLock) {
                        runCatching { player.release() }
                        if (activeMediaPlayer === player) {
                            activeMediaPlayer = null
                        }
                    }
                    true
                }
                mp.prepare()
                mp.start()
                activeMediaPlayer = mp
            }
        }
    }

    fun triggerVibration(context: Context, option: VibrationOption) {
        val vibrator = getVibrator(context) ?: return
        if (!vibrator.hasVibrator()) return

        val effect = if (vibrator.hasAmplitudeControl()) {
            VibrationEffect.createWaveform(option.timings, option.amplitudes, -1)
        } else {
            VibrationEffect.createWaveform(option.timings, -1)
        }

        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        @Suppress("DEPRECATION")
        vibrator.vibrate(effect, audioAttrs)
    }

    fun hasVibratorHardware(context: Context): Boolean =
        getVibrator(context)?.hasVibrator() == true

    fun hasAmplitudeControlHardware(context: Context): Boolean =
        getVibrator(context)?.let { it.hasVibrator() && it.hasAmplitudeControl() } == true

    private fun getVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}
