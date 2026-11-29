package com.kboard.shahid.app.data.preferences

import kotlinx.serialization.Serializable

@Serializable
enum class KeyboardHeight(val label: String, val keyHeightDp: Int) {
    SMALL("Small", 42),
    MEDIUM("Medium", 50),
    LARGE("Large", 58)
}

@Serializable
enum class OneHandedMode(val label: String) {
    OFF("Off"),
    LEFT("Left"),
    RIGHT("Right")
}

@Serializable
enum class VoiceLanguage(val label: String, val localeTag: String) {
    ENGLISH_IN("English (India)", "en-IN"),
    HINDI_IN("Hindi (India)", "hi-IN"),
    DEVICE_DEFAULT("Device Default", "")
}

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

@Serializable
enum class ThemePreset(val displayName: String) {
    MATERIAL_YOU("Material You"),
    MIDNIGHT("Midnight"),
    AMOLED_BLACK("AMOLED Black"),
    OCEAN("Ocean"),
    SUNSET("Sunset"),
    FOREST("Forest"),
    NEON("Neon"),
    PAPER("Paper"),
    GLASS("Glass")
}

@Serializable
enum class KeyShape(val label: String, val cornerDp: Int) {
    ROUNDED("Rounded", 10),
    SQUARE("Square", 3),
    BORDERLESS("Borderless", 10)
}

@Serializable
enum class SoundPack(val label: String) {
    DEFAULT("Default"),
    TYPEWRITER("Typewriter"),
    SOFT("Soft")
}

@Serializable
enum class AiProviderType(val displayName: String, val defaultBaseUrl: String, val defaultModel: String) {
    GEMINI("Gemini", "https://generativelanguage.googleapis.com/v1beta", "gemini-2.0-flash"),
    GROQ("Groq", "https://api.groq.com/openai/v1", "llama-3.3-70b-versatile"),
    OPENROUTER("OpenRouter", "https://openrouter.ai/api/v1", "google/gemini-2.0-flash-001"),
    CUSTOM("Custom", "", "")
}

@Serializable
data class CustomProviderConfig(
    val id: String,
    val name: String,
    val baseUrl: String,
    val modelId: String = "",
    val extraHeaders: Map<String, String> = emptyMap()
)

@Serializable
enum class TranslateLanguage(val displayName: String, val code: String) {
    ENGLISH("English", "en"),
    HINDI("Hindi", "hi"),
    URDU("Urdu", "ur"),
    BENGALI("Bengali", "bn"),
    MARATHI("Marathi", "mr"),
    TAMIL("Tamil", "ta"),
    ARABIC("Arabic", "ar"),
    SPANISH("Spanish", "es"),
    FRENCH("French", "fr"),
    CHINESE("Chinese (Simplified)", "zh-CN")
}

@Serializable
enum class HindiScript(val label: String) {
    DEVANAGARI("Devanagari (हिन्दी)"),
    ROMAN("Roman (Hinglish)")
}

@Serializable
data class TypingSettings(
    val autocorrect: Boolean = true,
    val autoCaps: Boolean = true,
    val doubleSpacePeriod: Boolean = true,
    val showNumberRow: Boolean = false,
    val showKeyPreview: Boolean = true,
    val keyboardHeight: KeyboardHeight = KeyboardHeight.MEDIUM,
    val oneHandedMode: OneHandedMode = OneHandedMode.OFF,
    val longPressDelayMs: Int = 350,
    val voiceLanguage: VoiceLanguage = VoiceLanguage.ENGLISH_IN,
    val voiceTranslateEnabled: Boolean = false
)

@Serializable
data class ThemeSettings(
    val preset: ThemePreset = ThemePreset.MIDNIGHT,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = true,
    val customPhotoUri: String? = null,
    val photoBlur: Float = 6f,
    val photoDim: Float = 0.45f,
    val keyTransparency: Float = 0.88f,
    val rgbBorderEnabled: Boolean = false,
    val keyGlowEnabled: Boolean = true,
    val keyRippleEnabled: Boolean = true,
    val keyBounceEnabled: Boolean = true,
    val keyShape: KeyShape = KeyShape.ROUNDED,
    val showKeyBorder: Boolean = false,
    val soundEnabled: Boolean = true,
    val soundVolume: Float = 0.6f,
    val soundPack: SoundPack = SoundPack.DEFAULT,
    val hapticEnabled: Boolean = true,
    val hapticStrength: Float = 0.55f
)

@Serializable
data class AiSettings(
    val activeProvider: AiProviderType = AiProviderType.GEMINI,
    val activeCustomProviderId: String? = null,
    val selectedModels: Map<String, String> = mapOf(
        AiProviderType.GEMINI.name to AiProviderType.GEMINI.defaultModel,
        AiProviderType.GROQ.name to AiProviderType.GROQ.defaultModel,
        AiProviderType.OPENROUTER.name to AiProviderType.OPENROUTER.defaultModel
    ),
    val manualModels: Map<String, String> = emptyMap(),
    val customProviders: List<CustomProviderConfig> = emptyList(),
    val temperature: Float = 0.4f,
    val maxTokens: Int = 512,
    val translateTarget: TranslateLanguage = TranslateLanguage.ENGLISH,
    val hindiScript: HindiScript = HindiScript.DEVANAGARI,
    val keepChatHistory: Boolean = false
) {
    fun activeProviderKeyId(): String =
        if (activeProvider == AiProviderType.CUSTOM && !activeCustomProviderId.isNullOrBlank()) {
            "custom_$activeCustomProviderId"
        } else {
            activeProvider.name
        }

    fun resolvedModelFor(keyId: String, fallback: String): String {
        val manual = manualModels[keyId]?.trim()
        if (!manual.isNullOrEmpty()) return manual
        return selectedModels[keyId]?.takeIf { it.isNotBlank() } ?: fallback
    }
}

@Serializable
data class PrivacySettings(
    val incognitoMode: Boolean = false,
    val clipboardExpiryHours: Int = 24
)

@Serializable
data class AppSettings(
    val onboardingCompleted: Boolean = false,
    val typing: TypingSettings = TypingSettings(),
    val theme: ThemeSettings = ThemeSettings(),
    val ai: AiSettings = AiSettings(),
    val privacy: PrivacySettings = PrivacySettings()
)
