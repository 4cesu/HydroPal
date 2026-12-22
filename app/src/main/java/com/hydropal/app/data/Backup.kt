package com.hydropal.app.data

import com.hydropal.app.domain.Activity
import com.hydropal.app.domain.CUSTOM_GOAL_RANGE_ML
import com.hydropal.app.domain.Climate
import com.hydropal.app.domain.DRINK_AMOUNT_RANGE_ML
import com.hydropal.app.domain.DrinkType
import com.hydropal.app.domain.Sex
import com.hydropal.app.domain.VolumeUnit
import com.hydropal.app.domain.WeightUnit
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

const val MAX_NICKNAME = 20
const val MIN_AGE = 14
const val MAX_AGE = 120
const val MIN_WEIGHT_KG = 25.0
const val MAX_WEIGHT_KG = 250.0

/** Everything the app stores about a person. */
data class Backup(val settings: Settings, val drinks: List<DrinkEntity>, val goals: List<DailyGoalEntity>)

/** [message] is shown to the user. */
class BackupException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** One readable JSON file. Reading checks every value, because the file may be damaged or edited. */
object BackupFormat {
    private const val APP = "HydroPal"
    private const val VERSION = 1

    fun write(backup: Backup): String = JSONObject()
        .put("app", APP)
        .put("format", VERSION)
        .put("settings", writeSettings(backup.settings))
        .put("goals", JSONArray(backup.goals.map { JSONObject().put("day", "${it.day}").put("goalMl", it.goalMl) }))
        .put(
            "drinks",
            JSONArray(
                backup.drinks.map {
                    JSONObject().put("time", "${it.time}").put("day", "${it.day}").put("type", it.type.name)
                        .put("amountMl", it.amountMl).put("countedMl", it.countedMl)
                },
            ),
        )
        .toString(1)

    fun read(text: String): Backup {
        try {
            val json = JSONObject(text)
            if (json.optString("app") != APP) throw BackupException("This is not a HydroPal backup file.")
            if (json.getInt("format") > VERSION) {
                throw BackupException("This backup comes from a newer HydroPal. Update the app, then try again.")
            }
            val goals = json.getJSONArray("goals").objects().map(::readGoal)
            val drinks = json.getJSONArray("drinks").objects().map(::readDrink)
            val goalDays = goals.map { it.day }.toSet()
            require(goalDays.size == goals.size) { "A day has two goals" }
            require(drinks.all { it.day in goalDays }) { "A drink has no goal for its day" }
            return Backup(readSettings(json.getJSONObject("settings")), drinks, goals)
        } catch (e: JSONException) {
            throw damaged(e)
        } catch (e: DateTimeException) {
            throw damaged(e)
        } catch (e: IllegalArgumentException) {
            throw damaged(e)
        }
    }

    private fun damaged(cause: Exception) = BackupException("This file is damaged, so nothing was changed.", cause)

    private fun JSONArray.objects(): List<JSONObject> = List(length(), ::getJSONObject)

    private fun readGoal(json: JSONObject) =
        DailyGoalEntity(LocalDate.parse(json.getString("day")), json.intIn("goalMl", CUSTOM_GOAL_RANGE_ML))

    private fun readDrink(json: JSONObject): DrinkEntity {
        val amount = json.intIn("amountMl", DRINK_AMOUNT_RANGE_ML)
        return DrinkEntity(
            time = Instant.parse(json.getString("time")),
            day = LocalDate.parse(json.getString("day")),
            type = enumValueOf<DrinkType>(json.getString("type")),
            amountMl = amount,
            countedMl = json.intIn("countedMl", 0..amount),
        )
    }

    private fun writeSettings(settings: Settings) = JSONObject()
        .put("nickname", settings.nickname)
        .put("volumeUnit", settings.volumeUnit.name)
        .put("weightUnit", settings.weightUnit.name)
        .put("weightKg", settings.weightKg)
        .put("age", settings.age)
        .put("sex", settings.sex?.name)
        .put("activity", settings.activity?.name)
        .put("climate", settings.climate?.name)
        .put("wake", "${settings.wake}")
        .put("sleep", "${settings.sleep}")
        .put("goalMl", settings.goalMl)
        .put("goalIsCustom", settings.goalIsCustom)
        .put("cupMl", settings.cupMl)
        .put("remindersOn", settings.remindersOn)
        .put("theme", settings.theme.name)

    private fun readSettings(json: JSONObject): Settings {
        val settings = Settings(
            onboardingDone = true,
            nickname = json.getString("nickname").take(MAX_NICKNAME),
            volumeUnit = enumValueOf<VolumeUnit>(json.getString("volumeUnit")),
            weightUnit = enumValueOf<WeightUnit>(json.getString("weightUnit")),
            weightKg = json.getDouble("weightKg"),
            age = json.intIn("age", MIN_AGE..MAX_AGE),
            sex = json.textOrNull("sex")?.let { enumValueOf<Sex>(it) },
            activity = json.textOrNull("activity")?.let { enumValueOf<Activity>(it) },
            climate = json.textOrNull("climate")?.let { enumValueOf<Climate>(it) },
            wake = LocalTime.parse(json.getString("wake")),
            sleep = LocalTime.parse(json.getString("sleep")),
            goalMl = json.intIn("goalMl", CUSTOM_GOAL_RANGE_ML),
            goalIsCustom = json.getBoolean("goalIsCustom"),
            cupMl = json.intIn("cupMl", DRINK_AMOUNT_RANGE_ML),
            remindersOn = json.getBoolean("remindersOn"),
            theme = enumValueOf<ThemeChoice>(json.getString("theme")),
        )
        require(settings.weightKg in MIN_WEIGHT_KG..MAX_WEIGHT_KG) { "Weight out of range" }
        require(settings.hoursProblem() == null) { "Unusable wake and sleep times" }
        return settings
    }

    private fun JSONObject.textOrNull(key: String): String? = if (isNull(key)) null else getString(key)

    private fun JSONObject.intIn(key: String, range: IntRange): Int =
        getInt(key).also { require(it in range) { "$key is out of range" } }
}
