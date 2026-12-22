package com.hydropal.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

private const val DAYS_IN_WEEK = 7L
private const val DAYS_IN_MONTH = 30L
private const val MONTHS_IN_YEAR = 12L
const val HOURS_IN_DAY = 24

data class Period(val from: LocalDate, val to: LocalDate)

/** Each range ends today, or a whole number of ranges before today. */
enum class HistoryRange {
    DAY, WEEK, MONTH, YEAR;

    fun periodWith(selected: LocalDate, today: LocalDate): Period = when (this) {
        DAY -> Period(selected, selected)
        WEEK -> daysEndingBefore(selected, today, DAYS_IN_WEEK)
        MONTH -> daysEndingBefore(selected, today, DAYS_IN_MONTH)
        YEAR -> {
            val now = YearMonth.from(today)
            val yearsBack = ChronoUnit.MONTHS.between(YearMonth.from(selected), now) / MONTHS_IN_YEAR
            val last = now.minusMonths(yearsBack * MONTHS_IN_YEAR)
            Period(last.minusMonths(MONTHS_IN_YEAR - 1).atDay(1), minOf(last.atEndOfMonth(), today))
        }
    }

    /** The same place in the previous (-1) or next (+1) period, never after today. */
    fun move(selected: LocalDate, by: Int, today: LocalDate): LocalDate {
        val moved = when (this) {
            DAY -> selected.plusDays(by.toLong())
            WEEK -> selected.plusDays(by * DAYS_IN_WEEK)
            MONTH -> selected.plusDays(by * DAYS_IN_MONTH)
            YEAR -> selected.plusMonths(by * MONTHS_IN_YEAR)
        }
        return minOf(moved, today)
    }

    private fun daysEndingBefore(selected: LocalDate, today: LocalDate, length: Long): Period {
        val periodsBack = ChronoUnit.DAYS.between(selected, today) / length
        val to = today.minusDays(periodsBack * length)
        return Period(to.minusDays(length - 1), to)
    }
}

/** A day, or a month in the year view. [days] holds only the days with drinks. */
data class HistoryBar(val from: LocalDate, val to: LocalDate, val days: List<DayTotal>, val goalMl: Int) {
    /** Per day with drinks. Days without any are left out, not counted as zero. */
    val averageMl: Int = days.averageMl()
    val goalMet: Boolean get() = days.isNotEmpty() && averageMl >= goalMl
}

/** [totals] may cover more than the period. [currentGoalMl] is used where a bar has no saved goal. */
fun historyBars(range: HistoryRange, period: Period, totals: List<DayTotal>, currentGoalMl: Int): List<HistoryBar> {
    val byDay = totals.filter { it.day >= period.from && it.day <= period.to }.associateBy { it.day }
    val spans = if (range == HistoryRange.YEAR) {
        generateSequence(YearMonth.from(period.from)) { it.plusMonths(1) }
            .takeWhile { it <= YearMonth.from(period.to) }
            .map { Period(it.atDay(1), minOf(it.atEndOfMonth(), period.to)) }
    } else {
        generateSequence(period.from) { it.plusDays(1) }.takeWhile { it <= period.to }.map { Period(it, it) }
    }
    return spans.map { span ->
        val days = generateSequence(span.from) { it.plusDays(1) }.takeWhile { it <= span.to }.mapNotNull(byDay::get).toList()
        val goal = if (days.isEmpty()) currentGoalMl else days.map { it.goalMl }.average().roundToInt()
        HistoryBar(span.from, span.to, days, goal)
    }.toList()
}

data class HistorySummary(val averageMl: Int, val daysMet: Int, val days: Int, val best: DayTotal)

/** Null when nothing was logged. */
fun summarize(bars: List<HistoryBar>): HistorySummary? {
    val days = bars.flatMap { it.days }
    val best = days.maxByOrNull { it.countedMl } ?: return null
    return HistorySummary(days.averageMl(), days.count { it.goalMet }, days.size, best)
}

/** Counted ml for each hour of the day, starting at [dayStart]. */
fun amountsByHour(drinks: List<Drink>, dayStart: Instant): List<Int> {
    val byHour = drinks.groupBy { ChronoUnit.HOURS.between(dayStart, it.time).toInt().coerceIn(0, HOURS_IN_DAY - 1) }
    return List(HOURS_IN_DAY) { hour -> byHour[hour].orEmpty().sumOf { it.countedMl } }
}

/** The start of the hour in which the day begins. */
fun DaySchedule.firstHour(day: LocalDate, zone: ZoneId): Instant =
    dayStart(day, zone).atZone(zone).truncatedTo(ChronoUnit.HOURS).toInstant()

private fun List<DayTotal>.averageMl(): Int = if (isEmpty()) 0 else map { it.countedMl }.average().roundToInt()
