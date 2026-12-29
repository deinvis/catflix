package com.catflix.domain.watch

/**
 * Derived watch progress of a whole title.
 *
 * This is intentionally **not** persisted: it is always computed from playback history, so it
 * can never drift out of sync with the episodes/movie the user actually watched. "Minha lista"
 * (watchlist) is a separate, purely manual concept.
 */
enum class WatchState {
    /** Nothing watched yet. */
    NOT_WATCHED,

    /** At least one episode/movie part was started but the title is not finished. */
    WATCHING,

    /** Every released episode (series) or the movie itself is finished. */
    WATCHED;

    val isStarted: Boolean get() = this != NOT_WATCHED
    val isFinished: Boolean get() = this == WATCHED
}
