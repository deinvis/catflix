package com.catflix.core.addons

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DubbedAddonDetectorTest {

    private fun manifest(name: String, vararg resources: String): AddonManifest =
        AddonManifest(
            id = "test.$name",
            name = name,
            resources = resources.map { AddonResource(name = it) }
        )

    @Test
    fun catalogWithoutStreamResourceIsNeverDubbedSource() {
        val addon = ManagedAddon(
            manifestUrl = "https://catalog.nuvio.tv/%7B%22language%22%3A%22pt-BR%22%7D/manifest.json",
            manifest = manifest("Nuvio Catalog Addon", "catalog", "meta"),
            enabled = true
        )
        assertFalse(DubbedAddonDetector.detect(addon))
    }

    @Test
    fun detectsDubbedKeywordsAndConfigUrlHints() {
        assertTrue(DubbedAddonDetector.detect("Mico-Leao Dublado BR", null))
        assertTrue(
            DubbedAddonDetector.detect(
                "Addon",
                null,
                "https://example.com/%7B%22audio%22%3A%22dublado%22%7D/manifest.json"
            )
        )
        assertTrue(DubbedAddonDetector.detect("FrostStream", "Filmes e series"))
    }

    @Test
    fun brazilianAddonsAreDetectedButSubtitledIsNot() {
        assertTrue(DubbedAddonDetector.detect("Brazuca Torrents", " torrents "))
        assertFalse(DubbedAddonDetector.detect("Brazuca Legendado", "legendado"))
    }

    @Test
    fun withDetectionPreservesExplicitUserOverride() {
        val addon = ManagedAddon(
            manifestUrl = "https://example.com/manifest.json",
            manifest = manifest("Generic English Addon", "stream"),
            enabled = true,
            dubbedPtBrOverride = true
        )
        val result = DubbedAddonDetector.withDetection(addon)
        assertTrue(result.suppliesDubbedPtBr)
        assertTrue(result.dubbedPtBrOverride == true)
        assertFalse(result.dubbedPtBrDetected)
    }
}
