package com.kboard.shahid.app.ai

import com.kboard.shahid.app.data.preferences.AiProviderType
import com.kboard.shahid.app.data.preferences.AiSettings
import com.kboard.shahid.app.data.preferences.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

data class AiRequestConfig(
    val providerType: AiProviderType,
    val baseUrl: String,
    val apiKey: String,
    val modelId: String,
    val temperature: Float,
    val maxTokens: Int,
    val extraHeaders: Map<String, String> = emptyMap()
)

interface AiClient {
    suspend fun complete(
        config: AiRequestConfig,
        systemPrompt: String,
        messages: List<AiMessage>
    ): AiResult<String>

    suspend fun fetchModels(config: AiRequestConfig): AiResult<List<AiModelInfo>>
}

abstract class BaseOkHttpAiClient(protected val httpClient: OkHttpClient) : AiClient {
    protected val json = Json { ignoreUnknownKeys = true }
    protected val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    protected suspend fun executeWithRetry(request: Request): Pair<Int, String> = withContext(Dispatchers.IO) {
        var lastEx: IOException? = null
        repeat(2) { attempt ->
            try {
                httpClient.newCall(request).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    return@withContext resp.code to body
                }
            } catch (e: IOException) {
                lastEx = e
                if (attempt == 0) delay(400)
            }
        }
        throw lastEx ?: IOException("Network request failed")
    }

    protected fun extractApiErrorMessage(body: String): String {
        return runCatching {
            val obj = json.parseToJsonElement(body).jsonObject
            obj["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                ?: obj["message"]?.jsonPrimitive?.contentOrNull
        }.getOrNull()?.take(160) ?: body.take(140).replace("\n", " ")
    }

    protected fun mapHttpError(code: Int, body: String): AiError {
        val detail = extractApiErrorMessage(body)
        return when (code) {
            400 -> AiError(AiErrorType.UNKNOWN, "Bad request (400): $detail")
            401, 403 -> AiError(AiErrorType.INVALID_KEY, "Invalid API key ($code). Check your key in AI settings.")
            404 -> AiError(AiErrorType.MODEL_NOT_FOUND, "Model not found (404). Try gemini-2.5-flash or fetch models.")
            429 -> AiError(AiErrorType.RATE_LIMITED, "Rate limit reached (429). Wait a moment or switch model/provider.")
            in 500..599 -> AiError(AiErrorType.SERVER_ERROR, "Provider server error ($code). Try again shortly.")
            else -> AiError(AiErrorType.UNKNOWN, "Error ($code): $detail")
        }
    }
}

class GeminiClient(httpClient: OkHttpClient) : BaseOkHttpAiClient(httpClient) {

    override suspend fun complete(
        config: AiRequestConfig,
        systemPrompt: String,
        messages: List<AiMessage>
    ): AiResult<String> = withContext(Dispatchers.IO) {
        if (config.apiKey.isBlank()) {
            return@withContext AiResult.Failure(
                AiError(AiErrorType.MISSING_KEY, "No Gemini API key set. Tap Fix to add one.")
            )
        }
        val model = config.modelId.trim().removePrefix("models/").ifBlank { AiProviderType.GEMINI.defaultModel }
        val url = "${config.baseUrl.trimEnd('/')}/models/$model:generateContent"

        val payload = buildJsonObject {
            if (systemPrompt.isNotBlank()) {
                put("systemInstruction", buildJsonObject {
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", systemPrompt) })
                    })
                })
            }
            put("contents", buildJsonArray {
                messages.forEach { msg ->
                    add(buildJsonObject {
                        put("role", if (msg.role == "assistant") "model" else "user")
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", msg.content) })
                        })
                    })
                }
            })
            put("generationConfig", buildJsonObject {
                put("temperature", config.temperature.toDouble())
                put("maxOutputTokens", config.maxTokens.coerceAtLeast(256))
                // Disable thinking tokens on Gemini 2.5 Flash/Lite for instant keyboard responses
                if (model.startsWith("gemini-2.5-flash")) {
                    put("thinkingConfig", buildJsonObject {
                        put("thinkingBudget", 0)
                    })
                }
            })
        }

        val req = Request.Builder()
            .url(url)
            .header("x-goog-api-key", config.apiKey.trim())
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        val start = System.currentTimeMillis()
        try {
            val (code, body) = executeWithRetry(req)
            val latency = System.currentTimeMillis() - start
            if (code !in 200..299) {
                return@withContext AiResult.Failure(mapHttpError(code, body))
            }
            val root = json.parseToJsonElement(body).jsonObject
            val candidates = root["candidates"]?.jsonArray
            val firstCandidate = candidates?.firstOrNull()?.jsonObject
            val parts = firstCandidate?.get("content")?.jsonObject?.get("parts")?.jsonArray.orEmpty()
            val text = parts
                .filter { it.jsonObject["thought"]?.jsonPrimitive?.booleanOrNull != true }
                .mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                .joinToString("")
                .trim()
            if (text.isEmpty()) {
                val blockReason = root["promptFeedback"]?.jsonObject?.get("blockReason")?.jsonPrimitive?.contentOrNull
                val finishReason = firstCandidate?.get("finishReason")?.jsonPrimitive?.contentOrNull
                val reason = blockReason ?: finishReason ?: "Empty response"
                AiResult.Failure(AiError(AiErrorType.UNKNOWN, "Gemini returned no text ($reason)."))
            } else {
                AiResult.Success(text, latency)
            }
        } catch (e: IOException) {
            AiResult.Failure(AiError(AiErrorType.NETWORK_ERROR, "Network error: ${e.message ?: "check internet"}", false))
        } catch (e: Exception) {
            AiResult.Failure(AiError(AiErrorType.UNKNOWN, "Parse error: ${e.message ?: "unexpected response"}"))
        }
    }

    override suspend fun fetchModels(config: AiRequestConfig): AiResult<List<AiModelInfo>> = withContext(Dispatchers.IO) {
        if (config.apiKey.isBlank()) {
            return@withContext AiResult.Failure(AiError(AiErrorType.MISSING_KEY, "Enter & save your Gemini API key first."))
        }
        val url = "${config.baseUrl.trimEnd('/')}/models?pageSize=100"
        val req = Request.Builder()
            .url(url)
            .header("x-goog-api-key", config.apiKey.trim())
            .get()
            .build()
        try {
            val (code, body) = executeWithRetry(req)
            if (code !in 200..299) return@withContext AiResult.Failure(mapHttpError(code, body))
            val root = json.parseToJsonElement(body).jsonObject
            val models = root["models"]?.jsonArray.orEmpty().mapNotNull { elem ->
                val obj = elem.jsonObject
                val methods = obj["supportedGenerationMethods"]?.jsonArray
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                    .orEmpty()
                if (!methods.contains("generateContent")) return@mapNotNull null
                val rawName = obj["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val id = rawName.removePrefix("models/")
                val display = obj["displayName"]?.jsonPrimitive?.contentOrNull ?: id
                AiModelInfo(id = id, displayName = "$display ($id)")
            }.sortedByDescending { it.id.contains("2.5-flash") }
            AiResult.Success(models)
        } catch (e: IOException) {
            AiResult.Failure(AiError(AiErrorType.NETWORK_ERROR, "Network error: ${e.message ?: "offline"}", false))
        } catch (e: Exception) {
            AiResult.Failure(AiError(AiErrorType.UNKNOWN, "Failed to parse models: ${e.message}"))
        }
    }
}

class OpenAiCompatibleClient(httpClient: OkHttpClient) : BaseOkHttpAiClient(httpClient) {

    override suspend fun complete(
        config: AiRequestConfig,
        systemPrompt: String,
        messages: List<AiMessage>
    ): AiResult<String> = withContext(Dispatchers.IO) {
        if (config.apiKey.isBlank()) {
            return@withContext AiResult.Failure(
                AiError(AiErrorType.MISSING_KEY, "No API key set for ${config.providerType.displayName}. Tap Fix to add one.")
            )
        }
        if (config.baseUrl.isBlank()) {
            return@withContext AiResult.Failure(
                AiError(AiErrorType.UNKNOWN, "Base URL is empty. Configure your provider URL in AI settings.")
            )
        }
        if (config.modelId.isBlank()) {
            return@withContext AiResult.Failure(
                AiError(AiErrorType.MODEL_NOT_FOUND, "No model selected. Pick a preset or enter a Model ID.")
            )
        }

        val url = "${config.baseUrl.trimEnd('/')}/chat/completions"
        val payload = buildJsonObject {
            put("model", config.modelId.trim())
            put("temperature", config.temperature.toDouble())
            put("max_tokens", config.maxTokens.coerceAtLeast(128))
            put("messages", buildJsonArray {
                if (systemPrompt.isNotBlank()) {
                    add(buildJsonObject {
                        put("role", "system")
                        put("content", systemPrompt)
                    })
                }
                messages.forEach { msg ->
                    add(buildJsonObject {
                        put("role", msg.role)
                        put("content", msg.content)
                    })
                }
            })
        }

        val builder = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${config.apiKey.trim()}")
            .post(payload.toString().toRequestBody(jsonMediaType))

        if (config.providerType == AiProviderType.OPENROUTER) {
            builder.header("HTTP-Referer", "https://kboard.shahid.app")
            builder.header("X-Title", "KBoard")
        }
        config.extraHeaders.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank()) builder.header(k.trim(), v.trim())
        }

        val start = System.currentTimeMillis()
        try {
            val (code, body) = executeWithRetry(builder.build())
            val latency = System.currentTimeMillis() - start
            if (code !in 200..299) return@withContext AiResult.Failure(mapHttpError(code, body))
            val root = json.parseToJsonElement(body).jsonObject
            val content = root["choices"]?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("message")
                ?.jsonObject?.get("content")
                ?.jsonPrimitive?.contentOrNull?.trim()
            if (content.isNullOrEmpty()) {
                AiResult.Failure(AiError(AiErrorType.UNKNOWN, "Empty response from provider."))
            } else {
                AiResult.Success(content, latency)
            }
        } catch (e: IOException) {
            AiResult.Failure(AiError(AiErrorType.NETWORK_ERROR, "Network error: ${e.message ?: "check internet"}", false))
        } catch (e: Exception) {
            AiResult.Failure(AiError(AiErrorType.UNKNOWN, "Parse error: ${e.message ?: "unexpected response"}"))
        }
    }

    override suspend fun fetchModels(config: AiRequestConfig): AiResult<List<AiModelInfo>> = withContext(Dispatchers.IO) {
        if (config.apiKey.isBlank()) {
            return@withContext AiResult.Failure(AiError(AiErrorType.MISSING_KEY, "Enter & save your API key first."))
        }
        if (config.baseUrl.isBlank()) {
            return@withContext AiResult.Failure(AiError(AiErrorType.UNKNOWN, "Enter a Base URL first."))
        }
        val url = "${config.baseUrl.trimEnd('/')}/models"
        val builder = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${config.apiKey.trim()}")
            .get()
        if (config.providerType == AiProviderType.OPENROUTER) {
            builder.header("HTTP-Referer", "https://kboard.shahid.app")
            builder.header("X-Title", "KBoard")
        }
        config.extraHeaders.forEach { (k, v) ->
            if (k.isNotBlank() && v.isNotBlank()) builder.header(k.trim(), v.trim())
        }
        try {
            val (code, body) = executeWithRetry(builder.build())
            if (code !in 200..299) return@withContext AiResult.Failure(mapHttpError(code, body))
            val root = json.parseToJsonElement(body).jsonObject
            val dataArr = root["data"] as? JsonArray ?: JsonArray(emptyList())
            val models = dataArr.mapNotNull { elem ->
                val obj = elem as? JsonObject ?: return@mapNotNull null
                val id = (obj["id"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
                val name = (obj["name"] as? JsonPrimitive)?.contentOrNull
                AiModelInfo(id = id, displayName = if (!name.isNullOrBlank() && name != id) "$name ($id)" else id)
            }.sortedBy { it.id }
            AiResult.Success(models)
        } catch (e: IOException) {
            AiResult.Failure(AiError(AiErrorType.NETWORK_ERROR, "Network error: ${e.message ?: "offline"}", false))
        } catch (e: Exception) {
            AiResult.Failure(AiError(AiErrorType.UNKNOWN, "Could not parse models list: ${e.message}"))
        }
    }
}

class AiProviderRouter(
    private val settingsRepository: SettingsRepository
) {
    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val geminiClient = GeminiClient(httpClient)
    private val openAiClient = OpenAiCompatibleClient(httpClient)

    private fun clientFor(type: AiProviderType): AiClient =
        if (type == AiProviderType.GEMINI) geminiClient else openAiClient

    suspend fun resolveConfig(
        overrideProvider: AiProviderType? = null,
        overrideCustomId: String? = null
    ): AiRequestConfig {
        val settings: AiSettings = settingsRepository.getSettings().ai
        val provider = overrideProvider ?: settings.activeProvider
        val customId = overrideCustomId ?: settings.activeCustomProviderId
        val keyId = if (provider == AiProviderType.CUSTOM && !customId.isNullOrBlank()) {
            "custom_$customId"
        } else {
            provider.name
        }
        val apiKey = settingsRepository.getApiKey(keyId)
        val customCfg = if (provider == AiProviderType.CUSTOM) {
            settings.customProviders.firstOrNull { it.id == customId }
        } else null

        val baseUrl = customCfg?.baseUrl ?: provider.defaultBaseUrl
        val modelId = settings.resolvedModelFor(keyId, customCfg?.modelId ?: provider.defaultModel)

        return AiRequestConfig(
            providerType = provider,
            baseUrl = baseUrl,
            apiKey = apiKey,
            modelId = modelId,
            temperature = settings.temperature,
            maxTokens = settings.maxTokens,
            extraHeaders = customCfg?.extraHeaders ?: emptyMap()
        )
    }

    suspend fun complete(
        systemPrompt: String,
        messages: List<AiMessage>,
        overrideConfig: AiRequestConfig? = null
    ): AiResult<String> {
        val cfg = overrideConfig ?: resolveConfig()
        return clientFor(cfg.providerType).complete(cfg, systemPrompt, messages)
    }

    suspend fun fetchModels(config: AiRequestConfig): AiResult<List<AiModelInfo>> =
        clientFor(config.providerType).fetchModels(config)

    suspend fun testConnection(config: AiRequestConfig): AiResult<String> =
        clientFor(config.providerType).complete(
            config = config.copy(maxTokens = 256, temperature = 0.0f),
            systemPrompt = "Reply with only the word OK.",
            messages = listOf(AiMessage("user", "Ping"))
        )
}
