package com.kboard.shahid.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DictionaryDao {
    @Query("SELECT COUNT(*) FROM dictionary_words")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(words: List<DictionaryWordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWord(word: DictionaryWordEntity)

    @Query("SELECT * FROM dictionary_words ORDER BY frequency DESC")
    suspend fun getAllWords(): List<DictionaryWordEntity>

    @Query("SELECT * FROM dictionary_words WHERE word = :word LIMIT 1")
    suspend fun getWord(word: String): DictionaryWordEntity?

    @Query("DELETE FROM dictionary_words WHERE word = :word")
    suspend fun deleteWord(word: String)

    @Query("DELETE FROM dictionary_words WHERE isUserLearned = 1")
    suspend fun clearLearnedWords()

    @Query("SELECT * FROM bigrams WHERE prevWord = :prev ORDER BY count DESC LIMIT 5")
    suspend fun getNextWords(prev: String): List<BigramEntity>

    @Query("SELECT * FROM bigrams")
    suspend fun getAllBigrams(): List<BigramEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBigram(bigram: BigramEntity)

    @Query("SELECT * FROM bigrams WHERE prevWord = :prev AND nextWord = :next LIMIT 1")
    suspend fun getBigram(prev: String, next: String): BigramEntity?

    @Query("DELETE FROM bigrams")
    suspend fun clearBigrams()
}

@Dao
interface PersonalDictionaryDao {
    @Query("SELECT * FROM personal_words ORDER BY word ASC")
    fun observeWords(): Flow<List<PersonalWordEntity>>

    @Query("SELECT * FROM personal_words")
    suspend fun getAllWords(): List<PersonalWordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWord(word: PersonalWordEntity)

    @Query("DELETE FROM personal_words WHERE word = :word")
    suspend fun deleteWord(word: String)

    @Query("DELETE FROM personal_words")
    suspend fun clearWords()

    @Query("SELECT * FROM text_shortcuts ORDER BY trigger ASC")
    fun observeShortcuts(): Flow<List<TextShortcutEntity>>

    @Query("SELECT * FROM text_shortcuts")
    suspend fun getAllShortcuts(): List<TextShortcutEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShortcut(shortcut: TextShortcutEntity)

    @Update
    suspend fun updateShortcut(shortcut: TextShortcutEntity)

    @Query("DELETE FROM text_shortcuts WHERE id = :id")
    suspend fun deleteShortcut(id: Long)

    @Query("DELETE FROM text_shortcuts")
    suspend fun clearShortcuts()
}

@Dao
interface ClipboardDao {
    @Query("SELECT * FROM clipboard_items ORDER BY isPinned DESC, timestamp DESC LIMIT 50")
    fun observeItems(): Flow<List<ClipboardItemEntity>>

    @Query("SELECT * FROM clipboard_items ORDER BY isPinned DESC, timestamp DESC LIMIT 50")
    suspend fun getAllItems(): List<ClipboardItemEntity>

    @Query("SELECT * FROM clipboard_items WHERE text = :text LIMIT 1")
    suspend fun findByText(text: String): ClipboardItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ClipboardItemEntity): Long

    @Query("UPDATE clipboard_items SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("UPDATE clipboard_items SET timestamp = :ts WHERE id = :id")
    suspend fun updateTimestamp(id: Long, ts: Long)

    @Query("DELETE FROM clipboard_items WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM clipboard_items WHERE isPinned = 0")
    suspend fun clearUnpinned()

    @Query("DELETE FROM clipboard_items")
    suspend fun clearAll()

    @Query("DELETE FROM clipboard_items WHERE isPinned = 0 AND timestamp < :cutoff")
    suspend fun deleteExpired(cutoff: Long)

    @Query(
        "DELETE FROM clipboard_items WHERE isPinned = 0 AND id NOT IN (" +
            "SELECT id FROM clipboard_items ORDER BY isPinned DESC, timestamp DESC LIMIT 50)"
    )
    suspend fun trimToLimit()
}
