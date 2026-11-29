package com.kboard.shahid.app.ime

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import com.kboard.shahid.app.AppContainer
import com.kboard.shahid.app.MainActivity
import com.kboard.shahid.app.ai.AiError
import com.kboard.shahid.app.ai.AiErrorType
import com.kboard.shahid.app.ai.AiMessage
import com.kboard.shahid.app.ai.AiResult
import com.kboard.shahid.app.ai.GifItem
import com.kboard.shahid.app.ai.ToneStyle
import com.kboard.shahid.app.data.local.ClipboardItemEntity
import com.kboard.shahid.app.data.preferences.HindiScript
import com.kboard.shahid.app.data.preferences.OneHandedMode
import com.kboard.shahid.app.data.preferences.TranslateLanguage
import com.kboard.shahid.app.data.preferences.VoiceLanguage
import com.kboard.shahid.app.domain.Suggestion
import com.kboard.shahid.app.util.EnterActionType
import com.kboard.shahid.app.util.InputFieldInspector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ImeController(
    private val container: AppContainer,
    private val scope: CoroutineScope,
    private val getInputConnection: () -> InputConnection?,
    private val getEditorInfo: () -> EditorInfo?,
    private val onRequestStartVoice: (VoiceLanguage) -> Unit,
    private val onRequestStopVoice: () -> Unit
) {
    private val _state = MutableStateFlow(ImeUiState())
    val state: StateFlow<ImeUiState> = _state.asStateFlow()

    private var lastShiftTapTime = 0L
    private var lastSpaceTapTime = 0L
    private var activeAiJob: Job? = null
    private var liveTranslateJob: Job? = null
    private var undoTimerJob: Job? = null
    private var gifSearchJob: Job? = null

    init {
        scope.launch {
            container.settingsRepository.settingsFlow.collectLatest { settings ->
                _state.update {
                    it.copy(
                        settings = settings,
                        translateTarget = settings.ai.translateTarget,
                        hindiScript = settings.ai.hindiScript
                    )
                }
            }
        }
        scope.launch {
            container.suggestionEngine.suggestions.collectLatest { list ->
                _state.update { it.copy(suggestions = list) }
            }
        }
        scope.launch {
            container.clipboardRepository.itemsFlow.collectLatest { items ->
                _state.update { it.copy(clipboardItems = items) }
            }
        }
        scope.launch {
            container.settingsRepository.observeGiphyKeyPresence().collectLatest { present ->
                _state.update { it.copy(hasGiphyKey = present) }
            }
        }
    }

    fun onStartInput(editorInfo: EditorInfo?) {
        val isPassword = InputFieldInspector.isPasswordField(editorInfo)
        val isNumeric = InputFieldInspector.isNumericOrPhoneField(editorInfo)
        val autoIncognito = InputFieldInspector.requestsNoPersonalizedLearning(editorInfo)
        val enterAction = InputFieldInspector.resolveEnterAction(editorInfo)

        _state.update {
            it.copy(
                isPasswordField = isPassword,
                isAutoIncognito = autoIncognito,
                enterAction = enterAction,
                page = if (isNumeric) KeyboardPage.NUMERIC else KeyboardPage.QWERTY,
                activePanel = if (isPassword) ImePanel.NONE else it.activePanel,
                liveTranslateOpen = if (isPassword) false else it.liveTranslateOpen,
                aiError = null
            )
        }
        updateAutoCapsAndSuggestions()
    }

    fun onFinishInput() {
        activeAiJob?.cancel()
        liveTranslateJob?.cancel()
        onRequestStopVoice()
        val keepHistory = _state.value.settings.ai.keepChatHistory && !_state.value.isIncognitoEffective
        _state.update {
            it.copy(
                activePanel = ImePanel.NONE,
                liveTranslateOpen = false,
                aiLoadingLabel = null,
                aiChatMessages = if (keepHistory) it.aiChatMessages else emptyList(),
                aiChatInput = "",
                smartReplies = emptyList(),
                emojiSearchFocused = false,
                gifSearchFocused = false
            )
        }
    }

    fun onClipboardChanged(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val s = _state.value
        if (s.isIncognitoEffective) return
        scope.launch {
            container.clipboardRepository.saveClip(clean)
        }
        // Show one-tap paste chip AND offer Smart Reply if it looks like a received message
        val offerSmartReply = !s.isPasswordField && clean.length in 3..500
        _state.update {
            it.copy(
                recentClipForStrip = clean,
                smartReplySourceText = if (offerSmartReply) clean else it.smartReplySourceText
            )
        }
    }

    fun dismissClipStripChip() {
        _state.update { it.copy(recentClipForStrip = null) }
    }

    private fun playFeedback(isSpecial: Boolean = false, isLongPress: Boolean = false) {
        val theme = _state.value.settings.theme
        container.soundManager.playClick(theme.soundEnabled, theme.soundPack, theme.soundVolume, isSpecial)
        container.hapticManager.vibrateKey(theme.hapticEnabled, theme.hapticStrength, null, isLongPress)
    }

    // -----------------------------------------------------------------------
    // Key Handling (routes to internal inputs OR app InputConnection)
    // -----------------------------------------------------------------------
    fun onKeyPress(key: KeySpec) {
        val isSpecial = key.type != KeyType.CHARACTER
        playFeedback(isSpecial = isSpecial)

        when (key.type) {
            KeyType.SHIFT -> handleShiftTap()
            KeyType.BACKSPACE -> handleBackspace()
            KeyType.SYMBOLS_TOGGLE -> _state.update { it.copy(page = KeyboardPage.SYMBOLS_1) }
            KeyType.SYMBOLS_MORE -> _state.update { it.copy(page = KeyboardPage.SYMBOLS_2) }
            KeyType.ALPHA_TOGGLE -> _state.update { it.copy(page = KeyboardPage.QWERTY) }
            KeyType.EMOJI -> togglePanel(ImePanel.EMOJI)
            KeyType.SPACE -> handleSpace()
            KeyType.ENTER -> handleEnter()
            KeyType.COMMA, KeyType.PERIOD, KeyType.CHARACTER -> handleCharacter(key.output)
        }
    }

    fun onAlternateSelected(text: String) {
        playFeedback(isSpecial = false, isLongPress = true)
        handleCharacter(text)
    }

    private fun handleShiftTap() {
        val now = System.currentTimeMillis()
        _state.update { cur ->
            val next = when (cur.shiftState) {
                ShiftState.OFF -> ShiftState.SHIFTED
                ShiftState.SHIFTED -> if (now - lastShiftTapTime < 360L) ShiftState.CAPS_LOCK else ShiftState.OFF
                ShiftState.CAPS_LOCK -> ShiftState.OFF
            }
            cur.copy(shiftState = next)
        }
        lastShiftTapTime = now
    }

    private fun isRoutingToInternalField(): Boolean {
        val s = _state.value
        return s.liveTranslateOpen ||
            s.activePanel == ImePanel.AI_CHAT ||
            (s.activePanel == ImePanel.EMOJI && s.emojiSearchFocused) ||
            (s.activePanel == ImePanel.GIF && s.gifSearchFocused)
    }

    private fun handleCharacter(raw: String) {
        val s = _state.value
        val text = if (s.page == KeyboardPage.QWERTY && s.shiftState != ShiftState.OFF && raw.length == 1 && raw[0].isLetter()) {
            raw.uppercase()
        } else {
            raw
        }

        if (s.liveTranslateOpen) {
            updateLiveTranslateInput(s.liveTranslateInput + text)
            if (s.shiftState == ShiftState.SHIFTED) _state.update { it.copy(shiftState = ShiftState.OFF) }
            return
        }
        if (s.activePanel == ImePanel.AI_CHAT) {
            _state.update {
                it.copy(
                    aiChatInput = it.aiChatInput + text,
                    shiftState = if (it.shiftState == ShiftState.SHIFTED) ShiftState.OFF else it.shiftState
                )
            }
            return
        }
        if (s.activePanel == ImePanel.EMOJI && s.emojiSearchFocused) {
            _state.update { it.copy(emojiSearchQuery = it.emojiSearchQuery + text) }
            return
        }
        if (s.activePanel == ImePanel.GIF && s.gifSearchFocused) {
            updateGifQuery(s.gifSearchQuery + text)
            return
        }

        val ic = getInputConnection() ?: return
        ic.commitText(text, 1)
        if (s.shiftState == ShiftState.SHIFTED) {
            _state.update { it.copy(shiftState = ShiftState.OFF) }
        }
        _state.update { it.copy(recentClipForStrip = null) }
        updateAutoCapsAndSuggestions()
    }

    fun handleBackspace() {
        val s = _state.value
        if (s.liveTranslateOpen) {
            if (s.liveTranslateInput.isNotEmpty()) {
                updateLiveTranslateInput(s.liveTranslateInput.dropLast(1))
            }
            return
        }
        if (s.activePanel == ImePanel.AI_CHAT) {
            if (s.aiChatInput.isNotEmpty()) {
                _state.update { it.copy(aiChatInput = it.aiChatInput.dropLast(1)) }
            }
            return
        }
        if (s.activePanel == ImePanel.EMOJI && s.emojiSearchFocused) {
            if (s.emojiSearchQuery.isNotEmpty()) {
                _state.update { it.copy(emojiSearchQuery = it.emojiSearchQuery.dropLast(1)) }
            }
            return
        }
        if (s.activePanel == ImePanel.GIF && s.gifSearchFocused) {
            if (s.gifSearchQuery.isNotEmpty()) {
                updateGifQuery(s.gifSearchQuery.dropLast(1))
            }
            return
        }

        val ic = getInputConnection() ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            ic.deleteSurroundingText(1, 0)
        }
        updateAutoCapsAndSuggestions()
    }

    private fun handleSpace() {
        val s = _state.value
        if (isRoutingToInternalField()) {
            handleCharacter(" ")
            return
        }
        val ic = getInputConnection() ?: return
        val now = System.currentTimeMillis()
        val before = ic.getTextBeforeCursor(80, 0)?.toString().orEmpty()

        // Double-space -> ". "
        if (s.settings.typing.doubleSpacePeriod &&
            now - lastSpaceTapTime < 380L &&
            before.endsWith(" ") &&
            before.length >= 2 &&
            before[before.length - 2].isLetterOrDigit()
        ) {
            ic.deleteSurroundingText(1, 0)
            ic.commitText(". ", 1)
            lastSpaceTapTime = 0L
            updateAutoCapsAndSuggestions()
            return
        }
        lastSpaceTapTime = now

        val (currentWord, prevWord) = extractCurrentAndPreviousWord(before)
        if (currentWord.isNotEmpty()) {
            var committed = currentWord
            if (s.settings.typing.autocorrect && !s.isPasswordField) {
                val correction = container.suggestionEngine.getAutocorrectCandidate(currentWord)
                if (correction != null && correction != currentWord) {
                    ic.deleteSurroundingText(currentWord.length, 0)
                    ic.commitText(correction, 1)
                    committed = correction
                }
            }
            container.suggestionEngine.recordCommittedWord(
                word = committed,
                previousWord = prevWord,
                canLearn = !s.isIncognitoEffective
            )
        }
        ic.commitText(" ", 1)
        updateAutoCapsAndSuggestions()
    }

    private fun handleEnter() {
        val s = _state.value
        if (s.liveTranslateOpen) {
            insertLiveTranslation()
            return
        }
        if (s.activePanel == ImePanel.AI_CHAT) {
            sendAiChatMessage()
            return
        }
        if (s.activePanel == ImePanel.GIF && s.gifSearchFocused) {
            _state.update { it.copy(gifSearchFocused = false) }
            triggerGifSearch(s.gifSearchQuery)
            return
        }

        val ic = getInputConnection() ?: return
        val info = getEditorInfo()
        val actionId = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        if (s.enterAction != EnterActionType.ENTER && actionId != EditorInfo.IME_ACTION_NONE) {
            ic.performEditorAction(actionId)
        } else {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        }
        updateAutoCapsAndSuggestions()
    }

    fun moveCursorBy(steps: Int) {
        if (steps == 0 || isRoutingToInternalField()) return
        val ic = getInputConnection() ?: return
        val extracted = ic.getExtractedText(ExtractedTextRequest(), 0)
        if (extracted != null) {
            val newPos = (extracted.selectionEnd + steps).coerceIn(0, extracted.text.length)
            ic.setSelection(newPos, newPos)
        } else {
            val keyCode = if (steps > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
            repeat(kotlin.math.abs(steps)) {
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            }
        }
        playFeedback(isSpecial = false)
    }

    // -----------------------------------------------------------------------
    // Suggestions
    // -----------------------------------------------------------------------
    fun onSuggestionTap(suggestion: Suggestion) {
        playFeedback(isSpecial = false)
        val ic = getInputConnection() ?: return
        val before = ic.getTextBeforeCursor(80, 0)?.toString().orEmpty()
        val (currentWord, prevWord) = extractCurrentAndPreviousWord(before)
        if (currentWord.isNotEmpty()) {
            ic.deleteSurroundingText(currentWord.length, 0)
        }
        ic.commitText(suggestion.text + " ", 1)
        if (!suggestion.isShortcut) {
            container.suggestionEngine.recordCommittedWord(
                word = suggestion.text,
                previousWord = prevWord,
                canLearn = !_state.value.isIncognitoEffective
            )
        }
        updateAutoCapsAndSuggestions()
    }

    fun onSuggestionRemove(suggestion: Suggestion) {
        container.suggestionEngine.removeSuggestion(suggestion.text)
    }

    private fun updateAutoCapsAndSuggestions() {
        val s = _state.value
        val ic = getInputConnection()
        val before = ic?.getTextBeforeCursor(80, 0)?.toString().orEmpty()

        // Auto-caps at sentence start
        if (s.settings.typing.autoCaps && s.page == KeyboardPage.QWERTY && s.shiftState != ShiftState.CAPS_LOCK) {
            val shouldCap = before.isEmpty() ||
                before.endsWith("\n") ||
                before.trimEnd().endsWith(".") && before.endsWith(" ") ||
                before.trimEnd().endsWith("!") && before.endsWith(" ") ||
                before.trimEnd().endsWith("?") && before.endsWith(" ")
            _state.update { it.copy(shiftState = if (shouldCap) ShiftState.SHIFTED else ShiftState.OFF) }
        }

        if (s.isPasswordField) {
            container.suggestionEngine.clear()
            return
        }
        val (currentWord, prevWord) = extractCurrentAndPreviousWord(before)
        container.suggestionEngine.updateQuery(currentWord, prevWord, enabled = true)
    }

    private fun extractCurrentAndPreviousWord(before: String): Pair<String, String?> {
        if (before.isEmpty()) return "" to null
        val isWordChar: (Char) -> Boolean = { it.isLetter() || it == '\'' }
        if (!isWordChar(before.last())) {
            val tokens = before.trimEnd().split(Regex("\\s+"))
            val prev = tokens.lastOrNull()?.filter { isWordChar(it) }
            return "" to prev
        }
        var i = before.length - 1
        while (i >= 0 && isWordChar(before[i])) i--
        val current = before.substring(i + 1)
        val preceding = before.substring(0, (i + 1).coerceAtLeast(0)).trimEnd()
        val prev = preceding.split(Regex("\\s+")).lastOrNull()?.filter { isWordChar(it) }
        return current to prev
    }

    // -----------------------------------------------------------------------
    // Field Text Extraction & Replacement + 5s Undo
    // -----------------------------------------------------------------------
    private fun readTargetText(): Pair<String, Boolean> {
        val ic = getInputConnection() ?: return "" to false
        val selected = ic.getSelectedText(0)?.toString()
        if (!selected.isNullOrEmpty()) return selected to true
        val extracted = ic.getExtractedText(ExtractedTextRequest(), 0)?.text?.toString()
        if (!extracted.isNullOrEmpty()) return extracted to false
        val before = ic.getTextBeforeCursor(5000, 0)?.toString().orEmpty()
        val after = ic.getTextAfterCursor(5000, 0)?.toString().orEmpty()
        return (before + after) to false
    }

    private fun replaceTargetText(newText: String, wasSelection: Boolean, undoLabel: String) {
        val ic = getInputConnection() ?: return
        val (oldFull, _) = readTargetText()
        if (wasSelection) {
            ic.commitText(newText, 1)
        } else {
            val extracted = ic.getExtractedText(ExtractedTextRequest(), 0)
            if (extracted != null && extracted.text.isNotEmpty()) {
                ic.beginBatchEdit()
                ic.setSelection(0, extracted.text.length)
                ic.commitText(newText, 1)
                ic.endBatchEdit()
            } else {
                val beforeLen = ic.getTextBeforeCursor(5000, 0)?.length ?: 0
                val afterLen = ic.getTextAfterCursor(5000, 0)?.length ?: 0
                ic.beginBatchEdit()
                ic.deleteSurroundingText(beforeLen, afterLen)
                ic.commitText(newText, 1)
                ic.endBatchEdit()
            }
        }
        startUndoWindow(oldFull, undoLabel)
        updateAutoCapsAndSuggestions()
    }

    private fun startUndoWindow(previousText: String, label: String) {
        undoTimerJob?.cancel()
        _state.update { it.copy(undoSnapshot = UndoSnapshot(previousText, label)) }
        undoTimerJob = scope.launch {
            delay(5000L)
            _state.update { it.copy(undoSnapshot = null) }
        }
    }

    fun performUndo() {
        val snap = _state.value.undoSnapshot ?: return
        undoTimerJob?.cancel()
        val ic = getInputConnection() ?: return
        val extracted = ic.getExtractedText(ExtractedTextRequest(), 0)
        if (extracted != null) {
            ic.beginBatchEdit()
            ic.setSelection(0, extracted.text.length)
            ic.commitText(snap.previousFullText, 1)
            ic.endBatchEdit()
        } else {
            val beforeLen = ic.getTextBeforeCursor(5000, 0)?.length ?: 0
            val afterLen = ic.getTextAfterCursor(5000, 0)?.length ?: 0
            ic.beginBatchEdit()
            ic.deleteSurroundingText(beforeLen, afterLen)
            ic.commitText(snap.previousFullText, 1)
            ic.endBatchEdit()
        }
        _state.update { it.copy(undoSnapshot = null) }
        updateAutoCapsAndSuggestions()
    }

    // -----------------------------------------------------------------------
    // Toolbar, Panels & Incognito
    // -----------------------------------------------------------------------
    fun toggleAiToolbar() {
        _state.update { it.copy(aiToolbarExpanded = !it.aiToolbarExpanded) }
    }

    fun setOneHandedMode(mode: OneHandedMode) {
        scope.launch {
            container.settingsRepository.updateSettings {
                it.copy(typing = it.typing.copy(oneHandedMode = mode))
            }
        }
    }

    fun toggleIncognito() {
        val next = !_state.value.settings.privacy.incognitoMode
        scope.launch {
            container.settingsRepository.updateSettings {
                it.copy(privacy = it.privacy.copy(incognitoMode = next))
            }
        }
    }

    fun togglePanel(panel: ImePanel) {
        _state.update { cur ->
            val next = if (cur.activePanel == panel) ImePanel.NONE else panel
            cur.copy(
                activePanel = next,
                liveTranslateOpen = if (next != ImePanel.NONE) false else cur.liveTranslateOpen,
                emojiSearchFocused = false,
                gifSearchFocused = false,
                aiError = null
            )
        }
        if (_state.value.activePanel == ImePanel.GIF && _state.value.gifItems.isEmpty() && _state.value.hasGiphyKey) {
            loadTrendingGifs()
        }
    }

    fun cancelActiveAi() {
        activeAiJob?.cancel()
        liveTranslateJob?.cancel()
        _state.update {
            it.copy(
                aiLoadingLabel = null,
                liveTranslateLoading = false,
                toneLoading = false,
                smartReplyLoading = false,
                aiChatLoading = false
            )
        }
    }

    fun dismissAiError() {
        _state.update { it.copy(aiError = null) }
    }

    fun openCompanionRoute(route: String) {
        val intent = Intent(container.appContext, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra("open_route", route)
        }
        container.appContext.startActivity(intent)
    }

    // -----------------------------------------------------------------------
    // 4.1 Translate (Live Bar + One-Tap Replace)
    // -----------------------------------------------------------------------
    fun toggleLiveTranslateBar() {
        if (_state.value.isPasswordField) return
        _state.update { cur ->
            val opening = !cur.liveTranslateOpen
            cur.copy(
                liveTranslateOpen = opening,
                activePanel = if (opening) ImePanel.NONE else cur.activePanel,
                liveTranslateInput = if (opening) "" else cur.liveTranslateInput,
                liveTranslateOutput = if (opening) "" else cur.liveTranslateOutput,
                liveTranslateDetectedLang = if (opening) "" else cur.liveTranslateDetectedLang,
                aiError = null
            )
        }
    }

    fun updateLiveTranslateInput(text: String) {
        _state.update { it.copy(liveTranslateInput = text, aiError = null) }
        liveTranslateJob?.cancel()
        if (text.isBlank()) {
            _state.update { it.copy(liveTranslateOutput = "", liveTranslateDetectedLang = "", liveTranslateLoading = false) }
            return
        }
        liveTranslateJob = scope.launch {
            delay(600L)
            _state.update { it.copy(liveTranslateLoading = true) }
            val s = _state.value
            when (val res = container.aiService.translate(text, s.translateTarget, s.hindiScript)) {
                is AiResult.Success -> _state.update {
                    it.copy(
                        liveTranslateOutput = res.data.translatedText,
                        liveTranslateDetectedLang = res.data.detectedLanguage,
                        liveTranslateLoading = false,
                        aiError = null
                    )
                }
                is AiResult.Failure -> _state.update {
                    it.copy(liveTranslateLoading = false, aiError = res.error)
                }
            }
        }
    }

    fun insertLiveTranslation() {
        val out = _state.value.liveTranslateOutput.ifBlank { _state.value.liveTranslateInput }
        if (out.isNotBlank()) {
            getInputConnection()?.commitText(out, 1)
        }
        _state.update {
            it.copy(
                liveTranslateInput = "",
                liveTranslateOutput = "",
                liveTranslateDetectedLang = ""
            )
        }
        updateAutoCapsAndSuggestions()
    }

    fun swapTranslateTarget() {
        val current = _state.value.translateTarget
        val next = if (current == TranslateLanguage.ENGLISH) TranslateLanguage.HINDI else TranslateLanguage.ENGLISH
        setTranslateTarget(next)
    }

    fun setTranslateTarget(language: TranslateLanguage) {
        _state.update { it.copy(translateTarget = language) }
        scope.launch {
            container.settingsRepository.updateSettings {
                it.copy(ai = it.ai.copy(translateTarget = language))
            }
        }
        val currentInput = _state.value.liveTranslateInput
        if (_state.value.liveTranslateOpen && currentInput.isNotBlank()) {
            updateLiveTranslateInput(currentInput)
        }
    }

    fun setHindiScript(script: HindiScript) {
        _state.update { it.copy(hindiScript = script) }
        scope.launch {
            container.settingsRepository.updateSettings {
                it.copy(ai = it.ai.copy(hindiScript = script))
            }
        }
        val currentInput = _state.value.liveTranslateInput
        if (_state.value.liveTranslateOpen && currentInput.isNotBlank()) {
            updateLiveTranslateInput(currentInput)
        }
    }

    fun oneTapTranslateReplace() {
        if (_state.value.isPasswordField) return
        val (text, wasSelection) = readTargetText()
        if (text.isBlank()) {
            _state.update { it.copy(aiError = AiError(AiErrorType.UNKNOWN, "Type text to translate first.", false)) }
            return
        }
        activeAiJob?.cancel()
        activeAiJob = scope.launch {
            _state.update { it.copy(aiLoadingLabel = "Translating…", aiError = null) }
            val s = _state.value
            when (val res = container.aiService.translate(text, s.translateTarget, s.hindiScript)) {
                is AiResult.Success -> {
                    withContext(Dispatchers.Main) {
                        replaceTargetText(res.data.translatedText, wasSelection, "Translated (${res.data.detectedLanguage})")
                    }
                    _state.update { it.copy(aiLoadingLabel = null) }
                }
                is AiResult.Failure -> _state.update { it.copy(aiLoadingLabel = null, aiError = res.error) }
            }
        }
    }

    // -----------------------------------------------------------------------
    // 4.2 Grammar & Spelling Fix
    // -----------------------------------------------------------------------
    fun runGrammarFix() {
        if (_state.value.isPasswordField) return
        val (text, wasSelection) = readTargetText()
        if (text.isBlank()) {
            _state.update { it.copy(aiError = AiError(AiErrorType.UNKNOWN, "Type text to fix grammar.", false)) }
            return
        }
        activeAiJob?.cancel()
        activeAiJob = scope.launch {
            _state.update { it.copy(aiLoadingLabel = "Fixing grammar…", aiError = null) }
            when (val res = container.aiService.fixGrammar(text)) {
                is AiResult.Success -> {
                    withContext(Dispatchers.Main) {
                        replaceTargetText(res.data, wasSelection, "Grammar fixed")
                    }
                    _state.update { it.copy(aiLoadingLabel = null) }
                }
                is AiResult.Failure -> _state.update { it.copy(aiLoadingLabel = null, aiError = res.error) }
            }
        }
    }

    // -----------------------------------------------------------------------
    // 4.3 Tone Rewrite
    // -----------------------------------------------------------------------
    fun openTonePanel() {
        if (_state.value.isPasswordField) return
        val (text, _) = readTargetText()
        _state.update {
            it.copy(
                activePanel = ImePanel.TONE_REWRITE,
                liveTranslateOpen = false,
                toneSourceText = text,
                selectedTone = null,
                tonePreviewText = "",
                aiError = null
            )
        }
    }

    fun selectTone(tone: ToneStyle) {
        val (latestText, _) = readTargetText()
        val source = latestText.ifBlank { _state.value.toneSourceText }
        if (source.isBlank()) {
            _state.update { it.copy(aiError = AiError(AiErrorType.UNKNOWN, "Type text in the field first.", false)) }
            return
        }
        activeAiJob?.cancel()
        activeAiJob = scope.launch {
            _state.update { it.copy(selectedTone = tone, toneLoading = true, aiError = null) }
            when (val res = container.aiService.rewriteTone(source, tone)) {
                is AiResult.Success -> _state.update {
                    it.copy(tonePreviewText = res.data, toneLoading = false)
                }
                is AiResult.Failure -> _state.update {
                    it.copy(toneLoading = false, aiError = res.error)
                }
            }
        }
    }

    fun applyTonePreview() {
        val preview = _state.value.tonePreviewText
        if (preview.isBlank()) return
        val (_, wasSelection) = readTargetText()
        replaceTargetText(preview, wasSelection, "Tone: ${_state.value.selectedTone?.label ?: "Rewritten"}")
        _state.update { it.copy(activePanel = ImePanel.NONE, tonePreviewText = "") }
    }

    // -----------------------------------------------------------------------
    // 4.4 Smart Reply
    // -----------------------------------------------------------------------
    fun triggerSmartReply(useClipboardSource: Boolean = false) {
        if (_state.value.isPasswordField) return
        val source = if (useClipboardSource) {
            _state.value.smartReplySourceText.orEmpty()
        } else {
            val (fieldText, _) = readTargetText()
            fieldText.ifBlank { _state.value.smartReplySourceText.orEmpty() }
        }
        if (source.isBlank()) {
            _state.update { it.copy(aiError = AiError(AiErrorType.UNKNOWN, "Copy a received message or type text first.", false)) }
            return
        }
        activeAiJob?.cancel()
        activeAiJob = scope.launch {
            _state.update { it.copy(smartReplyLoading = true, aiLoadingLabel = "Generating replies…", aiError = null) }
            when (val res = container.aiService.smartReply(source, _state.value.translateTarget)) {
                is AiResult.Success -> _state.update {
                    it.copy(
                        smartReplies = res.data.replies,
                        smartReplyLoading = false,
                        aiLoadingLabel = null
                    )
                }
                is AiResult.Failure -> _state.update {
                    it.copy(smartReplyLoading = false, aiLoadingLabel = null, aiError = res.error)
                }
            }
        }
    }

    fun commitSmartReply(reply: String) {
        playFeedback(isSpecial = false)
        getInputConnection()?.commitText(reply, 1)
        _state.update { it.copy(smartReplies = emptyList(), smartReplySourceText = null) }
        updateAutoCapsAndSuggestions()
    }

    fun dismissSmartReplies() {
        _state.update { it.copy(smartReplies = emptyList(), smartReplySourceText = null) }
    }

    // -----------------------------------------------------------------------
    // 4.5 AI Chat Panel
    // -----------------------------------------------------------------------
    fun updateAiChatInput(text: String) {
        _state.update { it.copy(aiChatInput = text) }
    }

    fun sendAiChatMessage() {
        val prompt = _state.value.aiChatInput.trim()
        if (prompt.isEmpty() || _state.value.aiChatLoading) return
        val updatedHistory = _state.value.aiChatMessages + AiMessage("user", prompt)
        _state.update { it.copy(aiChatMessages = updatedHistory, aiChatInput = "", aiChatLoading = true, aiError = null) }
        activeAiJob?.cancel()
        activeAiJob = scope.launch {
            when (val res = container.aiService.chat(updatedHistory)) {
                is AiResult.Success -> _state.update {
                    it.copy(
                        aiChatMessages = it.aiChatMessages + AiMessage("assistant", res.data),
                        aiChatLoading = false
                    )
                }
                is AiResult.Failure -> _state.update {
                    it.copy(aiChatLoading = false, aiError = res.error)
                }
            }
        }
    }

    fun regenerateLastAiAnswer() {
        val msgs = _state.value.aiChatMessages
        val lastUserIdx = msgs.indexOfLast { it.role == "user" }
        if (lastUserIdx < 0) return
        val trimmed = msgs.take(lastUserIdx + 1)
        _state.update { it.copy(aiChatMessages = trimmed, aiChatLoading = true, aiError = null) }
        activeAiJob?.cancel()
        activeAiJob = scope.launch {
            when (val res = container.aiService.chat(trimmed)) {
                is AiResult.Success -> _state.update {
                    it.copy(
                        aiChatMessages = it.aiChatMessages + AiMessage("assistant", res.data),
                        aiChatLoading = false
                    )
                }
                is AiResult.Failure -> _state.update {
                    it.copy(aiChatLoading = false, aiError = res.error)
                }
            }
        }
    }

    fun clearAiChat() {
        _state.update { it.copy(aiChatMessages = emptyList()) }
    }

    fun toggleKeepChatHistory() {
        val next = !_state.value.settings.ai.keepChatHistory
        scope.launch {
            container.settingsRepository.updateSettings {
                it.copy(ai = it.ai.copy(keepChatHistory = next))
            }
        }
    }

    fun insertTextIntoApp(text: String) {
        playFeedback(isSpecial = false)
        getInputConnection()?.commitText(text, 1)
        updateAutoCapsAndSuggestions()
    }

    fun copyTextToClipboard(text: String) {
        val cm = container.appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("KBoard", text))
        Toast.makeText(container.appContext, "Copied to clipboard", Toast.LENGTH_SHORT).show()
    }

    // -----------------------------------------------------------------------
    // Clipboard Panel
    // -----------------------------------------------------------------------
    fun commitClipboardItem(item: ClipboardItemEntity) {
        insertTextIntoApp(item.text)
        _state.update { it.copy(activePanel = ImePanel.NONE, recentClipForStrip = null) }
    }

    fun togglePinClipboard(item: ClipboardItemEntity) {
        scope.launch { container.clipboardRepository.togglePin(item) }
    }

    fun deleteClipboardItem(id: Long) {
        scope.launch { container.clipboardRepository.delete(id) }
    }

    fun clearClipboardUnpinned() {
        scope.launch { container.clipboardRepository.clearUnpinned() }
    }

    // -----------------------------------------------------------------------
    // Emoji & GIF
    // -----------------------------------------------------------------------
    fun commitEmoji(emoji: String) {
        playFeedback(isSpecial = false)
        container.emojiRepository.recordRecent(emoji)
        if (_state.value.liveTranslateOpen) {
            updateLiveTranslateInput(_state.value.liveTranslateInput + emoji)
        } else if (_state.value.activePanel == ImePanel.AI_CHAT) {
            _state.update { it.copy(aiChatInput = it.aiChatInput + emoji) }
        } else {
            getInputConnection()?.commitText(emoji, 1)
        }
    }

    fun setEmojiSearchFocused(focused: Boolean) {
        _state.update { it.copy(emojiSearchFocused = focused) }
    }

    fun updateEmojiQuery(q: String) {
        _state.update { it.copy(emojiSearchQuery = q) }
    }

    fun setGifSearchFocused(focused: Boolean) {
        _state.update { it.copy(gifSearchFocused = focused) }
    }

    fun updateGifQuery(q: String) {
        _state.update { it.copy(gifSearchQuery = q) }
        gifSearchJob?.cancel()
        gifSearchJob = scope.launch {
            delay(450L)
            triggerGifSearch(q)
        }
    }

    fun loadTrendingGifs() {
        scope.launch {
            val key = container.settingsRepository.getGiphyKey()
            if (key.isBlank()) {
                _state.update { it.copy(hasGiphyKey = false, gifLoading = false) }
                return@launch
            }
            _state.update { it.copy(gifLoading = true, gifError = null) }
            val result = container.giphyClient.trending(key)
            result.onSuccess { list ->
                _state.update { it.copy(gifItems = list, gifLoading = false) }
            }.onFailure { err ->
                _state.update { it.copy(gifLoading = false, gifError = err.message ?: "Failed to load GIFs") }
            }
        }
    }

    fun triggerGifSearch(query: String) {
        if (query.isBlank()) {
            loadTrendingGifs()
            return
        }
        scope.launch {
            val key = container.settingsRepository.getGiphyKey()
            if (key.isBlank()) return@launch
            _state.update { it.copy(gifLoading = true, gifError = null) }
            val result = container.giphyClient.search(key, query)
            result.onSuccess { list ->
                _state.update { it.copy(gifItems = list, gifLoading = false) }
            }.onFailure { err ->
                _state.update { it.copy(gifLoading = false, gifError = err.message ?: "Search failed") }
            }
        }
    }

    fun onGifSelected(item: GifItem) {
        val ic = getInputConnection()
        val info = getEditorInfo()
        val supportsGif = InputFieldInspector.supportsGifContent(info)
        if (!supportsGif || ic == null || info == null) {
            val link = item.shareUrl.ifBlank { item.fullGifUrl }
            copyTextToClipboard(link)
            Toast.makeText(container.appContext, "App doesn't accept GIFs — link copied!", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            val fileRes = container.giphyClient.downloadGifToCache(item)
            fileRes.onSuccess { file ->
                withContext(Dispatchers.Main) {
                    try {
                        val uri = FileProvider.getUriForFile(
                            container.appContext,
                            "${container.appContext.packageName}.fileprovider",
                            file
                        )
                        val desc = android.content.ClipDescription(item.title, arrayOf("image/gif"))
                        val contentInfo = InputContentInfoCompat(uri, desc, null)
                        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
                            InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION
                        } else 0
                        val ok = InputConnectionCompat.commitContent(ic, info, contentInfo, flags, null)
                        if (!ok) {
                            copyTextToClipboard(item.shareUrl.ifBlank { item.fullGifUrl })
                            Toast.makeText(container.appContext, "Copied GIF link instead", Toast.LENGTH_SHORT).show()
                        } else {
                            _state.update { it.copy(activePanel = ImePanel.NONE) }
                        }
                    } catch (_: Exception) {
                        copyTextToClipboard(item.shareUrl.ifBlank { item.fullGifUrl })
                        Toast.makeText(container.appContext, "Copied GIF link", Toast.LENGTH_SHORT).show()
                    }
                }
            }.onFailure {
                withContext(Dispatchers.Main) {
                    copyTextToClipboard(item.shareUrl.ifBlank { item.fullGifUrl })
                    Toast.makeText(container.appContext, "Copied GIF link", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // -----------------------------------------------------------------------
    // Voice Typing
    // -----------------------------------------------------------------------
    fun startVoiceTyping() {
        _state.update {
            it.copy(
                activePanel = ImePanel.VOICE,
                liveTranslateOpen = false,
                voicePartialText = "",
                voiceStatusMessage = "Listening…"
            )
        }
        onRequestStartVoice(_state.value.settings.typing.voiceLanguage)
    }

    fun stopVoiceTyping() {
        onRequestStopVoice()
        _state.update { it.copy(activePanel = ImePanel.NONE, voicePartialText = "") }
    }

    fun setVoiceLanguage(lang: VoiceLanguage) {
        scope.launch {
            container.settingsRepository.updateSettings {
                it.copy(typing = it.typing.copy(voiceLanguage = lang))
            }
        }
        if (_state.value.activePanel == ImePanel.VOICE) {
            onRequestStopVoice()
            onRequestStartVoice(lang)
        }
    }

    fun toggleVoiceTranslate() {
        val next = !_state.value.settings.typing.voiceTranslateEnabled
        scope.launch {
            container.settingsRepository.updateSettings {
                it.copy(typing = it.typing.copy(voiceTranslateEnabled = next))
            }
        }
    }

    fun onVoiceRmsChanged(rmsdB: Float) {
        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
        _state.update { it.copy(voiceRmsLevel = normalized) }
    }

    fun onVoicePartialResult(partial: String) {
        _state.update { it.copy(voicePartialText = partial, voiceStatusMessage = "Listening…") }
        if (!_state.value.settings.typing.voiceTranslateEnabled) {
            getInputConnection()?.setComposingText(partial, 1)
        }
    }

    fun onVoiceFinalResult(finalText: String) {
        val clean = finalText.trim()
        if (clean.isEmpty()) {
            _state.update { it.copy(activePanel = ImePanel.NONE) }
            return
        }
        val translateVoice = _state.value.settings.typing.voiceTranslateEnabled && !_state.value.isPasswordField
        if (translateVoice) {
            _state.update { it.copy(voiceStatusMessage = "Translating speech…") }
            scope.launch {
                val s = _state.value
                when (val res = container.aiService.translate(clean, s.translateTarget, s.hindiScript)) {
                    is AiResult.Success -> withContext(Dispatchers.Main) {
                        getInputConnection()?.commitText(res.data.translatedText + " ", 1)
                        _state.update { it.copy(activePanel = ImePanel.NONE, voicePartialText = "") }
                    }
                    is AiResult.Failure -> withContext(Dispatchers.Main) {
                        getInputConnection()?.commitText(clean + " ", 1)
                        _state.update { it.copy(activePanel = ImePanel.NONE, voicePartialText = "", aiError = res.error) }
                    }
                }
            }
        } else {
            getInputConnection()?.commitText(clean + " ", 1)
            _state.update { it.copy(activePanel = ImePanel.NONE, voicePartialText = "") }
            updateAutoCapsAndSuggestions()
        }
    }

    fun onVoiceError(message: String) {
        _state.update { it.copy(voiceStatusMessage = message) }
    }
}
