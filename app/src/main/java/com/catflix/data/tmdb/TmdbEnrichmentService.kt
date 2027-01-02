package com.catflix.data.tmdb

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class TmdbEnrichmentService(private val context: Context) {
    suspend fun enrichMetadata(query: String, year: Int? = null): Map<String, Any?> = withContext(Dispatchers.IO) {
        val result = mutableMapOf<String, Any?>()
        try {
            val encoded = java.net.URLEncoder.encode(query, "UTF-8")
            val urlStr = "https://api.themoviedb.org/3/search/multi?api_key=1d198ad97c9b8ec0b57e752cb5aa0f62&query=$encoded"
            if (year != null) {
                // optional year filter
            }
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
            }
            conn.inputStream.bufferedReader().use { reader ->
                val json = JSONObject(reader.readText())
                val results = json.optJSONArray("results")
                if (results != null && results.length() > 0) {
                    val first = results.getJSONObject(0)
                    result["title"] = first.optString("title").ifBlank { first.optString("name") }
                    result["overview"] = first.optString("overview")
                    val posterPath = first.optString("poster_path")
                    if (posterPath.isNotBlank()) {
                        result["posterUrl"] = "https://image.tmdb.org/t/p/w500$posterPath"
                    }
                    val backdropPath = first.optString("backdrop_path")
                    if (backdropPath.isNotBlank()) {
                        result["backdropUrl"] = "https://image.tmdb.org/t/p/w780$backdropPath"
                    }
                    result["rating"] = first.optDouble("vote_average", 0.0)
                    result["tmdbId"] = first.optInt("id")
                }
            }
            conn.disconnect()
        } catch (_: Exception) {}
        result
    }
}
