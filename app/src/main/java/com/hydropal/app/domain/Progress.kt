package com.hydropal.app.domain

import java.time.LocalDate

/** One day with at least one drink. */
data class DayTotal(val day: LocalDate, val countedMl: Int, val goalMl: Int) {
    val goalMet: Boolean get() = countedMl >= goalMl
}

data class Streaks(val current: Int, val best: Int)

/** Days in a row with the goal met. Today only counts once it is met, and never breaks a streak. */
fun calculateStreaks(days: List<DayTotal>, today: LocalDate): Streaks {
    val metDays = days.filter { it.goalMet }.map { it.day }.toSet()
    val lastDay = if (today in metDays) today else today.minusDays(1)

    return Streaks(
        current = streakEndingOn(lastDay, metDays),
        best = metDays.filter { it.plusDays(1) !in metDays }.maxOfOrNull { streakEndingOn(it, metDays) } ?: 0,
    )
}

private fun streakEndingOn(day: LocalDate, metDays: Set<LocalDate>): Int =
    generateSequence(day) { it.minusDays(1) }.takeWhile { it in metDays }.count()

enum class Badge(val target: Int) {
    FIRST_DRINK(1),
    FIRST_GOAL(1),
    STREAK_3(3),
    STREAK_7(7),
    STREAK_30(30),
    STREAK_100(100),
    DRINKS_100(100),
    DRINK_TYPES_5(5),
}

data class BadgeProgress(val badge: Badge, val progress: Int, val earned: Boolean)

fun calculateBadges(streaks: Streaks, drinkCount: Int, drinkTypeCount: Int, goalsMet: Int): List<BadgeProgress> =
    Badge.entries.map { badge ->
        when (badge) {
            Badge.FIRST_DRINK, Badge.DRINKS_100 -> badge.progressOf(drinkCount)
            Badge.FIRST_GOAL -> badge.progressOf(goalsMet)
            Badge.DRINK_TYPES_5 -> badge.progressOf(drinkTypeCount)
            // A finished streak badge stays earned. An unfinished one shows the streak still running.
            Badge.STREAK_3, Badge.STREAK_7, Badge.STREAK_30, Badge.STREAK_100 ->
                badge.progressOf(if (streaks.best >= badge.target) streaks.best else streaks.current)
        }
    }

private fun Badge.progressOf(value: Int) = BadgeProgress(this, value.coerceAtMost(target), value >= target)
