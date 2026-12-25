package com.qalam.keyboard.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ClipboardEntryEntity::class,
        PersonalWordEntity::class,
        BigramEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class QalamDatabase : RoomDatabase() {
    abstract fun clipboardDao(): ClipboardDao
    abstract fun personalWordDao(): PersonalWordDao
    abstract fun bigramDao(): BigramDao

    companion object {
        const val DB_NAME = "qalam_keyboard.db"

        @Volatile
        private var instance: QalamDatabase? = null

        fun getInstance(context: Context): QalamDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    QalamDatabase::class.java,
                    DB_NAME
                )
                    .fallbackToDestructiveMigrationOnDowngrade()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
