package com.hydropal.app.domain

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class AwakeWindow(val wake: Instant, val sleep: Instant)

/**
 * A person's day. It switches halfway through their sleep instead of at midnight, so a late drink
 * counts for the evening it belongs to. Each day is named after the date they wake up.
 */
data class DaySchedule(val wake: LocalTime, val sleep: LocalTime) {
    init {
        require(wake != sleep) { "Wake and sleep times must differ" }
    }

    private val halfSleep: Duration = minutesBetween(sleep, wake).dividedBy(2)

    fun dayStart(day: LocalDate, zone: ZoneId): Instant =
        day.atTime(wake).minus(halfSleep).atZone(zone).toInstant()

    fun dayOf(moment: Instant, zone: ZoneId): LocalDate {
        val date = moment.atZone(zone).toLocalDate()
        return when {
            moment >= dayStart(date.plusDays(1), zone) -> date.plusDays(1)
            moment >= dayStart(date, zone) -> date
            else -> date.minusDays(1)
        }
    }

    fun awakeWindow(day: LocalDate, zone: ZoneId): AwakeWindow {
        val sleepDate = if (sleep > wake) day else day.plusDays(1)
        return AwakeWindow(
            wake = day.atTime(wake).atZone(zone).toInstant(),
            sleep = sleepDate.atTime(sleep).atZone(zone).toInstant(),
        )
    }

    private fun minutesBetween(from: LocalTime, to: LocalTime): Duration {
        val direct = Duration.between(from, to)
        return if (direct.isNegative) direct.plusDays(1) else direct
    }
}
