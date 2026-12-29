package com.catflix.core.util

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

    /**
     * Normaliza o ID de navegação sem descartar prefixes de provedores não-TMDB
     * (anilist:, mal:, jikan:, kitsu:), que precisam ser resolvidos via TmdbBridge.
     */
    fun normalizeMediaId(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val trimmed = raw.trim()
        if (trimmed.startsWith("tmdb:", ignoreCase = true) || trimmed.startsWith("tmdb/", ignoreCase = true)) {
            val suffix = trimmed.substringAfter(':').substringAfter('/').substringBefore('?').substringBefore('/')
            return suffix.trim()
        }
        if (trimmed.all { it.isDigit() }) return trimmed
        val imdbPart = trimmed.split('/', ':', '?').firstOrNull {
            it.startsWith("tt", ignoreCase = true) && it.length >= 7 && it.substring(2).all { c -> c.isDigit() }
        }
        if (imdbPart != null) return imdbPart.trim()
        return trimmed
    }

    private suspend fun resolveTmdbId(mediaId: String, isTv: Boolean, imdbId: String? = null): String? = withContext(Dispatchers.IO) {
        val clean = normalizeMediaId(mediaId)
        if (clean.isNotEmpty() && clean.all { it.isDigit() }) return@withContext clean
        if (clean.startsWith("tt", ignoreCase = true)) {
            val resolved = runCatching { TmdbBridge.findTmdbIdByImdb(client, clean, isTv) }.getOrNull()
            if (!resolved.isNullOrBlank()) return@withContext resolved
        }
        if (!imdbId.isNullOrBlank() && imdbId.startsWith("tt", ignoreCase = true)) {
            val resolved = runCatching { TmdbBridge.findTmdbIdByImdb(client, imdbId, isTv) }.getOrNull()
            if (!resolved.isNullOrBlank()) return@withContext resolved
        }
        if (clean.contains(":", ignoreCase = true)) {
            val enriched = runCatching { TmdbBridge.fetchEnrichedDetails(client, clean, isTv, "tmdb") }.getOrNull()
            val resolved = enriched?.tmdbId?.takeIf { it.isNotBlank() }
            if (resolved != null) return@withContext resolved
        }
        // Tentativa final por título, quando o ID não é nem numérico nem IMDb
        runCatching { TmdbBridge.searchTmdbId(client, mediaId, null, isTv) }.getOrNull()
    }

    suspend fun fetchAllImages(mediaId: String, isTv: Boolean, imdbId: String? = null): TmdbAllImages? = withContext(Dispatchers.IO) {
        val tmdbId = resolveTmdbId(mediaId, isTv, imdbId) ?: return@withContext null
        val type = if (isTv) "tv" else "movie"
        val key = BuildConfig.TMDB_API_KEY
        val lang = "include_image_language=pt,en,null"
        // O app usa o proxy sem chave do TmdbBridge (BuildConfig.TMDB_API_KEY é vazio nos builds públicos).
        val candidates = buildList {
            val vaultUrl = "${TmdbBridge.BASE_URL}/$type/$tmdbId/images?$lang" +
                if (key.isNotBlank()) "&api_key=${URLEncoder.encode(key, Charsets.UTF_8.name())}" else ""
            add(vaultUrl)
            if (key.isNotBlank()) {
                add("https://api.themoviedb.org/3/$type/$tmdbId/images?$lang&api_key=${URLEncoder.encode(key, Charsets.UTF_8.name())}")
            }
        }
        for (url in candidates) {
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", TmdbBridge.DEFAULT_USER_AGENT)
                    .build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful || body.isBlank()) {
                        Log.w(TAG, "TMDB images failed ${resp.code} for $tmdbId ($url)")
                        return@use
                    }
                    val parsed = json.decodeFromString(TmdbImagesResponse.serializer(), body)
                    val posters = parsed.posters
                        .filter { !it.filePath.isNullOrBlank() }
                        .sortedWith(compareByDescending<TmdbImageItem> { it.language == "pt" }
                            .thenByDescending { it.language == "en" }
                            .thenByDescending { it.voteAverage }
                            .thenByDescending { it.voteCount })
                    val backdrops = parsed.backdrops
                        .filter { !it.filePath.isNullOrBlank() }
                        .sortedWith(compareByDescending<TmdbImageItem> { it.language == null || it.language == "pt" || it.language == "en" }
                            .thenByDescending { it.voteAverage }
                            .thenByDescending { it.width })
                    if (posters.isNotEmpty() || backdrops.isNotEmpty()) {
                        return@withContext TmdbAllImages(posters = posters, backdrops = backdrops)
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "TMDB images error for $tmdbId", t)
            }
        }
        null
    }
}
