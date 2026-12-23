package com.hydropal.app.domain

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderTest {
    private val zone = ZoneId.of("Asia/Manila")
    private val schedule = DaySchedule(LocalTime.of(7, 0), LocalTime.of(23, 0)) // Last reminder before 22:00.
    private val tomorrowWake = at("07:00", "2026-12-24")

    private fun at(time: String, date: String = "2026-12-23"): Instant =
        LocalDateTime.parse("${date}T$time").atZone(zone).toInstant()

    private fun drink(time: String, ml: Int = 250, type: DrinkType = DrinkType.WATER) =
        Drink(0, at(time), LocalDate.parse("2026-12-23"), type, ml, type.countedMl(ml))

    private fun next(
        now: Instant,
        drinks: List<Drink> = emptyList(),
        goal: Int = 2000,
        lastReminder: Instant? = null,
        enabledAt: Instant? = null,
        ignored: Int = 0,
        snoozedUntil: Instant? = null,
    ) = nextReminder(
        ReminderState(now, zone, schedule, goal, 250, drinks, lastReminder, enabledAt, ignored, snoozedUntil),
    )

    @Test
    fun `first reminder is at wake time`() {
        assertEquals(at("07:00"), next(at("05:00")))
    }

    @Test
    fun `missed first reminder is due now`() {
        assertEquals(at("09:00"), next(at("09:00")))
    }

    @Test
    fun `turning reminders on midday waits one gap instead of firing at once`() {
        // 10 hours left, 8 cups left: 75 minutes.
        assertEquals(at("13:15"), next(at("12:00"), enabledAt = at("12:00")))
    }

    @Test
    fun `gap spreads what is left over the time left`() {
        // After 12:00: 10 hours, 1000 ml left is 4 cups: 150 minutes.
        val drinks = listOf(drink("09:00", 500), drink("12:00", 500))

        assertEquals(at("14:30"), next(at("12:00"), drinks))
    }

    @Test
    fun `recalculating later does not move the reminder`() {
        val drinks = listOf(drink("09:00", 500), drink("12:00", 500))

        assertEquals(next(at("12:00"), drinks), next(at("14:00"), drinks))
    }

    @Test
    fun `gap is never shorter than 45 minutes`() {
        assertEquals(at("20:45"), next(at("20:00"), lastReminder = at("20:00")))
    }

    @Test
    fun `gap is never longer than 180 minutes`() {
        assertEquals(at("11:00"), next(at("08:00"), listOf(drink("08:00", 1000)), goal = 1250))
    }

    @Test
    fun `later of drink and reminder counts`() {
        // From 14:00: 8 hours, 1500 ml left is 6 cups: 80 minutes.
        assertEquals(at("15:20"), next(at("14:00"), listOf(drink("12:00", 500)), lastReminder = at("14:00")))
    }

    @Test
    fun `reaching the goal waits until tomorrow`() {
        assertEquals(tomorrowWake, next(at("15:00"), listOf(drink("09:00", 1000), drink("14:00", 1000))))
    }

    @Test
    fun `no reminders in the last hour before sleep`() {
        assertEquals(tomorrowWake, next(at("22:00"), lastReminder = at("21:00")))
        assertEquals(tomorrowWake, next(at("21:30"), lastReminder = at("21:30")))
        assertEquals(tomorrowWake, next(at("01:00", "2026-12-24")))
    }

    @Test
    fun `three ignored reminders use the longest gap`() {
        assertEquals(at("13:00"), next(at("10:00"), lastReminder = at("10:00"), ignored = 3))
        // Two ignored keeps the normal gap: 12 hours, 8 cups: 90 minutes.
        assertEquals(at("11:30"), next(at("10:00"), lastReminder = at("10:00"), ignored = 2))
    }

    @Test
    fun `snooze replaces the normal gap`() {
        assertEquals(at("10:15"), next(at("10:00"), lastReminder = at("10:00"), snoozedUntil = at("10:15")))
    }

    @Test
    fun `drinking after a snooze cancels the snooze`() {
        // From 10:05: 715 minutes left, 7 cups: 102 minutes and a bit.
        val result = next(at("10:05"), listOf(drink("10:05")), lastReminder = at("10:00"), snoozedUntil = at("10:15"))

        assertEquals(at("10:05").plus(Duration.ofMinutes(715).dividedBy(7)), result)
    }

    @Test
    fun `a drink just before wake time delays the first reminder`() {
        // From 06:55: 905 minutes left, 7 cups: 129 minutes and a bit.
        val result = next(at("06:55"), listOf(drink("06:55")))

        assertEquals(at("06:55").plus(Duration.ofMinutes(905).dividedBy(7)), result)
    }

    @Test
    fun `drinking very fast before wake time still pauses reminders`() {
        // The normal gap would be 56 minutes (910 minutes, 16 cups), so the one hour pause decides.
        val result = next(at("06:50"), listOf(drink("06:50", 1100)), goal = 5000)

        assertEquals(at("07:50"), result)
    }

    @Test
    fun `a drink in the night does not bring reminders before wake time`() {
        assertEquals(at("07:00"), next(at("03:30"), listOf(drink("03:30"))))
    }

    @Test
    fun `drinks ahead of a clock that was moved back do not hold reminders off`() {
        assertEquals(at("10:00"), next(at("10:00"), listOf(drink("20:00", 1100)), goal = 5000))
        // Timed from the 10:00 reminder, so waiting does not move it. 12 hours, 3900 ml is 16 cups: 45 minutes.
        assertEquals(at("10:45"), next(at("10:30"), listOf(drink("20:00", 1100)), goal = 5000, lastReminder = at("10:00")))
        assertEquals(
            at("10:15"),
            next(at("10:05"), listOf(drink("20:00")), lastReminder = at("10:00"), snoozedUntil = at("10:15")),
        )
    }

    @Test
    fun `a snooze that Android delivers late is still due`() {
        assertEquals(at("10:20"), next(at("10:20"), lastReminder = at("10:00"), snoozedUntil = at("10:15")))
    }

    @Test
    fun `snooze does not run past the reminder window or a reached goal`() {
        assertEquals(tomorrowWake, next(at("21:55"), lastReminder = at("21:55"), snoozedUntil = at("22:10")))
        assertEquals(
            tomorrowWake,
            next(at("10:00"), listOf(drink("08:00", 1000), drink("09:55", 1000)), snoozedUntil = at("10:15")),
        )
    }

    @Test
    fun `yesterday's reminder does not delay today`() {
        assertEquals(at("08:00"), next(at("08:00"), lastReminder = at("21:30", "2026-12-22")))
    }

    @Test
    fun `clock moved back does not push reminders far ahead`() {
        // The last reminder is now in the future, so it counts as now. 12 hours, 8 cups: 90 minutes.
        assertEquals(at("11:30"), next(at("10:00"), lastReminder = at("20:00")))
    }

    @Test
    fun `drinking very fast pauses reminders for an hour after the last drink`() {
        val fast = listOf(drink("20:00", 600), drink("20:30", 500))

        assertEquals(at("21:30"), fastDrinkingPauseUntil(fast))
        assertEquals(at("21:30"), next(at("20:30"), fast, goal = 3000))
    }

    @Test
    fun `exactly one litre in an hour, or more over a longer time, is not flagged`() {
        assertNull(fastDrinkingPauseUntil(emptyList()))
        assertNull(fastDrinkingPauseUntil(listOf(drink("12:00", 500), drink("12:30", 500))))
        assertNull(fastDrinkingPauseUntil(listOf(drink("12:00", 600), drink("13:01", 600))))
    }

    @Test
    fun `result is never in the past`() {
        val times = (0L until 48L).map { at("00:00").plus(Duration.ofMinutes(30 * it)) }

        times.forEach { now -> assert(next(now, listOf(drink("08:00"))) >= now) { "past reminder at $now" } }
    }
}
