package com.kboard.shahid.app.data.repository

import android.content.Context
import com.kboard.shahid.app.data.local.BigramEntity
import com.kboard.shahid.app.data.local.DictionaryDao
import com.kboard.shahid.app.data.local.DictionaryWordEntity
import com.kboard.shahid.app.data.local.PersonalDictionaryDao
import com.kboard.shahid.app.data.local.PersonalWordEntity
import com.kboard.shahid.app.data.local.TextShortcutEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class DictionaryRepository(
    private val context: Context,
    private val dictionaryDao: DictionaryDao,
    private val personalDao: PersonalDictionaryDao
) {
    val personalWordsFlow: Flow<List<PersonalWordEntity>> = personalDao.observeWords()
    val shortcutsFlow: Flow<List<TextShortcutEntity>> = personalDao.observeShortcuts()

    suspend fun ensureSeeded(): Unit = withContext(Dispatchers.IO) {
        if (dictionaryDao.count() > 0) return@withContext
        val batch = ArrayList<DictionaryWordEntity>(21_000)
        loadAssetWords("en_words.txt", isHinglish = false, out = batch)
        loadAssetWords("hinglish_words.txt", isHinglish = true, out = batch)
        batch.chunked(1000).forEach { chunk ->
            dictionaryDao.insertAll(chunk)
        }
    }

    private fun loadAssetWords(assetName: String, isHinglish: Boolean, out: MutableList<DictionaryWordEntity>) {
        try {
            context.assets.open(assetName).bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    val parts = line.split('\t')
                    if (parts.isNotEmpty()) {
                        val word = parts[0].trim().lowercase()
                        val freq = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 500
                        if (word.isNotEmpty()) {
                            out.add(
                                DictionaryWordEntity(
                                    word = word,
                                    frequency = freq,
                                    isUserLearned = false,
                                    isHinglish = isHinglish
                                )
                            )
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // ignore missing asset
        }
    }

    suspend fun getAllDictionaryWords(): List<DictionaryWordEntity> = withContext(Dispatchers.IO) {
        ensureSeeded()
        dictionaryDao.getAllWords()
    }

    suspend fun getAllBigrams(): List<BigramEntity> = withContext(Dispatchers.IO) {
        dictionaryDao.getAllBigrams()
    }

    suspend fun getAllPersonalWords(): List<PersonalWordEntity> = withContext(Dispatchers.IO) {
        personalDao.getAllWords()
    }

    suspend fun getAllShortcuts(): List<TextShortcutEntity> = withContext(Dispatchers.IO) {
        personalDao.getAllShortcuts()
    }

    suspend fun learnWord(word: String, prevWord: String?) = withContext(Dispatchers.IO) {
        val clean = word.trim().lowercase()
        if (clean.length < 2 || clean.any { !it.isLetter() && it != '\'' }) return@withContext
        val existing = dictionaryDao.getWord(clean)
        if (existing != null) {
            dictionaryDao.upsertWord(existing.copy(frequency = existing.frequency + 25))
        } else {
            dictionaryDao.upsertWord(
                DictionaryWordEntity(word = clean, frequency = 1200, isUserLearned = true)
            )
        }
        val prev = prevWord?.trim()?.lowercase()
        if (!prev.isNullOrEmpty() && prev.length >= 2) {
            val bg = dictionaryDao.getBigram(prev, clean)
            dictionaryDao.upsertBigram(
                BigramEntity(prevWord = prev, nextWord = clean, count = (bg?.count ?: 0) + 1)
            )
        }
    }

    suspend fun removeWordFromSuggestions(word: String) = withContext(Dispatchers.IO) {
        val clean = word.trim().lowercase()
        dictionaryDao.deleteWord(clean)
        personalDao.deleteWord(clean)
    }

    suspend fun clearLearnedData() = withContext(Dispatchers.IO) {
        dictionaryDao.clearLearnedWords()
        dictionaryDao.clearBigrams()
    }

    suspend fun addPersonalWord(word: String) = withContext(Dispatchers.IO) {
        val clean = word.trim()
        if (clean.isNotEmpty()) {
            personalDao.insertWord(PersonalWordEntity(word = clean))
        }
    }

    suspend fun deletePersonalWord(word: String) = withContext(Dispatchers.IO) {
        personalDao.deleteWord(word)
    }

    suspend fun addOrUpdateShortcut(id: Long = 0, trigger: String, expansion: String) = withContext(Dispatchers.IO) {
        val t = trigger.trim().lowercase()
        val e = expansion.trim()
        if (t.isNotEmpty() && e.isNotEmpty()) {
            if (id == 0L) {
                personalDao.insertShortcut(TextShortcutEntity(trigger = t, expansion = e))
            } else {
                personalDao.updateShortcut(TextShortcutEntity(id = id, trigger = t, expansion = e))
            }
        }
    }

    suspend fun deleteShortcut(id: Long) = withContext(Dispatchers.IO) {
        personalDao.deleteShortcut(id)
    }

    suspend fun replacePersonalData(words: List<String>, shortcuts: List<Pair<String, String>>) = withContext(Dispatchers.IO) {
        personalDao.clearWords()
        personalDao.clearShortcuts()
        words.forEach { w -> if (w.isNotBlank()) personalDao.insertWord(PersonalWordEntity(word = w.trim())) }
        shortcuts.forEach { (t, e) ->
            if (t.isNotBlank() && e.isNotBlank()) {
                personalDao.insertShortcut(TextShortcutEntity(trigger = t.trim().lowercase(), expansion = e.trim()))
            }
        }
    }
}
