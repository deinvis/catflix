package com.catflix.ui.player

import com.catflix.core.model.StreamSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamLanguageMetadataTest {

    private fun option(
        id: String,
        serverName: String,
        addon: String = "Torrentio",
        isTorrent: Boolean = false,
        languageBadge: String? = null,
        url: String = "https://cdn.example.com/$id/stream.m3u8"
    ) = ServerSourceOption(
        id = id,
        serverName = serverName,
        resolutionLabel = "1080p",
        label = "$serverName · 1080p",
        streamSource = StreamSource(url = url, quality = "1080p", infoHash = if (isTorrent) "a".repeat(40) else null),
        isTorrent = isTorrent,
        addonNames = listOf(addon),
        languageBadge = languageBadge
    )

    @Test
    fun foreignStreamFromDubbedAddonIsSunkAndFilteredOut() {
        val dubbedKeys = setOf("Torrentio", "Sessão Fechada", "Mico-Leão Dublado")
        val ptbr = option("pt", "Filme 2024 PT-BR 1080p", addon = "Torrentio", isTorrent = true)
        val unknownDirect = option("unk", "Servidor Rápido 1080p", addon = "Mico-Leão Dublado")
        val unknownTorrent = option("trt", "Filme 2024 1080p WEB-DL", addon = "Torrentio", isTorrent = true)
        val english = option("en", "Filme 2024 ENG 1080p", addon = "Torrentio", isTorrent = true)
        val flagEn = option("flag", "Release \uD83C\uDDEC\uD83C\uDDE7 1080p", addon = "Sessão Fechada")
        val badgeEn = option("badge", "Servidor 1080p", addon = "Sessão Fechada", languageBadge = "[EN]")

        val all = listOf(english, unknownTorrent, flagEn, ptbr, badgeEn, unknownDirect)
        val ordered = all.sortedBy { StreamLanguageMetadata.dubbedOrderRank(it, dubbedKeys) }
        assertEquals(listOf("pt", "unk", "trt", "en", "flag", "badge"), ordered.map { it.id })

        assertTrue(StreamLanguageMetadata.matchesPtBrFilter(ptbr, dubbedKeys))
        assertTrue(StreamLanguageMetadata.matchesPtBrFilter(unknownDirect, dubbedKeys))
        assertFalse(StreamLanguageMetadata.matchesPtBrFilter(unknownTorrent, dubbedKeys))
        assertFalse(StreamLanguageMetadata.matchesPtBrFilter(english, dubbedKeys))
        assertFalse(StreamLanguageMetadata.matchesPtBrFilter(flagEn, dubbedKeys))
        assertFalse(StreamLanguageMetadata.matchesPtBrFilter(badgeEn, dubbedKeys))
    }

    @Test
    fun detectsShortCodesFlagsAndUrlHintsForSourceFilter() {
        val dubbedKeys = setOf("Torrentio")
        val ptbr = option("a", "Episódio 01 [pt-BR] 1080p", addon = "Torrentio", isTorrent = true)
        val ptbrUrl = option("b", "Servidor 1080p", addon = "Torrentio", url = "https://cdn.example.com/stream.m3u8?lang=ptbr")
        val fra = option("c", "Film [FRA] 1080p", addon = "Torrentio", isTorrent = true)
        val es = option("d", "Servidor 1080p", addon = "Torrentio", languageBadge = "[ES]")

        assertTrue(matchesLanguage(ptbr, StreamLanguageFilter.PT, dubbedKeys))
        assertTrue(matchesLanguage(ptbrUrl, StreamLanguageFilter.PT, dubbedKeys))
        assertFalse(matchesLanguage(fra, StreamLanguageFilter.PT, dubbedKeys))
        assertFalse(matchesLanguage(es, StreamLanguageFilter.PT, dubbedKeys))
        assertTrue(matchesLanguage(fra, StreamLanguageFilter.FR, dubbedKeys))
        assertTrue(matchesLanguage(es, StreamLanguageFilter.ES, dubbedKeys))
    }

    @Test
    fun userRulesOverrideHeuristic() {
        val rules = "meuaddon:subtitled,especial:dubbed"
        val forcedSub = option("x", "Filme PT-BR 1080p", addon = "Torrentio", isTorrent = true)
            .copy(addonNames = listOf("meuaddon"))
        val forcedDub = option("y", "Filme ENG 1080p", addon = "Torrentio", isTorrent = true)
            .copy(addonNames = listOf("especial"))

        assertEquals(3, StreamLanguageMetadata.dubbedOrderRank(forcedSub, setOf("Torrentio"), rules))
        assertEquals(0, StreamLanguageMetadata.dubbedOrderRank(forcedDub, setOf("Torrentio"), rules))
        assertFalse(StreamLanguageMetadata.matchesPtBrFilter(forcedSub, setOf("Torrentio"), rules))
        assertTrue(StreamLanguageMetadata.matchesPtBrFilter(forcedDub, setOf("Torrentio"), rules))
    }
}
