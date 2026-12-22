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

class HydroPalApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}

/** Creates each shared object once. */
class AppContainer(context: Context) {
    private val dataStore = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
    ) { context.preferencesDataStoreFile("settings") }

    val drinks = DrinkRepository(HydroPalDatabase.create(context).drinkDao())
    val hydration = Hydration(drinks, SettingsRepository(dataStore), DeviceTime)
}

val Context.container: AppContainer get() = (applicationContext as HydroPalApplication).container
