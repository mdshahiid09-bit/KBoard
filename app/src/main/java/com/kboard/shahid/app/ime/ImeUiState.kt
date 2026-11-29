package com.kboard.shahid.app.ime

import com.kboard.shahid.app.ai.AiError
import com.kboard.shahid.app.ai.AiMessage
import com.kboard.shahid.app.ai.GifItem
import com.kboard.shahid.app.ai.ToneStyle
import com.kboard.shahid.app.data.local.ClipboardItemEntity
import com.kboard.shahid.app.data.preferences.AppSettings
import com.kboard.shahid.app.data.preferences.HindiScript
import com.kboard.shahid.app.data.preferences.TranslateLanguage
import com.kboard.shahid.app.domain.Suggestion
import com.kboard.shahid.app.util.EnterActionType

enum class KeyboardPage {
    QWERTY,
    SYMBOLS_1,
    SYMBOLS_2,
    NUMERIC
}

enum class ShiftState {
    OFF,
    SHIFTED,
    CAPS_LOCK
}

enum class ImePanel {
    NONE,
    EMOJI,
    GIF,
    CLIPBOARD,
    TONE_REWRITE,
    AI_CHAT,
    VOICE
}

data class UndoSnapshot(
    val previousFullText: String,
    val label: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class ImeUiState(
    val settings: AppSettings = AppSettings(),
    val page: KeyboardPage = KeyboardPage.QWERTY,
    val shiftState: ShiftState = ShiftState.SHIFTED,
    val activePanel: ImePanel = ImePanel.NONE,
    val enterAction: EnterActionType = EnterActionType.ENTER,
    val isPasswordField: Boolean = false,
    val isAutoIncognito: Boolean = false,
    val aiToolbarExpanded: Boolean = true,

    // Suggestions & clipboard chips
    val suggestions: List<Suggestion> = emptyList(),
    val recentClipForStrip: String? = null,
    val clipboardItems: List<ClipboardItemEntity> = emptyList(),

    // AI loading / error / undo
    val aiLoadingLabel: String? = null,
    val aiError: AiError? = null,
    val undoSnapshot: UndoSnapshot? = null,

    // Live translate bar
    val liveTranslateOpen: Boolean = false,
    val liveTranslateInput: String = "",
    val liveTranslateOutput: String = "",
    val liveTranslateDetectedLang: String = "",
    val liveTranslateLoading: Boolean = false,
    val translateTarget: TranslateLanguage = TranslateLanguage.ENGLISH,
    val hindiScript: HindiScript = HindiScript.DEVANAGARI,

    // Tone rewrite
    val toneSourceText: String = "",
    val selectedTone: ToneStyle? = null,
    val tonePreviewText: String = "",
    val toneLoading: Boolean = false,

    // Smart reply
    val smartReplySourceText: String? = null,
    val smartReplies: List<String> = emptyList(),
    val smartReplyLoading: Boolean = false,

    // AI Chat
    val aiChatMessages: List<AiMessage> = emptyList(),
    val aiChatInput: String = "",
    val aiChatLoading: Boolean = false,

    // Emoji & GIF
    val emojiSearchQuery: String = "",
    val emojiSearchFocused: Boolean = false,
    val gifSearchQuery: String = "",
    val gifSearchFocused: Boolean = false,
    val gifItems: List<GifItem> = emptyList(),
    val gifLoading: Boolean = false,
    val gifError: String? = null,
    val hasGiphyKey: Boolean = false,

    // Voice typing
    val voicePartialText: String = "",
    val voiceRmsLevel: Float = 0f,
    val voiceStatusMessage: String = "Listening…"
) {
    val isIncognitoEffective: Boolean
        get() = isPasswordField || isAutoIncognito || settings.privacy.incognitoMode
}
