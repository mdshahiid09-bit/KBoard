package com.kboard.shahid.app.data.repository

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class EmojiItem(
    val char: String,
    val name: String,
    val keywords: String,
    val category: String,
    val skinTone: Boolean = false
)

class EmojiRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val _allEmojis = MutableStateFlow<List<EmojiItem>>(emptyList())
    val allEmojis: StateFlow<List<EmojiItem>> = _allEmojis.asStateFlow()

    private val _recentEmojis = MutableStateFlow<List<String>>(
        listOf("😂", "❤️", "👍", "🔥", "🙏", "😊", "🎉", "✨")
    )
    val recentEmojis: StateFlow<List<String>> = _recentEmojis.asStateFlow()

    val skinToneModifiers = listOf("", "🏻", "🏼", "🏽", "🏾", "🏿")

    suspend fun preload() = withContext(Dispatchers.IO) {
        if (_allEmojis.value.isNotEmpty()) return@withContext
        try {
            val raw = context.assets.open("emojis.json").bufferedReader().use { it.readText() }
            _allEmojis.value = json.decodeFromString<List<EmojiItem>>(raw)
        } catch (_: Exception) {
            _allEmojis.value = emptyList()
        }
    }

    fun recordRecent(emoji: String) {
        val updated = (listOf(emoji) + _recentEmojis.value.filter { it != emoji }).take(32)
        _recentEmojis.value = updated
    }

    fun applySkinTone(baseEmoji: String, modifier: String): String {
        if (modifier.isEmpty()) return baseEmoji
        val stripped = baseEmoji.replace("\uFE0F", "")
        return stripped + modifier
    }
}
