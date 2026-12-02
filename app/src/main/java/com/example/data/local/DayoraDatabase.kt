package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.CategoryDao
import com.example.data.local.dao.ReminderDao
import com.example.data.local.dao.ReminderHistoryDao
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.ReminderEntity
import com.example.data.local.entity.ReminderHistoryEntity

/**
 * Central Room database for DAYORA storing reminders, categories, and completion history offline.
 */
@Database(
    entities = [
        ReminderEntity::class,
        CategoryEntity::class,
        ReminderHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class DayoraDatabase : RoomDatabase() {

    abstract fun reminderDao(): ReminderDao
    abstract fun categoryDao(): CategoryDao
    abstract fun reminderHistoryDao(): ReminderHistoryDao

    companion object {
        private const val DB_NAME = "dayora_database.db"

        val PREDEFINED_CATEGORIES = listOf(
            CategoryEntity(id = 1L, name = "Personal", colorHex = 0xFF4A7EC7, iconKey = "person", isPredefined = true),
            CategoryEntity(id = 2L, name = "Work", colorHex = 0xFF7E6FB8, iconKey = "work", isPredefined = true),
            CategoryEntity(id = 3L, name = "Study", colorHex = 0xFF3E8E8A, iconKey = "school", isPredefined = true),
            CategoryEntity(id = 4L, name = "Health", colorHex = 0xFFC86B79, iconKey = "favorite", isPredefined = true),
            CategoryEntity(id = 5L, name = "Shopping", colorHex = 0xFFC58B42, iconKey = "shopping_bag", isPredefined = true),
            CategoryEntity(id = 6L, name = "Other", colorHex = 0xFF6B778C, iconKey = "bookmark", isPredefined = true)
        )

        @Volatile
        private var INSTANCE: DayoraDatabase? = null

        fun getInstance(context: Context): DayoraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): DayoraDatabase {
            return Room.databaseBuilder(appContext, DayoraDatabase::class.java, DB_NAME)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        PREDEFINED_CATEGORIES.forEach { category ->
                            db.execSQL(
                                """
                                INSERT OR IGNORE INTO categories (id, name, colorHex, iconKey, isPredefined)
                                VALUES (?, ?, ?, ?, ?)
                                """.trimIndent(),
                                arrayOf<Any>(
                                    category.id,
                                    category.name,
                                    category.colorHex,
                                    category.iconKey,
                                    if (category.isPredefined) 1 else 0
                                )
                            )
                        }
                    }
                })
                .build()
        }
    }
}
