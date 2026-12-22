package com.hydropal.app.data

import com.hydropal.app.domain.DayTotal
import com.hydropal.app.domain.Drink
import com.hydropal.app.domain.DrinkType
import com.hydropal.app.domain.DropletMood
import com.hydropal.app.domain.Period
import com.hydropal.app.domain.Streaks
import com.hydropal.app.domain.calculateStreaks
import com.hydropal.app.domain.cupsLeft
import com.hydropal.app.domain.droplet
import com.hydropal.app.domain.fastDrinkingPauseUntil
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

interface TimeSource {
    fun now(): Instant
    fun zone(): ZoneId
}

object DeviceTime : TimeSource {
    override fun now(): Instant = Instant.now()
    override fun zone(): ZoneId = ZoneId.systemDefault()
}

data class Today(
    val now: Instant,
    val day: LocalDate,
    val settings: Settings,
    val drinks: List<Drink>,
    val streaks: Streaks,
    val mood: DropletMood,
) {
    val goalMl: Int get() = settings.goalMl
    val countedMl: Int = drinks.sumOf { it.countedMl }
    val leftMl: Int get() = (goalMl - countedMl).coerceAtLeast(0)
    val goalMet: Boolean get() = leftMl == 0
    val cupsLeft: Int get() = cupsLeft(goalMl, countedMl, settings.cupMl)
    val progress: Float get() = (countedMl.toFloat() / goalMl).coerceIn(0f, 1f)
    val drinkingTooFast: Boolean get() = fastDrinkingPauseUntil(drinks)?.let { it > now } == true
}

/** The app, notification and widget all read and change data through here, so they always agree. */
class Hydration(
    private val drinks: DrinkRepository,
    private val settingsRepository: SettingsRepository,
    private val time: TimeSource,
) {
    /** Runs after every change. Used to reschedule reminders and refresh the widget. */
    var onChanged: suspend () -> Unit = {}

    val settings: Flow<Settings> = settingsRepository.settings

    /** Logs a drink now and returns its id, which Undo needs. */
    suspend fun log(type: DrinkType, amountMl: Int): Long {
        val current = settings.first()
        val now = time.now()
        val id = drinks.log(type, amountMl, now, current.schedule.dayOf(now, time.zone()), current.goalMl)
        onChanged()
        return id
    }

    suspend fun update(id: Long, type: DrinkType, amountMl: Int) {
        drinks.update(id, type, amountMl)
        onChanged()
    }

    suspend fun delete(id: Long) {
        drinks.delete(id)
        onChanged()
    }

    suspend fun changeSettings(transform: (Settings) -> Settings) {
        val before = settings.first()
        settingsRepository.update(transform)
        val after = settings.first()
        if (after.goalMl != before.goalMl) {
            drinks.setGoal(after.schedule.dayOf(time.now(), time.zone()), after.goalMl)
        }
        onChanged()
    }

    suspend fun backup(): Backup = Backup(settings.first(), drinks.allDrinks(), drinks.allGoals())

    /** Replaces everything. If any part fails, the old data stays. */
    suspend fun restore(backup: Backup) {
        val before = backup()
        drinks.replaceAll(backup.drinks, backup.goals)
        try {
            settingsRepository.update { backup.settings }
        } catch (e: Exception) {
            withContext(NonCancellable) { drinks.replaceAll(before.drinks, before.goals) }
            throw e
        }
        onChanged()
    }

    /** Back to a fresh install, starting at onboarding. */
    suspend fun deleteEverything() = restore(Backup(Settings(), emptyList(), emptyList()))

    fun observeDrinks(day: LocalDate): Flow<List<Drink>> = drinks.observeDrinks(day)

    fun observeAllDayTotals(): Flow<List<DayTotal>> = drinks.observeDayTotals(FIRST_DAY, LAST_DAY)

    fun observeTypeTotals(period: Period): Flow<List<TypeTotal>> = drinks.observeTypeTotals(period.from, period.to)

    fun observeCounts(): Flow<DrinkCounts> = drinks.observeCounts()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeToday(): Flow<Today> {
        val clock = combine(settings, ticks()) { settings, now -> settings to now }
        val dayData = clock
            .map { (settings, now) -> settings.schedule.dayOf(now, time.zone()) }
            .distinctUntilChanged()
            .flatMapLatest { day ->
                combine(drinks.observeDrinks(day), observeAllDayTotals()) { drinks, totals ->
                    DayData(day, drinks, totals)
                }
            }
        return combine(clock, dayData) { (settings, now), data ->
            Today(
                now = now,
                day = data.day,
                settings = settings,
                drinks = data.drinks,
                streaks = calculateStreaks(data.totals, data.day),
                mood = droplet(
                    now, time.zone(), settings.schedule, data.drinks.sumOf { it.countedMl }, settings.goalMl,
                ),
            )
        }
    }

    private data class DayData(val day: LocalDate, val drinks: List<Drink>, val totals: List<DayTotal>)

    private fun ticks(): Flow<Instant> = flow {
        while (true) {
            emit(time.now())
            delay(TICK_MILLIS)
        }
    }

    companion object {
        private const val TICK_MILLIS = 20_000L
        val FIRST_DAY: LocalDate = LocalDate.of(2000, 1, 1)
        val LAST_DAY: LocalDate = LocalDate.of(2999, 12, 31)
    }
}
