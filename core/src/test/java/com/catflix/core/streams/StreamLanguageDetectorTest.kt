package com.catflix.core.streams

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamLanguageDetectorTest {

    @Test
    fun detectsShortCodesWordsAndFlags() {
        assertEquals(PtBrSignal.EXPLICIT, StreamLanguageDetector.ptBrSignal("Torrentio | PT-BR 1080p"))
        assertEquals(PtBrSignal.EXPLICIT, StreamLanguageDetector.ptBrSignal("ptbr DUBLADO"))
        assertEquals(PtBrSignal.EXPLICIT, StreamLanguageDetector.ptBrSignal("[POR] [ENG]"))
        assertEquals(PtBrSignal.EXPLICIT, StreamLanguageDetector.ptBrSignal("Release \uD83C\uDDE7\uD83C\uDDF7 4K"))
        assertEquals(PtBrSignal.EXPLICIT, StreamLanguageDetector.ptBrSignal("Portugu\u00eas / Brasil"))

        // DUAL/MULTI/LEG/ENG DUB sozinhos nao provam audio PT-BR (principalmente em torrents).
        assertEquals(PtBrSignal.UNKNOWN, StreamLanguageDetector.ptBrSignal("DUAL 1080p"))
        assertEquals(PtBrSignal.UNKNOWN, StreamLanguageDetector.ptBrSignal("MULTI 1080p"))
        assertEquals(PtBrSignal.FOREIGN, StreamLanguageDetector.ptBrSignal("Movie ENG DUB 1080p"))
        assertEquals(PtBrSignal.FOREIGN, StreamLanguageDetector.ptBrSignal("Movie ENG 1080p"))
        assertEquals(PtBrSignal.FOREIGN, StreamLanguageDetector.ptBrSignal("[EN] WEB-DL"))
        assertEquals(PtBrSignal.FOREIGN, StreamLanguageDetector.ptBrSignal("Film FRA 720p"))
        assertEquals(PtBrSignal.FOREIGN, StreamLanguageDetector.ptBrSignal("Release \uD83C\uDDEC\uD83C\uDDE7"))
        assertEquals(PtBrSignal.FOREIGN, StreamLanguageDetector.ptBrSignal("Release \uD83C\uDDFA\uD83C\uDDF8"))
        assertEquals(PtBrSignal.FOREIGN, StreamLanguageDetector.ptBrSignal("Anime JPN"))
        assertEquals(PtBrSignal.UNKNOWN, StreamLanguageDetector.ptBrSignal("Server 1080p WEB-DL"))
    }

    @Test
    fun doesNotMatchSubstringsOrRipTags() {
        assertEquals(PtBrSignal.UNKNOWN, StreamLanguageDetector.ptBrSignal("Open Season 1080p"))
        assertEquals(PtBrSignal.UNKNOWN, StreamLanguageDetector.ptBrSignal("BRRip x264"))
        assertEquals(PtBrSignal.UNKNOWN, StreamLanguageDetector.ptBrSignal("Attempt Export"))
    }

    @Test
    fun extractsExplicitLanguageHintsFromUrl() {
        val url = "https://cdn.example.com/en/stream.m3u8?lang=pt-BR&token=secret"
        val hints = StreamLanguageDetector.extractUrlLanguageHints(url)
        assertTrue(hints.contains("pt-BR") || hints.contains("pt-br"))
        assertTrue(StreamLanguageDetector.hasLanguageTag(StreamLanguageDetector.detectLanguages(hints), "pt"))
        assertFalse(StreamLanguageDetector.hasLanguageTag(StreamLanguageDetector.detectLanguages("en"), "pt"))
        assertTrue(StreamLanguageDetector.hasLanguageTag(StreamLanguageDetector.detectLanguages("en"), "en"))
    }
}
