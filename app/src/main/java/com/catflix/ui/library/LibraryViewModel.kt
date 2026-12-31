package com.catflix.ui.library

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.catflix.core.model.MediaType
import com.catflix.data.repository.LibraryRepository
import com.catflix.data.repository.Playlist
import com.catflix.data.repository.PlaylistRepository
import com.catflix.data.repository.LibraryRepository.LibraryNotice
import com.catflix.ui.theme.ItemRemovalVisualState
import com.catflix.ui.theme.QuietRecedeMotionTokens
import com.catflix.ui.theme.computeBatchExitStaggers
import com.catflix.ui.theme.maxVisibleExitStaggerMs
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LibrarySection(val label: String) {
    DOWNLOADS("Downloads"),
    SAVED("Saved"),
    PLAYLIST("Playlist")
}

enum class DownloadsSubFilter(val label: String) {
    ALL("All Downloads"),
    MOVIES("Movies"),
    TV_SERIES("TV Series"),
    ACTIVE("Active")
}

enum class LibraryFilter(val label: String) {
    ALL("All"),
    WATCHLIST("Watchlist"),
    HISTORY("History"),
    FAVORITES("Favorites"),
    DOWNLOADS("Downloads"),
    WATCHING("Watching"),
    TO_BE_WATCHED("To Be Watched"),
    COMPLETED("Completed")
}

/**
 * First filter level of the Saved tab: the media kind the user is browsing.
 * Kept separate from [LibraryFilter] because the Playlist tab must keep its own filter axis.
 */
enum class SavedMediaKind(@param:androidx.annotation.StringRes val labelRes: Int) {
    MOVIES(com.catflix.R.string.library_filter_movies),
    SERIES(com.catflix.R.string.library_filter_series)
}

/**
 * Second filter level of the Saved tab: the watched state within a [SavedMediaKind].
 *
 * There is intentionally no "all" entry — the user always sees one concrete bucket, and
 * [defaultFor] picks the most useful starting point for each media kind.
 */
enum class SavedFilter(@param:androidx.annotation.StringRes val labelRes: Int) {
    WATCHING(com.catflix.R.string.library_status_watching),
    WATCHED(com.catflix.R.string.library_status_watched),
    WATCHLIST(com.catflix.R.string.library_filter_watchlist),
    FAVORITES(com.catflix.R.string.library_filter_favorites),
    DROPPED(com.catflix.R.string.library_filter_dropped);

    companion object {
        /** Starting bucket when the Saved tab opens or the media kind changes. */
        fun defaultFor(kind: SavedMediaKind): SavedFilter = when (kind) {
            SavedMediaKind.MOVIES, SavedMediaKind.SERIES -> WATCHING
        }
    }
}

enum class LibrarySortOrder(
    val label: String,
    @androidx.annotation.StringRes val labelRes: Int
) {
    RECENTLY_ADDED("Recently Added", com.catflix.R.string.library_sort_recently_added),
    TITLE("Title (A-Z)", com.catflix.R.string.library_sort_title),
    RELEASE_DATE("Release Date", com.catflix.R.string.library_sort_release_date)
}

data class LibraryItem(
    val id: String,
    val mediaId: String,
    val title: String,
    val episodeTitle: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val posterUrl: String?,
    val backdropUrl: String?,
    val mediaType: MediaType,
    val rating: Double?,
    val year: Int?,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isCompleted: Boolean = false,
    val isWatchlist: Boolean = false,
    val isHistory: Boolean = false,
    val isFavorite: Boolean = false,
    val status: String = "TO_BE_WATCHED", // TO_BE_WATCHED, WATCHING, COMPLETED
    val provider: String? = null,
    val episodeData: String? = null,
    val timestamp: Long = 0L
) {
    val progress: Float
        get() = if (durationMs > 0L) (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

class LibraryViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = LibraryRepository.getInstance(application)
    private val preferencesRepository = com.catflix.data.preferences.PreferencesRepository.getInstance(application)
    private val downloadRepository = com.catflix.download.DownloadRepository.getInstance(application)

    init {
        com.catflix.data.sync.MediaSyncManager.getInstance(application).repairMissingLocalPostersAsync()
    }

    private val _selectedSection = MutableStateFlow(LibrarySection.SAVED)
    val selectedSection: StateFlow<LibrarySection> = _selectedSection.asStateFlow()

    private val _downloadsSubFilter = MutableStateFlow(DownloadsSubFilter.ALL)
    val downloadsSubFilter: StateFlow<DownloadsSubFilter> = _downloadsSubFilter.asStateFlow()

    fun setDownloadsSubFilter(filter: DownloadsSubFilter) {
        _downloadsSubFilter.value = filter
    }

    fun selectSection(section: LibrarySection) {
        exitSelectionMode()
        _selectedSection.value = section
        when (section) {
            LibrarySection.DOWNLOADS -> {
                _selectedFilter.value = LibraryFilter.DOWNLOADS
            }
            LibrarySection.SAVED -> {
                applySavedSelection(syncFilter = true)
            }
            LibrarySection.PLAYLIST -> {
                if (_selectedFilter.value !in listOf(LibraryFilter.HISTORY, LibraryFilter.WATCHING, LibraryFilter.COMPLETED)) {
                    _selectedFilter.value = LibraryFilter.HISTORY
                }
            }
        }
    }

    private val _selectedFilter = MutableStateFlow(LibraryFilter.ALL)
    val selectedFilter: StateFlow<LibraryFilter> = _selectedFilter.asStateFlow()

    // ---------------------------------------------------------------------------------------------
    // Saved tab: two independent filter levels (kind -> filter), each kind remembering its own
    // selection so switching Filmes <-> Séries never surprises the user with an empty reset.
    // ---------------------------------------------------------------------------------------------

    private val _savedMediaKind = MutableStateFlow(SavedMediaKind.MOVIES)
    val savedMediaKind: StateFlow<SavedMediaKind> = _savedMediaKind.asStateFlow()

    private val _savedFilters = MutableStateFlow(
        SavedMediaKind.entries.associateWith { SavedFilter.defaultFor(it) }
    )
    val savedFilters: StateFlow<Map<SavedMediaKind, SavedFilter>> = _savedFilters.asStateFlow()

    /** Currently active second-level filter for the visible media kind. */
    val savedFilter: StateFlow<SavedFilter> = combine(_savedMediaKind, _savedFilters) { kind, filters ->
        filters[kind] ?: SavedFilter.defaultFor(kind)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SavedFilter.WATCHING)

    fun selectSavedMediaKind(kind: SavedMediaKind) {
        if (_savedMediaKind.value == kind) return
        exitSelectionMode()
        _savedMediaKind.value = kind
        applySavedSelection(syncFilter = true)
    }

    fun selectSavedFilter(filter: SavedFilter) {
        exitSelectionMode()
        _savedFilters.update { it + (_savedMediaKind.value to filter) }
        applySavedSelection(syncFilter = true)
    }

    /**
     * Projects the active Saved selection onto [LibraryFilter] so the Playlist tab and the removal
     * pipeline keep working unchanged, while the Saved grid itself is driven by kind + filter.
     */
    private fun applySavedSelection(syncFilter: Boolean) {
        if (!syncFilter) return
        val kind = _savedMediaKind.value
        val filter = _savedFilters.value[kind] ?: SavedFilter.defaultFor(kind)
        _selectedFilter.value = when (filter) {
            SavedFilter.WATCHLIST -> LibraryFilter.WATCHLIST
            SavedFilter.FAVORITES -> LibraryFilter.FAVORITES
            SavedFilter.WATCHED -> LibraryFilter.COMPLETED
            SavedFilter.WATCHING -> LibraryFilter.WATCHING
            SavedFilter.DROPPED -> LibraryFilter.ALL
        }
    }

    private val _sortOrder = MutableStateFlow(LibrarySortOrder.RECENTLY_ADDED)
    val sortOrder: StateFlow<LibrarySortOrder> = _sortOrder.asStateFlow()

    fun setSortOrder(order: LibrarySortOrder) {
        _sortOrder.value = order
    }

    val favoriteMediaIds = preferencesRepository.favoriteMediaIds

    fun toggleFavorite(mediaId: String) {
        viewModelScope.launch {
            preferencesRepository.toggleFavorite(mediaId)
        }
    }

    val watchlist = repository.watchlist
    val continueWatching = repository.continueWatching
    val history = repository.history
    val completed = repository.completed
    val downloads = downloadRepository.downloads

    fun pauseDownload(id: String) = downloadRepository.pauseDownload(id)
    fun resumeDownload(id: String) = downloadRepository.resumeDownload(id)
    fun removeDownload(id: String) = downloadRepository.removeDownload(id)
    suspend fun getStorageStats() = downloadRepository.getStorageStats()

    fun setInitialFilter(filter: LibraryFilter) {
        selectFilter(filter)
    }

    private val playlistRepository = PlaylistRepository.getInstance(application)

    val playlists: StateFlow<List<Playlist>> = playlistRepository.allPlaylists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isPlaylistsLoaded: StateFlow<Boolean> = playlistRepository.allPlaylists
        .map { true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isDownloadsLoaded: StateFlow<Boolean> = downloadRepository.downloads
        .map { true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun createPlaylist(title: String) {
        viewModelScope.launch {
            playlistRepository.createPlaylist(title)
        }
    }

    fun deletePlaylist(id: String) {
        viewModelScope.launch {
            playlistRepository.deletePlaylist(id)
        }
    }

    fun renamePlaylist(id: String, title: String) {
        viewModelScope.launch {
            playlistRepository.renamePlaylist(id, title)
        }
    }

    fun clearPlaylist(id: String) {
        viewModelScope.launch {
            playlistRepository.clearPlaylist(id)
        }
    }

    fun updatePlaylistLastPlayed(id: String) {
        viewModelScope.launch {
            playlistRepository.updateLastPlayed(id)
        }
    }

    fun removeItemFromPlaylist(playlistId: String, itemKey: String) {
        viewModelScope.launch {
            playlistRepository.removeItemFromPlaylist(playlistId, itemKey)
        }
    }

    val isOfflineOnly: StateFlow<Boolean> = preferencesRepository.libraryOfflineOnly
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun toggleOfflineOnly() {
        viewModelScope.launch {
            preferencesRepository.setLibraryOfflineOnly(!isOfflineOnly.value)
        }
    }

    val libraryLastTab: Flow<Int> = preferencesRepository.libraryLastTab

    val userNotices = repository.userNotices

    fun saveLastTab(tabIndex: Int) {
        viewModelScope.launch {
            preferencesRepository.setLibraryLastTab(tabIndex)
        }
    }

    val downloadsMap: StateFlow<Map<String, com.catflix.download.DownloadItem>> = downloadRepository.downloads
        .map { list ->
            val map = mutableMapOf<String, com.catflix.download.DownloadItem>()
            for (item in list) {
                map[item.id] = item
            }
            // For mediaId, prioritize active in-progress states over completed
            val groupedByMedia = list.groupBy { it.mediaId }
            for ((mediaId, items) in groupedByMedia) {
                val prioritized = items.minByOrNull { item ->
                    when (item.state) {
                        com.catflix.download.DownloadState.DOWNLOADING -> 0
                        com.catflix.download.DownloadState.QUEUED -> 1
                        com.catflix.download.DownloadState.PAUSED -> 2
                        com.catflix.download.DownloadState.COMPLETED -> 3
                        com.catflix.download.DownloadState.FAILED -> 4
                    }
                }
                if (prioritized != null) {
                    map[mediaId] = prioritized
                }
            }
            map
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val historyMap: StateFlow<Map<String, com.catflix.data.local.PlaybackHistoryEntity>> = repository.history
        .map { list ->
            val map = mutableMapOf<String, com.catflix.data.local.PlaybackHistoryEntity>()
            for (h in list) {
                map.putIfAbsent(h.mediaId, h)
            }
            map
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    fun deleteSelectedDownloads() {
        val selected = _selectedItemIds.value
        viewModelScope.launch {
            for (id in selected) {
                downloadRepository.removeDownload(id)
            }
            exitSelectionMode()
        }
    }

    /** Legacy per-[LibraryFilter] counts kept for the Playlist and Downloads tabs. */
    val filterCounts: StateFlow<Map<LibraryFilter, Int>> = combine(
        repository.watchlist,
        repository.history,
        repository.completed,
        preferencesRepository.favoriteMediaIds,
        downloadRepository.downloads
    ) { watchlists, histories, completeds, favoriteIds, downloadsList ->
        val completedMediaIds = completeds.map { it.mediaId }.toSet()
        val watchlistMediaIds = watchlists.map { it.mediaId }.toSet()

        // Manual watchlist status is independent of playback history: marking a title watched
        // never turns "Minha lista" into "Concluído".
        val fromWatchlist = watchlists.map { w ->
            when (w.status) {
                "COMPLETED" -> "COMPLETED"
                "WATCHING" -> "TO_BE_WATCHED"
                else -> w.status
            }
        }
        val fromHistoryOnly = histories.filter { it.mediaId !in watchlistMediaIds }.distinctBy { it.mediaId }.map { h ->
            if (h.isCompleted) "COMPLETED" else "WATCHING"
        }
        val allStatuses = fromWatchlist + fromHistoryOnly

        val allMediaIds = watchlistMediaIds + histories.map { it.mediaId }.toSet() + downloadsList.map { it.mediaId }.toSet()
        val favoritesCount = favoriteIds.count { it in allMediaIds }

        mapOf(
            LibraryFilter.ALL to allStatuses.size,
            LibraryFilter.WATCHLIST to watchlists.size,
            LibraryFilter.HISTORY to histories.size,
            LibraryFilter.FAVORITES to favoritesCount,
            LibraryFilter.DOWNLOADS to downloadsList.size,
            LibraryFilter.TO_BE_WATCHED to fromWatchlist.count { it == "TO_BE_WATCHED" },
            LibraryFilter.COMPLETED to allStatuses.count { it == "COMPLETED" }
        )
    }.combine(repository.watchingSeriesIds) { counts, watchingSeriesIds ->
        counts to watchingSeriesIds
    }.combine(repository.continueWatching) { (counts, seriesIds), activeContinueWatching ->
        val watchingMovieIds = activeContinueWatching
            .filter { it.mediaType?.contains("MOVIE", ignoreCase = true) == true }
            .map { it.mediaId }
        counts to (seriesIds + watchingMovieIds)
    }.combine(repository.droppedMediaIds) { (counts, watchingIds), droppedIds ->
        val dropped = droppedIds.toSet()
        counts + (LibraryFilter.WATCHING to (watchingIds - dropped).size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _pendingRemovalIds = MutableStateFlow<Set<String>>(emptySet())
    private val _pendingClearHistory = MutableStateFlow(false)
    private val _savedRemovalStates = MutableStateFlow<Map<String, ItemRemovalVisualState>>(emptyMap())
    val savedRemovalStates: StateFlow<Map<String, ItemRemovalVisualState>> = _savedRemovalStates.asStateFlow()
    private var savedRemovalTxCounter = 0L
    private var pendingDeletionJob: Job? = null
    private var pendingTimeoutJob: Job? = null

    private data class LibraryData(
        val watchlists: List<com.catflix.data.local.WatchlistEntity>,
        val histories: List<com.catflix.data.local.PlaybackHistoryEntity>,
        val completeds: List<com.catflix.data.local.PlaybackHistoryEntity>,
        val favoriteIds: Set<String>,
        val downloads: List<com.catflix.download.DownloadItem> = emptyList(),
        val activeContinueWatching: List<com.catflix.data.local.PlaybackHistoryEntity> = emptyList(),
        val droppedMediaIds: Set<String> = emptySet(),
        val watchingSeriesIds: Set<String> = emptySet()
    )

    private val libraryDataFlow = combine(
        repository.watchlist,
        repository.history,
        repository.completed,
        preferencesRepository.favoriteMediaIds,
        downloadRepository.downloads
    ) { watchlists, histories, completeds, favoriteIds, downloads ->
        LibraryData(watchlists, histories, completeds, favoriteIds, downloads)
    }.combine(repository.droppedMediaIds) { data, droppedIds ->
        data.copy(droppedMediaIds = droppedIds.toSet())
    }.combine(repository.continueWatching) { data, activeContinueWatching ->
        data.copy(activeContinueWatching = activeContinueWatching)
    }.combine(repository.watchingSeriesIds) { data, watchingSeriesIds ->
        data.copy(watchingSeriesIds = watchingSeriesIds)
    }

    val isDataLoaded: StateFlow<Boolean> = libraryDataFlow
        .map { true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /** Everything needed to answer both filter levels of the Saved tab without re-reading the DB. */
    private data class LibrarySnapshot(
        val allCombined: List<LibraryItem>,
        val fromWatchlist: List<LibraryItem>,
        val historyItems: List<LibraryItem>,
        /** Movies currently in "Continuar assistindo". */
        val activeContinueWatchingIds: Set<String> = emptySet(),
        val droppedMediaIds: Set<String> = emptySet(),
        /** Series in "Assistindo" — shared single source of truth with Home's "Maratonando". */
        val watchingSeriesIds: Set<String> = emptySet()
    )

    private fun buildLibrarySnapshot(data: LibraryData, sortOrder: LibrarySortOrder): LibrarySnapshot {
        val watchlists = data.watchlists
        val histories = data.histories
        val completeds = data.completeds
        val favoriteIds = data.favoriteIds
        val downloads = data.downloads
        val activeContinueWatching = data.activeContinueWatching
        val droppedMediaIds = data.droppedMediaIds
        val watchingSeriesIds = data.watchingSeriesIds
        val historyMap = mutableMapOf<String, com.catflix.data.local.PlaybackHistoryEntity>()
        for (h in histories) {
            historyMap.putIfAbsent(h.mediaId, h)
        }
        val completedMediaIds = completeds.map { it.mediaId }.toSet()
        val watchlistMediaIds = watchlists.map { it.mediaId }.toSet()
        val historyMediaIds = histories.map { it.mediaId }.toSet()

        // 1. Build unified models for watchlist items: the list is manual-only ("Quero ver").
        val fromWatchlist = watchlists.map { w ->
            val hist = historyMap[w.mediaId]
            val isDone = w.status == "COMPLETED" || completedMediaIds.contains(w.mediaId) ||
                (hist != null && (hist.isCompleted || (hist.durationMs > 0L && hist.currentPositionMs.toFloat() / hist.durationMs >= SAVED_WATCHED_RATIO)))
            val computedStatus = when {
                isDone -> "COMPLETED"
                w.status == "WATCHING" -> "TO_BE_WATCHED"
                else -> w.status
            }
            val resolvedType = try { MediaType.valueOf(w.mediaType) } catch (_: Exception) { MediaType.MOVIE }
            val isMovie = resolvedType == MediaType.MOVIE
            val cachedTmdb = if (w.posterUrl.isNullOrBlank() && hist?.posterUrl.isNullOrBlank()) {
                com.catflix.core.util.TmdbBridge.getCachedEnrichedDetails(w.mediaId, !isMovie)
            } else null

            LibraryItem(
                id = hist?.id ?: w.mediaId,
                mediaId = w.mediaId,
                title = sanitizeTitle(w.title),
                episodeTitle = if (isMovie) null else hist?.episodeTitle?.let { sanitizeTitle(it) },
                seasonNumber = if (isMovie) null else hist?.seasonNumber,
                episodeNumber = if (isMovie) null else hist?.episodeNumber,
                posterUrl = w.posterUrl ?: hist?.posterUrl ?: cachedTmdb?.posterUrl,
                backdropUrl = w.backdropUrl ?: hist?.backdropUrl ?: cachedTmdb?.backdropUrl,
                mediaType = resolvedType,
                rating = w.rating,
                year = w.year,
                currentPositionMs = hist?.currentPositionMs ?: 0L,
                durationMs = hist?.durationMs ?: 0L,
                isCompleted = isDone,
                isWatchlist = true,
                isHistory = hist != null,
                isFavorite = w.mediaId in favoriteIds,
                status = computedStatus,
                provider = hist?.provider,
                episodeData = hist?.episodeData,
                timestamp = w.addedTimestamp
            )
        }

        // 2. Build items from history that aren't in watchlist
        val fromHistoryOnly = histories
            .filter { it.mediaId !in watchlistMediaIds }
            .distinctBy { it.mediaId }
            .map { h ->
                val computedStatus = if (h.isCompleted) "COMPLETED" else "WATCHING"
                val resolvedType = h.mediaType?.let {
                    try { MediaType.valueOf(it) } catch (_: Exception) { null }
                } ?: if (h.seasonNumber != null || h.episodeNumber != null) MediaType.TV_SERIES else MediaType.MOVIE
                val isMovie = resolvedType == MediaType.MOVIE
                val cachedTmdb = if (h.posterUrl.isNullOrBlank()) {
                    com.catflix.core.util.TmdbBridge.getCachedEnrichedDetails(h.mediaId, !isMovie)
                } else null

                LibraryItem(
                    id = h.id,
                    mediaId = h.mediaId,
                    title = sanitizeTitle(h.title),
                    episodeTitle = if (isMovie) null else h.episodeTitle?.let { sanitizeTitle(it) },
                    seasonNumber = if (isMovie) null else h.seasonNumber,
                    episodeNumber = if (isMovie) null else h.episodeNumber,
                    posterUrl = h.posterUrl ?: cachedTmdb?.posterUrl,
                    backdropUrl = h.backdropUrl ?: cachedTmdb?.backdropUrl,
                    mediaType = resolvedType,
                    rating = null,
                    year = null,
                    currentPositionMs = h.currentPositionMs,
                    durationMs = h.durationMs,
                    isCompleted = h.isCompleted,
                    isWatchlist = false,
                    isHistory = true,
                    isFavorite = h.mediaId in favoriteIds,
                    status = computedStatus,
                    provider = h.provider,
                    episodeData = h.episodeData,
                    timestamp = h.lastWatchedTimestamp
                )
            }

        // 3. Build unified items for downloads that are not yet in watchlist or history
        val coveredMediaIds = watchlistMediaIds + historyMediaIds
        val fromDownloadsOnly = downloads
            .filter { it.mediaId !in coveredMediaIds }
            .groupBy { it.mediaId }
            .map { (mediaId, dlList) ->
                val primaryDl = dlList.first()
                val isTv = primaryDl.isTvSeries || primaryDl.mediaType.equals("tv", ignoreCase = true)
                val rawTitle = if (isTv && primaryDl.title.contains(": ")) {
                    primaryDl.title.substringBefore(": ")
                } else {
                    primaryDl.title
                }
                val cleanTitle = sanitizeTitle(rawTitle)
                val isAllCompleted = dlList.all { it.state == com.catflix.download.DownloadState.COMPLETED }
                val resolvedType = if (isTv) MediaType.TV_SERIES else MediaType.MOVIE

                LibraryItem(
                    id = "download_$mediaId",
                    mediaId = mediaId,
                    title = cleanTitle,
                    episodeTitle = null,
                    seasonNumber = null,
                    episodeNumber = null,
                    posterUrl = primaryDl.posterUrl ?: primaryDl.backdropUrl,
                    backdropUrl = primaryDl.backdropUrl ?: primaryDl.posterUrl,
                    mediaType = resolvedType,
                    rating = null,
                    year = null,
                    currentPositionMs = 0L,
                    durationMs = 0L,
                    isCompleted = isAllCompleted,
                    isWatchlist = false,
                    isHistory = false,
                    isFavorite = mediaId in favoriteIds,
                    status = if (isAllCompleted) "COMPLETED" else "WATCHING",
                    provider = primaryDl.provider,
                    episodeData = null,
                    timestamp = dlList.maxOfOrNull { it.createdAt } ?: 0L
                )
            }

        val historyItems = histories.map { h ->
            val resolvedType = h.mediaType?.let {
                try { MediaType.valueOf(it) } catch (_: Exception) { null }
            } ?: if (h.seasonNumber != null || h.episodeNumber != null) MediaType.TV_SERIES else MediaType.MOVIE

            LibraryItem(
                id = h.id,
                mediaId = h.mediaId,
                title = sanitizeTitle(h.title),
                episodeTitle = h.episodeTitle?.let { sanitizeTitle(it) },
                seasonNumber = h.seasonNumber,
                episodeNumber = h.episodeNumber,
                posterUrl = h.posterUrl,
                backdropUrl = h.backdropUrl,
                mediaType = resolvedType,
                rating = null,
                year = null,
                currentPositionMs = h.currentPositionMs,
                durationMs = h.durationMs,
                isCompleted = h.isCompleted,
                isWatchlist = h.mediaId in watchlistMediaIds,
                isHistory = true,
                isFavorite = h.mediaId in favoriteIds,
                status = if (h.isCompleted) "COMPLETED" else "WATCHING",
                provider = h.provider,
                episodeData = h.episodeData,
                timestamp = h.lastWatchedTimestamp
            )
        }

        return LibrarySnapshot(
            allCombined = sortItems(fromWatchlist + fromHistoryOnly + fromDownloadsOnly, sortOrder),
            fromWatchlist = sortItems(fromWatchlist, sortOrder),
            historyItems = sortItems(historyItems, sortOrder),
            activeContinueWatchingIds = activeContinueWatching.map { it.mediaId }.toSet(),
            droppedMediaIds = droppedMediaIds,
            watchingSeriesIds = watchingSeriesIds
        )
    }

    private fun sortItems(items: List<LibraryItem>, sortOrder: LibrarySortOrder): List<LibraryItem> =
        when (sortOrder) {
            LibrarySortOrder.RECENTLY_ADDED -> items.sortedByDescending { it.timestamp.coerceAtLeast(0L) }
            LibrarySortOrder.TITLE -> items.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { normalizeTitleForSort(it.title) })
            LibrarySortOrder.RELEASE_DATE -> items.sortedByDescending { it.year ?: 0 }
        }

    /** Progress ratio from which a movie counts as watched inside the Saved tab. */
    private companion object {
        const val SAVED_WATCHED_RATIO = 0.75f
        const val SAVED_MIN_PROGRESS_MS = 1_000L
    }

    private fun SavedMediaKind.matches(item: LibraryItem): Boolean = when (this) {
        SavedMediaKind.MOVIES -> item.mediaType == MediaType.MOVIE && item.seasonNumber == null && item.episodeNumber == null
        SavedMediaKind.SERIES -> item.mediaType == MediaType.TV_SERIES || item.mediaType == MediaType.ANIME || item.seasonNumber != null || item.episodeNumber != null
    }

    private fun isWatchedForSavedTab(item: LibraryItem, kind: SavedMediaKind): Boolean {
        if (item.isCompleted || item.status == "COMPLETED") return true
        // A series is whole-watched only when the completion rule already flagged it; a single
        // episode crossing the ratio must never complete the series.
        if (kind == SavedMediaKind.SERIES) return false
        return item.durationMs > 0L && item.currentPositionMs.toFloat() / item.durationMs >= SAVED_WATCHED_RATIO
    }

    private fun isWatchingForSavedTab(item: LibraryItem, kind: SavedMediaKind, snapshot: LibrarySnapshot): Boolean {
        if (item.mediaId in snapshot.droppedMediaIds) return false
        if (isWatchedForSavedTab(item, kind)) return false
        return if (kind == SavedMediaKind.SERIES) {
            item.mediaId in snapshot.watchingSeriesIds
        } else {
            item.mediaId in snapshot.activeContinueWatchingIds
        }
    }

    private fun savedItems(snapshot: LibrarySnapshot, kind: SavedMediaKind, filter: SavedFilter): List<LibraryItem> {
        val ofKind = snapshot.allCombined.filter { kind.matches(it) }
        return when (filter) {
            SavedFilter.WATCHING -> ofKind.filter { isWatchingForSavedTab(it, kind, snapshot) }
            SavedFilter.WATCHED -> ofKind.filter { isWatchedForSavedTab(it, kind) && it.mediaId !in snapshot.droppedMediaIds }
            // "Minha lista" is manual-only: queued titles ("Quero ver") of this media kind that are NOT yet watched.
            SavedFilter.WATCHLIST -> snapshot.fromWatchlist.filter { kind.matches(it) && !isWatchedForSavedTab(it, kind) && it.mediaId !in snapshot.droppedMediaIds }
            SavedFilter.FAVORITES -> ofKind.filter { it.isFavorite && it.mediaId !in snapshot.droppedMediaIds }
            SavedFilter.DROPPED -> ofKind.filter { it.mediaId in snapshot.droppedMediaIds }
        }
    }

    private val librarySnapshot: Flow<LibrarySnapshot> = combine(
        _sortOrder,
        libraryDataFlow
    ) { sortOrder, data -> buildLibrarySnapshot(data, sortOrder) }

    /**
     * Badge counts for the Saved tab chips, split by both filter levels so the numbers on screen
     * always match what tapping the chip actually shows.
     */
    data class SavedFilterCounts(
        val byKind: Map<SavedMediaKind, Int>,
        val byFilter: Map<SavedMediaKind, Map<SavedFilter, Int>>
    ) {
        fun kindCount(kind: SavedMediaKind): Int = byKind[kind] ?: 0
        fun filterCount(kind: SavedMediaKind, filter: SavedFilter): Int =
            byFilter[kind]?.get(filter) ?: 0
    }

    val savedFilterCounts: StateFlow<SavedFilterCounts> = librarySnapshot
        .map { snapshot -> computeSavedFilterCounts(snapshot) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            SavedFilterCounts(emptyMap(), emptyMap())
        )

    /** Total unique saved titles (movies + series), independent of the active sub-filter. */
    val totalSavedCount: StateFlow<Int> = librarySnapshot
        .map { snapshot -> snapshot.allCombined.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private fun computeSavedFilterCounts(snapshot: LibrarySnapshot): SavedFilterCounts {
        val byKind = SavedMediaKind.entries.associateWith { candidate ->
            snapshot.allCombined.count { candidate.matches(it) }
        }
        val byFilter = SavedMediaKind.entries.associateWith { candidate ->
            SavedFilter.entries.associateWith { filter ->
                savedItems(snapshot, candidate, filter).size
            }
        }
        return SavedFilterCounts(byKind = byKind, byFilter = byFilter)
    }

    private val savedSelection: Flow<Pair<SavedMediaKind, SavedFilter>> =
        combine(_savedMediaKind, savedFilter) { kind, filter -> kind to filter }

    private val sectionSelection: Flow<Pair<LibrarySection, LibraryFilter>> =
        combine(_selectedSection, _selectedFilter) { section, filter -> section to filter }

    private val pendingState: Flow<Pair<Set<String>, Boolean>> =
        combine(_pendingRemovalIds, _pendingClearHistory) { ids, clear -> ids to clear }

    val items: StateFlow<List<LibraryItem>> = combine(
        savedSelection,
        sectionSelection,
        librarySnapshot,
        pendingState
    ) { (kind, savedFilter), (section, filter), snapshot, (pendingRemovalIds, pendingClearHistory) ->
        val rawList = if (section == LibrarySection.SAVED) {
            savedItems(snapshot, kind, savedFilter)
        } else if (pendingClearHistory && filter == LibraryFilter.HISTORY) {
            emptyList()
        } else {
            when (filter) {
                LibraryFilter.WATCHLIST -> snapshot.fromWatchlist
                LibraryFilter.FAVORITES -> snapshot.allCombined.filter { it.isFavorite }
                LibraryFilter.HISTORY -> snapshot.historyItems
                LibraryFilter.ALL, LibraryFilter.DOWNLOADS -> snapshot.allCombined
                LibraryFilter.WATCHING -> snapshot.allCombined.filter { item ->
                    item.mediaId !in snapshot.droppedMediaIds &&
                        !isWatchedForSavedTab(item, SavedMediaKind.MOVIES) &&
                        if (item.mediaType == MediaType.MOVIE) {
                            item.mediaId in snapshot.activeContinueWatchingIds
                        } else {
                            item.mediaId in snapshot.watchingSeriesIds
                        }
                }
                LibraryFilter.TO_BE_WATCHED -> snapshot.fromWatchlist.filter {
                    it.status == "TO_BE_WATCHED"
                }
                LibraryFilter.COMPLETED -> snapshot.allCombined.filter {
                    it.isCompleted || it.status == "COMPLETED"
                }
            }
        }
        rawList.filter { it.id !in pendingRemovalIds }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedItemIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedItemIds: StateFlow<Set<String>> = _selectedItemIds.asStateFlow()

    private val _isSelectionMode = MutableStateFlow(false)
    val isSelectionMode: StateFlow<Boolean> = _isSelectionMode.asStateFlow()

    fun selectFilter(filter: LibraryFilter) {
        exitSelectionMode()
        _selectedFilter.value = filter
        when (filter) {
            LibraryFilter.DOWNLOADS -> _selectedSection.value = LibrarySection.DOWNLOADS
            LibraryFilter.WATCHLIST, LibraryFilter.FAVORITES, LibraryFilter.TO_BE_WATCHED -> _selectedSection.value = LibrarySection.SAVED
            LibraryFilter.HISTORY, LibraryFilter.WATCHING -> _selectedSection.value = LibrarySection.PLAYLIST
            LibraryFilter.ALL -> {
                if (_selectedSection.value == LibrarySection.DOWNLOADS) {
                    _selectedSection.value = LibrarySection.SAVED
                }
            }
            LibraryFilter.COMPLETED -> {
                if (_selectedSection.value == LibrarySection.DOWNLOADS) {
                    _selectedSection.value = LibrarySection.SAVED
                }
            }
        }
    }

    fun startSelectionMode(initialItemId: String? = null) {
        _isSelectionMode.value = true
        _selectedItemIds.value = if (initialItemId != null) setOf(initialItemId) else emptySet()
    }

    fun exitSelectionMode() {
        _isSelectionMode.value = false
        _selectedItemIds.value = emptySet()
    }

    fun toggleSelection(itemId: String) {
        val current = _selectedItemIds.value
        _selectedItemIds.value = if (itemId in current) current - itemId else current + itemId
    }

    fun selectAllIds(allIds: Set<String>) {
        if (allIds.isEmpty()) return
        val current = _selectedItemIds.value
        if (current.containsAll(allIds)) {
            _selectedItemIds.value = current - allIds
        } else {
            _selectedItemIds.value = current + allIds
        }
    }

    fun selectAll(allItems: List<LibraryItem>) {
        selectAllIds(allItems.map { it.id }.toSet())
    }

    fun deleteSelected(allItems: List<LibraryItem>) {
        val selectedIds = _selectedItemIds.value
        val toRemove = allItems.filter { it.id in selectedIds }
        removeGroupFromCurrentFilter(toRemove)
        exitSelectionMode()
    }

    fun moveToWatching(item: LibraryItem) {
        // "Assistindo" is derived from playback progress, not a list status: the only manual
        // action is queueing the title so it shows up in "Quero ver".
        moveToToBeWatched(item)
    }

    fun moveToToBeWatched(item: LibraryItem) {
        viewModelScope.launch {
            if (item.isWatchlist) {
                repository.updateWatchlistStatus(item.mediaId, "TO_BE_WATCHED")
            } else {
                repository.addToWatchlist(
                    mediaId = item.mediaId,
                    title = item.title,
                    posterUrl = item.posterUrl,
                    backdropUrl = item.backdropUrl,
                    mediaType = item.mediaType.name,
                    rating = item.rating,
                    year = item.year,
                    status = "TO_BE_WATCHED"
                )
            }
        }
    }

    fun moveToBeWatched(item: LibraryItem) = moveToToBeWatched(item)

    fun markAsCompleted(item: LibraryItem) {
        viewModelScope.launch {
            repository.markAsCompleted(item.id)
        }
    }

    /**
     * What the user is looking at when deleting, so removal matches the bucket on screen instead of
     * guessing from the shared filter. The Saved tab carries both levels; other tabs use [Legacy].
     */
    private sealed interface RemovalScope {
        data class Saved(val kind: SavedMediaKind, val filter: SavedFilter) : RemovalScope
        data class Legacy(val filter: LibraryFilter) : RemovalScope
    }

    private fun currentRemovalScope(): RemovalScope =
        if (_selectedSection.value == LibrarySection.SAVED) {
            val kind = _savedMediaKind.value
            RemovalScope.Saved(kind, _savedFilters.value[kind] ?: SavedFilter.defaultFor(kind))
        } else {
            RemovalScope.Legacy(_selectedFilter.value)
        }

    fun removeFromCurrentFilter(item: LibraryItem) {
        removeGroupFromCurrentFilter(listOf(item))
    }

    fun removeGroupFromCurrentFilter(itemsToRemove: List<LibraryItem>): Job =
        removeGroupForScope(itemsToRemove, currentRemovalScope())

    private fun removeGroupForFilter(
        itemsToRemove: List<LibraryItem>,
        filter: LibraryFilter
    ): Job = removeGroupForScope(itemsToRemove, RemovalScope.Legacy(filter))

    private fun removeGroupForScope(
        itemsToRemove: List<LibraryItem>,
        scope: RemovalScope
    ): Job {
        if (itemsToRemove.isEmpty()) return Job().apply { complete() }
        return viewModelScope.launch {
            val mediaIds = itemsToRemove.map { it.mediaId }.distinct()
            val historyIds = itemsToRemove.map { it.id }.distinct()

            when (scope) {
                is RemovalScope.Saved -> removeGroupFromSavedFilter(itemsToRemove, mediaIds, historyIds, scope.filter)
                is RemovalScope.Legacy -> when (scope.filter) {
                    LibraryFilter.WATCHLIST, LibraryFilter.TO_BE_WATCHED -> {
                        repository.removeFromWatchlistBatch(mediaIds)
                    }
                    LibraryFilter.FAVORITES -> {
                        for (item in itemsToRemove) {
                            preferencesRepository.setFavorite(item.mediaId, false)
                        }
                    }
                    LibraryFilter.WATCHING -> {
                        // Dismissing "Assistindo" clears the progress; the manual list is untouched.
                        repository.removeFromHistoryByMediaIdsBatch(mediaIds)
                        repository.removeFromHistoryBatch(historyIds)
                    }
                    LibraryFilter.COMPLETED -> {
                        repository.removeFromHistoryByMediaIdsBatch(mediaIds)
                        repository.removeFromHistoryBatch(historyIds)
                        repository.removeFromWatchlistBatch(mediaIds)
                    }
                    LibraryFilter.HISTORY -> {
                        repository.removeFromHistoryBatch(historyIds)
                        repository.removeFromHistoryByMediaIdsBatch(mediaIds)
                    }
                    LibraryFilter.DOWNLOADS -> {
                        for (item in itemsToRemove) {
                            downloadRepository.removeDownload(item.id)
                        }
                    }
                    LibraryFilter.ALL -> {
                        repository.removeFromWatchlistBatch(mediaIds)
                        repository.removeFromHistoryByMediaIdsBatch(mediaIds)
                        repository.removeFromHistoryBatch(historyIds)
                        for (item in itemsToRemove) {
                            if (item.isFavorite) {
                                preferencesRepository.setFavorite(item.mediaId, false)
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Removal semantics per Saved bucket:
     * - Watchlist: leaves the manual list only.
     * - Favoritos: only unfavorites.
     * - Assistindo: undoes progress (derived state), leaving the manual list untouched.
     * - Concluído: fully forgets the title (progress + list), matching the old behaviour.
     */
    private suspend fun removeGroupFromSavedFilter(
        itemsToRemove: List<LibraryItem>,
        mediaIds: List<String>,
        historyIds: List<String>,
        filter: SavedFilter
    ) {
        when (filter) {
            SavedFilter.WATCHLIST -> repository.removeFromWatchlistBatch(mediaIds)
            SavedFilter.FAVORITES -> {
                for (item in itemsToRemove) {
                    preferencesRepository.setFavorite(item.mediaId, false)
                }
            }
            SavedFilter.WATCHING -> {
                // Clearing "Assistindo" only undoes progress; the manual list stays as the user set it.
                repository.removeFromHistoryByMediaIdsBatch(mediaIds)
                repository.removeFromHistoryBatch(historyIds)
            }
            SavedFilter.WATCHED -> {
                repository.removeFromHistoryByMediaIdsBatch(mediaIds)
                repository.removeFromHistoryBatch(historyIds)
                repository.removeFromWatchlistBatch(mediaIds)
            }
            SavedFilter.DROPPED -> {
                for (item in itemsToRemove) {
                    repository.restoreSeries(item.mediaId)
                }
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    private data class RemovalUndoPayload(
        val removedItemIds: Set<String>,
        val watchlistSnapshots: List<com.catflix.data.local.WatchlistEntity>,
        val historySnapshots: List<com.catflix.data.local.PlaybackHistoryEntity>,
        val favoriteMediaIdsToRestore: List<String>
    )

    private fun captureRemovalUndoPayload(
        itemsToRemove: List<LibraryItem>,
        scope: RemovalScope
    ): RemovalUndoPayload {
        val removedItemIds = itemsToRemove.map { it.id }.toSet()
        val watchlistSnapshots = itemsToRemove.filter { it.isWatchlist }.map { item ->
            com.catflix.data.local.WatchlistEntity(
                mediaId = item.mediaId,
                profileId = "default_user",
                title = item.title,
                posterUrl = item.posterUrl,
                backdropUrl = item.backdropUrl,
                mediaType = item.mediaType.name,
                rating = item.rating,
                year = item.year,
                status = item.status,
                addedTimestamp = item.timestamp
            )
        }
        val currentHistoryMap = historyMap.value
        val historySnapshots = itemsToRemove.filter { it.isHistory }.map { item ->
            currentHistoryMap[item.mediaId] ?: com.catflix.data.local.PlaybackHistoryEntity(
                id = item.id,
                mediaId = item.mediaId,
                title = item.title,
                episodeTitle = item.episodeTitle,
                seasonNumber = item.seasonNumber,
                episodeNumber = item.episodeNumber,
                posterUrl = item.posterUrl,
                backdropUrl = item.backdropUrl,
                currentPositionMs = item.currentPositionMs,
                durationMs = item.durationMs,
                lastWatchedTimestamp = item.timestamp,
                isCompleted = item.isCompleted,
                provider = item.provider,
                mediaType = item.mediaType.name,
                episodeData = item.episodeData
            )
        }
        val favoriteMediaIdsToRestore = when (scope) {
            is RemovalScope.Saved ->
                if (scope.filter == SavedFilter.FAVORITES) {
                    itemsToRemove.filter { it.isFavorite }.map { it.mediaId }
                } else {
                    emptyList()
                }
            is RemovalScope.Legacy ->
                if (scope.filter == LibraryFilter.FAVORITES || scope.filter == LibraryFilter.ALL) {
                    itemsToRemove.filter { it.isFavorite }.map { it.mediaId }
                } else {
                    emptyList()
                }
        }
        return RemovalUndoPayload(
            removedItemIds = removedItemIds,
            watchlistSnapshots = watchlistSnapshots,
            historySnapshots = historySnapshots,
            favoriteMediaIdsToRestore = favoriteMediaIdsToRestore
        )
    }

    private suspend fun restoreRemovalPayload(payload: RemovalUndoPayload) {
        if (payload.watchlistSnapshots.isNotEmpty()) {
            repository.insertWatchlistBatch(payload.watchlistSnapshots)
        }
        if (payload.historySnapshots.isNotEmpty()) {
            repository.insertPlaybackHistoryBatch(payload.historySnapshots)
        }
        if (payload.favoriteMediaIdsToRestore.isNotEmpty()) {
            preferencesRepository.setFavoritesBatch(payload.favoriteMediaIdsToRestore, true)
        }
    }

    fun requestRemoveFromCurrentFilterWithUndo(
        itemsToRemove: List<LibraryItem>,
        visibleIdsInOrder: List<String> = emptyList(),
        reduceMotion: Boolean = false,
        onUndoAvailable: (undoAction: () -> Unit) -> Unit
    ) {
        if (itemsToRemove.isEmpty()) return

        val capturedScope = currentRemovalScope()
        val payload = captureRemovalUndoPayload(itemsToRemove, capturedScope)
        val removedItemIds = payload.removedItemIds
        val txId = ++savedRemovalTxCounter
        val staggers = if (reduceMotion) {
            removedItemIds.associateWith { 0L }
        } else {
            computeBatchExitStaggers(removedItemIds, visibleIdsInOrder)
        }
        val maxStagger = if (reduceMotion) 0L else maxVisibleExitStaggerMs(staggers)
        val handoffDelay = if (reduceMotion) 0L else QuietRecedeMotionTokens.DialogHandoffMs
        val commitOffset = if (reduceMotion) {
            QuietRecedeMotionTokens.ReduceMotionFadeMs.toLong()
        } else {
            QuietRecedeMotionTokens.ReflowCommitOffsetMs
        }

        _savedRemovalStates.update { state ->
            state + removedItemIds.associateWith { ItemRemovalVisualState.Exiting(txId, staggers[it] ?: 0L) }
        }

        viewModelScope.launch {
            delay(handoffDelay + maxStagger + commitOffset)

            _pendingRemovalIds.update { it + removedItemIds }
            _savedRemovalStates.update { state ->
                state.filterValues { (it as? ItemRemovalVisualState.Exiting)?.transactionId != txId }
            }

            pendingDeletionJob?.cancel()
            val deletionJob = removeGroupForScope(itemsToRemove, capturedScope)
            pendingDeletionJob = deletionJob

            pendingTimeoutJob?.cancel()
            val timeoutJob = viewModelScope.launch {
                delay(6000L)
                _pendingRemovalIds.update { it - removedItemIds }
            }
            pendingTimeoutJob = timeoutJob

            onUndoAvailable {
                deletionJob.cancel()
                timeoutJob.cancel()
                val restoreTxId = ++savedRemovalTxCounter
                val restoreStaggers = if (reduceMotion) {
                    removedItemIds.associateWith { 0L }
                } else {
                    computeBatchExitStaggers(
                        targetIds = removedItemIds,
                        visibleIdsInOrder = visibleIdsInOrder,
                        perItemCapMs = 12L,
                        totalBudgetMs = 36L
                    )
                }
                viewModelScope.launch {
                    _savedRemovalStates.update { state ->
                        state + removedItemIds.associateWith {
                            ItemRemovalVisualState.Restoring(restoreTxId, restoreStaggers[it] ?: 0L)
                        }
                    }
                    _pendingRemovalIds.update { it - removedItemIds }
                    restoreRemovalPayload(payload)
                    delay(QuietRecedeMotionTokens.RestoreCleanupDelayMs + 36L)
                    _savedRemovalStates.update { state ->
                        state.filterValues { (it as? ItemRemovalVisualState.Restoring)?.transactionId != restoreTxId }
                    }
                }
            }
        }
    }

    fun removeFromCurrentFilterWithUndo(
        itemsToRemove: List<LibraryItem>,
        onUndoAvailable: (undoAction: () -> Unit) -> Unit
    ) {
        if (itemsToRemove.isEmpty()) return

        val capturedScope = currentRemovalScope()
        val payload = captureRemovalUndoPayload(itemsToRemove, capturedScope)
        val removedItemIds = payload.removedItemIds

        // 1. Immediately reflect deletion in UI state so items disappear without any UI lag
        _pendingRemovalIds.update { it + removedItemIds }

        // 2. Launch DB deletion and save the Job
        pendingDeletionJob?.cancel()
        val deletionJob = removeGroupForScope(itemsToRemove, capturedScope)
        pendingDeletionJob = deletionJob

        // 3. Register undo action
        onUndoAvailable {
            // Cancel pending deletion job if still executing to prevent delete-after-restore race
            deletionJob.cancel()
            pendingTimeoutJob?.cancel()

            viewModelScope.launch {
                // Immediately restore to UI state
                _pendingRemovalIds.update { it - removedItemIds }

                // Restore database entities
                restoreRemovalPayload(payload)
            }
        }

        // 4. Auto-clean pending removal IDs after timeout once deletion has settled
        pendingTimeoutJob?.cancel()
        pendingTimeoutJob = viewModelScope.launch {
            delay(6000L)
            _pendingRemovalIds.update { it - removedItemIds }
        }
    }

    fun clearHistoryWithUndo(
        onUndoAvailable: (undoAction: () -> Unit) -> Unit
    ) {
        val historySnapshots = historyMap.value.values.toList()
        _pendingClearHistory.value = true
        val clearJob = viewModelScope.launch {
            repository.clearHistory()
        }
        onUndoAvailable {
            clearJob.cancel()
            viewModelScope.launch {
                _pendingClearHistory.value = false
                if (historySnapshots.isNotEmpty()) {
                    repository.insertPlaybackHistoryBatch(historySnapshots)
                }
            }
        }
    }

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            _isRefreshing.value = true
            delay(500L)
            _isRefreshing.value = false
        }
    }
}


private fun normalizeTitleForSort(rawTitle: String): String {
    val trimmed = rawTitle.trim()
    val lower = trimmed.lowercase()
    return when {
        lower.startsWith("the ") -> trimmed.substring(4).trimStart()
        lower.startsWith("a ") -> trimmed.substring(2).trimStart()
        lower.startsWith("an ") -> trimmed.substring(3).trimStart()
        else -> trimmed
    }
}
