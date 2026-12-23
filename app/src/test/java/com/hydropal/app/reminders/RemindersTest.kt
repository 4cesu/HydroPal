package com.hydropal.app.reminders

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hydropal.app.data.DrinkRepository
import com.hydropal.app.data.HydroPalDatabase
import com.hydropal.app.data.Hydration
import com.hydropal.app.data.SettingsRepository
import com.hydropal.app.data.TimeSource
import com.hydropal.app.domain.DrinkType
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class RemindersTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val zone = ZoneId.of("Asia/Manila")
    private var clock = "2026-12-23T12:00"
    private val time = object : TimeSource {
        override fun now(): Instant = at(clock)
        override fun zone() = zone
    }
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private lateinit var database: HydroPalDatabase
    private lateinit var hydration: Hydration
    private lateinit var reminders: Reminders

    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant()
    private fun alarm(): Instant? = alarms.scheduledAlarms.also { assert(it.size <= 1) { "More than one alarm" } }
        .firstOrNull()?.triggerAtMs?.let(Instant::ofEpochMilli)
    private fun shown() = shadowOf(notifications).getNotification(ReminderNotifier.NOTIFICATION_ID)

    @Before
    fun setUp() = runBlocking {
        database = Room.inMemoryDatabaseBuilder(context, HydroPalDatabase::class.java).build()
        val store = PreferenceDataStoreFactory.create(scope = scope) { File(folder.root, "r.preferences_pb") }
        hydration = Hydration(DrinkRepository(database.drinkDao()), SettingsRepository(store), time)
        reminders = Reminders(context, hydration, ReminderStore(store), ReminderNotifier(context), time)
        hydration.onChanged = { reminders.reschedule() }
        shadowOf(notifications).setNotificationsEnabled(true)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        hydration.changeSettings { it.copy(onboardingDone = true, remindersOn = true, nickname = "Sam") }
    }

    @After
    fun tearDown() {
        scope.cancel()
        database.close()
    }

    @Test
    fun `turning on plans one gap ahead and turning off cancels`() = runBlocking {
        // 10 hours left, 8 cups: 75 minutes.
        assertEquals(at("2026-12-23T13:15"), alarm())
        assertEquals(alarm(), reminders.nextAt.value)

        hydration.changeSettings { it.copy(remindersOn = false) }

        assertNull(alarm())
        assertNull(reminders.nextAt.value)
    }

    @Test
    fun `alarm shows the reminder and plans the next one`() = runBlocking {
        clock = "2026-12-23T13:15"
        reminders.onAlarm()

        val extras = shown()!!.extras
        assertEquals("Time for a sip, Sam", extras.getCharSequence("android.title").toString())
        assertEquals("2,000 ml to go. That's 8 cups.", extras.getCharSequence("android.text").toString())
        assertEquals(listOf("Add 250 ml", "Snooze 15 min"), shown()!!.actions.map { it.title.toString() })
        assert(alarm()!! > at("2026-12-23T13:59"))
    }

    @Test
    fun `adding from the notification logs a cup and hides it`() = runBlocking {
        clock = "2026-12-23T13:15"
        reminders.onAlarm()
        clock = "2026-12-23T13:16"

        reminders.addUsualCup()

        assertNull(shown())
        assertEquals(250, hydration.observeToday().first().countedMl)
        assert(alarm()!! > at("2026-12-23T14:00"))
    }

    @Test
    fun `snooze comes back in 15 minutes`() = runBlocking {
        clock = "2026-12-23T13:15"
        reminders.onAlarm()

        reminders.snooze()

        assertNull(shown())
        assertEquals(at("2026-12-23T13:30"), alarm())
        clock = "2026-12-23T13:30"
        reminders.onAlarm()
        assertNotNull(shown())
        assert(alarm()!! >= at("2026-12-23T14:15"))
    }

    @Test
    fun `out of date alarm stays silent after a drink`() = runBlocking {
        clock = "2026-12-23T13:14"
        hydration.log(DrinkType.WATER, 250)
        clock = "2026-12-23T13:15"

        reminders.onAlarm()

        assertNull(shown())
    }

    @Test
    fun `reaching the goal hides the reminder and waits for tomorrow`() = runBlocking {
        clock = "2026-12-23T13:15"
        reminders.onAlarm()

        hydration.log(DrinkType.WATER, 2000)

        assertNull(shown())
        assertEquals(at("2026-12-24T07:00"), alarm())
    }

    @Test
    fun `slows down after three ignored reminders`() = runBlocking {
        repeat(4) {
            clock = LocalDateTime.ofInstant(alarm(), zone).toString()
            reminders.onAlarm()
        }

        assertEquals(at(clock).plusSeconds(180 * 60), alarm())
    }

    @Test
    fun `blocked notifications do not cause a loop`() = runBlocking {
        shadowOf(notifications).setNotificationsEnabled(false)
        clock = "2026-12-23T13:15"

        reminders.onAlarm()

        assertNull(shown())
        assert(alarm()!! >= at("2026-12-23T14:00"))
    }

    @Test
    fun `alarm is exact, and falls back when Android does not allow that`() = runBlocking {
        assertEquals(0L, alarms.scheduledAlarms.single().windowLengthMs)
        assert(alarms.scheduledAlarms.single().isAllowWhileIdle)

        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        reminders.reschedule()

        assertEquals(at("2026-12-23T13:15"), alarm())
        assert(alarms.scheduledAlarms.single().windowLengthMs != 0L)
    }

    @Test
    fun `reminders keep coming after the clock is moved back`() = runBlocking {
        clock = "2026-12-23T20:00"
        hydration.log(DrinkType.WATER, 250)
        clock = LocalDateTime.ofInstant(alarm(), zone).toString()
        reminders.onAlarm()
        clock = "2026-12-23T10:00"
        reminders.reschedule()

        repeat(2) {
            notifications.cancelAll()
            clock = LocalDateTime.ofInstant(alarm(), zone).toString()
            reminders.onAlarm()
            assertNotNull("No reminder at $clock", shown())
        }
        assert(at(clock) < at("2026-12-23T16:01"))
    }

    @Test
    fun `clock moved back does not stretch a snooze`() = runBlocking {
        clock = "2026-12-23T20:00"
        reminders.onAlarm()
        reminders.snooze()
        clock = "2026-12-23T10:00"

        reminders.reschedule()

        assertEquals(at("2026-12-23T10:15"), alarm())
    }

    @Test
    fun `snoozing a test reminder works after a drink`() = runBlocking {
        hydration.log(DrinkType.WATER, 250)
        clock = "2026-12-23T12:05"
        reminders.showTest()

        reminders.snooze()

        assertEquals(at("2026-12-23T12:20"), alarm())
    }

    @Test
    fun `reminders ignored yesterday do not slow down today`() = runBlocking {
        repeat(5) {
            clock = LocalDateTime.ofInstant(alarm(), zone).toString()
            reminders.onAlarm()
        }
        clock = "2026-12-24T07:00"

        reminders.onAlarm()

        // 15 hours left, 8 cups: 112.5 minutes.
        assertEquals(at("2026-12-24T08:52:30"), alarm())
    }

    @Test
    fun `a failing alarm tries again instead of ending all reminders`() = runBlocking {
        clock = "2026-12-23T13:15"
        val broken = Reminders(
            context,
            Hydration(DrinkRepository(database.drinkDao()), SettingsRepository(FailingStore), time),
            ReminderStore(FailingStore), ReminderNotifier(context), time,
        )

        assert(runCatching { broken.onAlarm() }.isFailure)
        assertEquals(at("2026-12-23T13:30"), alarm())

        // After a restart no alarm is left, so planning must recover too.
        clock = "2026-12-23T14:00"
        assert(runCatching { broken.reschedule() }.isFailure)
        assertEquals(at("2026-12-23T14:15"), alarm())
    }

    private object FailingStore : DataStore<Preferences> {
        override val data = flow<Preferences> { throw IOException("Disk trouble") }
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) = throw IOException("Disk trouble")
    }
}
