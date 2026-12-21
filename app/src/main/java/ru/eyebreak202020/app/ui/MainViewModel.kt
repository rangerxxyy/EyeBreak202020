package ru.eyebreak202020.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.eyebreak202020.app.alarm.ReminderScheduler
import ru.eyebreak202020.app.alarm.SignalPlayer
import ru.eyebreak202020.app.data.SettingsRepository
import ru.eyebreak202020.app.domain.ScheduleCalculator
import ru.eyebreak202020.app.model.AppSettings
import ru.eyebreak202020.app.model.PausePreset
import ru.eyebreak202020.app.model.SignalMode
import ru.eyebreak202020.app.model.SoundOption
import ru.eyebreak202020.app.model.ThemeMode
import ru.eyebreak202020.app.model.VibrationOption
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class MainUiState(
    val settings: AppSettings = AppSettings(),
    val nowMillis: Long = System.currentTimeMillis(),
    val nextTrigger: ZonedDateTime? = null,
    val nextTriggerFormatted: String = "—",
    val remainingFormatted: String = "—",
    val intervalProgress: Float = 0f,
    val pauseUntilFormatted: String? = null,
    val hasNotificationPermission: Boolean = true,
    val canScheduleExactAlarms: Boolean = true,
    val hasVibrator: Boolean = true,
    val hasAmplitudeControl: Boolean = false,
    val showCountdownSheet: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = SettingsRepository(appContext)
    private val permissionRefreshTrigger = MutableStateFlow(0)
    private val showCountdownFlow = MutableStateFlow(false)
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("ru"))

    // Тикер работает исключительно пока экран приложения открыт (SharingStarted.WhileSubscribed)
    private val foregroundTicker = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1_000L)
        }
    }

    val uiState: StateFlow<MainUiState> = combine(
        repository.settingsFlow,
        foregroundTicker,
        permissionRefreshTrigger,
        showCountdownFlow
    ) { settings, nowMillis, _, showCountdown ->
        val zoneId = ZoneId.systemDefault()
        val nowInstant = Instant.ofEpochMilli(nowMillis)
        val nowZdt = ZonedDateTime.ofInstant(nowInstant, zoneId)

        val nextZdt = ScheduleCalculator.findNextTrigger(
            settings = settings,
            nowInstant = nowInstant,
            zoneId = zoneId
        )

        val nextLabel = if (nextZdt != null) {
            ScheduleCalculator.formatNextTriggerLabel(nextZdt, nowZdt)
        } else {
            "Нет запланированных сигналов"
        }

        val remainingLabel = if (nextZdt != null) {
            ScheduleCalculator.formatRemainingDuration(nextZdt.toInstant().toEpochMilli(), nowMillis)
        } else {
            "—"
        }

        val intervalMillis = settings.intervalMinutes.coerceAtLeast(5).toLong() * 60_000L
        val progress = if (settings.masterEnabled && nextZdt != null) {
            val left = (nextZdt.toInstant().toEpochMilli() - nowMillis).coerceAtLeast(0L)
            (1f - left.toFloat() / intervalMillis.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

        val pauseLabel = settings.pauseUntilMillis
            ?.takeIf { it > nowMillis }
            ?.let { millis ->
                val pauseZdt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(millis), zoneId)
                if (pauseZdt.toLocalDate() > nowZdt.toLocalDate()) {
                    "до конца дня"
                } else {
                    "до ${pauseZdt.format(timeFormatter)}"
                }
            }

        MainUiState(
            settings = settings,
            nowMillis = nowMillis,
            nextTrigger = nextZdt,
            nextTriggerFormatted = nextLabel,
            remainingFormatted = remainingLabel,
            intervalProgress = progress,
            pauseUntilFormatted = pauseLabel,
            hasNotificationPermission = SignalPlayer.hasNotificationPermission(appContext),
            canScheduleExactAlarms = ReminderScheduler.canScheduleExactAlarms(appContext),
            hasVibrator = SignalPlayer.hasVibratorHardware(appContext),
            hasAmplitudeControl = SignalPlayer.hasAmplitudeControlHardware(appContext),
            showCountdownSheet = showCountdown
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MainUiState(
            hasNotificationPermission = SignalPlayer.hasNotificationPermission(appContext),
            canScheduleExactAlarms = ReminderScheduler.canScheduleExactAlarms(appContext),
            hasVibrator = SignalPlayer.hasVibratorHardware(appContext),
            hasAmplitudeControl = SignalPlayer.hasAmplitudeControlHardware(appContext)
        )
    )

    fun refreshPermissionsAndSchedule() {
        permissionRefreshTrigger.value += 1
        viewModelScope.launch {
            ReminderScheduler.reschedule(appContext)
        }
    }

    fun setMasterEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setMasterEnabled(enabled)
            ReminderScheduler.reschedule(appContext)
        }
    }

    fun updateDaySchedule(
        dayOfWeek: DayOfWeek,
        enabled: Boolean,
        startMinutes: Int,
        endMinutes: Int
    ) {
        viewModelScope.launch {
            repository.updateDaySchedule(dayOfWeek, enabled, startMinutes, endMinutes)
            ReminderScheduler.reschedule(appContext)
        }
    }

    fun applyPause(preset: PausePreset) {
        viewModelScope.launch {
            val zoneId = ZoneId.systemDefault()
            val nowMillis = System.currentTimeMillis()
            val untilMillis = when (preset) {
                PausePreset.MINUTES_30 -> nowMillis + 30L * 60_000L
                PausePreset.HOUR_1 -> nowMillis + 60L * 60_000L
                PausePreset.UNTIL_END_OF_DAY -> {
                    LocalDate.now(zoneId)
                        .plusDays(1)
                        .atStartOfDay(zoneId)
                        .toInstant()
                        .toEpochMilli()
                }
            }
            repository.setPauseUntil(untilMillis)
            ReminderScheduler.reschedule(appContext)
        }
    }

    fun resumeImmediately() {
        viewModelScope.launch {
            repository.setPauseUntil(null)
            if (!uiState.value.settings.masterEnabled) {
                repository.setMasterEnabled(true)
            }
            ReminderScheduler.reschedule(appContext)
        }
    }

    fun setSignalMode(mode: SignalMode) {
        viewModelScope.launch {
            repository.setSignalMode(mode)
            if (mode != SignalMode.SOUND_AND_VIBRATION) {
                SignalPlayer.stopAnySound()
            }
        }
    }

    fun setSoundOption(sound: SoundOption) {
        viewModelScope.launch {
            repository.setSoundOption(sound)
        }
    }

    fun setVibrationOption(vibration: VibrationOption) {
        viewModelScope.launch {
            repository.setVibrationOption(vibration)
            SignalPlayer.triggerVibration(appContext, vibration)
        }
    }

    fun setSoundVolume(volume: Float) {
        viewModelScope.launch {
            repository.setSoundVolume(volume)
        }
    }

    fun setSkipWhenScreenOff(skip: Boolean) {
        viewModelScope.launch {
            repository.setSkipWhenScreenOff(skip)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDynamicColor(enabled)
        }
    }

    fun setIntervalMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.setIntervalMinutes(minutes)
            ReminderScheduler.reschedule(appContext)
        }
    }

    fun setBreakDurationSeconds(seconds: Int) {
        viewModelScope.launch {
            repository.setBreakDurationSeconds(seconds)
        }
    }

    fun previewSound(sound: SoundOption) {
        SignalPlayer.previewSoundOnly(appContext, sound, uiState.value.settings.soundVolume)
    }

    fun testCurrentSignalOnly() {
        SignalPlayer.playConfiguredSignal(appContext, uiState.value.settings)
    }

    fun testFullReminderNotificationAndSignal() {
        val current = uiState.value.settings
        SignalPlayer.showReminderNotification(appContext)
        SignalPlayer.playConfiguredSignal(appContext, current)
    }

    fun openCountdown() {
        showCountdownFlow.value = true
    }

    fun closeCountdown() {
        showCountdownFlow.value = false
    }

    fun onCountdownCompleted() {
        SignalPlayer.playCompletionPulse(appContext, uiState.value.settings)
        viewModelScope.launch {
            repository.incrementCompletedToday()
        }
    }
}
