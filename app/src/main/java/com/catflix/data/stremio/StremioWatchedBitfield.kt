package com.catflix.data.stremio

import android.util.Base64
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Codec do campo `state.watched` do Stremio para séries.
 *
 * O valor é `"<anchorVideoId>:<anchorLength>:<base64(deflate(bytes))>"`, onde cada
 * bit de `bytes` representa um vídeo na ordem canônica do Cinemeta — ordenada por
 * `(season, episode, released)`. O bit `i` é o i-ésimo vídeo dessa ordem, e
 * `anchorLength` ancora o índice do último episódio assistido para o Stremio
 * conseguir corrigir a grade quando o catálogo muda.
 *
 * Reescrever esse campo exige a lista de episódios do Cinemeta; sem ela o valor
 * remoto deve ser preservado intacto (nunca zerado).
 */
object StremioWatchedBitfield {

    /** Um vídeo do Cinemeta, como o Stremio ordena para montar o bitfield. */
    data class Video(
        val id: String,
        val season: Int?,
        val episode: Int?,
        val released: String? = null
    )

    fun episodeFromVideoId(videoId: String?): Pair<Int, Int>? {
        if (videoId.isNullOrBlank()) return null
        val parts = videoId.split(":")
        if (parts.size < 3) return null
        val season = parts[parts.size - 2].toIntOrNull() ?: return null
        val episode = parts[parts.size - 1].toIntOrNull() ?: return null
        if (season < 0 || episode < 0) return null
        return season to episode
    }

    /** Ordem canônica: season, episode e, por desempate, data de lançamento. */
    fun canonicalOrder(videos: List<Video>): List<Video> = videos.sortedWith(
        compareBy<Video>(
            { it.season ?: Int.MIN_VALUE },
            { it.episode ?: Int.MIN_VALUE },
            { releasedMs(it.released) }
        )
    )

    private fun releasedMs(raw: String?): Long {
        if (raw.isNullOrBlank()) return Long.MIN_VALUE
        return runCatching { java.time.Instant.parse(raw).toEpochMilli() }
            .recoverCatching { java.time.LocalDate.parse(raw.take(10)).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli() }
            .getOrNull() ?: Long.MIN_VALUE
    }

    /** Decodifica o bitfield em pares (season, episode) assistidos. */
    fun decode(watchedField: String?, videos: List<Video>): Set<Pair<Int, Int>> {
        if (watchedField.isNullOrBlank() || videos.isEmpty()) return emptySet()
        val parts = watchedField.split(":")
        if (parts.size < 3) return emptySet()
        val b64 = parts.last()
        val anchorLength = parts[parts.size - 2].toIntOrNull() ?: return emptySet()
        if (anchorLength <= 0) return emptySet()
        val anchorVideoId = parts.dropLast(2).joinToString(":")

        val bytes = runCatching { inflate(Base64.decode(b64, Base64.DEFAULT)) }.getOrNull()
            ?: return emptySet()
        if (bytes.isEmpty()) return emptySet()

        val sorted = canonicalOrder(videos)
        val anchorIdx = sorted.indexOfFirst { it.id == anchorVideoId }
        val offset = if (anchorIdx >= 0) anchorLength - anchorIdx - 1 else 0

        val result = HashSet<Pair<Int, Int>>()
        for (i in sorted.indices) {
            val bitIdx = i + offset
            if (bitIdx < 0 || bitIdx >= bytes.size * 8) continue
            val isSet = (bytes[bitIdx shr 3].toInt() and (1 shl (bitIdx and 7))) != 0
            if (!isSet) continue
            val v = sorted[i]
            val s = v.season ?: continue
            val e = v.episode ?: continue
            result.add(s to e)
        }
        return result
    }

    /** Codifica o conjunto de episódios assistidos de volta no formato do Stremio. */
    fun encode(watchedKeys: Set<Pair<Int, Int>>, videos: List<Video>): String? {
        if (videos.isEmpty()) return null
        val sorted = canonicalOrder(videos)
        val bytes = ByteArray((sorted.size + 7) / 8)
        var lastWatchedIdx = -1
        for (i in sorted.indices) {
            val v = sorted[i]
            val s = v.season
            val e = v.episode
            if (s == null || e == null) continue
            if ((s to e) in watchedKeys) {
                bytes[i shr 3] = (bytes[i shr 3].toInt() or (1 shl (i and 7))).toByte()
                lastWatchedIdx = i
            }
        }
        val anchorIdx = if (lastWatchedIdx >= 0) lastWatchedIdx else 0
        val anchorId = sorted.getOrNull(anchorIdx)?.id ?: return null
        val b64 = Base64.encodeToString(deflate(bytes), Base64.NO_WRAP)
        return "$anchorId:${anchorIdx + 1}:$b64"
    }

    private fun inflate(input: ByteArray): ByteArray {
        val inflater = Inflater(true)
        try {
            inflater.setInput(input)
            val out = ByteArrayOutputStream(input.size * 4)
            val buffer = ByteArray(4096)
            while (!inflater.finished()) {
                val read = inflater.inflate(buffer)
                if (read == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                    continue
                }
                out.write(buffer, 0, read)
            }
            return out.toByteArray()
        } finally {
            inflater.end()
        }
    }

    private fun deflate(input: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, true)
        try {
            deflater.setInput(input)
            deflater.finish()
            val out = ByteArrayOutputStream(input.size * 2 + 16)
            val buffer = ByteArray(4096)
            while (!deflater.finished()) {
                val written = deflater.deflate(buffer)
                if (written <= 0) break
                out.write(buffer, 0, written)
            }
            return out.toByteArray()
        } finally {
            deflater.end()
        }
    }
}
