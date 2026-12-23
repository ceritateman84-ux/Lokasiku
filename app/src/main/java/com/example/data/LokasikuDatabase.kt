package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FamilyMember::class,
        SafeZone::class,
        ActivityLog::class,
        SosAlert::class,
    ],
    version = 1,
    exportSchema = false
)
abstract class LokasikuDatabase : RoomDatabase() {
    abstract fun dao(): LokasikuDao

    companion object {
        @Volatile
        private var instance: LokasikuDatabase? = null

        fun getInstance(context: Context): LokasikuDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LokasikuDatabase::class.java,
                    "lokasiku_db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}
