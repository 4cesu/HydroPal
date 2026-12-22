package com.hydropal.app.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryTest {
    private val today = LocalDate.of(2026, 12, 23)
    private fun total(daysAgo: Long, ml: Int, goal: Int = 2000) = DayTotal(today.minusDays(daysAgo), ml, goal)
    private fun bars(range: HistoryRange, totals: List<DayTotal>, selected: LocalDate = today) =
        historyBars(range, range.periodWith(selected, today), totals, 2200)

    @Test
    fun `periods end today`() {
        assertEquals(Period(today, today), HistoryRange.DAY.periodWith(today, today))
        assertEquals(Period(LocalDate.of(2026, 12, 17), today), HistoryRange.WEEK.periodWith(today, today))
        assertEquals(Period(LocalDate.of(2026, 11, 24), today), HistoryRange.MONTH.periodWith(today, today))
        assertEquals(Period(LocalDate.of(2026, 1, 1), today), HistoryRange.YEAR.periodWith(today, today))
    }

    @Test
    fun `an older day falls in the matching earlier period`() {
        assertEquals(
            Period(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 16)),
            HistoryRange.WEEK.periodWith(LocalDate.of(2026, 12, 16), today),
        )
        assertEquals(
            Period(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31)),
            HistoryRange.YEAR.periodWith(LocalDate.of(2025, 12, 31), today),
        )
    }

    @Test
    fun `moving back and forward returns, and never passes today`() {
        HistoryRange.entries.forEach { range ->
            val back = range.move(today, -1, today)
            assertTrue(range.periodWith(back, today).to < today)
            assertEquals(today, range.move(back, 1, today))
            assertEquals(today, range.move(today, 1, today))
        }
    }

    @Test
    fun `no data gives empty bars and no summary`() {
        listOf(HistoryRange.WEEK to 7, HistoryRange.MONTH to 30, HistoryRange.YEAR to 12).forEach { (range, count) ->
            val bars = bars(range, emptyList())
            assertEquals(count, bars.size)
            assertTrue(bars.all { it.averageMl == 0 && !it.goalMet && it.goalMl == 2200 })
            assertNull(summarize(bars))
        }
    }

    @Test
    fun `one day of data fills one bar`() {
        val bars = bars(HistoryRange.WEEK, listOf(total(2, 2100)))

        assertEquals(listOf(0, 0, 0, 0, 2100, 0, 0), bars.map { it.averageMl })
        assertTrue(bars[4].goalMet)
        assertEquals(HistorySummary(2100, 1, 1, total(2, 2100)), summarize(bars))
    }

    @Test
    fun `a year of data is averaged per month over days with drinks`() {
        // 1000 ml on odd days of the month, 3000 ml on even days, nothing on the 31st.
        val totals = (0L until 365).map { today.minusDays(it) }.filter { it.dayOfMonth != 31 }
            .map { DayTotal(it, if (it.dayOfMonth % 2 == 0) 3000 else 1000, 2000) }

        val bars = bars(HistoryRange.YEAR, totals)

        assertEquals(12, bars.size)
        assertEquals(2000, bars[0].averageMl) // January: 15 odd and 15 even days.
        assertEquals(30, bars[0].days.size)
        assertEquals(LocalDate.of(2026, 1, 31), bars[0].to)
        assertEquals(today, bars.last().to)
        assertEquals(totals.count { it.day.year == 2026 }, bars.sumOf { it.days.size })
        assertEquals(totals.count { it.day.year == 2026 && it.countedMl == 3000 }, summarize(bars)!!.daysMet)
    }

    @Test
    fun `each day is judged by its own goal`() {
        val bars = bars(HistoryRange.WEEK, listOf(total(1, 1600, 1500), total(0, 1600, 2000)))

        assertTrue(bars[5].goalMet)
        assertFalse(bars[6].goalMet)
        assertEquals(1500, bars[5].goalMl)
    }

    @Test
    fun `day view puts drinks in the right hour, including after midnight`() {
        val zone = ZoneId.of("Asia/Manila")
        val schedule = DaySchedule(LocalTime.of(7, 0), LocalTime.of(23, 0)) // Day starts at 3:00.
        fun drink(time: String) =
            Drink(0, LocalDateTime.parse(time).atZone(zone).toInstant(), today, DrinkType.WATER, 250, 250)

        val hours = amountsByHour(
            listOf(drink("2026-12-23T03:00"), drink("2026-12-23T09:10"), drink("2026-12-23T09:50"), drink("2026-12-24T01:00")),
            schedule.firstHour(today, zone),
        )

        assertEquals(24, hours.size)
        assertEquals(mapOf(0 to 250, 6 to 500, 22 to 250), hours.withIndex().filter { it.value > 0 }.associate { it.index to it.value })
    }
}
