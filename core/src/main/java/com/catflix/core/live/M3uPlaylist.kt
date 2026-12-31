package com.catflix.core.live

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

/**
 * Lê playlists M3U/M3U8 estendidas (`#EXTINF`), linha a linha, direto do
 * stream — o arquivo nunca é carregado inteiro na memória.
 *
 * Entende `tvg-id`, `tvg-name`, `tvg-logo`, `group-title`, `#EXTGRP` e os
 * headers `#EXTVLCOPT`/`#EXTHTTP` que muitos canais exigem (referer).
 * Playlists sem `#EXTINF` também são aceitas: cada URL vira um canal.
 */
object M3uPlaylist {

    fun channels(text: String): List<LiveChannel> = channels(text.reader())

    fun channels(input: InputStream): List<LiveChannel> =
        channels(InputStreamReader(input, StandardCharsets.UTF_8))

    fun channels(reader: java.io.Reader): List<LiveChannel> {
        val out = mutableListOf<LiveChannel>()
        var current: Draft? = null

        fun flush() {
            current?.let { draft -> draft.url?.let { out += draft.toChannel() } }
            current = null
        }

        BufferedReader(reader).lineSequence().forEach { raw ->
            val line = raw.trim()
            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    flush()
                    current = Draft.fromExtInf(line)
                }
                line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                    val group = line.substringAfter(':').trim().ifBlank { null }
                    if (current != null && current?.group == null) current?.group = group
                }
                line.startsWith("#EXTVLCOPT:", ignoreCase = true) ->
                    current?.applyVlc(line.substringAfter(':'))
                line.startsWith("#EXTHTTP:", ignoreCase = true) ->
                    current?.applyHttp(line.substringAfter(':'))
                line.isEmpty() || line.startsWith("#") -> Unit
                current != null -> {
                    current?.url = line
                    flush()
                }
                looksLikeUrl(line) -> out += LiveChannel(
                    name = line.substringAfterLast('/').substringBefore('?'),
                    streams = listOf(LiveStream(url = line))
                )
            }
        }
        flush()
        return out
    }

    private fun looksLikeUrl(line: String): Boolean =
        line.lowercase().startsWith("http") || line.startsWith("rtmp") ||
            line.startsWith("rtsp") || line.startsWith("udp") || line.startsWith("content://")

    /** Atributos `chave="valor"` (ou `'valor'`) de uma linha `#EXTINF`. */
    internal fun attributes(input: String): Map<String, String> =
        Regex("""([A-Za-z0-9_-]+)\s*=\s*(?:"([^"]*)"|'([^']*)')""").findAll(input)
            .associate { match ->
                match.groupValues[1].lowercase() to
                    match.groupValues[2].ifEmpty { match.groupValues[3] }
            }

    private class Draft(
        val name: String,
        var group: String?,
        val tvgId: String?,
        val logo: String?,
        var url: String? = null,
        val headers: MutableMap<String, String> = mutableMapOf()
    ) {
        fun applyVlc(option: String) {
            val key = option.substringBefore('=', "").trim().lowercase()
            val value = option.substringAfter('=', "").trim()
            when (key) {
                "http-referrer", "http-referer" -> headers["Referer"] = value
                "http-user-agent" -> headers["User-Agent"] = value
                "http-origin" -> headers["Origin"] = value
            }
        }

        fun applyHttp(json: String) {
            Regex(""""([^"]+)"\s*:\s*"([^"]*)"""").findAll(json).forEach {
                headers[it.groupValues[1]] = it.groupValues[2]
            }
        }

        fun toChannel(): LiveChannel = LiveChannel(
            name = name.ifBlank { url?.substringAfterLast('/').orEmpty() },
            logoUrl = logo,
            group = group,
            streams = listOf(
                LiveStream(
                    url = url.orEmpty(),
                    referer = headers.entries.firstOrNull { it.key.equals("referer", true) }?.value,
                    userAgent = headers.entries.firstOrNull { it.key.equals("user-agent", true) }?.value
                )
            )
        )

        companion object {
            fun fromExtInf(line: String): Draft {
                val attrs = attributes(line)
                return Draft(
                    // O nome vem depois da última vírgula; os atributos ficam antes.
                    name = line.substringAfterLast(',').trim(),
                    group = attrs["group-title"]?.ifBlank { null },
                    tvgId = attrs["tvg-id"]?.ifBlank { null },
                    logo = attrs["tvg-logo"]?.ifBlank { null }
                )
            }
        }
    }
}
