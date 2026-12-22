package com.hydropal.app.data

import com.hydropal.app.domain.CUSTOM_GOAL_RANGE_ML
import com.hydropal.app.domain.DRINK_AMOUNT_RANGE_ML
import com.hydropal.app.domain.DayTotal
import com.hydropal.app.domain.Drink
import com.hydropal.app.domain.DrinkType
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The only way to read or change drinks, so the app, notification and widget always agree. */
class DrinkRepository(private val dao: DrinkDao) {

    /** Returns the new drink's id, which Undo needs. [goalMl] is kept only if the day has no goal yet. */
    suspend fun log(type: DrinkType, amountMl: Int, time: Instant, day: LocalDate, goalMl: Int): Long {
        requireAmount(amountMl)
        requireGoal(goalMl)
        val drink = DrinkEntity(
            time = time,
            day = day,
            type = type,
            amountMl = amountMl,
            countedMl = type.countedMl(amountMl),
        )
        return dao.log(drink, goalMl)
    }

    suspend fun update(id: Long, type: DrinkType, amountMl: Int) {
        requireAmount(amountMl)
        dao.update(id, type, amountMl, type.countedMl(amountMl))
    }

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun setGoal(day: LocalDate, goalMl: Int) {
        requireGoal(goalMl)
        dao.setGoal(DailyGoalEntity(day, goalMl))
    }

    suspend fun allDrinks(): List<DrinkEntity> = dao.allDrinks()

    suspend fun allGoals(): List<DailyGoalEntity> = dao.allGoals()

    /** All or nothing. */
    suspend fun replaceAll(drinks: List<DrinkEntity>, goals: List<DailyGoalEntity>) = dao.replaceAll(drinks, goals)

    fun observeDrinks(day: LocalDate): Flow<List<Drink>> =
        dao.observeDrinks(day).map { drinks -> drinks.map { it.toDrink() } }

    /** Oldest first. Days without drinks are left out. */
    fun observeDayTotals(from: LocalDate, to: LocalDate): Flow<List<DayTotal>> = dao.observeDayTotals(from, to)

    /** Largest first. */
    fun observeTypeTotals(from: LocalDate, to: LocalDate): Flow<List<TypeTotal>> = dao.observeTypeTotals(from, to)

    fun observeCounts(): Flow<DrinkCounts> = dao.observeCounts()

    private fun requireAmount(amountMl: Int) =
        require(amountMl in DRINK_AMOUNT_RANGE_ML) { "Amount must be within $DRINK_AMOUNT_RANGE_ML ml" }

    private fun requireGoal(goalMl: Int) =
        require(goalMl in CUSTOM_GOAL_RANGE_ML) { "Goal must be within $CUSTOM_GOAL_RANGE_ML ml" }

    private fun DrinkEntity.toDrink() = Drink(id, time, day, type, amountMl, countedMl)
}
