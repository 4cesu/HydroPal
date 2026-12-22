package com.hydropal.app.domain

import kotlin.math.roundToInt

/** Base is drinks only: 80% of the EFSA total water intake for ages 14 and up. See plan.md 3.2. */
enum class Sex(val baseMl: Int, val referenceKg: Double) {
    MALE(2000, 70.0),
    FEMALE(1600, 60.0),
    UNSPECIFIED(1800, 65.0),
}

enum class Activity(val extraMl: Int) { LOW(0), MODERATE(250), HIGH(500) }

enum class Climate(val extraMl: Int) { MILD(0), WARM(250), HOT(500) }

data class GoalFactors(val sex: Sex, val weightKg: Double, val activity: Activity, val climate: Climate)

data class GoalBreakdown(val baseMl: Int, val activityMl: Int, val climateMl: Int, val totalMl: Int)

/** Goals a person may set by hand. */
val CUSTOM_GOAL_RANGE_ML = 500..5000

private val CALCULATED_GOAL_RANGE_ML = 1200..3500
private const val MIN_WEIGHT_EFFECT = 0.8
private const val MAX_WEIGHT_EFFECT = 1.3
private const val GOAL_STEP_ML = 50

fun calculateGoal(factors: GoalFactors): GoalBreakdown {
    require(factors.weightKg.isFinite() && factors.weightKg > 0) { "Weight must be above zero" }

    val weightEffect = (factors.weightKg / factors.sex.referenceKg).coerceIn(MIN_WEIGHT_EFFECT, MAX_WEIGHT_EFFECT)
    val baseMl = (factors.sex.baseMl * weightEffect).roundToInt()
    val sumMl = baseMl + factors.activity.extraMl + factors.climate.extraMl
    val roundedMl = (sumMl / GOAL_STEP_ML.toDouble()).roundToInt() * GOAL_STEP_ML

    return GoalBreakdown(
        baseMl = baseMl,
        activityMl = factors.activity.extraMl,
        climateMl = factors.climate.extraMl,
        totalMl = roundedMl.coerceIn(CALCULATED_GOAL_RANGE_ML),
    )
}

/** Usual cups still needed to reach the goal, rounded up. */
fun cupsLeft(goalMl: Int, countedMl: Int, cupMl: Int): Int {
    require(cupMl > 0) { "Cup size must be above zero" }
    val leftMl = (goalMl - countedMl).coerceAtLeast(0)
    return (leftMl + cupMl - 1) / cupMl
}
