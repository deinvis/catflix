package com.catflix.domain.watch

import org.junit.Assert.assertEquals
import org.junit.Test

class WatchStateResolverTest {
    private fun progress(position: Long, duration: Long = 1_000L, completed: Boolean = false) =
        WatchStateResolver.Progress(position, duration, completed)

    @Test
    fun `series with no episode progress is not watched`() {
        val result = WatchStateResolver.resolveSeriesState(
            seasonEpisodes = listOf(1 to 1, 1 to 2),
            episodeProgress = emptyMap()
        )
        assertEquals(WatchState.NOT_WATCHED, result)
    }

    @Test
    fun `one started episode makes series watching`() {
        val result = WatchStateResolver.resolveSeriesState(
            seasonEpisodes = listOf(1 to 1, 1 to 2),
            episodeProgress = mapOf((1 to 1) to progress(200L))
        )
        assertEquals(WatchState.WATCHING, result)
    }

    @Test
    fun `all released episodes finished makes series watched`() {
        val result = WatchStateResolver.resolveSeriesState(
            seasonEpisodes = listOf(1 to 1, 1 to 2),
            episodeProgress = mapOf(
                (1 to 1) to progress(900L),
                (1 to 2) to progress(1_000L)
            )
        )
        assertEquals(WatchState.WATCHED, result)
    }

    @Test
    fun `specials do not affect series state`() {
        val result = WatchStateResolver.resolveSeriesState(
            seasonEpisodes = listOf(0 to 1, 1 to 1),
            episodeProgress = mapOf((1 to 1) to progress(1_000L))
        )
        assertEquals(WatchState.WATCHED, result)
    }
}
