package com.catflix.ui.details

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MoreLikeThisHelpersTest {

    @Test
    fun sceneBackdropModeGuardsAgainstCopiedPosterUrlsAndMissingArt() {
        assertEquals(
            SceneBackdropMode.LANDSCAPE,
            resolveSceneBackdropMode("https://img/wide.jpg", "https://img/poster.jpg")
        )
        assertEquals(
            SceneBackdropMode.PORTRAIT_FALLBACK,
            resolveSceneBackdropMode("https://img/same.jpg", "https://img/same.jpg")
        )
        assertEquals(
            SceneBackdropMode.PORTRAIT_FALLBACK,
            resolveSceneBackdropMode(null, "https://img/poster.jpg")
        )
        assertEquals(
            SceneBackdropMode.EMPTY,
            resolveSceneBackdropMode(" ", null)
        )
    }

    @Test
    fun subMetaOmitsInvalidYearsAndJoinsCleanly() {
        assertEquals("2024 · Film", formatRelatedSubMeta(2024, "Film"))
        assertEquals("Series", formatRelatedSubMeta(null, "Series"))
        assertEquals("Anime", formatRelatedSubMeta(0, "Anime"))
        assertEquals("2025", formatRelatedSubMeta(2025, ""))
    }

    @Test
    fun sceneCardLogoOnlyShowsOnLandscapeCardsWhenAvailableAndHealthy() {
        assertTrue(shouldShowSceneCardLogo(SceneBackdropMode.LANDSCAPE, "https://img/logo.png", false))
        assertFalse(shouldShowSceneCardLogo(SceneBackdropMode.LANDSCAPE, "https://img/logo.png", true))
        assertFalse(shouldShowSceneCardLogo(SceneBackdropMode.LANDSCAPE, " ", false))
        assertFalse(shouldShowSceneCardLogo(SceneBackdropMode.PORTRAIT_FALLBACK, "https://img/logo.png", false))
        assertFalse(shouldShowSceneCardLogo(SceneBackdropMode.EMPTY, "https://img/logo.png", false))
    }
}
