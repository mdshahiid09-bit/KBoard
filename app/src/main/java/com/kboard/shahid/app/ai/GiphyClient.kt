package com.kboard.shahid.app.ai

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

data class GifItem(
    val id: String,
    val title: String,
    val previewUrl: String,
    val fullGifUrl: String,
    val shareUrl: String
)

class GiphyClient(
    private val context: Context,
    private val httpClient: OkHttpClient
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun trending(apiKey: String, limit: Int = 24): Result<List<GifItem>> =
        fetch("https://api.giphy.com/v1/gifs/trending", apiKey, null, limit)

    suspend fun search(apiKey: String, query: String, limit: Int = 24): Result<List<GifItem>> =
        fetch("https://api.giphy.com/v1/gifs/search", apiKey, query, limit)

    private suspend fun fetch(
        endpoint: String,
        apiKey: String,
        query: String?,
        limit: Int
    ): Result<List<GifItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val urlBuilder = endpoint.toHttpUrl().newBuilder()
                .addQueryParameter("api_key", apiKey)
                .addQueryParameter("limit", limit.toString())
                .addQueryParameter("rating", "pg-13")
            if (!query.isNullOrBlank()) {
                urlBuilder.addQueryParameter("q", query.trim())
            }
            val req = Request.Builder().url(urlBuilder.build()).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error(if (resp.code == 401 || resp.code == 403) "Invalid Giphy API key (${resp.code})" else "Giphy error (${resp.code})")
                }
                val body = resp.body?.string().orEmpty()
                val data = json.parseToJsonElement(body).jsonObject["data"]?.jsonArray.orEmpty()
                data.mapNotNull { elem ->
                    val obj = elem.jsonObject
                    val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    val title = obj["title"]?.jsonPrimitive?.contentOrNull ?: "GIF"
                    val shareUrl = obj["url"]?.jsonPrimitive?.contentOrNull ?: ""
                    val images = obj["images"]?.jsonObject ?: return@mapNotNull null
                    val preview = images["fixed_width_small"]?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
                        ?: images["fixed_width"]?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
                        ?: return@mapNotNull null
                    val full = images["downsized_medium"]?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
                        ?: images["fixed_width"]?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
                        ?: preview
                    GifItem(id = id, title = title, previewUrl = preview, fullGifUrl = full, shareUrl = shareUrl)
                }
            }
        }
    }

    suspend fun downloadGifToCache(item: GifItem): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "gifs").apply { mkdirs() }
            // Keep cache tidy
            dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(15)?.forEach { it.delete() }
            val outFile = File(dir, "kboard_${item.id}.gif")
            if (outFile.exists() && outFile.length() > 0) return@runCatching outFile
            val req = Request.Builder().url(item.fullGifUrl).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Failed to download GIF (${resp.code})")
                val bytes = resp.body?.bytes() ?: error("Empty GIF payload")
                outFile.writeBytes(bytes)
            }
            outFile
        }
    }
}
