package ru.eyebreak202020.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.eyebreak202020.app.model.AppSettings
import ru.eyebreak202020.app.model.DaySchedule
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

class ScheduleCalculatorTest {

    private val zone = ZoneId.of("Europe/Moscow")
    private val defaultSettings = AppSettings()

    @Test
    fun `first reminder arrives 20 minutes after interval start`() {
        // Понедельник 2 ноября 2026, расписание 08:00–18:00; проверка в 07:55
        val now = ZonedDateTime.of(2026, 11, 2, 7, 55, 0, 0, zone).toInstant()
        val next = ScheduleCalculator.findNextTrigger(defaultSettings, now, zone)
        assertEquals(ZonedDateTime.of(2026, 11, 2, 8, 20, 0, 0, zone), next)
    }

    @Test
    fun `reminders step every 20 minutes within schedule`() {
        val t0820 = ZonedDateTime.of(2026, 11, 2, 8, 20, 1, 0, zone).toInstant()
        val next = ScheduleCalculator.findNextTrigger(defaultSettings, t0820, zone)
        assertEquals(ZonedDateTime.of(2026, 11, 2, 8, 40, 0, 0, zone), next)
    }

    @Test
    fun `mid-interval launch picks next slot without immediate firing`() {
        val midLaunch = ZonedDateTime.of(2026, 11, 2, 10, 7, 30, 0, zone).toInstant()
        val next = ScheduleCalculator.findNextTrigger(defaultSettings, midLaunch, zone)
        assertEquals(ZonedDateTime.of(2026, 11, 2, 10, 20, 0, 0, zone), next)
    }

    @Test
    fun `reminders stop after end time and roll over to next day schedule`() {
        // Понедельник 18:00:01 -> вторник имеет интервал 09:00–17:00 -> первый сигнал 09:20
        val afterMonEnd = ZonedDateTime.of(2026, 11, 2, 18, 0, 1, 0, zone).toInstant()
        val next = ScheduleCalculator.findNextTrigger(defaultSettings, afterMonEnd, zone)
        assertEquals(ZonedDateTime.of(2026, 11, 3, 9, 20, 0, 0, zone), next)
    }

    @Test
    fun `disabled weekend days produce no reminders and skip to Monday`() {
        // Пятница 6 ноября 2026 после 15:00 -> Сб и Вс выключены -> Понедельник 9 ноября 08:20
        val friAfterEnd = ZonedDateTime.of(2026, 11, 6, 15, 1, 0, 0, zone).toInstant()
        val next = ScheduleCalculator.findNextTrigger(defaultSettings, friAfterEnd, zone)
        assertEquals(ZonedDateTime.of(2026, 11, 9, 8, 20, 0, 0, zone), next)
    }

    @Test
    fun `schedule modification dynamically recalculates next slot`() {
        val customWed = DaySchedule(DayOfWeek.WEDNESDAY, true, 10 * 60, 19 * 60)
        val updated = defaultSettings.copy(
            schedules = defaultSettings.schedules + (DayOfWeek.WEDNESDAY to customWed)
        )
        val wedMorning = ZonedDateTime.of(2026, 11, 4, 8, 45, 0, 0, zone).toInstant()
        val next = ScheduleCalculator.findNextTrigger(updated, wedMorning, zone)
        assertEquals(ZonedDateTime.of(2026, 11, 4, 10, 20, 0, 0, zone), next)
    }

    @Test
    fun `temporary pause suppresses reminders during pause window`() {
        val nowZdt = ZonedDateTime.of(2026, 11, 2, 10, 15, 0, 0, zone)
        val pauseUntil = nowZdt.plusMinutes(30).toInstant().toEpochMilli() // до 10:45
        val pausedSettings = defaultSettings.copy(pauseUntilMillis = pauseUntil)

        // В 10:20 сигнал подаваться не должен
        val at1020 = ZonedDateTime.of(2026, 11, 2, 10, 20, 0, 0, zone).toInstant()
        assertFalse(ScheduleCalculator.shouldFireAtMoment(pausedSettings, at1020, zone))

        // Следующий запланированный слот после 10:45 — это 11:00
        val next = ScheduleCalculator.findNextTrigger(pausedSettings, nowZdt.toInstant(), zone)
        assertEquals(ZonedDateTime.of(2026, 11, 2, 11, 0, 0, 0, zone), next)
    }

    @Test
    fun `master switch off returns null trigger`() {
        val offSettings = defaultSettings.copy(masterEnabled = false)
        val now = ZonedDateTime.of(2026, 11, 2, 10, 0, 0, 0, zone).toInstant()
        assertNull(ScheduleCalculator.findNextTrigger(offSettings, now, zone))
    }

    @Test
    fun `handles DST transition zone accurately`() {
        val londonZone = ZoneId.of("Europe/London")
        val now = ZonedDateTime.of(2026, 10, 26, 8, 5, 0, 0, londonZone).toInstant()
        val next = ScheduleCalculator.findNextTrigger(defaultSettings, now, londonZone)
        assertNotNull(next)
        assertEquals(ZonedDateTime.of(2026, 10, 26, 8, 20, 0, 0, londonZone), next)
    }

    @Test
    fun `custom interval calculates next trigger accurately`() {
        val custom = defaultSettings.copy(intervalMinutes = 30)
        val now = ZonedDateTime.of(2026, 11, 2, 7, 55, 0, 0, zone).toInstant()
        val next = ScheduleCalculator.findNextTrigger(custom, now, zone)
        assertEquals(ZonedDateTime.of(2026, 11, 2, 8, 30, 0, 0, zone), next)
    }
}
