package ru.eyebreak202020.app.model

import androidx.annotation.RawRes
import ru.eyebreak202020.app.R
import java.time.DayOfWeek
import java.util.Locale

data class DaySchedule(
    val dayOfWeek: DayOfWeek,
    val enabled: Boolean,
    val startMinutes: Int, // минуты от 00:00 (0..1439)
    val endMinutes: Int    // минуты от 00:00 (0..1439)
) {
    val startHour: Int get() = startMinutes / 60
    val startMinute: Int get() = startMinutes % 60
    val endHour: Int get() = endMinutes / 60
    val endMinute: Int get() = endMinutes % 60

    val formattedStart: String get() = formatMinutes(startMinutes)
    val formattedEnd: String get() = formatMinutes(endMinutes)
    val formattedRange: String get() = "$formattedStart – $formattedEnd"

    val firstReminderFormatted: String
        get() = formatMinutes((startMinutes + 20).coerceAtMost(endMinutes))

    companion object {
        fun formatMinutes(totalMinutes: Int): String {
            val h = (totalMinutes / 60).coerceIn(0, 23)
            val m = (totalMinutes % 60).coerceIn(0, 59)
            return String.format(Locale.ROOT, "%02d:%02d", h, m)
        }
    }
}

fun DayOfWeek.russianFullName(): String = when (this) {
    DayOfWeek.MONDAY -> "Понедельник"
    DayOfWeek.TUESDAY -> "Вторник"
    DayOfWeek.WEDNESDAY -> "Среда"
    DayOfWeek.THURSDAY -> "Четверг"
    DayOfWeek.FRIDAY -> "Пятница"
    DayOfWeek.SATURDAY -> "Суббота"
    DayOfWeek.SUNDAY -> "Воскресенье"
}

fun DayOfWeek.russianShortName(): String = when (this) {
    DayOfWeek.MONDAY -> "Пн"
    DayOfWeek.TUESDAY -> "Вт"
    DayOfWeek.WEDNESDAY -> "Ср"
    DayOfWeek.THURSDAY -> "Чт"
    DayOfWeek.FRIDAY -> "Пт"
    DayOfWeek.SATURDAY -> "Сб"
    DayOfWeek.SUNDAY -> "Вс"
}

enum class SignalMode(val title: String, val description: String) {
    SOUND_AND_VIBRATION(
        title = "Звук + вибрация",
        description = "Воспроизводится выбранная мелодия одновременно с вибрацией"
    ),
    VIBRATION_ONLY(
        title = "Только вибрация",
        description = "Звук полностью отключён даже при включённом звуковом профиле телефона"
    ),
    NOTIFICATION_ONLY(
        title = "Только уведомление",
        description = "Тихий всплывающий баннер без звука и вибрации — удобно на созвонах"
    )
}

enum class ThemeMode(val title: String) {
    SYSTEM("Система"),
    LIGHT("Светлая"),
    DARK("Тёмная"),
    AMOLED("AMOLED")
}

enum class SoundOption(
    val title: String,
    val subtitle: String,
    @RawRes val rawResId: Int
) {
    SOFT_BELL(
        title = "Мягкий колокольчик",
        subtitle = "Спокойный двузвучный перезвон",
        rawResId = R.raw.sound_soft_bell
    ),
    WARM_CHIME(
        title = "Тёплый аккорд",
        subtitle = "Плавное арпеджио из четырёх нот",
        rawResId = R.raw.sound_warm_chime
    ),
    CRYSTAL_DROP(
        title = "Хрустальная капля",
        subtitle = "Чистый деликатный тон",
        rawResId = R.raw.sound_crystal_drop
    ),
    DOUBLE_PING(
        title = "Двойной сигнал",
        subtitle = "Два чётких коротких импульса",
        rawResId = R.raw.sound_double_ping
    ),
    BAMBOO_TAP(
        title = "Бамбуковый стук",
        subtitle = "Мягкий тёплый двойной тон",
        rawResId = R.raw.sound_bamboo_tap
    ),
    SOFT_GONG(
        title = "Тихий гонг",
        subtitle = "Плавный резонанс поющей чаши",
        rawResId = R.raw.sound_soft_gong
    ),
    WATER_DROP(
        title = "Капля воды",
        subtitle = "Лёгкий восходящий отклик",
        rawResId = R.raw.sound_water_drop
    )
}

enum class VibrationOption(
    val title: String,
    val subtitle: String,
    val timings: LongArray,
    val amplitudes: IntArray
) {
    SHORT(
        title = "Короткая (300 мс)",
        subtitle = "Одиночный лаконичный импульс",
        timings = longArrayOf(0L, 300L),
        amplitudes = intArrayOf(0, 190)
    ),
    DOUBLE_STANDARD(
        title = "Двойная стандартная",
        subtitle = "Два ритмичных импульса по 250 мс",
        timings = longArrayOf(0L, 250L, 150L, 250L),
        amplitudes = intArrayOf(0, 210, 0, 210)
    ),
    LONG(
        title = "Длинная (800 мс)",
        subtitle = "Продолжительный ощутимый сигнал",
        timings = longArrayOf(0L, 800L),
        amplitudes = intArrayOf(0, 235)
    ),
    GENTLE_PULSE(
        title = "Мягкий пульс",
        subtitle = "Три плавные нарастающие волны",
        timings = longArrayOf(0L, 170L, 120L, 200L, 120L, 280L),
        amplitudes = intArrayOf(0, 120, 0, 175, 0, 230)
    )
}

enum class PausePreset(val label: String) {
    MINUTES_30("На 30 мин"),
    HOUR_1("На 1 час"),
    UNTIL_END_OF_DAY("До конца дня")
}

data class AppSettings(
    val masterEnabled: Boolean = true,
    val schedules: Map<DayOfWeek, DaySchedule> = defaultWeekSchedules(),
    val signalMode: SignalMode = SignalMode.SOUND_AND_VIBRATION,
    val soundOption: SoundOption = SoundOption.SOFT_BELL,
    val vibrationOption: VibrationOption = VibrationOption.DOUBLE_STANDARD,
    val pauseUntilMillis: Long? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val intervalMinutes: Int = 20,
    val breakDurationSeconds: Int = 20,
    val soundVolume: Float = 0.85f,
    val skipWhenScreenOff: Boolean = true,
    val completedToday: Int = 0,
    val statsDate: String = ""
) {
    fun isPausedAt(nowMillis: Long): Boolean =
        pauseUntilMillis != null && pauseUntilMillis > nowMillis

    companion object {
        val INTERVAL_PRESETS = listOf(15, 20, 30, 45, 60)
        val BREAK_PRESETS = listOf(15, 20, 30, 45, 60)

        fun defaultWeekSchedules(): Map<DayOfWeek, DaySchedule> = mapOf(
            DayOfWeek.MONDAY to DaySchedule(DayOfWeek.MONDAY, true, 8 * 60, 18 * 60),
            DayOfWeek.TUESDAY to DaySchedule(DayOfWeek.TUESDAY, true, 9 * 60, 17 * 60),
            DayOfWeek.WEDNESDAY to DaySchedule(DayOfWeek.WEDNESDAY, true, 8 * 60 + 30, 16 * 60 + 30),
            DayOfWeek.THURSDAY to DaySchedule(DayOfWeek.THURSDAY, true, 9 * 60, 18 * 60),
            DayOfWeek.FRIDAY to DaySchedule(DayOfWeek.FRIDAY, true, 8 * 60, 15 * 60),
            DayOfWeek.SATURDAY to DaySchedule(DayOfWeek.SATURDAY, false, 9 * 60, 14 * 60),
            DayOfWeek.SUNDAY to DaySchedule(DayOfWeek.SUNDAY, false, 9 * 60, 14 * 60)
        )
    }
}
