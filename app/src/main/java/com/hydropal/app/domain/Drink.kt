package com.hydropal.app.domain

import java.time.Instant
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * What can be logged, and how much of it counts toward the goal. The percentages are our estimates.
 * The names are stored in the database, so renaming one needs a migration.
 */
enum class DrinkType(val countsPercent: Int) {
    WATER(100),
    SPARKLING_WATER(100),
    SPORTS_DRINK(100),
    TEA(95),
    COFFEE(90),
    MILK(90),
    JUICE(90),
    SOFT_DRINK(90);

    fun countedMl(amountMl: Int): Int = (amountMl * countsPercent / 100.0).roundToInt()
}

val DRINK_AMOUNT_RANGE_ML = 1..2000

data class Drink(
    val id: Long,
    val time: Instant,
    val day: LocalDate,
    val type: DrinkType,
    val amountMl: Int,
    val countedMl: Int,
)
