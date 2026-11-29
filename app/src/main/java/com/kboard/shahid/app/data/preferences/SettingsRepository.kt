package com.kboard.shahid.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kboard.shahid.app.util.KeystoreCrypto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.kboardDataStore: DataStore<Preferences> by preferencesDataStore(name = "kboard_settings")

class SettingsRepository(
    private val context: Context,
    private val crypto: KeystoreCrypto
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val settingsKey = stringPreferencesKey("app_settings_json")
    private fun apiKeyPref(id: String) = stringPreferencesKey("enc_key_$id")
    private val giphyKeyPref = stringPreferencesKey("enc_key_giphy")

    val settingsFlow: Flow<AppSettings> = context.kboardDataStore.data.map { prefs ->
        val raw = prefs[settingsKey]
        if (raw.isNullOrBlank()) {
            AppSettings()
        } else {
            try {
                json.decodeFromString<AppSettings>(raw)
            } catch (_: Exception) {
                AppSettings()
            }
        }
    }

    suspend fun getSettings(): AppSettings = settingsFlow.first()

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.kboardDataStore.edit { prefs ->
            val current = prefs[settingsKey]?.let {
                runCatching { json.decodeFromString<AppSettings>(it) }.getOrNull()
            } ?: AppSettings()
            val updated = transform(current)
            prefs[settingsKey] = json.encodeToString(updated)
        }
    }

    suspend fun replaceSettings(newSettings: AppSettings) {
        context.kboardDataStore.edit { prefs ->
            prefs[settingsKey] = json.encodeToString(newSettings)
        }
    }

    suspend fun saveApiKey(providerKeyId: String, rawKey: String) {
        context.kboardDataStore.edit { prefs ->
            if (rawKey.isBlank()) {
                prefs.remove(apiKeyPref(providerKeyId))
            } else {
                prefs[apiKeyPref(providerKeyId)] = crypto.encrypt(rawKey.trim())
            }
        }
    }

    suspend fun getApiKey(providerKeyId: String): String {
        val prefs = context.kboardDataStore.data.first()
        val enc = prefs[apiKeyPref(providerKeyId)] ?: return ""
        return crypto.decrypt(enc)
    }

    fun observeApiKeyPresence(providerKeyId: String): Flow<Boolean> =
        context.kboardDataStore.data.map { prefs ->
            !prefs[apiKeyPref(providerKeyId)].isNullOrBlank()
        }

    suspend fun saveGiphyKey(rawKey: String) {
        context.kboardDataStore.edit { prefs ->
            if (rawKey.isBlank()) {
                prefs.remove(giphyKeyPref)
            } else {
                prefs[giphyKeyPref] = crypto.encrypt(rawKey.trim())
            }
        }
    }

    suspend fun getGiphyKey(): String {
        val prefs = context.kboardDataStore.data.first()
        val enc = prefs[giphyKeyPref] ?: return ""
        return crypto.decrypt(enc)
    }

    fun observeGiphyKeyPresence(): Flow<Boolean> =
        context.kboardDataStore.data.map { !it[giphyKeyPref].isNullOrBlank() }

    suspend fun getAllApiKeysMap(): Map<String, String> {
        val prefs = context.kboardDataStore.data.first()
        val result = mutableMapOf<String, String>()
        prefs.asMap().forEach { (k, v) ->
            if (k.name.startsWith("enc_key_") && v is String && v.isNotBlank()) {
                val id = k.name.removePrefix("enc_key_")
                val dec = crypto.decrypt(v)
                if (dec.isNotBlank()) result[id] = dec
            }
        }
        return result
    }

    suspend fun restoreApiKeysMap(keys: Map<String, String>) {
        context.kboardDataStore.edit { prefs ->
            keys.forEach { (id, raw) ->
                if (raw.isNotBlank()) {
                    prefs[stringPreferencesKey("enc_key_$id")] = crypto.encrypt(raw)
                }
            }
        }
    }
}
