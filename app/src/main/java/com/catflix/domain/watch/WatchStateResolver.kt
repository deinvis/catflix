package com.catflix.domain.watch

/**
 * Single source of truth for the "not watched / watching / watched" tri-state.
 *
 * Series: an episode counts as watched when it is completed or at least 90% played.
 * Specials (season 0) are ignored, matching how the details screen and the series
 * completion flow already behave.
 */
object WatchStateResolver {

    /** Completion threshold shared by movies and episodes. */
    const val COMPLETION_RATIO = 0.9f

    data class Progress(
        val currentPositionMs: Long,
        val durationMs: Long,
        val isCompleted: Boolean
    ) {
        val isFinished: Boolean
            get() = isCompleted || (durationMs > 0L && currentPositionMs >= durationMs * COMPLETION_RATIO)

        val isStarted: Boolean
            get() = isFinished || currentPositionMs > 0L
    }

    /**
     * @param seasonEpisodes released episodes keyed by (season, episode); season 0 must be excluded.
     * @param episodeProgress playback progress for those same keys.
     */
    fun resolveSeriesState(
        seasonEpisodes: Collection<Pair<Int, Int>>,
        episodeProgress: Map<Pair<Int, Int>, Progress?>
    ): WatchState {
        val released = seasonEpisodes.filter { it.first > 0 }
        if (released.isEmpty()) return WatchState.NOT_WATCHED

        var anyFinished = false
        var anyStarted = false
        for (key in released) {
            val progress = episodeProgress[key] ?: continue
            if (progress.isFinished) {
                anyFinished = true
                anyStarted = true
            } else if (progress.isStarted) {
                anyStarted = true
            }
        }
        return when {
            !anyStarted -> WatchState.NOT_WATCHED
            // A series is only "watched" when every released episode is finished.
            anyFinished && released.all { key -> episodeProgress[key]?.isFinished == true } -> WatchState.WATCHED
            else -> WatchState.WATCHING
        }
    }

    fun resolveMovieState(progress: Progress?): WatchState = when {
        progress == null -> WatchState.NOT_WATCHED
        progress.isFinished -> WatchState.WATCHED
        progress.isStarted -> WatchState.WATCHING
        else -> WatchState.NOT_WATCHED
    }

    /**
     * What a tap on the watched button should do next.
     *
     * Series without any watched episode only ever toggle between NOT_WATCHED and WATCHED, so a
     * single tap marks everything and a second tap clears everything. Once the user has at least
     * one episode, the button gains the middle "WATCHING" state and the tap completes the series.
     */
    fun nextSeriesState(current: WatchState, hasAnyEpisode: Boolean): WatchState = when {
        !hasAnyEpisode -> if (current == WatchState.WATCHED) WatchState.NOT_WATCHED else WatchState.WATCHED
        current == WatchState.WATCHED -> WatchState.NOT_WATCHED
        // NOT_WATCHED can only happen with no episodes, handled above.
        else -> WatchState.WATCHED
    }

    fun nextMovieState(current: WatchState): WatchState =
        if (current == WatchState.WATCHED) WatchState.NOT_WATCHED else WatchState.WATCHED
}
