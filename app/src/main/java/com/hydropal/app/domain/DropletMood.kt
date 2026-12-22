package com.hydropal.app.domain

import java.time.Duration
import java.time.Instant
import java.time.ZoneId

enum class DropletMood { THIRSTY, OKAY, HAPPY, CELEBRATING, SLEEPING }

private const val THIRSTY_BEHIND = 0.25
private const val OKAY_BEHIND = 0.10

/** Mood from how far progress is behind where it should be at this time of day. */
fun droplet(now: Instant, zone: ZoneId, schedule: DaySchedule, countedMl: Int, goalMl: Int): DropletMood {
    if (countedMl >= goalMl) return DropletMood.CELEBRATING

    val window = schedule.awakeWindow(schedule.dayOf(now, zone), zone)
    if (now < window.wake || now >= window.sleep) return DropletMood.SLEEPING

    val end = window.sleep.minus(QUIET_BEFORE_SLEEP)
    val dayDone = Duration.between(window.wake, now).toMinutes().toDouble() / Duration.between(window.wake, end).toMinutes()
    val behind = dayDone.coerceAtMost(1.0) - countedMl.toDouble() / goalMl
    return when {
        behind > THIRSTY_BEHIND -> DropletMood.THIRSTY
        behind > OKAY_BEHIND -> DropletMood.OKAY
        else -> DropletMood.HAPPY
    }
}
