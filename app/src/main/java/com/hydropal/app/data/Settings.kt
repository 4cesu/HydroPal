package com.hydropal.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.hydropal.app.domain.Activity
import com.hydropal.app.domain.Climate
import com.hydropal.app.domain.DaySchedule
import com.hydropal.app.domain.GoalBreakdown
import com.hydropal.app.domain.GoalFactors
import com.hydropal.app.domain.Sex
import com.hydropal.app.domain.VolumeUnit
import com.hydropal.app.domain.WeightUnit
import com.hydropal.app.domain.calculateGoal
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private const val SECONDS_PER_DAY = 24 * 60 * 60
private const val MIN_AWAKE_MINUTES = 4 * 60
private const val MAX_AWAKE_MINUTES = 22 * 60

enum class ThemeChoice { SYSTEM, LIGHT, DARK }

/** [sex], [activity] and [climate] are null until answered in onboarding. */
data class Settings(
    val onboardingDone: Boolean = false,
    val onboardingStep: Int = 0,
    val nickname: String = "",
    val volumeUnit: VolumeUnit = VolumeUnit.ML,
    val weightUnit: WeightUnit = WeightUnit.KG,
    val weightKg: Double = 60.0,
    val age: Int = 25,
    val sex: Sex? = null,
    val activity: Activity? = null,
    val climate: Climate? = null,
    val wake: LocalTime = LocalTime.of(7, 0),
    val sleep: LocalTime = LocalTime.of(23, 0),
    val goalMl: Int = 2000,
    val goalIsCustom: Boolean = false,
    val cupMl: Int = 250,
    val remindersOn: Boolean = false,
    val hideReminderCard: Boolean = false,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
) {
    val schedule: DaySchedule get() = DaySchedule(wake, sleep)

    /** Why these hours cannot be used, or null when they are fine. */
    fun hoursProblem(): String? {
        val awakeMinutes = Math.floorMod(sleep.toSecondOfDay() - wake.toSecondOfDay(), SECONDS_PER_DAY) / 60
        return when {
            awakeMinutes < MIN_AWAKE_MINUTES -> "You need to be awake for at least 4 hours."
            awakeMinutes > MAX_AWAKE_MINUTES -> "Leave at least 2 hours for sleep."
            else -> null
        }
    }

    fun calculatedGoal(): GoalBreakdown = calculateGoal(
        GoalFactors(sex ?: Sex.UNSPECIFIED, weightKg, activity ?: Activity.LOW, climate ?: Climate.MILD),
    )
}

class SettingsRepository(private val store: DataStore<Preferences>) {
    val settings: Flow<Settings> = store.data.map { it.toSettings() }.distinctUntilChanged()

    suspend fun update(transform: (Settings) -> Settings) {
        store.edit { preferences ->
            val changed = transform(preferences.toSettings())
            preferences[ONBOARDING_DONE] = changed.onboardingDone
            preferences[ONBOARDING_STEP] = changed.onboardingStep
            preferences[NICKNAME] = changed.nickname
            preferences[VOLUME_UNIT] = changed.volumeUnit.name
            preferences[WEIGHT_UNIT] = changed.weightUnit.name
            preferences[WEIGHT_KG] = changed.weightKg
            preferences[AGE] = changed.age
            changed.sex?.let { preferences[SEX] = it.name } ?: preferences.remove(SEX)
            changed.activity?.let { preferences[ACTIVITY] = it.name } ?: preferences.remove(ACTIVITY)
            changed.climate?.let { preferences[CLIMATE] = it.name } ?: preferences.remove(CLIMATE)
            preferences[WAKE] = changed.wake.toSecondOfDay()
            preferences[SLEEP] = changed.sleep.toSecondOfDay()
            preferences[GOAL_ML] = changed.goalMl
            preferences[GOAL_IS_CUSTOM] = changed.goalIsCustom
            preferences[CUP_ML] = changed.cupMl
            preferences[REMINDERS_ON] = changed.remindersOn
            preferences[HIDE_REMINDER_CARD] = changed.hideReminderCard
            preferences[THEME] = changed.theme.name
        }
    }

    private fun Preferences.toSettings(): Settings {
        val default = Settings()
        return Settings(
            onboardingDone = this[ONBOARDING_DONE] ?: default.onboardingDone,
            onboardingStep = this[ONBOARDING_STEP] ?: default.onboardingStep,
            nickname = this[NICKNAME] ?: default.nickname,
            volumeUnit = this[VOLUME_UNIT].toEnum<VolumeUnit>() ?: default.volumeUnit,
            weightUnit = this[WEIGHT_UNIT].toEnum<WeightUnit>() ?: default.weightUnit,
            weightKg = this[WEIGHT_KG] ?: default.weightKg,
            age = this[AGE] ?: default.age,
            sex = this[SEX].toEnum<Sex>(),
            activity = this[ACTIVITY].toEnum<Activity>(),
            climate = this[CLIMATE].toEnum<Climate>(),
            wake = this[WAKE]?.let { LocalTime.ofSecondOfDay(it.toLong()) } ?: default.wake,
            sleep = this[SLEEP]?.let { LocalTime.ofSecondOfDay(it.toLong()) } ?: default.sleep,
            goalMl = this[GOAL_ML] ?: default.goalMl,
            goalIsCustom = this[GOAL_IS_CUSTOM] ?: default.goalIsCustom,
            cupMl = this[CUP_ML] ?: default.cupMl,
            remindersOn = this[REMINDERS_ON] ?: default.remindersOn,
            hideReminderCard = this[HIDE_REMINDER_CARD] ?: default.hideReminderCard,
            theme = this[THEME].toEnum<ThemeChoice>() ?: default.theme,
        )
    }

    private inline fun <reified T : Enum<T>> String?.toEnum(): T? = enumValues<T>().firstOrNull { it.name == this }

    private companion object {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val ONBOARDING_STEP = intPreferencesKey("onboarding_step")
        val NICKNAME = stringPreferencesKey("nickname")
        val VOLUME_UNIT = stringPreferencesKey("volume_unit")
        val WEIGHT_UNIT = stringPreferencesKey("weight_unit")
        val WEIGHT_KG = doublePreferencesKey("weight_kg")
        val AGE = intPreferencesKey("age")
        val SEX = stringPreferencesKey("sex")
        val ACTIVITY = stringPreferencesKey("activity")
        val CLIMATE = stringPreferencesKey("climate")
        val WAKE = intPreferencesKey("wake_seconds")
        val SLEEP = intPreferencesKey("sleep_seconds")
        val GOAL_ML = intPreferencesKey("goal_ml")
        val GOAL_IS_CUSTOM = booleanPreferencesKey("goal_is_custom")
        val CUP_ML = intPreferencesKey("cup_ml")
        val REMINDERS_ON = booleanPreferencesKey("reminders_on")
        val HIDE_REMINDER_CARD = booleanPreferencesKey("hide_reminder_card")
        val THEME = stringPreferencesKey("theme")
    }
}
