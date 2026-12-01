package com.ryosoftware.calls_blocker.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Number::class, HistoryEntry::class, BlockSuggestion::class, ScheduleRule::class],
    version = 4,
    exportSchema = false
)
@TypeConverters(ActionConverter::class, DirectionConverter::class, NumberTypeConverter::class, ReasonConverter::class, TypeConverter::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun numberDao(): NumberDao
    abstract fun historyDao(): HistoryDao
    abstract fun blockSuggestionDao(): BlockSuggestionDao
    abstract fun scheduleRuleDao(): ScheduleRuleDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = Migration(1, 2) { database ->
            database.execSQL("ALTER TABLE history ADD COLUMN flags INTEGER NOT NULL DEFAULT 0")
        }

        private val MIGRATION_2_3 = Migration(2, 3) { database ->
            database.execSQL("ALTER TABLE schedule_rules ADD COLUMN repeat_days INTEGER NOT NULL DEFAULT 0")
        }

        private val MIGRATION_3_4 = Migration(3, 4) { database ->
            database.execSQL("CREATE INDEX IF NOT EXISTS index_history_timestamp ON history (timestamp)")
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "calls_blocker.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
