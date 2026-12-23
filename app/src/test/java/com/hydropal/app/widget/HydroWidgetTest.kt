package com.hydropal.app.widget

import android.app.Application
import android.appwidget.AppWidgetManager
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.hydropal.app.R
import com.hydropal.app.data.DeviceTime
import com.hydropal.app.data.DrinkRepository
import com.hydropal.app.data.HydroPalDatabase
import com.hydropal.app.data.Hydration
import com.hydropal.app.data.SettingsRepository
import com.hydropal.app.data.ThemeChoice
import com.hydropal.app.domain.DrinkType
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class HydroWidgetTest {
    @get:Rule
    val folder = TemporaryFolder()
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val widgets = shadowOf(AppWidgetManager.getInstance(context))
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private lateinit var database: HydroPalDatabase
    private lateinit var hydration: Hydration
    private var id = 0
    private var nextReminder: Instant? = null

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(context, HydroPalDatabase::class.java).build()
        val store = PreferenceDataStoreFactory.create(scope = scope) { File(folder.root, "w.preferences_pb") }
        hydration = Hydration(DrinkRepository(database.drinkDao()), SettingsRepository(store), DeviceTime)
        val updater = WidgetUpdater(context, hydration) { nextReminder }
        hydration.onChanged = updater::update
        id = widgets.createWidget(StaticProvider::class.java, R.layout.widget_wide)
        widgets.addBoundWidget(id, android.appwidget.AppWidgetProviderInfo().apply {
            provider = android.content.ComponentName(context, HydroWidgetProvider::class.java)
        })
    }

    class StaticProvider : android.appwidget.AppWidgetProvider()

    @After
    fun tearDown() {
        scope.cancel()
        database.close()
    }

    private fun text(view: Int) = widgets.getViewFor(id).findViewById<TextView>(view).text.toString()

    @Test
    fun `shows the same total as the app after every change`() = runBlocking {
        hydration.changeSettings { it.copy(onboardingDone = true) }
        assertEquals("2,000 ml to go", text(R.id.widget_left))
        assertEquals("8 cups left", text(R.id.widget_cups))
        assertEquals("+250 ml", text(R.id.widget_add))

        val drink = hydration.log(DrinkType.WATER, 1750)
        assertEquals("250 ml to go", text(R.id.widget_left))
        assertEquals("1 cup left", text(R.id.widget_cups))

        hydration.log(DrinkType.WATER, 250)
        assertEquals("Goal reached!", text(R.id.widget_left))

        hydration.delete(drink)
        assertEquals("1,750 ml to go", text(R.id.widget_left))
    }

    private fun visibility(view: Int) = widgets.getViewFor(id).findViewById<View>(view).visibility

    private fun resize(width: Int, landscapeHeight: Int, portraitHeight: Int) = AppWidgetManager.getInstance(context).updateAppWidgetOptions(
        id,
        Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, width)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, landscapeHeight)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, portraitHeight)
        },
    )

    private fun at(daysAhead: Long, hour: Int, minute: Int): Instant =
        LocalDate.now().plusDays(daysAhead).atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant()

    @Test
    fun `shows when the next reminder is`() = runBlocking {
        nextReminder = at(daysAhead = 0, hour = 13, minute = 15)
        hydration.changeSettings { it.copy(onboardingDone = true) }
        assertEquals("Reminder ~1:15 PM", text(R.id.widget_next))
        assertEquals(View.VISIBLE, visibility(R.id.widget_next))
        assertEquals(View.VISIBLE, visibility(R.id.widget_cups))

        nextReminder = at(daysAhead = 1, hour = 7, minute = 0)
        hydration.log(DrinkType.WATER, 2000)
        assertEquals("Reminder tomorrow ~7:00 AM", text(R.id.widget_next))
        assertEquals(
            "Next reminder tomorrow around 7:00 AM",
            widgets.getViewFor(id).findViewById<View>(R.id.widget_next).contentDescription,
        )
    }

    @Test
    fun `hides the reminder line when none is planned`() = runBlocking {
        hydration.changeSettings { it.copy(onboardingDone = true) }

        assertEquals(View.GONE, visibility(R.id.widget_next))
        assertEquals(View.VISIBLE, visibility(R.id.widget_cups))
    }

    @Test
    fun `a low widget keeps the reminder and drops the cups`() = runBlocking {
        nextReminder = at(daysAhead = 0, hour = 13, minute = 15)
        resize(width = 300, landscapeHeight = 100, portraitHeight = 120)
        hydration.changeSettings { it.copy(onboardingDone = true) }

        assertEquals(View.VISIBLE, visibility(R.id.widget_next))
        assertEquals(View.GONE, visibility(R.id.widget_cups))

        resize(width = 300, landscapeHeight = 100, portraitHeight = 220)
        hydration.log(DrinkType.WATER, 250)

        assertEquals(View.VISIBLE, visibility(R.id.widget_next))
        assertEquals(View.VISIBLE, visibility(R.id.widget_cups))
    }

    @Test
    fun `offers no button before onboarding, and follows a fixed theme`() = runBlocking {
        hydration.changeSettings { it.copy(theme = ThemeChoice.DARK) }

        assertEquals("Tap to get started", text(R.id.widget_cups))
        assertEquals(View.GONE, widgets.getViewFor(id).findViewById<View>(R.id.widget_add).visibility)
        assertEquals(context.getColor(R.color.dark_ink), widgets.getViewFor(id).findViewById<TextView>(R.id.widget_left).currentTextColor)
    }
}
