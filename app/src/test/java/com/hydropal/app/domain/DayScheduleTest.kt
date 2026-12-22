package com.hydropal.app.domain

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DayScheduleTest {
    private val manila = ZoneId.of("Asia/Manila")
    private val newYork = ZoneId.of("America/New_York")
    private val usual = schedule("07:00", "23:00") // Day switches at 03:00.

    private fun schedule(wake: String, sleep: String) = DaySchedule(LocalTime.parse(wake), LocalTime.parse(sleep))
    private fun at(text: String, zone: ZoneId = manila) = LocalDateTime.parse(text).atZone(zone).toInstant()
    private fun day(text: String) = LocalDate.parse(text)

    @Test
    fun `a drink after midnight still belongs to the evening before`() {
        assertEquals(day("2026-12-23"), usual.dayOf(at("2026-12-24T00:30"), manila))
        assertEquals(day("2026-12-23"), usual.dayOf(at("2026-12-24T02:59"), manila))
        assertEquals(day("2026-12-24"), usual.dayOf(at("2026-12-24T03:00"), manila))
    }

    @Test
    fun `late sleeper switches day in the middle of their sleep`() {
        val late = schedule("12:00", "04:00")

        assertEquals(day("2026-12-23"), late.dayOf(at("2026-12-24T07:59"), manila))
        assertEquals(day("2026-12-24"), late.dayOf(at("2026-12-24T08:00"), manila))
    }

    @Test
    fun `very early sleeper switches day before midnight`() {
        val early = schedule("02:00", "18:00") // Middle of sleep is 22:00.

        assertEquals(day("2026-12-23"), early.dayOf(at("2026-12-23T21:59"), manila))
        assertEquals(day("2026-12-24"), early.dayOf(at("2026-12-23T22:00"), manila))
        assertEquals(at("2026-12-23T22:00"), early.dayStart(day("2026-12-24"), manila))
    }

    @Test
    fun `awake window can cross midnight`() {
        val window = schedule("12:00", "04:00").awakeWindow(day("2026-12-23"), manila)

        assertEquals(at("2026-12-23T12:00"), window.wake)
        assertEquals(at("2026-12-24T04:00"), window.sleep)
    }

    @Test
    fun `day start agrees with the day it starts`() {
        listOf(usual, schedule("12:00", "04:00"), schedule("02:00", "18:00"), schedule("16:00", "08:00")).forEach {
            val start = it.dayStart(day("2026-12-24"), manila)
            assertEquals(day("2026-12-24"), it.dayOf(start, manila))
            assertEquals(day("2026-12-23"), it.dayOf(start.minusMillis(1), manila))
        }
    }

    @Test
    fun `same moment can be a different day in another time zone`() {
        val moment = at("2026-12-24T09:00", manila)

        assertEquals(day("2026-12-24"), usual.dayOf(moment, manila))
        assertEquals(day("2026-12-23"), usual.dayOf(moment, newYork))
    }

    @Test
    fun `wake time stays on the clock when daylight saving starts`() {
        // Clocks jump forward on 14 March 2027 in New York.
        val before = usual.awakeWindow(day("2027-03-13"), newYork)
        val after = usual.awakeWindow(day("2027-03-14"), newYork)

        assertEquals(at("2027-03-14T07:00", newYork), after.wake)
        assertEquals(Duration.ofHours(23), Duration.between(before.wake, after.wake))
    }

    @Test
    fun `day still switches when daylight saving skips the switch time`() {
        val skipped = schedule("06:00", "23:00") // Middle of sleep is 02:30, which does not exist that night.

        val start = skipped.dayStart(day("2027-03-14"), newYork)

        assertEquals(day("2027-03-14"), skipped.dayOf(start, newYork))
        assertEquals(day("2027-03-13"), skipped.dayOf(start.minusMillis(1), newYork))
    }

    @Test
    fun `equal wake and sleep times are rejected`() {
        assertThrows(IllegalArgumentException::class.java) { schedule("07:00", "07:00") }
    }
}
