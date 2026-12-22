package com.hydropal.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class GoalTest {
    private fun goal(
        sex: Sex = Sex.UNSPECIFIED,
        kg: Double = 65.0,
        activity: Activity = Activity.LOW,
        climate: Climate = Climate.MILD,
    ) = calculateGoal(GoalFactors(sex, kg, activity, climate))

    @Test
    fun `matches the worked example in the plan`() {
        val result = goal(Sex.FEMALE, 54.0, Activity.MODERATE, Climate.HOT)

        assertEquals(GoalBreakdown(baseMl = 1440, activityMl = 250, climateMl = 500, totalMl = 2200), result)
    }

    @Test
    fun `reference weights give the base amount`() {
        assertEquals(2000, goal(Sex.MALE, 70.0).totalMl)
        assertEquals(1600, goal(Sex.FEMALE, 60.0).totalMl)
        assertEquals(1800, goal(Sex.UNSPECIFIED, 65.0).totalMl)
    }

    @Test
    fun `weight effect is limited at both ends`() {
        assertEquals(1600, goal(Sex.MALE, 35.0).totalMl)
        assertEquals(2600, goal(Sex.MALE, 200.0).totalMl)
    }

    @Test
    fun `total never exceeds the maximum`() {
        assertEquals(3500, goal(Sex.MALE, 200.0, Activity.HIGH, Climate.HOT).totalMl)
    }

    @Test
    fun `total is rounded to the nearest 50`() {
        assertEquals(1650, goal(Sex.FEMALE, 61.0).totalMl)
    }

    @Test
    fun `impossible weight is rejected`() {
        assertThrows(IllegalArgumentException::class.java) { goal(kg = 0.0) }
        assertThrows(IllegalArgumentException::class.java) { goal(kg = Double.NaN) }
    }

    @Test
    fun `cups left rounds up and stops at zero`() {
        assertEquals(4, cupsLeft(goalMl = 2200, countedMl = 1250, cupMl = 250))
        assertEquals(1, cupsLeft(goalMl = 2200, countedMl = 2199, cupMl = 250))
        assertEquals(0, cupsLeft(goalMl = 2200, countedMl = 2500, cupMl = 250))
    }

    @Test
    fun `drinks count by their percentage`() {
        assertEquals(250, DrinkType.WATER.countedMl(250))
        assertEquals(190, DrinkType.TEA.countedMl(200))
        assertEquals(225, DrinkType.COFFEE.countedMl(250))
    }
}
