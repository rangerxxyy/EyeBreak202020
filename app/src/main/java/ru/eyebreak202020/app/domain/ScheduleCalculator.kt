package ru.eyebreak202020.app.domain

import ru.eyebreak202020.app.model.AppSettings
import ru.eyebreak202020.app.model.russianShortName
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object ScheduleCalculator {

    const val INTERVAL_MINUTES = 20L
    private const val DELIVERY_TOLERANCE_MINUTES = 5L
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("ru"))
    private val dateMonthFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("ru"))

    /**
     * Вычисляет ближайшее будущее время срабатывания напоминания по правилу 20-20-20:
     * - первое срабатывание дня = start + 20 мин;
     * - шаг = 20 мин вплоть до end включительно;
     * - учитывает временную паузу, локальный часовой пояс и переходы на летнее/зимнее время;
     * - при запуске в середине интервала возвращает следующий слот без мгновенного срабатывания.
     */
    fun findNextTrigger(
        settings: AppSettings,
        nowInstant: Instant,
        zoneId: ZoneId
    ): ZonedDateTime? {
        if (!settings.masterEnabled) return null

        val intervalMinutes = settings.intervalMinutes.coerceAtLeast(5).toLong()
        val nowZdt = ZonedDateTime.ofInstant(nowInstant, zoneId)
        val today = nowZdt.toLocalDate()
        val pauseInstant = settings.pauseUntilMillis?.let { Instant.ofEpochMilli(it) }

        // Проверяем текущий день + следующие 7 дней (полный оборот недели)
        for (dayOffset in 0L..7L) {
            val checkDate = today.plusDays(dayOffset)
            val daySchedule = settings.schedules[checkDate.dayOfWeek] ?: continue
            if (!daySchedule.enabled) continue
            if (daySchedule.endMinutes < daySchedule.startMinutes + intervalMinutes) continue

            val startTime = LocalTime.of(daySchedule.startHour, daySchedule.startMinute)
            val endTime = LocalTime.of(daySchedule.endHour, daySchedule.endMinute)

            val startZdt = ZonedDateTime.of(checkDate, startTime, zoneId)
            val endInstant = ZonedDateTime.of(checkDate, endTime, zoneId).toInstant()

            var step = 1L
            while (true) {
                val candidate = startZdt.plusMinutes(intervalMinutes * step)
                val candidateInstant = candidate.toInstant()
                if (candidateInstant.isAfter(endInstant)) {
                    break
                }
                val isStrictlyFuture = candidateInstant.isAfter(nowInstant)
                val isAfterPause = pauseInstant == null || !candidateInstant.isBefore(pauseInstant)
                if (isStrictlyFuture && isAfterPause) {
                    return candidate
                }
                step++
            }
        }

        return null
    }

    /**
     * Проверяет, допустимо ли подать сигнал в текущий момент срабатывания будильника
     * (защита от устаревших сигналов, если телефон был выключен до вечера или поставлен на паузу).
     */
    fun shouldFireAtMoment(
        settings: AppSettings,
        nowInstant: Instant,
        zoneId: ZoneId
    ): Boolean {
        if (!settings.masterEnabled) return false
        if (settings.isPausedAt(nowInstant.toEpochMilli())) return false

        val intervalMinutes = settings.intervalMinutes.coerceAtLeast(5).toLong()
        val nowZdt = ZonedDateTime.ofInstant(nowInstant, zoneId)
        val today = nowZdt.toLocalDate()
        val daySchedule = settings.schedules[today.dayOfWeek] ?: return false
        if (!daySchedule.enabled) return false
        if (daySchedule.endMinutes < daySchedule.startMinutes + intervalMinutes) return false

        val startTime = LocalTime.of(daySchedule.startHour, daySchedule.startMinute)
        val endTime = LocalTime.of(daySchedule.endHour, daySchedule.endMinute)

        val firstAllowed = ZonedDateTime.of(today, startTime, zoneId)
            .plusMinutes(intervalMinutes)
            .minusSeconds(30)
            .toInstant()
        val lastAllowed = ZonedDateTime.of(today, endTime, zoneId)
            .plusMinutes(DELIVERY_TOLERANCE_MINUTES)
            .toInstant()

        return !nowInstant.isBefore(firstAllowed) && !nowInstant.isAfter(lastAllowed)
    }

    fun formatNextTriggerLabel(trigger: ZonedDateTime, now: ZonedDateTime): String {
        val triggerDate = trigger.toLocalDate()
        val today = now.toLocalDate()
        val timePart = trigger.format(timeFormatter)

        return when (triggerDate) {
            today -> "Сегодня в $timePart"
            today.plusDays(1) -> "Завтра в $timePart"
            else -> "${triggerDate.dayOfWeek.russianShortName()}, ${triggerDate.format(dateMonthFormatter)} в $timePart"
        }
    }

    fun formatRemainingDuration(triggerMillis: Long, nowMillis: Long): String {
        val diffSeconds = ((triggerMillis - nowMillis) / 1000L).coerceAtLeast(0L)
        val days = diffSeconds / 86_400L
        val hours = (diffSeconds % 86_400L) / 3_600L
        val minutes = (diffSeconds % 3_600L) / 60L
        val seconds = diffSeconds % 60L

        return when {
            days > 0L -> "${days} дн. ${hours} ч ${minutes} мин"
            hours > 0L -> "${hours} ч ${minutes} мин ${seconds} сек"
            minutes > 0L -> "${minutes} мин ${String.format(Locale.ROOT, "%02d", seconds)} сек"
            else -> "${seconds} сек"
        }
    }
}
