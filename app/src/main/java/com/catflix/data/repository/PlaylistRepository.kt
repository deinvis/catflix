package com.catflix.data.repository

import android.content.Context
import com.catflix.R
import com.catflix.core.model.MediaType
import com.catflix.data.local.AppDatabase
import com.catflix.data.local.PlaybackHistoryDao
import com.catflix.data.local.PlaybackHistoryEntity
import com.catflix.data.local.WatchlistDao
import com.catflix.data.local.WatchlistEntity
import com.catflix.data.preferences.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

@Serializable
data class PlaylistItem(
    val mediaId: String,
    val title: String,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val isTvSeries: Boolean = false,
    val year: Int? = null,
    val durationMinutes: Int? = null,
    val provider: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val episodeTitle: String? = null,
    val episodeData: String? = null,
    /** True while a favorite still has no metadata resolved; rendered as a loading placeholder. */
    val isMetadataPending: Boolean = false
) {
    val uniqueKey: String
        get() = when {
            episodeData != null -> "${mediaId}_${episodeData}"
            seasonNumber != null && episodeNumber != null -> "${mediaId}_s${seasonNumber}e${episodeNumber}"
            else -> mediaId
        }
}

@Serializable
data class Playlist(
    val id: String,
    val title: String,
    val items: List<PlaylistItem> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val lastPlayedAt: Long = 0L,
    val isSystem: Boolean = false,
    val isDeleted: Boolean = false,
    val clientUpdatedAtMs: Long = System.currentTimeMillis()
)

class PlaylistRepository private constructor(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jsonStore = com.catflix.data.local.AtomicJsonStore(
        file = File(context.filesDir, "user_playlists.json"),
        serializer = kotlinx.serialization.builtins.ListSerializer(Playlist.serializer()),
        default = emptyList<Playlist>()
    )

    private val db = AppDatabase.getInstance(context)
    private val libraryRepository = LibraryRepository.getInstance(context)
    private val preferencesRepository = PreferencesRepository.getInstance(context)

    private val stateLock = Any()
    private val _rawPlaylists = MutableStateFlow<List<Playlist>>(emptyList())
    private val _userPlaylists = MutableStateFlow<List<Playlist>>(emptyList())
    val userPlaylists: StateFlow<List<Playlist>> = _userPlaylists.asStateFlow()

    private inline fun updatePlaylistsState(transform: (List<Playlist>) -> List<Playlist>): List<Playlist> {
        return synchronized(stateLock) {
            val nextRaw = transform(_rawPlaylists.value)
            _rawPlaylists.value = nextRaw
            _userPlaylists.value = nextRaw.filterNot { it.isDeleted }
            nextRaw
        }
    }

    @Volatile
    private var isDiskLoaded = false

    init {
        loadUserPlaylists()
    }

    private fun loadUserPlaylists() {
        scope.launch {
            awaitLoaded()
        }
    }

    suspend fun awaitLoaded(): List<Playlist> {
        if (isDiskLoaded && _rawPlaylists.value.isNotEmpty()) return _userPlaylists.value
        try {
            val parsed = jsonStore.read()
            updatePlaylistsState { current ->
                if (current.isEmpty()) {
                    parsed
                } else {
                    val currentIds = current.map { it.id }.toSet()
                    val missingFromMemory = parsed.filterNot { it.id in currentIds }
                    current + missingFromMemory
                }
            }
            isDiskLoaded = true
        } catch (_: Exception) {
            isDiskLoaded = true
        }
        return _userPlaylists.value
    }

    /**
     * Unified stream of playlists combining built-in smart playlists (Watchlist, Continue Watching, Favorites)
     * with user-created custom playlists.
     */
    /** Metadata resolved on demand for favorited titles that exist in no local table. */
    private val _favoriteMetadata = MutableStateFlow<Map<String, PlaylistItem>>(emptyMap())
    private val favoriteEnrichRequested = java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * Resolves art/title/runtime for favorites that are not present in the watchlist or history.
     * Called when the Favorites list is actually opened, so no background network traffic happens
     * for users who never open it. Resolved entries are memoized (and TMDB keeps its disk cache).
     */
    fun enrichFavoriteMetadata() {
        if (!favoriteEnrichRequested.compareAndSet(false, true)) return
        scope.launch {
            try {
                val favoriteIds = preferencesRepository.favoriteMediaIds.first()
                if (favoriteIds.isEmpty()) return@launch
                val known = _favoriteMetadata.value.keys
                val pending = favoriteIds.filterNot { it in known }
                if (pending.isEmpty()) return@launch
                val client = com.catflix.core.network.DohDns.metadataClient
                for (mediaId in pending) {
                    try {
                        val enriched = com.catflix.core.util.TmdbBridge.getCachedEnrichedDetails(mediaId, isTv = false)
                            ?: com.catflix.core.util.TmdbBridge.getCachedEnrichedDetails(mediaId, isTv = true)
                            ?: com.catflix.core.util.TmdbBridge.fetchEnrichedDetails(
                                client = client,
                                tmdbId = mediaId,
                                isTv = false,
                                providerName = "tmdb"
                            )
                            ?: com.catflix.core.util.TmdbBridge.fetchEnrichedDetails(
                                client = client,
                                tmdbId = mediaId,
                                isTv = true,
                                providerName = "tmdb"
                            )
                            ?: continue
                        val isTv = enriched.seasonNumbers.isNotEmpty()
                        val item = PlaylistItem(
                            mediaId = mediaId,
                            title = enriched.title.replace('+', ' ').trim(),
                            posterUrl = enriched.posterUrl,
                            backdropUrl = enriched.backdropUrl,
                            isTvSeries = isTv,
                            year = enriched.year,
                            durationMinutes = enriched.runtimeMinutes
                                ?: parseRuntimeMinutes(enriched.duration)
                        )
                        if (item.title.isNotBlank()) {
                            _favoriteMetadata.value = _favoriteMetadata.value + (mediaId to item)
                        }
                    } catch (_: Exception) {
                    }
                }
            } catch (_: Exception) {
            } finally {
                favoriteEnrichRequested.set(false)
            }
        }
    }

    /** Parses TMDB runtimes such as "45m", "2h 10m" or a bare minute count. */
    private fun parseRuntimeMinutes(raw: String?): Int? {
        if (raw.isNullOrBlank()) return null
        val hours = Regex("""(\d+)\s*h""").find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        val minutes = Regex("""(\d+)\s*m""").find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        val total = hours * 60 + minutes
        if (total > 0) return total
        return raw.filter { it.isDigit() }.toIntOrNull()?.takeIf { it > 0 }
    }

    val allPlaylists: Flow<List<Playlist>> = combine(
        libraryRepository.watchlist,
        libraryRepository.continueWatching,
        preferencesRepository.favoriteMediaIds,
        _userPlaylists,
        _favoriteMetadata
    ) { watchlists, continueWatching, favoriteIds, userLists, favoriteMetadata ->
        val result = mutableListOf<Playlist>()

        // 1. User playlists first if any exist
        result.addAll(userLists.filterNot { it.isDeleted })

        // 2. Watchlist playlist (if items exist)
        if (watchlists.isNotEmpty()) {
            val items = watchlists.map { w ->
                val isTv = w.mediaType.equals("TV_SERIES", ignoreCase = true) || w.mediaType.equals("ANIME", ignoreCase = true)
                PlaylistItem(
                    mediaId = w.mediaId,
                    title = w.title.replace('+', ' ').trim(),
                    posterUrl = w.posterUrl,
                    backdropUrl = w.backdropUrl,
                    isTvSeries = isTv,
                    year = w.year
                )
            }
            result.add(
                Playlist(
                    id = "system_watchlist",
                    title = context.getString(R.string.library_system_watchlist),
                    items = items,
                    createdAt = watchlists.firstOrNull()?.addedTimestamp ?: 0L,
                    isSystem = true
                )
            )
        }

        // 3. Continue Watching playlist (if history exists)
        if (continueWatching.isNotEmpty()) {
            val items = continueWatching.distinctBy { it.mediaId }.map { h ->
                val isTv = h.seasonNumber != null || h.episodeNumber != null || h.mediaType?.contains("tv", ignoreCase = true) == true
                PlaylistItem(
                    mediaId = h.mediaId,
                    title = h.title.replace('+', ' ').trim(),
                    posterUrl = h.posterUrl,
                    backdropUrl = h.backdropUrl,
                    isTvSeries = isTv,
                    seasonNumber = h.seasonNumber,
                    episodeNumber = h.episodeNumber,
                    episodeTitle = h.episodeTitle?.replace('+', ' ')?.trim(),
                    provider = h.provider,
                    episodeData = h.episodeData
                )
            }
            result.add(
                Playlist(
                    id = "system_continue_watching",
                    title = context.getString(R.string.library_system_continue),
                    items = items,
                    createdAt = continueWatching.firstOrNull()?.lastWatchedTimestamp ?: 0L,
                    lastPlayedAt = continueWatching.firstOrNull()?.lastWatchedTimestamp ?: 0L,
                    isSystem = true
                )
            )
        }

        // 4. Favorites playlist: every hearted title, regardless of where its metadata lives.
        // Watchlist rows win, then playback history, then metadata resolved on demand from TMDB.
        // Favorites whose metadata is still unknown are kept in the list as loading placeholders
        // so both devices always show the same count.
        if (favoriteIds.isNotEmpty()) {
            val watchlistById = watchlists.associateBy { it.mediaId }
            val historyById = continueWatching.associateBy { it.mediaId }
            val favItems = favoriteIds.mapNotNull { mediaId ->
                val w = watchlistById[mediaId]
                if (w != null) {
                    val isTv = w.mediaType.equals("TV_SERIES", ignoreCase = true) || w.mediaType.equals("ANIME", ignoreCase = true)
                    return@mapNotNull PlaylistItem(
                        mediaId = w.mediaId,
                        title = w.title.replace('+', ' ').trim(),
                        posterUrl = w.posterUrl,
                        backdropUrl = w.backdropUrl,
                        isTvSeries = isTv,
                        year = w.year
                    )
                }
                val h = historyById[mediaId]
                if (h != null) {
                    val isTv = h.seasonNumber != null || h.episodeNumber != null ||
                        h.mediaType?.contains("tv", ignoreCase = true) == true
                    return@mapNotNull PlaylistItem(
                        mediaId = h.mediaId,
                        title = h.title.replace('+', ' ').trim(),
                        posterUrl = h.posterUrl,
                        backdropUrl = h.backdropUrl,
                        isTvSeries = isTv,
                        year = null
                    )
                }
                favoriteMetadata[mediaId] ?: PlaylistItem(
                    mediaId = mediaId,
                    title = "",
                    isMetadataPending = true
                )
            }
            if (favItems.isNotEmpty()) {
                result.add(
                    Playlist(
                        id = "system_favorites",
                        title = context.getString(R.string.library_system_favorites),
                        items = favItems,
                        isSystem = true
                    )
                )
            }
        }

        // Sort: most recently played first; if none played, most recently created
        result.sortedWith(
            compareByDescending<Playlist> { it.lastPlayedAt }
                .thenByDescending { it.createdAt }
        )
    }

    fun createPlaylist(title: String, initialItems: List<PlaylistItem> = emptyList(), syncToRemote: Boolean = true): Playlist {
        val cleanTitle = title.replace('+', ' ').trim().ifBlank { context.getString(R.string.library_new_playlist) }
        val cleanedInitialItems = initialItems.map {
            it.copy(title = it.title.replace('+', ' ').trim(), episodeTitle = it.episodeTitle?.replace('+', ' ')?.trim())
        }
        val now = System.currentTimeMillis()
        val newPlaylist = Playlist(
            id = UUID.randomUUID().toString(),
            title = cleanTitle,
            items = cleanedInitialItems,
            createdAt = now,
            clientUpdatedAtMs = now
        )
        updatePlaylistsState { current ->
            if (current.any { it.id == newPlaylist.id }) current else listOf(newPlaylist) + current
        }
        scope.launch {
            try {
                jsonStore.update { diskList ->
                    if (diskList.any { it.id == newPlaylist.id }) diskList else listOf(newPlaylist) + diskList
                }
                if (syncToRemote) {
                    com.catflix.data.sync.MediaSyncManager.getInstance(context).notifyPlaylistsChanged()
                }
                com.catflix.data.sync.supabase.SupabaseSyncManager.getInstance(context).scheduleSync()
            } catch (_: Exception) {}
        }
        return newPlaylist
    }

    /** Built-in playlists (watchlist, continue watching, favorites) are fixed and cannot be deleted. */
    fun deletePlaylist(playlistId: String) {
        if (playlistId.startsWith("system_")) return
        val now = System.currentTimeMillis()
        updatePlaylistsState { current ->
            current.map {
                if (it.id == playlistId) {
                    it.copy(isDeleted = true, clientUpdatedAtMs = maxOf(now, it.clientUpdatedAtMs + 1L))
                } else it
            }
        }
        scope.launch {
            try {
                jsonStore.update { diskList ->
                    diskList.map {
                        if (it.id == playlistId) {
                            it.copy(isDeleted = true, clientUpdatedAtMs = maxOf(now, it.clientUpdatedAtMs + 1L))
                        } else it
                    }
                }
                com.catflix.data.sync.supabase.SupabaseSyncManager.getInstance(context).scheduleSync()
            } catch (_: Exception) {}
        }
    }

    /** Renames a user-created playlist and propagates the change to cloud sync. */
    fun renamePlaylist(playlistId: String, newTitle: String) {
        if (playlistId.startsWith("system_")) return
        val cleanTitle = newTitle.replace('+', ' ').trim().takeIf { it.isNotEmpty() } ?: return
        val now = System.currentTimeMillis()
        updatePlaylistsState { current ->
            current.map {
                if (it.id == playlistId && !it.isDeleted) {
                    it.copy(title = cleanTitle, clientUpdatedAtMs = maxOf(now, it.clientUpdatedAtMs + 1L))
                } else it
            }
        }
        scope.launch {
            try {
                jsonStore.update { diskList ->
                    diskList.map {
                        if (it.id == playlistId && !it.isDeleted) {
                            it.copy(title = cleanTitle, clientUpdatedAtMs = maxOf(now, it.clientUpdatedAtMs + 1L))
                        } else it
                    }
                }
                com.catflix.data.sync.supabase.SupabaseSyncManager.getInstance(context).scheduleSync()
            } catch (_: Exception) {}
        }
    }

    /** Removes every item from a user-created playlist while keeping the playlist itself. */
    fun clearPlaylist(playlistId: String) {
        if (playlistId.startsWith("system_")) return
        val now = System.currentTimeMillis()
        updatePlaylistsState { current ->
            current.map {
                if (it.id == playlistId && !it.isDeleted) {
                    it.copy(items = emptyList(), clientUpdatedAtMs = maxOf(now, it.clientUpdatedAtMs + 1L))
                } else it
            }
        }
        scope.launch {
            try {
                jsonStore.update { diskList ->
                    diskList.map {
                        if (it.id == playlistId && !it.isDeleted) {
                            it.copy(items = emptyList(), clientUpdatedAtMs = maxOf(now, it.clientUpdatedAtMs + 1L))
                        } else it
                    }
                }
                com.catflix.data.sync.MediaSyncManager.getInstance(context).notifyPlaylistsChanged()
                com.catflix.data.sync.supabase.SupabaseSyncManager.getInstance(context).scheduleSync()
            } catch (_: Exception) {}
        }
    }

    fun addItemToPlaylist(playlistId: String, item: PlaylistItem, syncToRemote: Boolean = true) {
        val now = System.currentTimeMillis()
        val cleanItem = item.copy(
            title = item.title.replace('+', ' ').trim(),
            episodeTitle = item.episodeTitle?.replace('+', ' ')?.trim()
        )
        updatePlaylistsState { list ->
            list.map { pl ->
                if (pl.id == playlistId) {
                    val existing = pl.items.find { it.uniqueKey == cleanItem.uniqueKey }
                    val mergedItem = if (existing != null) {
                        cleanItem.copy(
                            posterUrl = cleanItem.posterUrl ?: existing.posterUrl,
                            backdropUrl = cleanItem.backdropUrl ?: existing.backdropUrl
                        )
                    } else cleanItem
                    val filtered = pl.items.filterNot { it.uniqueKey == cleanItem.uniqueKey }
                    pl.copy(
                        items = listOf(mergedItem) + filtered,
                        isDeleted = false,
                        clientUpdatedAtMs = maxOf(now, pl.clientUpdatedAtMs + 1L)
                    )
                } else pl
            }
        }
        scope.launch {
            try {
                jsonStore.update { diskList ->
                    diskList.map { pl ->
                        if (pl.id == playlistId) {
                            val existing = pl.items.find { it.uniqueKey == cleanItem.uniqueKey }
                            val mergedItem = if (existing != null) {
                                cleanItem.copy(
                                    posterUrl = cleanItem.posterUrl ?: existing.posterUrl,
                                    backdropUrl = cleanItem.backdropUrl ?: existing.backdropUrl
                                )
                            } else cleanItem
                            val filtered = pl.items.filterNot { it.uniqueKey == cleanItem.uniqueKey }
                            pl.copy(
                                items = listOf(mergedItem) + filtered,
                                isDeleted = false,
                                clientUpdatedAtMs = maxOf(now, pl.clientUpdatedAtMs + 1L)
                            )
                        } else pl
                    }
                }
                if (syncToRemote) {
                    com.catflix.data.sync.MediaSyncManager.getInstance(context).notifyPlaylistsChanged()
                }
                com.catflix.data.sync.supabase.SupabaseSyncManager.getInstance(context).scheduleSync()
            } catch (_: Exception) {}
        }
    }

    fun removeItemFromPlaylist(playlistId: String, itemKey: String) {
        val now = System.currentTimeMillis()
        val cleanKey = itemKey.trim()
        updatePlaylistsState { list ->
            list.map { pl ->
                if (pl.id == playlistId) {
                    pl.copy(
                        items = pl.items.filterNot { it.uniqueKey == cleanKey || it.mediaId == cleanKey },
                        clientUpdatedAtMs = maxOf(now, pl.clientUpdatedAtMs + 1L)
                    )
                } else pl
            }
        }
        scope.launch {
            try {
                jsonStore.update { diskList ->
                    diskList.map { pl ->
                        if (pl.id == playlistId) {
                            pl.copy(
                                items = pl.items.filterNot { it.uniqueKey == cleanKey || it.mediaId == cleanKey },
                                clientUpdatedAtMs = maxOf(now, pl.clientUpdatedAtMs + 1L)
                            )
                        } else pl
                    }
                }
                com.catflix.data.sync.MediaSyncManager.getInstance(context).notifyPlaylistsChanged()
                com.catflix.data.sync.supabase.SupabaseSyncManager.getInstance(context).scheduleSync()
            } catch (_: Exception) {}
        }
    }

    fun updateLastPlayed(playlistId: String) {
        val now = System.currentTimeMillis()
        updatePlaylistsState { list ->
            list.map {
                if (it.id == playlistId) {
                    it.copy(lastPlayedAt = now, clientUpdatedAtMs = maxOf(now, it.clientUpdatedAtMs + 1L))
                } else it
            }
        }
        scope.launch {
            try {
                jsonStore.update { diskList ->
                    diskList.map {
                        if (it.id == playlistId) {
                            it.copy(lastPlayedAt = now, clientUpdatedAtMs = maxOf(now, it.clientUpdatedAtMs + 1L))
                        } else it
                    }
                }
                com.catflix.data.sync.supabase.SupabaseSyncManager.getInstance(context).scheduleSync()
            } catch (_: Exception) {}
        }
    }

    /**
     * Returns all user-created custom playlists.
     */
    fun getUserPlaylists(): List<Playlist> = _userPlaylists.value

    suspend fun getAllPlaylistsIncludingDeleted(): List<Playlist> {
        awaitLoaded()
        return _rawPlaylists.value
    }

    suspend fun mergeRemotePlaylists(remotePlaylists: List<com.catflix.core.sync.supabase.CloudPlaylist>) {
        if (remotePlaylists.isEmpty()) return
        awaitLoaded()
        val jsonParser = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val updatedRaw = updatePlaylistsState { localList ->
            val localMap = localList.associateBy { it.id }.toMutableMap()
            for (remote in remotePlaylists) {
                val existing = localMap[remote.playlistId]
                val remoteWins = existing == null ||
                    remote.clientUpdatedAtMs > existing.clientUpdatedAtMs ||
                    (remote.clientUpdatedAtMs == existing.clientUpdatedAtMs && !existing.isDeleted && remote.isDeleted)
                if (remoteWins) {
                    val parsedItems = try {
                        jsonParser.decodeFromString<List<PlaylistItem>>(remote.itemsJson)
                    } catch (_: Exception) {
                        emptyList()
                    }
                    localMap[remote.playlistId] = Playlist(
                        id = remote.playlistId,
                        title = remote.title,
                        items = parsedItems,
                        createdAt = remote.createdAtMs,
                        lastPlayedAt = remote.lastPlayedAtMs,
                        isSystem = remote.isSystem,
                        isDeleted = remote.isDeleted,
                        clientUpdatedAtMs = remote.clientUpdatedAtMs
                    )
                }
            }
            localMap.values.toList()
        }
        try {
            jsonStore.write(updatedRaw)
        } catch (_: Exception) {}
    }

    /**
     * Backfills missing poster/backdrop artwork across all user playlists for items matching [mediaId] or [title].
     */
    suspend fun backfillItemArtwork(
        mediaId: String,
        title: String,
        posterUrl: String,
        backdropUrl: String?,
        year: Int? = null
    ) {
        if (posterUrl.isBlank()) return
        val normTitle = title.replace('+', ' ').trim().lowercase()
        var changed = false
        updatePlaylistsState { list ->
            list.map { pl ->
                var plChanged = false
                val updatedItems = pl.items.map { item ->
                    val matches = item.mediaId == mediaId || item.title.trim().lowercase() == normTitle
                    if (matches && (item.posterUrl.isNullOrBlank() || item.backdropUrl.isNullOrBlank())) {
                        plChanged = true
                        changed = true
                        item.copy(
                            posterUrl = item.posterUrl?.takeIf { it.isNotBlank() } ?: posterUrl,
                            backdropUrl = item.backdropUrl?.takeIf { it.isNotBlank() } ?: backdropUrl ?: posterUrl,
                            year = item.year ?: year
                        )
                    } else {
                        item
                    }
                }
                if (plChanged) pl.copy(items = updatedItems) else pl
            }
        }
        if (changed) {
            try {
                jsonStore.update { diskList ->
                    diskList.map { pl ->
                        val updatedItems = pl.items.map { item ->
                            val matches = item.mediaId == mediaId || item.title.trim().lowercase() == normTitle
                            if (matches && (item.posterUrl.isNullOrBlank() || item.backdropUrl.isNullOrBlank())) {
                                item.copy(
                                    posterUrl = item.posterUrl?.takeIf { it.isNotBlank() } ?: posterUrl,
                                    backdropUrl = item.backdropUrl?.takeIf { it.isNotBlank() } ?: backdropUrl ?: posterUrl,
                                    year = item.year ?: year
                                )
                            } else {
                                item
                            }
                        }
                        pl.copy(items = updatedItems)
                    }
                }
            } catch (_: Exception) {}
        }
    }

    /**
     * Restores playlists from a configuration snapshot, preserving existing unique entries or updating older ones.
     */
    suspend fun restorePlaylists(playlists: List<Playlist>) {
        if (playlists.isEmpty()) return
        awaitLoaded()
        val now = System.currentTimeMillis()
        val updatedRaw = updatePlaylistsState { current ->
            val localMap = current.associateBy { it.id }.toMutableMap()
            for (incoming in playlists) {
                val existing = localMap[incoming.id]
                val updatedIncoming = incoming.copy(
                    isDeleted = false,
                    clientUpdatedAtMs = if (incoming.clientUpdatedAtMs > 0L) maxOf(incoming.clientUpdatedAtMs, now) else now
                )
                if (existing == null || updatedIncoming.clientUpdatedAtMs >= existing.clientUpdatedAtMs) {
                    localMap[incoming.id] = updatedIncoming
                }
            }
            localMap.values.toList()
        }
        try {
            jsonStore.write(updatedRaw)
            com.catflix.data.sync.supabase.SupabaseSyncManager.getInstance(context).scheduleSync()
        } catch (_: Exception) {}
    }

    companion object {
        @Volatile
        private var instance: PlaylistRepository? = null

        fun getInstance(context: Context): PlaylistRepository {
            return instance ?: synchronized(this) {
                instance ?: PlaylistRepository(context.applicationContext).also { instance = it }
            }
        }

        fun resetForTesting() {
            instance = null
        }
    }
}
