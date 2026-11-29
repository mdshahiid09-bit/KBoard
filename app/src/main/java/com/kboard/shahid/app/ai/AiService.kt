package com.kboard.shahid.app.ai

import com.kboard.shahid.app.data.preferences.HindiScript
import com.kboard.shahid.app.data.preferences.TranslateLanguage

class AiService(private val router: AiProviderRouter) {

    suspend fun translate(
        text: String,
        targetLanguage: TranslateLanguage,
        hindiScript: HindiScript
    ): AiResult<TranslateResult> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return AiResult.Failure(AiError(AiErrorType.UNKNOWN, "Nothing to translate.", false))
        }
        val targetSpec = if (targetLanguage == TranslateLanguage.HINDI) {
            if (hindiScript == HindiScript.ROMAN) {
                "Hindi written in Roman/Latin script (Hinglish)"
            } else {
                "Hindi written in Devanagari script"
            }
        } else {
            targetLanguage.displayName
        }

        val systemPrompt = """
You are a precise real-time keyboard translator.
You deeply understand Hinglish (Hindi written in Latin script like "kal milte hai yaar", "kya haal hai"), informal chat slang, abbreviations, and typos.
Detect the source language and translate the user's text into $targetSpec.
Output format (strictly 2 lines, no markdown, no quotes, no extra commentary):
LANG: <short detected source language name, e.g. Hinglish, Hindi, English>
TEXT: <only the natural translated text>
        """.trimIndent()

        return when (val res = router.complete(systemPrompt, listOf(AiMessage("user", trimmed)))) {
            is AiResult.Failure -> res
            is AiResult.Success -> {
                val lines = res.data.lines().map { it.trim() }.filter { it.isNotEmpty() }
                val detected = lines.firstOrNull { it.startsWith("LANG:", ignoreCase = true) }
                    ?.substringAfter(":")?.trim().orEmpty().ifEmpty { "Auto" }
                val translated = lines.firstOrNull { it.startsWith("TEXT:", ignoreCase = true) }
                    ?.substringAfter(":")?.trim()
                    ?: res.data.removeSurrounding("\"").trim()
                AiResult.Success(TranslateResult(detected, translated), res.latencyMs)
            }
        }
    }

    suspend fun fixGrammar(text: String): AiResult<String> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return AiResult.Failure(AiError(AiErrorType.UNKNOWN, "Type or select text first.", false))
        }
        val systemPrompt = """
Fix grammar, spelling, and punctuation errors in the user's text.
Keep the exact original language (including Hinglish if written in Hinglish), tone, and meaning.
Return ONLY the corrected text with no quotes, no explanations, and no markdown.
        """.trimIndent()
        return when (val res = router.complete(systemPrompt, listOf(AiMessage("user", trimmed)))) {
            is AiResult.Failure -> res
            is AiResult.Success -> AiResult.Success(res.data.removeSurrounding("\"").trim(), res.latencyMs)
        }
    }

    suspend fun rewriteTone(text: String, tone: ToneStyle): AiResult<String> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return AiResult.Failure(AiError(AiErrorType.UNKNOWN, "Type or select text first.", false))
        }
        val systemPrompt = """
Rewrite the user's message so it sounds ${tone.instruction}.
Keep the same language (including Hinglish if written in Hinglish) and preserve the core meaning.
Return ONLY the rewritten message with no quotes, no labels, and no explanations.
        """.trimIndent()
        return when (val res = router.complete(systemPrompt, listOf(AiMessage("user", trimmed)))) {
            is AiResult.Failure -> res
            is AiResult.Success -> AiResult.Success(res.data.removeSurrounding("\"").trim(), res.latencyMs)
        }
    }

    suspend fun smartReply(
        receivedMessage: String,
        targetLanguage: TranslateLanguage
    ): AiResult<SmartReplyResult> {
        val trimmed = receivedMessage.trim()
        if (trimmed.isEmpty()) {
            return AiResult.Failure(AiError(AiErrorType.UNKNOWN, "Copy or type a message first.", false))
        }
        val systemPrompt = """
Generate 3 short, natural chat replies to the received message below.
Write replies in ${targetLanguage.displayName}. If the received message is in Hinglish, make the 3rd reply a natural Hinglish reply.
Return strictly 3 lines, each starting with "1.", "2.", "3." and nothing else. Keep each reply under 14 words.
        """.trimIndent()
        return when (val res = router.complete(systemPrompt, listOf(AiMessage("user", trimmed)))) {
            is AiResult.Failure -> res
            is AiResult.Success -> {
                val parsed = res.data.lines()
                    .map { it.trim().replace(Regex("^\\d+[.)\\-:]\\s*"), "").removeSurrounding("\"") }
                    .filter { it.isNotBlank() }
                    .take(3)
                if (parsed.isEmpty()) {
                    AiResult.Failure(AiError(AiErrorType.UNKNOWN, "No replies generated.", false))
                } else {
                    AiResult.Success(SmartReplyResult(parsed), res.latencyMs)
                }
            }
        }
    }

    suspend fun chat(history: List<AiMessage>): AiResult<String> {
        val systemPrompt = """
You are KBoard AI, a helpful, concise assistant built into an Android keyboard.
Respond in the same language the user writes in (including Hinglish) unless asked otherwise.
Keep answers clear, well-structured, and ready to insert into messages or notes.
        """.trimIndent()
        return router.complete(systemPrompt, history)
    }
}
