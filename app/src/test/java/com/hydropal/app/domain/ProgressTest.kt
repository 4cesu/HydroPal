package com.hydropal.app.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressTest {
    private val today = LocalDate.of(2026, 12, 23)

    private fun daysAgo(ago: Long, counted: Int = 2000, goal: Int = 2000) = DayTotal(today.minusDays(ago), counted, goal)

    @Test
    fun `no history means no streak`() {
        assertEquals(Streaks(0, 0), calculateStreaks(emptyList(), today))
    }

    @Test
    fun `unfinished today keeps yesterday's streak`() {
        val days = listOf(daysAgo(0, counted = 100), daysAgo(1), daysAgo(2))

        assertEquals(Streaks(current = 2, best = 2), calculateStreaks(days, today))
    }

    @Test
    fun `finished today adds to the streak`() {
        assertEquals(3, calculateStreaks(listOf(daysAgo(0), daysAgo(1), daysAgo(2)), today).current)
    }

    @Test
    fun `a missed or empty day breaks the streak but best is kept`() {
        val missed = listOf(daysAgo(0), daysAgo(1, counted = 1999), daysAgo(2), daysAgo(3))
        val empty = listOf(daysAgo(0), daysAgo(2), daysAgo(3))

        assertEquals(Streaks(current = 1, best = 2), calculateStreaks(missed, today))
        assertEquals(Streaks(current = 1, best = 2), calculateStreaks(empty, today))
    }

    @Test
    fun `each day is judged by its own goal`() {
        val days = listOf(daysAgo(0, 1600, 1500), daysAgo(1, 1600, 2000))

        assertEquals(1, calculateStreaks(days, today).current)
    }

    @Test
    fun `order of days does not matter`() {
        assertEquals(3, calculateStreaks(listOf(daysAgo(1), daysAgo(0), daysAgo(2)), today).best)
    }

    @Test
    fun `badges show progress and never go past their target`() {
        val badges = calculateBadges(Streaks(current = 4, best = 7), drinkCount = 250, drinkTypeCount = 4, goalsMet = 9)
            .associateBy { it.badge }

        assertTrue(badges.getValue(Badge.STREAK_7).earned)
        assertEquals(7, badges.getValue(Badge.STREAK_7).progress)
        assertFalse(badges.getValue(Badge.STREAK_30).earned)
        assertEquals(4, badges.getValue(Badge.STREAK_30).progress)
        assertEquals(100, badges.getValue(Badge.DRINKS_100).progress)
        assertFalse(badges.getValue(Badge.DRINK_TYPES_5).earned)
        assertTrue(badges.getValue(Badge.FIRST_GOAL).earned)
        assertEquals(Badge.entries.size, badges.size)
    }

    @Test
    fun `new user has no badges`() {
        assertTrue(calculateBadges(Streaks(0, 0), 0, 0, 0).none { it.earned })
    }
}
