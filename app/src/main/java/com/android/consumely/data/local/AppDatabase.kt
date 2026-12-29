package com.android.consumely.data.local

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.android.consumely.data.local.converter.Converters
import com.android.consumely.data.local.dao.ItemDao
import com.android.consumely.data.local.dao.LocationDao
import com.android.consumely.data.local.entity.ItemEntity
import com.android.consumely.data.local.entity.LocationEntity
import com.android.consumely.data.local.model.LocationType

@Database(
    entities = [LocationEntity::class, ItemEntity::class],
    version = 2,
    autoMigrations = [
        AutoMigration(from = 1, to = 2)
    ],
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun locationDao(): LocationDao
    abstract fun itemDao(): ItemDao

    companion object {
        const val PANTRY_ID = "location_pantry_default"
        const val FRIDGE_ID = "location_fridge_default"
        const val FREEZER_ID = "location_freezer_default"
        const val BASEMENT_ID = "location_basement_default"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "consumely_database"
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            val sql = "INSERT OR IGNORE INTO locations (id, name, type, isDefault, sortOrder) VALUES (?, ?, ?, ?, ?)"
                            db.execSQL(sql, arrayOf<Any>(PANTRY_ID, "Pantry", LocationType.PANTRY.name, 1, 0))
                            db.execSQL(sql, arrayOf<Any>(FRIDGE_ID, "Fridge", LocationType.FRIDGE.name, 1, 1))
                            db.execSQL(sql, arrayOf<Any>(FREEZER_ID, "Freezer", LocationType.FREEZER.name, 1, 2))
                            db.execSQL(sql, arrayOf<Any>(BASEMENT_ID, "Basement", LocationType.PANTRY.name, 1, 3))
                        }
                    })
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
