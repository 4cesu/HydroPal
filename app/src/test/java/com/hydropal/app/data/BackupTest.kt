package com.hydropal.app.data

import android.app.Application
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hydropal.app.domain.Activity
import com.hydropal.app.domain.Climate
import com.hydropal.app.domain.DrinkType
import com.hydropal.app.domain.Sex
import com.hydropal.app.domain.VolumeUnit
import java.io.File
import java.io.IOException
import java.time.LocalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class BackupTest {
    @get:Rule
    val folder = TemporaryFolder()
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private lateinit var database: HydroPalDatabase
    private lateinit var hydration: Hydration
    private var failWrites = false

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        database = Room.inMemoryDatabaseBuilder(context, HydroPalDatabase::class.java).build()
        val real = PreferenceDataStoreFactory.create(scope = scope) { File(folder.root, "b.preferences_pb") }
        val store = object : DataStore<Preferences> {
            override val data = real.data
            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
                if (failWrites) throw IOException("disk full")
                return real.updateData(transform)
            }
        }
        hydration = Hydration(DrinkRepository(database.drinkDao()), SettingsRepository(store), DeviceTime)
        hydration.changeSettings {
            it.copy(
                onboardingDone = true, nickname = "Sam \"S\"", volumeUnit = VolumeUnit.FL_OZ, weightKg = 54.4, age = 30,
                sex = Sex.FEMALE, activity = Activity.HIGH, climate = Climate.HOT, wake = LocalTime.of(9, 30),
                sleep = LocalTime.of(1, 0), goalMl = 2450, goalIsCustom = true, cupMl = 237, theme = ThemeChoice.DARK,
            )
        }
        hydration.log(DrinkType.WATER, 300)
        hydration.log(DrinkType.TEA, 200)
        Unit
    }

    @After
    fun tearDown() {
        scope.cancel()
        database.close()
    }

    private suspend fun content() = hydration.backup().let { it.copy(drinks = it.drinks.map { d -> d.copy(id = 0) }) }

    private fun rejected(text: String) = assertThrows(BackupException::class.java) { BackupFormat.read(text) }.message!!

    @Test
    fun `backup restores exactly after everything is deleted`() = runBlocking {
        val before = content()
        val file = BackupFormat.write(hydration.backup())

        hydration.deleteEverything()
        assertEquals(Backup(Settings(), emptyList(), emptyList()), content())
        hydration.restore(BackupFormat.read(file))

        assertEquals(before, content())
        assertEquals(490, hydration.observeToday().first().countedMl)
    }

    @Test
    fun `skipped answers survive`() = runBlocking {
        hydration.changeSettings { it.copy(sex = null, nickname = "") }

        val copy = BackupFormat.read(BackupFormat.write(hydration.backup()))

        assertEquals(null, copy.settings.sex)
        assertEquals("", copy.settings.nickname)
    }

    @Test
    fun `other and newer files are explained`() {
        assertTrue(rejected("""{"hello":1}""").contains("not a HydroPal backup"))
        assertTrue(rejected("""{"app":"HydroPal","format":2}""").contains("newer HydroPal"))
    }

    @Test
    fun `damaged files are rejected`() = runBlocking {
        val good = BackupFormat.write(hydration.backup())
        val damaged = listOf(
            "",
            "not json",
            good.dropLast(40),
            good.replace("\"TEA\"", "\"LAVA\""),
            good.replace("\"amountMl\": 200", "\"amountMl\": 999999"),
            good.replace("\"amountMl\": 200", "\"amountMl\": -5"),
            good.replace("\"goalMl\": 2450", "\"goalMl\": 0"),
            good.replace("\"weightKg\": 54.4", "\"weightKg\": 5000"),
            good.replace("\"wake\": \"09:30\"", "\"wake\": \"01:00\""),
            good.replace("\"wake\": \"09:30\"", "\"wake\": \"99:30\""),
            good.replace(Regex("\"goals\": \\[[^]]*]"), "\"goals\": []"),
        )
        damaged.forEach { text ->
            assertFalse("Test did not change the file", text == good)
            assertTrue(text.take(60), rejected(text).contains("damaged"))
        }
    }

    @Test
    fun `a restore that fails halfway keeps the old data`() = runBlocking {
        val before = content()
        val other = Backup(Settings(onboardingDone = true, nickname = "Other"), emptyList(), emptyList())
        failWrites = true

        assertThrows(IOException::class.java) { runBlocking { hydration.restore(other) } }

        assertEquals(before, content())
    }
}
