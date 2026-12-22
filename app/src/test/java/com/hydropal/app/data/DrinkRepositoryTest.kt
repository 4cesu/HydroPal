package com.hydropal.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hydropal.app.domain.DaySchedule
import com.hydropal.app.domain.DayTotal
import com.hydropal.app.domain.DrinkType
import com.hydropal.app.domain.HistoryRange
import com.hydropal.app.domain.historyBars
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DrinkRepositoryTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val zone = ZoneId.of("Asia/Manila")
    private val schedule = DaySchedule(LocalTime.of(7, 0), LocalTime.of(23, 0))
    private val day = LocalDate.of(2026, 12, 23)
    private lateinit var database: HydroPalDatabase
    private lateinit var repository: DrinkRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(context, HydroPalDatabase::class.java).build()
        repository = DrinkRepository(database.drinkDao())
    }

    @After
    fun tearDown() = database.close()

    private suspend fun log(
        time: String = "2026-12-23T12:00",
        ml: Int = 250,
        type: DrinkType = DrinkType.WATER,
        goal: Int = 2000,
        repo: DrinkRepository = repository,
    ) = repo.log(type, ml, LocalDateTime.parse(time).atZone(zone).toInstant(), schedule.dayOf(LocalDateTime.parse(time).atZone(zone).toInstant(), zone), goal)

    private suspend fun totals() = repository.observeDayTotals(day.minusDays(30), day.plusDays(30)).first()

    @Test
    fun `logged drink comes back unchanged`() = runTest {
        val id = log(ml = 200, type = DrinkType.TEA)

        val drink = repository.observeDrinks(day).first().single()

        assertEquals(id, drink.id)
        assertEquals(DrinkType.TEA, drink.type)
        assertEquals(200, drink.amountMl)
        assertEquals(190, drink.countedMl)
        assertEquals(LocalDateTime.parse("2026-12-23T12:00").atZone(zone).toInstant(), drink.time)
    }

    @Test
    fun `drink after midnight is saved on the evening before`() = runTest {
        log(time = "2026-12-24T01:00")

        assertEquals(1, repository.observeDrinks(day).first().size)
    }

    @Test
    fun `undo removes only that drink`() = runTest {
        val first = log(time = "2026-12-23T10:00")
        val second = log(time = "2026-12-23T11:00")

        repository.delete(second)

        assertEquals(listOf(first), repository.observeDrinks(day).first().map { it.id })
    }

    @Test
    fun `editing changes amount and type but keeps the day`() = runTest {
        val id = log()

        repository.update(id, DrinkType.COFFEE, 100)

        val drink = repository.observeDrinks(day).first().single()
        assertEquals(DrinkType.COFFEE, drink.type)
        assertEquals(90, drink.countedMl)
        assertEquals(day, drink.day)
    }

    @Test
    fun `changing the goal affects only that day`() = runTest {
        log(time = "2026-12-22T12:00", ml = 500)
        log(ml = 500)

        repository.setGoal(day, 2500)
        log(ml = 250, goal = 3000) // The goal already saved for the day must win.

        assertEquals(listOf(DayTotal(day.minusDays(1), 500, 2000), DayTotal(day, 750, 2500)), totals())
    }

    @Test
    fun `a day whose drinks were all deleted is empty again`() = runTest {
        repository.delete(log())

        assertTrue(totals().isEmpty())
    }

    @Test
    fun `counts drinks and different types`() = runTest {
        log(); log(); log(type = DrinkType.MILK)

        assertEquals(DrinkCounts(drinks = 3, types = 2), repository.observeCounts().first())
    }

    @Test
    fun `amounts and goals out of range are rejected`() = runTest {
        listOf(0, -5, 2001).forEach { ml ->
            assertThrows(IllegalArgumentException::class.java) { kotlinx.coroutines.runBlocking { log(ml = ml) } }
        }
        listOf(499, 5001).forEach { goal ->
            assertThrows(IllegalArgumentException::class.java) {
                kotlinx.coroutines.runBlocking { repository.setGoal(day, goal) }
            }
        }
        assertTrue(repository.observeDrinks(day).first().isEmpty())
    }

    @Test
    fun `data survives closing and reopening the app`() = runTest {
        val name = "reopen-test.db"
        val firstRun = HydroPalDatabase.create(context, name)
        log(repo = DrinkRepository(firstRun.drinkDao()))
        firstRun.close()

        val secondRun = HydroPalDatabase.create(context, name)
        val drinks = DrinkRepository(secondRun.drinkDao()).observeDrinks(day).first()
        secondRun.close()

        assertEquals(1, drinks.size)
    }

    @Test
    fun `charts match the database over a full year`() = runTest {
        val ids = (0L until 365).map { back ->
            log("${day.minusDays(back)}T10:00", ml = 1000 + back.toInt())
            log("${day.minusDays(back)}T15:00", ml = 500, type = DrinkType.TEA)
        }
        repository.delete(ids[10])
        val period = HistoryRange.YEAR.periodWith(day, day)

        val bars = historyBars(HistoryRange.YEAR, period, repository.observeDayTotals(period.from, period.to).first(), 2000)
        val types = repository.observeTypeTotals(period.from, period.to).first()

        val days = (0 until 365).filter { !day.minusDays(it.toLong()).isBefore(period.from) }
        assertEquals(days.sumOf { 1000 + it + if (it == 10) 0 else 475 }, bars.flatMap { it.days }.sumOf { it.countedMl })
        assertEquals(listOf(DrinkType.WATER, DrinkType.TEA), types.map { it.type })
        assertEquals(500 * (days.size - 1), types[1].amountMl)
    }
}
