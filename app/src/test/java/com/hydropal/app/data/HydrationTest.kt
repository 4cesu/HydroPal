package com.hydropal.app.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hydropal.app.domain.Activity
import com.hydropal.app.domain.Climate
import com.hydropal.app.domain.DrinkType
import com.hydropal.app.domain.Sex
import com.hydropal.app.domain.VolumeUnit
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HydrationTest {
    @get:Rule
    val folder = TemporaryFolder()

    private class FakeTime(var text: String = "2026-12-23T14:00") : TimeSource {
        override fun zone(): ZoneId = ZoneId.of("Asia/Manila")
        override fun now(): Instant = LocalDateTime.parse(text).atZone(zone()).toInstant()
    }

    private val time = FakeTime()
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private lateinit var database: HydroPalDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var hydration: Hydration

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, HydroPalDatabase::class.java).build()
        settings = SettingsRepository(
            PreferenceDataStoreFactory.create(scope = scope) { File(folder.root, "s.preferences_pb") },
        )
        hydration = Hydration(DrinkRepository(database.drinkDao()), settings, time)
    }

    @After
    fun tearDown() {
        scope.cancel()
        database.close()
    }

    private suspend fun today() = hydration.observeToday().first()

    @Test
    fun `settings are remembered exactly`() = runBlocking {
        val saved = Settings(
            onboardingDone = true, onboardingStep = 4, nickname = "Sam", volumeUnit = VolumeUnit.FL_OZ,
            weightKg = 54.5, age = 30, sex = Sex.FEMALE, activity = Activity.HIGH, climate = Climate.HOT,
            wake = LocalTime.of(6, 30), sleep = LocalTime.of(0, 15), goalMl = 2350, goalIsCustom = true,
            cupMl = 237, remindersOn = true, theme = ThemeChoice.DARK,
        )

        settings.update { saved }

        assertEquals(saved, settings.settings.first())
    }

    @Test
    fun `today adds up drinks and what is left`() = runBlocking {
        settings.update { it.copy(goalMl = 2200) }
        hydration.log(DrinkType.WATER, 1050)
        hydration.log(DrinkType.TEA, 200)

        val today = today()

        assertEquals(1240, today.countedMl)
        assertEquals(960, today.leftMl)
        assertEquals(4, today.cupsLeft)
        assertEquals(LocalDate.of(2026, 12, 23), today.day)
    }

    @Test
    fun `new day starts empty and keeps the streak`() = runBlocking {
        hydration.log(DrinkType.WATER, 2000)
        time.text = "2026-12-24T08:00"

        val today = today()

        assertEquals(0, today.countedMl)
        assertEquals(1, today.streaks.current)
    }

    @Test
    fun `changing the goal applies to today but not yesterday`() = runBlocking {
        hydration.log(DrinkType.WATER, 2000)
        time.text = "2026-12-24T08:00"
        hydration.log(DrinkType.WATER, 2000)

        hydration.changeSettings { it.copy(goalMl = 3000) }

        assertEquals(3000, today().goalMl)
        assertEquals(1, today().streaks.current)
    }

    @Test
    fun `every change tells the reminders and widget`() = runBlocking {
        var calls = 0
        hydration.onChanged = { calls++ }

        val id = hydration.log(DrinkType.WATER, 250)
        hydration.update(id, DrinkType.TEA, 100)
        hydration.delete(id)
        hydration.changeSettings { it.copy(cupMl = 350) }

        assertEquals(4, calls)
    }

    @Test
    fun `calculated goal follows the answers`() {
        val answers = Settings(sex = Sex.FEMALE, weightKg = 54.0, activity = Activity.MODERATE, climate = Climate.HOT)

        assertEquals(2200, answers.calculatedGoal().totalMl)
    }
}
