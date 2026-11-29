package com.kboard.shahid.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "dictionary_words",
    indices = [Index(value = ["frequency"])]
)
data class DictionaryWordEntity(
    @PrimaryKey val word: String,
    val frequency: Int,
    val isUserLearned: Boolean = false,
    val isHinglish: Boolean = false
)

@Entity(
    tableName = "bigrams",
    primaryKeys = ["prevWord", "nextWord"],
    indices = [Index(value = ["prevWord", "count"])]
)
data class BigramEntity(
    val prevWord: String,
    val nextWord: String,
    val count: Int = 1
)

@Entity(tableName = "personal_words")
data class PersonalWordEntity(
    @PrimaryKey val word: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "text_shortcuts",
    indices = [Index(value = ["trigger"], unique = true)]
)
data class TextShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trigger: String,
    val expansion: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "clipboard_items",
    indices = [Index(value = ["timestamp"])]
)
data class ClipboardItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val isPinned: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)
