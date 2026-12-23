package com.hydropal.app.domain

import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** Everything needed to pick the next reminder. [drinksToday] must all belong to the current day. */
data class ReminderState(
    val now: Instant,
    val zone: ZoneId,
    val schedule: DaySchedule,
    val goalMl: Int,
    val cupMl: Int,
    val drinksToday: List<Drink>,
    val lastReminderAt: Instant? = null,
    val enabledAt: Instant? = null,
    val ignoredInARow: Int = 0,
    val snoozedUntil: Instant? = null,
)

internal val QUIET_BEFORE_SLEEP = Duration.ofHours(1)
private val MIN_GAP = Duration.ofMinutes(45)
private val MAX_GAP = Duration.ofMinutes(180)
private const val IGNORED_BEFORE_BACKING_OFF = 3

private val FAST_DRINKING_WINDOW = Duration.ofHours(1)
private const val FAST_DRINKING_LIMIT_ML = 1000

/** When to remind next. Equal to now when a reminder is already due. Rules are in plan.md 3.4. */
fun nextReminder(state: ReminderState): Instant = with(state) {
    val today = schedule.dayOf(now, zone)
    val firstToday = schedule.awakeWindow(today, zone).wake
    val endToday = schedule.awakeWindow(today, zone).sleep.minus(QUIET_BEFORE_SLEEP)
    val firstTomorrow = schedule.awakeWindow(today.plusDays(1), zone).wake

    val leftCups = cupsLeft(goalMl, drinksToday.sumOf { it.countedMl }, cupMl)
    if (leftCups == 0) return firstTomorrow

    val planned = activeSnooze() ?: plannedTime(firstToday, endToday, leftCups)
    val pause = fastDrinkingPauseUntil(pastDrinks())
    val candidate = listOfNotNull(planned, pause, firstToday, now).max()
    return if (candidate < endToday) candidate else firstTomorrow
}

/**
 * Drinks lie in the future if the clock was moved back. They still count towards the goal, but timing
 * reminders from them would push each reminder ahead again and again, so none would ever be due.
 */
private fun ReminderState.pastDrinks(): List<Drink> = drinksToday.filter { it.time <= now }

/** A snooze lasts until its reminder is shown, which clears it, or until something is drunk after the reminder. */
private fun ReminderState.activeSnooze(): Instant? {
    val drankSinceReminder = pastDrinks().any { it.time > (lastReminderAt ?: Instant.MIN) }
    return snoozedUntil?.takeUnless { drankSinceReminder }
}

private fun ReminderState.plannedTime(firstToday: Instant, endToday: Instant, leftCups: Int): Instant {
    // A reminder event after now means the clock was moved back, so treat it as now.
    // Drinks before wake time count, but reminder events from an earlier day do not.
    val reminderEvents = listOfNotNull(lastReminderAt, enabledAt).filter { it >= firstToday }
    val lastEvent = (pastDrinks().map { it.time } + reminderEvents)
        .maxOrNull()
        ?.coerceAtMost(now)
        ?: return firstToday

    val evenGap = Duration.between(lastEvent, endToday).dividedBy(leftCups.toLong())
    val gap = if (ignoredInARow >= IGNORED_BEFORE_BACKING_OFF) MAX_GAP else evenGap.coerceIn(MIN_GAP, MAX_GAP)
    return lastEvent.plus(gap)
}

/** Set when more than a litre was logged within the hour up to the last drink. */
fun fastDrinkingPauseUntil(drinks: List<Drink>): Instant? {
    val lastTime = drinks.maxOfOrNull { it.time } ?: return null
    val recentMl = drinks.filter { it.time >= lastTime.minus(FAST_DRINKING_WINDOW) }.sumOf { it.amountMl }
    return if (recentMl > FAST_DRINKING_LIMIT_ML) lastTime.plus(FAST_DRINKING_WINDOW) else null
}
