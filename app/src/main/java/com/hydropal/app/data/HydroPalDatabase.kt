package com.hydropal.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import java.time.Instant
import java.time.LocalDate

/** Never add a destructive fallback here. Every version change needs a tested migration. */
@Database(entities = [DrinkEntity::class, DailyGoalEntity::class], version = 1)
@TypeConverters(TimeConverters::class)
abstract class HydroPalDatabase : RoomDatabase() {
    abstract fun drinkDao(): DrinkDao

    companion object {
        private const val FILE_NAME = "hydropal.db"

        fun create(context: Context, name: String = FILE_NAME): HydroPalDatabase =
            Room.databaseBuilder(context.applicationContext, HydroPalDatabase::class.java, name).build()
    }
}

class TimeConverters {
    @TypeConverter
    fun toMillis(value: Instant): Long = value.toEpochMilli()

    @TypeConverter
    fun toInstant(value: Long): Instant = Instant.ofEpochMilli(value)

    /** Dates are saved like 2026-12-23, which also sorts correctly. */
    @TypeConverter
    fun toText(value: LocalDate): String = value.toString()

    @TypeConverter
    fun toDate(value: String): LocalDate = LocalDate.parse(value)
}
