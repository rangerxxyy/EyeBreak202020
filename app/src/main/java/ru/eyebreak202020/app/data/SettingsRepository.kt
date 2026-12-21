package ru.eyebreak202020.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import ru.eyebreak202020.app.model.AppSettings
import ru.eyebreak202020.app.model.DaySchedule
import ru.eyebreak202020.app.model.SignalMode
import ru.eyebreak202020.app.model.SoundOption
import ru.eyebreak202020.app.model.ThemeMode
import ru.eyebreak202020.app.model.VibrationOption
import java.io.IOException
import java.time.DayOfWeek
import java.time.LocalDate

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "eye_break_202020_settings"
)

class SettingsRepository(context: Context) {

    private val appContext = context.applicationContext

    private object Keys {
        val MASTER_ENABLED = booleanPreferencesKey("master_enabled")
        val SIGNAL_MODE = stringPreferencesKey("signal_mode")
        val SOUND_OPTION = stringPreferencesKey("sound_option")
        val VIBRATION_OPTION = stringPreferencesKey("vibration_option")
        val PAUSE_UNTIL_MILLIS = longPreferencesKey("pause_until_millis")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val INTERVAL_MINUTES = intPreferencesKey("interval_minutes")
        val BREAK_DURATION_SECONDS = intPreferencesKey("break_duration_seconds")
        val SOUND_VOLUME = floatPreferencesKey("sound_volume")
        val SKIP_WHEN_SCREEN_OFF = booleanPreferencesKey("skip_when_screen_off")
        val COMPLETED_TODAY = intPreferencesKey("completed_today")
        val STATS_DATE = stringPreferencesKey("stats_date")

        fun dayEnabled(dow: DayOfWeek) = booleanPreferencesKey("day_${dow.value}_enabled")
        fun dayStart(dow: DayOfWeek) = intPreferencesKey("day_${dow.value}_start_min")
        fun dayEnd(dow: DayOfWeek) = intPreferencesKey("day_${dow.value}_end_min")
    }

    val settingsFlow: Flow<AppSettings> = appContext.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> mapPreferences(prefs) }

    suspend fun getSnapshot(): AppSettings = settingsFlow.first()

    suspend fun setMasterEnabled(enabled: Boolean) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.MASTER_ENABLED] = enabled
            if (!enabled) {
                prefs.remove(Keys.PAUSE_UNTIL_MILLIS)
            }
        }
    }

    suspend fun updateDaySchedule(
        dayOfWeek: DayOfWeek,
        enabled: Boolean,
        startMinutes: Int,
        endMinutes: Int
    ) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.dayEnabled(dayOfWeek)] = enabled
            prefs[Keys.dayStart(dayOfWeek)] = startMinutes.coerceIn(0, 1439)
            prefs[Keys.dayEnd(dayOfWeek)] = endMinutes.coerceIn(0, 1439)
        }
    }

    suspend fun setSignalMode(mode: SignalMode) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.SIGNAL_MODE] = mode.name
        }
    }

    suspend fun setSoundOption(sound: SoundOption) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.SOUND_OPTION] = sound.name
        }
    }

    suspend fun setVibrationOption(vibration: VibrationOption) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.VIBRATION_OPTION] = vibration.name
        }
    }

    suspend fun setPauseUntil(epochMillis: Long?) {
        appContext.dataStore.edit { prefs ->
            if (epochMillis == null) {
                prefs.remove(Keys.PAUSE_UNTIL_MILLIS)
            } else {
                prefs[Keys.PAUSE_UNTIL_MILLIS] = epochMillis
            }
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.DYNAMIC_COLOR] = enabled
        }
    }

    suspend fun setIntervalMinutes(minutes: Int) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.INTERVAL_MINUTES] = minutes.coerceIn(5, 180)
        }
    }

    suspend fun setBreakDurationSeconds(seconds: Int) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.BREAK_DURATION_SECONDS] = seconds.coerceIn(10, 300)
        }
    }

    suspend fun setSoundVolume(volume: Float) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.SOUND_VOLUME] = volume.coerceIn(0.05f, 1f)
        }
    }

    suspend fun setSkipWhenScreenOff(skip: Boolean) {
        appContext.dataStore.edit { prefs ->
            prefs[Keys.SKIP_WHEN_SCREEN_OFF] = skip
        }
    }

    suspend fun incrementCompletedToday() {
        val today = LocalDate.now().toString()
        appContext.dataStore.edit { prefs ->
            val currentDate = prefs[Keys.STATS_DATE]
            val currentCount = if (currentDate == today) (prefs[Keys.COMPLETED_TODAY] ?: 0) else 0
            prefs[Keys.STATS_DATE] = today
            prefs[Keys.COMPLETED_TODAY] = currentCount + 1
        }
    }

    private fun mapPreferences(prefs: Preferences): AppSettings {
        val defaults = AppSettings.defaultWeekSchedules()
        val schedules = DayOfWeek.entries.associateWith { dow ->
            val def = defaults.getValue(dow)
            DaySchedule(
                dayOfWeek = dow,
                enabled = prefs[Keys.dayEnabled(dow)] ?: def.enabled,
                startMinutes = prefs[Keys.dayStart(dow)] ?: def.startMinutes,
                endMinutes = prefs[Keys.dayEnd(dow)] ?: def.endMinutes
            )
        }

        val signalMode = prefs[Keys.SIGNAL_MODE]
            ?.let { runCatching { SignalMode.valueOf(it) }.getOrNull() }
            ?: SignalMode.SOUND_AND_VIBRATION

        val soundOption = prefs[Keys.SOUND_OPTION]
            ?.let { runCatching { SoundOption.valueOf(it) }.getOrNull() }
            ?: SoundOption.SOFT_BELL

        val vibrationOption = prefs[Keys.VIBRATION_OPTION]
            ?.let { runCatching { VibrationOption.valueOf(it) }.getOrNull() }
            ?: VibrationOption.DOUBLE_STANDARD

        val themeMode = prefs[Keys.THEME_MODE]
            ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.SYSTEM

        val today = LocalDate.now().toString()
        val storedDate = prefs[Keys.STATS_DATE] ?: ""
        val completedToday = if (storedDate == today) (prefs[Keys.COMPLETED_TODAY] ?: 0) else 0

        return AppSettings(
            masterEnabled = prefs[Keys.MASTER_ENABLED] ?: true,
            schedules = schedules,
            signalMode = signalMode,
            soundOption = soundOption,
            vibrationOption = vibrationOption,
            pauseUntilMillis = prefs[Keys.PAUSE_UNTIL_MILLIS],
            themeMode = themeMode,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            intervalMinutes = (prefs[Keys.INTERVAL_MINUTES] ?: 20).coerceIn(5, 180),
            breakDurationSeconds = (prefs[Keys.BREAK_DURATION_SECONDS] ?: 20).coerceIn(10, 300),
            soundVolume = (prefs[Keys.SOUND_VOLUME] ?: 0.85f).coerceIn(0.05f, 1f),
            skipWhenScreenOff = prefs[Keys.SKIP_WHEN_SCREEN_OFF] ?: true,
            completedToday = completedToday,
            statsDate = today
        )
    }
}
