package com.kboard.shahid.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        DictionaryWordEntity::class,
        BigramEntity::class,
        PersonalWordEntity::class,
        TextShortcutEntity::class,
        ClipboardItemEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class KBoardDatabase : RoomDatabase() {
    abstract fun dictionaryDao(): DictionaryDao
    abstract fun personalDictionaryDao(): PersonalDictionaryDao
    abstract fun clipboardDao(): ClipboardDao

    companion object {
        fun build(context: Context): KBoardDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                KBoardDatabase::class.java,
                "kboard.db"
            ).fallbackToDestructiveMigration().build()
    }
}
