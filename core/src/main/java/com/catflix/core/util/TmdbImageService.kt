package com.catflix.core.util

import android.content.Context
import android.util.Log
import com.catflix.core.BuildConfig
import com.catflix.core.network.DohDns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder

@Serializable
data class TmdbImageItem(
    @SerialName("file_path") val filePath: String? = null,
    @SerialName("iso_639_1") val language: String? = null,
    @SerialName("vote_average") val voteAverage: Double = 0.0,
    @SerialName("vote_count") val voteCount: Int = 0,
    val width: Int = 0,
    val height: Int = 0
) {
    fun url(size: String): String? = filePath?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/$size$it" }
}

@Serializable
private data class TmdbImagesResponse(
    val posters: List<TmdbImageItem> = emptyList(),
    val backdrops: List<TmdbImageItem> = emptyList()
)

data class TmdbAllImages(
    val posters: List<TmdbImageItem> = emptyList(),
    val backdrops: List<TmdbImageItem> = emptyList()
)

object TmdbImageService {
    private const val TAG = "TmdbImageService"
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val client: OkHttpClient by lazy { DohDns.createOkHttpClient() }

    fun normalizeMediaId(raw: String?): String {
        return raw?.trim().orEmpty()
            .removePrefix("tmdb:")
            .removePrefix("tmdb/")
            .substringBefore(':')
            .substringBefore('/')
            .trim()
    }

    private suspend fun resolveTmdbId(mediaId: String, isTv: Boolean): String? = withContext(Dispatchers.IO) {
        val clean = normalizeMediaId(mediaId)
        if (clean.isBlank()) return@withContext null
        if (clean.all { it.isDigit() }) return@withContext clean
        if (clean.startsWith("tt", ignoreCase = true)) {
            return@withContext runCatching { TmdbBridge.findTmdbIdByImdb(client, clean, isTv) }.getOrNull()
        }
        if (clean.startsWith("anilist:", true) || clean.startsWith("mal:", true) || clean.startsWith("jikan:", true)) {
            val enriched = runCatching { TmdbBridge.fetchEnrichedDetails(client, clean, isTv, "tmdb") }.getOrNull()
            return@withContext enriched?.tmdbId?.takeIf { it.isNotBlank() }
        }
        null
    }

    suspend fun fetchAllImages(mediaId: String, isTv: Boolean): TmdbAllImages? = withContext(Dispatchers.IO) {
        val tmdbId = resolveTmdbId(mediaId, isTv) ?: return@withContext null
        val type = if (isTv) "tv" else "movie"
        val key = BuildConfig.TMDB_API_KEY
        if (key.isBlank()) return@withContext null
        val url = "https://api.themoviedb.org/3/$type/$tmdbId/images?api_key=${URLEncoder.encode(key, Charsets.UTF_8.name())}&include_image_language=pt,en,null"
        try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Euthopiar/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful || body.isBlank()) {
                    Log.w(TAG, "TMDB images failed ${resp.code} for $tmdbId")
                    return@withContext null
                }
                val parsed = json.decodeFromString(TmdbImagesResponse.serializer(), body)
                val posters = parsed.posters
                    .filter { !it.filePath.isNullOrBlank() }
                    .sortedWith(compareByDescending<TmdbImageItem> { it.language == "pt" }.thenByDescending { it.language == "en" }.thenByDescending { it.voteAverage }.thenByDescending { it.voteCount })
                val backdrops = parsed.backdrops
                    .filter { !it.filePath.isNullOrBlank() }
                    .sortedWith(compareByDescending<TmdbImageItem> { it.language == null || it.language == "pt" || it.language == "en" }.thenByDescending { it.voteAverage }.thenByDescending { it.width })
                TmdbAllImages(posters = posters, backdrops = backdrops)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "TMDB images error for $tmdbId", t)
            null
        }
    }
}
