package com.hydropal.app

import android.app.Application
import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.hydropal.app.data.DeviceTime
import com.hydropal.app.data.DrinkRepository
import com.hydropal.app.data.HydroPalDatabase
import com.hydropal.app.data.Hydration
import com.hydropal.app.data.SettingsRepository
import com.hydropal.app.reminders.ReminderNotifier
import com.hydropal.app.reminders.ReminderStore
import com.hydropal.app.reminders.Reminders
import com.hydropal.app.update.AndroidApkInstaller
import com.hydropal.app.update.UpdateClient
import com.hydropal.app.update.Updater
import com.hydropal.app.widget.WidgetUpdater
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class HydroPalApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}

/** Creates each shared object once. */
class AppContainer(context: Context) {
    /** For work that must finish even if the screen closes. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val dataStore = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
    ) { context.preferencesDataStoreFile("settings") }

    val drinks = DrinkRepository(HydroPalDatabase.create(context).drinkDao())
    val hydration = Hydration(drinks, SettingsRepository(dataStore), DeviceTime)
    private val notifier = ReminderNotifier(context)
    val reminders = Reminders(context, hydration, ReminderStore(dataStore), notifier, DeviceTime)

    val widget = WidgetUpdater(context, hydration) { reminders.nextAt.value?.takeIf { notifier.canShow() } }

    val updater = Updater(
        client = UpdateClient(BuildConfig.UPDATE_URL, allowHttp = BuildConfig.DEBUG),
        installer = AndroidApkInstaller(context),
        folder = File(context.cacheDir, "update"),
        installedVersion = BuildConfig.VERSION_NAME,
        store = dataStore,
        time = DeviceTime,
        scope = scope,
    )

    init {
        hydration.onChanged = ::refreshOutsideApp
    }

    /** Brings everything outside the app's own screens up to date. */
    suspend fun refreshOutsideApp() {
        reminders.reschedule()
        widget.update()
    }
}

val Context.container: AppContainer get() = (applicationContext as HydroPalApplication).container
