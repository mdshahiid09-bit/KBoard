package com.kboard.shahid.app.data.repository

import com.kboard.shahid.app.data.preferences.AppSettings
import com.kboard.shahid.app.data.preferences.SettingsRepository
import com.kboard.shahid.app.util.KeystoreCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ShortcutBackup(val trigger: String, val expansion: String)

@Serializable
data class KBoardBackupPayload(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val settings: AppSettings,
    val personalWords: List<String> = emptyList(),
    val shortcuts: List<ShortcutBackup> = emptyList(),
    val encryptedApiKeys: String? = null
)

class BackupManager(
    private val settingsRepository: SettingsRepository,
    private val dictionaryRepository: DictionaryRepository,
    private val crypto: KeystoreCrypto
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportJson(includeApiKeys: Boolean, password: String?): String = withContext(Dispatchers.IO) {
        val settings = settingsRepository.getSettings()
        val words = dictionaryRepository.getAllPersonalWords().map { it.word }
        val shortcuts = dictionaryRepository.getAllShortcuts().map { ShortcutBackup(it.trigger, it.expansion) }
        val encryptedKeys = if (includeApiKeys && !password.isNullOrBlank()) {
            val keysMap = settingsRepository.getAllApiKeysMap()
            val keysJson = json.encodeToString(keysMap)
            crypto.encryptWithPassword(keysJson, password)
        } else {
            null
        }
        val payload = KBoardBackupPayload(
            settings = settings,
            personalWords = words,
            shortcuts = shortcuts,
            encryptedApiKeys = encryptedKeys
        )
        json.encodeToString(payload)
    }

    fun backupHasEncryptedKeys(rawJson: String): Boolean = runCatching {
        val payload = json.decodeFromString<KBoardBackupPayload>(rawJson)
        !payload.encryptedApiKeys.isNullOrBlank()
    }.getOrDefault(false)

    suspend fun importJson(rawJson: String, password: String?): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = json.decodeFromString<KBoardBackupPayload>(rawJson)
            settingsRepository.replaceSettings(payload.settings)
            dictionaryRepository.replacePersonalData(
                words = payload.personalWords,
                shortcuts = payload.shortcuts.map { it.trigger to it.expansion }
            )
            var keysRestored = 0
            if (!payload.encryptedApiKeys.isNullOrBlank() && !password.isNullOrBlank()) {
                val decryptedJson = crypto.decryptWithPassword(payload.encryptedApiKeys, password)
                val keysMap = json.decodeFromString<Map<String, String>>(decryptedJson)
                settingsRepository.restoreApiKeysMap(keysMap)
                keysRestored = keysMap.size
            }
            "Restored settings, ${payload.personalWords.size} words, ${payload.shortcuts.size} shortcuts" +
                if (keysRestored > 0) ", and $keysRestored API keys." else "."
        }
    }
}
