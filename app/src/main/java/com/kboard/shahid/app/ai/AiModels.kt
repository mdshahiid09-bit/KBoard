package com.kboard.shahid.app.ai

enum class AiErrorType {
    MISSING_KEY,
    INVALID_KEY,
    MODEL_NOT_FOUND,
    RATE_LIMITED,
    NETWORK_ERROR,
    SERVER_ERROR,
    UNKNOWN
}

data class AiError(
    val type: AiErrorType,
    val message: String,
    val canOpenSettings: Boolean = true
)

sealed class AiResult<out T> {
    data class Success<T>(val data: T, val latencyMs: Long = 0L) : AiResult<T>()
    data class Failure(val error: AiError) : AiResult<Nothing>()
}

data class AiMessage(
    val role: String, // "user" or "assistant"
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class AiModelInfo(
    val id: String,
    val displayName: String = id
)

enum class ToneStyle(val label: String, val instruction: String) {
    FORMAL("Formal", "formal and polished"),
    CASUAL("Casual", "casual and relaxed"),
    FRIENDLY("Friendly", "warm and friendly"),
    PROFESSIONAL("Professional", "clear, concise, and professional"),
    FUNNY("Funny", "lighthearted, witty, and funny"),
    POLITE("Polite", "courteous, respectful, and polite"),
    SHORT("Short", "brief and concise while keeping the core meaning"),
    ROMANTIC("Romantic", "affectionate, sweet, and romantic")
}

data class TranslateResult(
    val detectedLanguage: String,
    val translatedText: String
)

data class SmartReplyResult(
    val replies: List<String>
)
