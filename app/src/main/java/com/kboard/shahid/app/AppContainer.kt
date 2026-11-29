package com.kboard.shahid.app

import android.content.Context
import com.kboard.shahid.app.ai.AiProviderRouter
import com.kboard.shahid.app.ai.AiService
import com.kboard.shahid.app.ai.GiphyClient
import com.kboard.shahid.app.data.local.KBoardDatabase
import com.kboard.shahid.app.data.preferences.SettingsRepository
import com.kboard.shahid.app.data.repository.BackupManager
import com.kboard.shahid.app.data.repository.ClipboardRepository
import com.kboard.shahid.app.data.repository.DictionaryRepository
import com.kboard.shahid.app.data.repository.EmojiRepository
import com.kboard.shahid.app.domain.SuggestionEngine
import com.kboard.shahid.app.util.HapticManager
import com.kboard.shahid.app.util.KeystoreCrypto
import com.kboard.shahid.app.util.SoundManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val crypto = KeystoreCrypto()
    val database = KBoardDatabase.build(appContext)
    val settingsRepository = SettingsRepository(appContext, crypto)
    val dictionaryRepository = DictionaryRepository(appContext, database.dictionaryDao(), database.personalDictionaryDao())
    val clipboardRepository = ClipboardRepository(database.clipboardDao())
    val emojiRepository = EmojiRepository(appContext)
    val backupManager = BackupManager(settingsRepository, dictionaryRepository, crypto)

    val aiProviderRouter = AiProviderRouter(settingsRepository)
    val aiService = AiService(aiProviderRouter)
    val giphyClient = GiphyClient(appContext, aiProviderRouter.httpClient)

    val suggestionEngine = SuggestionEngine(dictionaryRepository, appScope)
    val soundManager = SoundManager(appContext, appScope)
    val hapticManager = HapticManager(appContext)

    init {
        suggestionEngine.preloadAsync()
        appScope.launch(Dispatchers.IO) {
            emojiRepository.preload()
            val expiry = settingsRepository.getSettings().privacy.clipboardExpiryHours
            clipboardRepository.purgeExpired(expiry)
        }
    }
}
