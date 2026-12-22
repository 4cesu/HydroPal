package com.hydropal.app.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.hydropal.app.domain.DayTotal
import com.hydropal.app.domain.DrinkType
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "drink_entry", indices = [Index("day")])
data class DrinkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val time: Instant,
    val day: LocalDate,
    val type: DrinkType,
    @ColumnInfo(name = "amount_ml") val amountMl: Int,
    @ColumnInfo(name = "counted_ml") val countedMl: Int,
)

@Entity(tableName = "daily_goal")
data class DailyGoalEntity(
    @PrimaryKey val day: LocalDate,
    @ColumnInfo(name = "goal_ml") val goalMl: Int,
)

/** Actual ml drunk of one type. */
data class TypeTotal(val type: DrinkType, val amountMl: Int)

data class DrinkCounts(val drinks: Int, val types: Int)

@Dao
interface DrinkDao {
    @Insert
    suspend fun insert(drink: DrinkEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGoalIfMissing(goal: DailyGoalEntity)

    /** Saves the drink, and the day's goal if this is the day's first drink. */
    @Transaction
    suspend fun log(drink: DrinkEntity, goalMl: Int): Long {
        insertGoalIfMissing(DailyGoalEntity(drink.day, goalMl))
        return insert(drink)
    }

    @Upsert
    suspend fun setGoal(goal: DailyGoalEntity)

    @Query("UPDATE drink_entry SET type = :type, amount_ml = :amountMl, counted_ml = :countedMl WHERE id = :id")
    suspend fun update(id: Long, type: DrinkType, amountMl: Int, countedMl: Int)

    @Query("DELETE FROM drink_entry WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM drink_entry ORDER BY time, id")
    suspend fun allDrinks(): List<DrinkEntity>

    @Query("SELECT * FROM daily_goal ORDER BY day")
    suspend fun allGoals(): List<DailyGoalEntity>

    @Insert
    suspend fun insertDrinks(drinks: List<DrinkEntity>)

    @Insert
    suspend fun insertGoals(goals: List<DailyGoalEntity>)

    @Query("DELETE FROM drink_entry")
    suspend fun deleteDrinks()

    @Query("DELETE FROM daily_goal")
    suspend fun deleteGoals()

    @Transaction
    suspend fun replaceAll(drinks: List<DrinkEntity>, goals: List<DailyGoalEntity>) {
        deleteDrinks()
        deleteGoals()
        insertGoals(goals)
        insertDrinks(drinks)
    }

    @Query("SELECT * FROM drink_entry WHERE day = :day ORDER BY time, id")
    fun observeDrinks(day: LocalDate): Flow<List<DrinkEntity>>

    @Query(
        """
        SELECT drink_entry.day AS day, SUM(counted_ml) AS countedMl, goal_ml AS goalMl
        FROM drink_entry JOIN daily_goal ON daily_goal.day = drink_entry.day
        WHERE drink_entry.day BETWEEN :from AND :to
        GROUP BY drink_entry.day ORDER BY drink_entry.day
        """,
    )
    fun observeDayTotals(from: LocalDate, to: LocalDate): Flow<List<DayTotal>>

    @Query(
        """
        SELECT type, SUM(amount_ml) AS amountMl FROM drink_entry
        WHERE day BETWEEN :from AND :to GROUP BY type ORDER BY amountMl DESC, type
        """,
    )
    fun observeTypeTotals(from: LocalDate, to: LocalDate): Flow<List<TypeTotal>>

    @Query("SELECT COUNT(*) AS drinks, COUNT(DISTINCT type) AS types FROM drink_entry")
    fun observeCounts(): Flow<DrinkCounts>
}
