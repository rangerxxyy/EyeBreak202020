package ru.eyebreak202020.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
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
import ru.eyebreak202020.app.model.VibrationOption
import java.io.IOException
import java.time.DayOfWeek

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

        return AppSettings(
            masterEnabled = prefs[Keys.MASTER_ENABLED] ?: true,
            schedules = schedules,
            signalMode = signalMode,
            soundOption = soundOption,
            vibrationOption = vibrationOption,
            pauseUntilMillis = prefs[Keys.PAUSE_UNTIL_MILLIS]
        )
    }
}
