package com.hydropal.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hydropal.app.HydroPalApplication
import com.hydropal.app.data.DrinkCounts
import com.hydropal.app.data.Hydration
import com.hydropal.app.data.Settings
import com.hydropal.app.data.Today
import com.hydropal.app.data.TypeTotal
import com.hydropal.app.domain.DayTotal
import com.hydropal.app.domain.Drink
import com.hydropal.app.domain.DrinkType
import com.hydropal.app.domain.Period
import com.hydropal.app.reminders.Reminders
import com.hydropal.app.update.Updater
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The drink that Undo would remove. */
data class LoggedDrink(val id: Long, val type: DrinkType, val amountMl: Int)

class AppViewModel(private val hydration: Hydration, private val reminders: Reminders, val updater: Updater) : ViewModel() {
    /** Null until loaded. */
    val settings: StateFlow<Settings?> = hydration.settings.stateIn(viewModelScope, WHILE_VISIBLE, null)
    val today: StateFlow<Today?> = hydration.observeToday().stateIn(viewModelScope, WHILE_VISIBLE, null)

    val nextReminder: StateFlow<Instant?> = reminders.nextAt

    val dayTotals: StateFlow<List<DayTotal>?> =
        hydration.observeAllDayTotals().stateIn(viewModelScope, WHILE_VISIBLE, null)
    val counts: StateFlow<DrinkCounts?> = hydration.observeCounts().stateIn(viewModelScope, WHILE_VISIBLE, null)

    fun drinksOn(day: LocalDate): Flow<List<Drink>> = hydration.observeDrinks(day)

    fun typeTotals(period: Period): Flow<List<TypeTotal>> = hydration.observeTypeTotals(period)

    private val _justLogged = MutableStateFlow<LoggedDrink?>(null)
    val justLogged: StateFlow<LoggedDrink?> = _justLogged.asStateFlow()

    fun log(type: DrinkType, amountMl: Int) {
        viewModelScope.launch { _justLogged.value = LoggedDrink(hydration.log(type, amountMl), type, amountMl) }
    }

    fun undo() {
        val logged = _justLogged.value ?: return
        _justLogged.value = null
        delete(logged.id)
    }

    fun undoExpired(logged: LoggedDrink) {
        _justLogged.compareAndSet(logged, null)
    }

    fun update(id: Long, type: DrinkType, amountMl: Int) {
        viewModelScope.launch { hydration.update(id, type, amountMl) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { hydration.delete(id) }
    }

    fun changeSettings(transform: (Settings) -> Settings) {
        viewModelScope.launch { hydration.changeSettings(transform) }
    }

    fun sendTestReminder() {
        viewModelScope.launch { reminders.showTest() }
    }

    companion object {
        private val WHILE_VISIBLE = SharingStarted.WhileSubscribed(5_000)

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as HydroPalApplication).container
                AppViewModel(container.hydration, container.reminders, container.updater)
            }
        }
    }
}
