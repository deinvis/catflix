package com.catflix.data.stremio

import org.json.JSONObject

/**
 * Item da coleção `libraryItem` do datastore do Stremio.
 *
 * O Stremio guarda num único objeto tudo o que ele sabe de um título:
 * watchlist (`removed`/`temp`), progresso (`state.timeOffset`) e assistidos
 * (`state.flaggedWatched`/`timesWatched` para filme e `state.watched`, um
 * bitfield comprimido, para série).
 *
 * Semântica de `removed`/`temp` (mesma usada pelos clientes oficiais):
 * - `removed = false` → está na watchlist ("minha biblioteca").
 * - `removed = true, temp = true` → só passou por "continuar assistindo".
 * - `removed = true, temp = false` → removido da biblioteca (tombstone).
 */
data class StremioLibraryItem(
    val id: String,
    val type: String = "movie",
    val name: String = "",
    val poster: String? = null,
    val posterShape: String? = null,
    val removed: Boolean = false,
    val temp: Boolean = false,
    val ctime: String? = null,
    val mtime: String? = null,
    val state: StremioLibraryItemState = StremioLibraryItemState(),
    /** Campos desconhecidos que o Stremio grava e precisamos devolver intactos. */
    val extras: Map<String, String> = emptyMap()
) {
    val isSeries: Boolean
        get() = type.equals("series", ignoreCase = true) ||
            type.equals("tv", ignoreCase = true) ||
            type.equals("channel", ignoreCase = true) ||
            type.equals("anime", ignoreCase = true)

    /** Está de fato na biblioteca (watchlist) do usuário. */
    val isInLibrary: Boolean
        get() = !removed

    /** Só apareceu porque foi assistido, sem ser salvo na biblioteca. */
    val isTempOnly: Boolean
        get() = removed && temp

    fun toJson(): JSONObject = JSONObject().apply {
        put("_id", id)
        put("type", type)
        if (name.isNotBlank()) put("name", name)
        if (poster != null) put("poster", poster) else put("poster", JSONObject.NULL)
        posterShape?.let { put("posterShape", it) }
        put("removed", removed)
        put("temp", temp)
        ctime?.let { put("_ctime", it) }
        mtime?.let { put("_mtime", it) }
        put("state", state.toJson())
        extras.forEach { (k, v) -> runCatching { put(k, org.json.JSONTokener(v).nextValue()) } }
    }

    companion object {
        private val KNOWN_KEYS = setOf(
            "_id", "id", "type", "name", "poster", "posterShape",
            "removed", "temp", "_ctime", "_mtime", "state", "_ctimeMs", "_mtimeMs"
        )

        fun fromJson(obj: JSONObject): StremioLibraryItem {
            val extras = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (key in KNOWN_KEYS) continue
                val value = obj.opt(key) ?: continue
                if (value == JSONObject.NULL) continue
                runCatching { extras[key] = value.toString() }
            }
            return StremioLibraryItem(
                id = obj.optString("_id", obj.optString("id", "")),
                type = obj.optString("type", "movie"),
                name = obj.optString("name", ""),
                poster = obj.optString("poster", "").takeIf { it.isNotBlank() && it != "null" },
                posterShape = obj.optString("posterShape", "").takeIf { it.isNotBlank() },
                removed = obj.optBoolean("removed", false),
                temp = obj.optBoolean("temp", false),
                ctime = obj.optString("_ctime", "").takeIf { it.isNotBlank() },
                mtime = obj.optString("_mtime", "").takeIf { it.isNotBlank() },
                state = obj.optJSONObject("state")?.let { StremioLibraryItemState.fromJson(it) }
                    ?: StremioLibraryItemState(),
                extras = extras
            )
        }
    }
}

data class StremioLibraryItemState(
    val lastWatched: String? = null,
    val timeWatched: Long = 0L,
    val timeOffset: Long = 0L,
    val overallTimeWatched: Long = 0L,
    val timesWatched: Int = 0,
    val flaggedWatched: Int = 0,
    val duration: Long = 0L,
    val videoId: String? = null,
    /** Bitfield comprimido: "<anchorVideoId>:<anchorLength>:<base64(deflate(bytes))>". */
    val watched: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val noNotif: Boolean = false,
    val lastVidReleased: String? = null
) {
    /** Filme já assistido. Para séries, ver [StremioWatchedBitfield]. */
    val movieWatched: Boolean
        get() = flaggedWatched > 0 || timesWatched > 0

    /** Tem progresso em andamento (continuar assistindo). */
    val hasResume: Boolean
        get() = timeOffset > 0L

    /** Assistiu mais de 90% da duração — tratado como finalizado pelo Stremio. */
    val finishedByRatio: Boolean
        get() = duration > 0L && timeOffset.toDouble() / duration.toDouble() >= FINISHED_RATIO

    /** Episódio apontado por `video_id`/`season`/`episode`. */
    fun resumeEpisode(): Pair<Int, Int>? {
        val s = season
        val e = episode
        if (s != null && e != null) return s to e
        val vid = videoId ?: return null
        return StremioWatchedBitfield.episodeFromVideoId(vid)
    }

    fun toJson(): JSONObject = JSONObject().apply {
        lastWatched?.let { put("lastWatched", it) } ?: put("lastWatched", JSONObject.NULL)
        put("timeWatched", timeWatched)
        put("timeOffset", timeOffset)
        put("overallTimeWatched", overallTimeWatched)
        put("timesWatched", timesWatched)
        put("flaggedWatched", flaggedWatched)
        put("duration", duration)
        videoId?.let { put("video_id", it) } ?: put("video_id", JSONObject.NULL)
        watched?.let { put("watched", it) } ?: put("watched", JSONObject.NULL)
        season?.let { put("season", it) }
        episode?.let { put("episode", it) }
        put("noNotif", noNotif)
        lastVidReleased?.let { put("lastVidReleased", it) } ?: put("lastVidReleased", JSONObject.NULL)
    }

    companion object {
        const val FINISHED_RATIO = 0.9

        fun fromJson(obj: JSONObject): StremioLibraryItemState = StremioLibraryItemState(
            lastWatched = obj.optString("lastWatched", "").takeIf { it.isNotBlank() && it != "null" },
            timeWatched = obj.optLong("timeWatched", 0L),
            timeOffset = obj.optLong("timeOffset", 0L),
            overallTimeWatched = obj.optLong("overallTimeWatched", 0L),
            timesWatched = obj.optInt("timesWatched", 0),
            flaggedWatched = obj.optInt("flaggedWatched", 0),
            duration = obj.optLong("duration", 0L),
            videoId = obj.optString("video_id", "").takeIf { it.isNotBlank() && it != "null" },
            watched = obj.optString("watched", "").takeIf { it.isNotBlank() && it != "null" },
            season = if (obj.has("season") && !obj.isNull("season")) obj.optInt("season") else null,
            episode = if (obj.has("episode") && !obj.isNull("episode")) obj.optInt("episode") else null,
            noNotif = obj.optBoolean("noNotif", false),
            lastVidReleased = obj.optString("lastVidReleased", "").takeIf { it.isNotBlank() && it != "null" }
        )
    }
}
