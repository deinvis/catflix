package com.catflix.data.repository

import android.content.Context
import com.catflix.core.model.EpisodeItem
import com.catflix.core.model.MediaDetail
import com.catflix.core.model.MediaItem
import com.catflix.core.model.MediaType
import com.catflix.data.local.AppDatabase
import com.catflix.data.local.PlaybackHistoryDao
import com.catflix.data.local.PlaybackHistoryEntity
import com.catflix.data.local.WatchlistDao
import com.catflix.data.local.WatchlistEntity
import com.catflix.data.profile.ProfileManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryRepository(
    private val watchlistDao: WatchlistDao,
    private val playbackHistoryDao: PlaybackHistoryDao,
    private val droppedMediaDao: com.catflix.data.local.DroppedMediaDao,
    private val profileManager: ProfileManager? = null,
    private val syncManagerProvider: (() -> com.catflix.data.sync.MediaSyncManager)? = null,
    private val supabaseSyncManagerProvider: (() -> com.catflix.data.sync.supabase.SupabaseSyncManager)? = null
) {
    private val resolverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun notifyCloudSync() {
        supabaseSyncManagerProvider?.invoke()?.scheduleSync()
    }

    val droppedMediaIds: Flow<List<String>> =
        profileManager?.activeProfile?.flatMapLatest { profile ->
            droppedMediaDao.observeDroppedMediaIds(profile.id.ifBlank { "default_user" })
        } ?: droppedMediaDao.observeDroppedMediaIds("default_user")

    fun observeIsDropped(mediaId: String): Flow<Boolean> =
        profileManager?.activeProfile?.flatMapLatest { profile ->
            droppedMediaDao.observeDropped(mediaId, profile.id.ifBlank { "default_user" })
                .map { it?.isDropped == true && !it.isDeleted }
        } ?: droppedMediaDao.observeDropped(mediaId, "default_user")
            .map { it?.isDropped == true && !it.isDeleted }

    suspend fun dropSeries(mediaId: String) {
        val profileId = currentProfileId()
        val now = System.currentTimeMillis()
        droppedMediaDao.upsert(
            com.catflix.data.local.DroppedMediaEntity(
                mediaId = mediaId,
                profileId = profileId,
                isDropped = true,
                isDirty = true,
                isDeleted = false,
                clientUpdatedAtMs = now
            )
        )
        notifyCloudSync()
    }

    suspend fun restoreSeries(mediaId: String) {
        val profileId = currentProfileId()
        val now = System.currentTimeMillis()
        droppedMediaDao.markDeleted(mediaId, profileId, now)
        notifyCloudSync()
    }

    /** One-shot user-facing notices emitted by library mutations (e.g. partially completed series). */
    sealed interface LibraryNotice {
        /** Series marked watched only for locally known episodes; the rest syncs when back online. */
        data class SeriesPartiallyCompleted(
            val watchedCount: Int,
            val totalCount: Int
        ) : LibraryNotice
    }

    private val _userNotices = MutableSharedFlow<LibraryNotice>(
        replay = 0,
        extraBufferCapacity = 4,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val userNotices: SharedFlow<LibraryNotice> = _userNotices.asSharedFlow()
    private fun currentProfileId(): String = profileManager?.activeProfile?.value?.id ?: "default_user"

    private suspend fun nextWatchlistTs(mediaId: String, profileId: String, now: Long): Long {
        val raw = watchlistDao.getRawItem(mediaId, profileId)
        return maxOf(now, (raw?.clientUpdatedAtMs ?: 0L) + 1L)
    }

    private suspend fun nextPlaybackTs(id: String, now: Long): Long {
        val raw = playbackHistoryDao.getRawById(id)
        return maxOf(now, maxOf(raw?.clientUpdatedAtMs ?: 0L, raw?.lastWatchedTimestamp ?: 0L) + 1L)
    }

    val watchlist: Flow<List<WatchlistEntity>> =
        profileManager?.activeProfile?.flatMapLatest { profile ->
            watchlistDao.observeWatchlist(profile.id)
        } ?: watchlistDao.observeWatchlist("default_user")

    val continueWatching: Flow<List<PlaybackHistoryEntity>> =
        combine(
            profileManager?.activeProfile?.flatMapLatest { profile ->
                playbackHistoryDao.observeAllContinueWatching(profile.id)
            } ?: playbackHistoryDao.observeAllContinueWatching("default_user"),
            droppedMediaIds
        ) { history, droppedIds ->
            val droppedSet = droppedIds.toSet()
            dedupeContinueWatching(history.filter { it.mediaId !in droppedSet })
        }

    val history: Flow<List<PlaybackHistoryEntity>> =
        profileManager?.activeProfile?.flatMapLatest { profile ->
            playbackHistoryDao.observeHistory(profileId = profile.id)
        } ?: playbackHistoryDao.observeHistory(profileId = "default_user")

    /**
     * Single source of truth for "Maratonando" (Home) and "Assistindo" (Library -> Saved -> Series).
     * Uses all episode rows with WatchStateResolver, excludes dropped and fully completed series,
     * and emits an immediate offline estimate before refining against TMDB released episodes.
     */
    val watchingSeriesIds: kotlinx.coroutines.flow.StateFlow<Set<String>> =
        combine(watchlist, history, droppedMediaIds) { watchlistRows, historyRows, dropped ->
            Triple(watchlistRows, historyRows, dropped.toSet())
        }
            .distinctUntilChanged()
            .flatMapLatest { (watchlistRows, historyRows, dropped) ->
                flow { resolveWatchingSeriesIds(watchlistRows, historyRows, dropped, ::emit) }
                    .flowOn(Dispatchers.IO)
            }
            .stateIn(resolverScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val completed: Flow<List<PlaybackHistoryEntity>> =
        profileManager?.activeProfile?.flatMapLatest { profile ->
            playbackHistoryDao.observeCompleted(profileId = profile.id)
        } ?: playbackHistoryDao.observeCompleted(profileId = "default_user")

    /**
     * Dedupes continue-watching rows by logical media identity.
     * Prevents duplicate cards on Home when the same title exists under multiple provider keys
     * (e.g. "tmdb" vs "default"), different provider/profile-id normalization, or cross-device
     * ID mismatches for the same title/episode. Keeps the most recent/best row.
     */
    private fun dedupeContinueWatching(rows: List<PlaybackHistoryEntity>): List<PlaybackHistoryEntity> {
        if (rows.size <= 1) return rows

        fun isBetter(candidate: PlaybackHistoryEntity, current: PlaybackHistoryEntity): Boolean {
            return compareBy<PlaybackHistoryEntity> { it.lastWatchedTimestamp }
                .thenBy { it.clientUpdatedAtMs }
                .thenBy { it.currentPositionMs }
                .thenBy { if (!it.provider.isNullOrBlank()) 1 else 0 }
                .thenBy { if (it.id.contains("::")) 1 else 0 } // prefer canonical id shape
                .compare(candidate, current) > 0
        }

        // Pass 1: collapse exact logical media rows (same profile+mediaId).
        val byMedia = linkedMapOf<String, PlaybackHistoryEntity>()
        for (row in rows) {
            val profile = row.profileId.trim().ifBlank { "default_user" }.lowercase()
            val media = row.mediaId.trim().lowercase()
            val key = "$profile|$media"
            val existing = byMedia[key]
            if (existing == null || isBetter(row, existing)) byMedia[key] = row
        }

        // Pass 2: collapse obvious cross-ID duplicates (same title + same episode bucket).
        // This catches cases where the same show/movie was stored under different media IDs.
        val byTitle = linkedMapOf<String, PlaybackHistoryEntity>()
        for (row in byMedia.values) {
            val profile = row.profileId.trim().ifBlank { "default_user" }.lowercase()
            val title = row.title.trim().lowercase()
            val season = row.seasonNumber?.toString() ?: "_"
            val episode = row.episodeNumber?.toString() ?: "_"
            val isTv = row.seasonNumber != null || row.episodeNumber != null
            val key = if (title.isBlank()) "id:${row.id.lowercase()}" else "$profile|$title|$isTv|$season|$episode"
            val existing = byTitle[key]
            if (existing == null || isBetter(row, existing)) byTitle[key] = row
        }

        return byTitle.values.sortedByDescending { it.lastWatchedTimestamp }
    }

    fun getContinueWatching(provider: String? = null): Flow<List<PlaybackHistoryEntity>> {
        val base = profileManager?.activeProfile?.flatMapLatest { profile ->
            playbackHistoryDao.observeContinueWatching(provider, profile.id)
        } ?: playbackHistoryDao.observeContinueWatching(provider, "default_user")
        return combine(base, droppedMediaIds) { history, droppedIds ->
            val droppedSet = droppedIds.toSet()
            dedupeContinueWatching(history.filter { it.mediaId !in droppedSet })
        }
    }

    fun isWatchlisted(mediaId: String): Flow<Boolean> {
        return profileManager?.activeProfile?.flatMapLatest { profile ->
            watchlistDao.isWatchlisted(mediaId, profile.id)
        } ?: watchlistDao.isWatchlisted(mediaId, "default_user")
    }

    fun getWatchlistEntity(mediaId: String): Flow<WatchlistEntity?> {
        return profileManager?.activeProfile?.flatMapLatest { profile ->
            watchlistDao.observeItem(mediaId, profile.id)
        } ?: watchlistDao.observeItem(mediaId, "default_user")
    }

    fun getLatestPlaybackForMedia(mediaId: String, provider: String? = null): Flow<PlaybackHistoryEntity?> {
        return profileManager?.activeProfile?.flatMapLatest { profile ->
            playbackHistoryDao.observeLatestPlaybackForMedia(mediaId, provider, profile.id)
        } ?: playbackHistoryDao.observeLatestPlaybackForMedia(mediaId, provider, "default_user")
    }

    fun getPlaybackForMedia(mediaId: String, provider: String? = null): Flow<List<PlaybackHistoryEntity>> {
        return profileManager?.activeProfile?.flatMapLatest { profile ->
            playbackHistoryDao.observePlaybackForMedia(mediaId, provider, profile.id)
        } ?: playbackHistoryDao.observePlaybackForMedia(mediaId, provider, "default_user")
    }

    suspend fun setWatchlistStatus(mediaDetail: MediaDetail, status: String) {
        val profileId = currentProfileId()
        val now = System.currentTimeMillis()
        val isTvMedia = mediaDetail.type.name.contains("TV", ignoreCase = true) ||
            mediaDetail.type.name.contains("ANIME", ignoreCase = true)

        // Marking a series as watched must watch every regular episode, not just the series row.
        if (status == "COMPLETED" && isTvMedia) {
            markSeriesCompleted(mediaDetail.id, mediaDetail.title)
            return
        }

        val existing = watchlistDao.getWatchlistItem(mediaDetail.id, profileId)
        val statusChanged = existing != null && existing.status != status
        if (existing != null) {
            watchlistDao.updateStatus(mediaDetail.id, status, profileId, now)
        } else {
            val ts = nextWatchlistTs(mediaDetail.id, profileId, now)
            val entity = WatchlistEntity(
                mediaId = mediaDetail.id,
                profileId = profileId,
                title = mediaDetail.title,
                posterUrl = mediaDetail.posterUrl,
                backdropUrl = mediaDetail.backdropUrl,
                mediaType = mediaDetail.type.name,
                rating = mediaDetail.rating?.toDoubleOrNull(),
                year = mediaDetail.year,
                status = status,
                addedTimestamp = now,
                isDirty = true,
                isDeleted = false,
                clientUpdatedAtMs = ts
            )
            watchlistDao.insert(entity)
        }
        if (status == "TO_BE_WATCHED" || status == "WATCHING") {
            // Re-sending a status the title already had only risks duplicate tracker writes;
            // a real change is a list move on Simkl.
            if (existing == null) {
                syncManagerProvider?.invoke()?.notifyWatchlistAdded(mediaDetail, status)
                syncManagerProvider?.invoke()?.scheduleStremioLibrarySync()
            } else if (statusChanged) {
                syncManagerProvider?.invoke()?.notifySimklStatusMoved(
                    mediaId = mediaDetail.id,
                    title = mediaDetail.title,
                    isTv = isTvMedia,
                    status = status
                )
            }
        } else if (status == "COMPLETED") {
            val isTv = mediaDetail.type.name.contains("TV", ignoreCase = true) || mediaDetail.type.name.contains("ANIME", ignoreCase = true)
            syncManagerProvider?.invoke()?.notifyMediaCompleted(mediaDetail.id, mediaDetail.title, isTv)
        }
        notifyCloudSync()
    }

    suspend fun setWatchlistStatus(item: MediaItem, status: String) {
        val profileId = currentProfileId()
        val now = System.currentTimeMillis()
        val existing = watchlistDao.getWatchlistItem(item.id, profileId)
        if (existing != null) {
            watchlistDao.updateStatus(item.id, status, profileId, now)
        } else {
            val ts = nextWatchlistTs(item.id, profileId, now)
            val entity = WatchlistEntity(
                mediaId = item.id,
                profileId = profileId,
                title = item.title,
                posterUrl = item.posterUrl,
                backdropUrl = item.backdropUrl,
                mediaType = item.type.name,
                rating = item.rating?.toDoubleOrNull(),
                year = item.year,
                status = status,
                addedTimestamp = now,
                isDirty = true,
                isDeleted = false,
                clientUpdatedAtMs = ts
            )
            watchlistDao.insert(entity)
        }
        if (status == "TO_BE_WATCHED" || status == "WATCHING") {
            syncManagerProvider?.invoke()?.notifyWatchlistAdded(item, status)
            syncManagerProvider?.invoke()?.scheduleStremioLibrarySync()
        } else if (status == "COMPLETED") {
            val isTv = item.type.name.contains("TV", ignoreCase = true) || item.type.name.contains("ANIME", ignoreCase = true)
            syncManagerProvider?.invoke()?.notifyMediaCompleted(item.id, item.title, isTv)
        }
        notifyCloudSync()
    }

    suspend fun toggleWatchlist(item: MediaItem): Boolean {
        val profileId = currentProfileId()
        val exists = watchlistDao.countWatchlist(item.id, profileId) > 0
        val now = System.currentTimeMillis()
        return if (exists) {
            watchlistDao.softDelete(item.id, profileId, now)
            val isTv = item.type.name.contains("TV", ignoreCase = true) || item.type.name.contains("ANIME", ignoreCase = true)
            syncManagerProvider?.invoke()?.notifyWatchlistRemoved(item.id, item.title, isTv)
            syncManagerProvider?.invoke()?.scheduleStremioLibrarySync()
            notifyCloudSync()
            false
        } else {
            val ts = nextWatchlistTs(item.id, profileId, now)
            val entity = WatchlistEntity(
                mediaId = item.id,
                profileId = profileId,
                title = item.title,
                posterUrl = item.posterUrl,
                backdropUrl = item.backdropUrl,
                mediaType = item.type.name,
                rating = item.rating?.toDoubleOrNull(),
                year = item.year,
                status = "TO_BE_WATCHED",
                addedTimestamp = now,
                isDirty = true,
                isDeleted = false,
                clientUpdatedAtMs = ts
            )
            watchlistDao.insert(entity)
            syncManagerProvider?.invoke()?.notifyWatchlistAdded(item, "TO_BE_WATCHED")
            syncManagerProvider?.invoke()?.scheduleStremioLibrarySync()
            notifyCloudSync()
            true
        }
    }

    /** Watched state lives in playback history; the manual watchlist status is left untouched. */
    suspend fun markAsWatched(item: MediaItem) = Unit

    suspend fun toggleWatchlist(mediaDetail: MediaDetail): Boolean {
        val profileId = currentProfileId()
        val exists = watchlistDao.countWatchlist(mediaDetail.id, profileId) > 0
        val now = System.currentTimeMillis()
        return if (exists) {
            watchlistDao.softDelete(mediaDetail.id, profileId, now)
            val isTv = mediaDetail.type.name.contains("TV", ignoreCase = true) || mediaDetail.type.name.contains("ANIME", ignoreCase = true)
            syncManagerProvider?.invoke()?.notifyWatchlistRemoved(mediaDetail.id, mediaDetail.title, isTv)
            syncManagerProvider?.invoke()?.scheduleStremioLibrarySync()
            notifyCloudSync()
            false
        } else {
            val ts = nextWatchlistTs(mediaDetail.id, profileId, now)
            val entity = WatchlistEntity(
                mediaId = mediaDetail.id,
                profileId = profileId,
                title = mediaDetail.title,
                posterUrl = mediaDetail.posterUrl,
                backdropUrl = mediaDetail.backdropUrl,
                mediaType = mediaDetail.type.name,
                rating = mediaDetail.rating?.toDoubleOrNull(),
                year = mediaDetail.year,
                status = "TO_BE_WATCHED",
                addedTimestamp = now,
                isDirty = true,
                isDeleted = false,
                clientUpdatedAtMs = ts
            )
            watchlistDao.insert(entity)
            syncManagerProvider?.invoke()?.notifyWatchlistAdded(mediaDetail, "TO_BE_WATCHED")
            syncManagerProvider?.invoke()?.scheduleStremioLibrarySync()
            notifyCloudSync()
            true
        }
    }

    suspend fun removeFromWatchlist(mediaId: String) {
        val profileId = currentProfileId()
        val now = System.currentTimeMillis()
        val existing = watchlistDao.getWatchlistItem(mediaId, profileId)
        watchlistDao.softDelete(mediaId, profileId, now)
        syncManagerProvider?.invoke()?.notifyWatchlistRemoved(
            mediaId = mediaId,
            title = existing?.title,
            isTv = com.catflix.data.sync.TrackerReconciliationPolicy.isTvMediaType(existing?.mediaType)
        )
        notifyCloudSync()
    }

    suspend fun removeFromWatchlistBatch(mediaIds: List<String>) {
        if (mediaIds.isNotEmpty()) {
            val profileId = currentProfileId()
            val now = System.currentTimeMillis()
            val targetSet = mediaIds.toSet()
            val removedMeta = watchlistDao.getAllWatchlist()
                .filter { it.profileId == profileId && it.mediaId in targetSet }
                .map {
                    Triple(
                        it.mediaId,
                        it.title,
                        com.catflix.data.sync.TrackerReconciliationPolicy.isTvMediaType(it.mediaType)
                    )
                }
                .ifEmpty { mediaIds.map { Triple(it, null, false) } }
            watchlistDao.softDeleteBatch(mediaIds, profileId, now)
            syncManagerProvider?.invoke()?.notifyWatchlistRemovedBatch(removedMeta)
            notifyCloudSync()
        }
    }

    suspend fun insertWatchlistBatch(items: List<WatchlistEntity>) {
        val profileId = currentProfileId()
        val now = System.currentTimeMillis()
        for (item in items) {
            val ts = nextWatchlistTs(item.mediaId, profileId, now)
            watchlistDao.insert(item.copy(profileId = profileId, isDeleted = false, isDirty = true, clientUpdatedAtMs = ts))
        }
        notifyCloudSync()
    }

    suspend fun insertPlaybackHistoryBatch(items: List<PlaybackHistoryEntity>) {
        if (items.isEmpty()) return
        val profileId = currentProfileId()
        val now = System.currentTimeMillis()
        val scoped = items.map { entity ->
            val properId = if (entity.id.contains("::")) {
                entity.id
            } else {
                PlaybackHistoryEntity.buildId(entity.provider, entity.mediaId, entity.seasonNumber, entity.episodeNumber, profileId)
            }
            val ts = nextPlaybackTs(properId, now)
            entity.copy(
                id = properId,
                profileId = profileId,
                isDeleted = false,
                isDirty = true,
                lastWatchedTimestamp = ts,
                clientUpdatedAtMs = ts
            )
        }
        playbackHistoryDao.upsertBatch(scoped)
        notifyCloudSync()
    }

    suspend fun addToWatchlist(
        mediaId: String,
        title: String,
        posterUrl: String?,
        backdropUrl: String?,
        mediaType: String,
        rating: Double?,
        year: Int?,
        status: String = "TO_BE_WATCHED"
    ) {
        val profileId = currentProfileId()
        val now = System.currentTimeMillis()
        val ts = nextWatchlistTs(mediaId, profileId, now)
        val entity = WatchlistEntity(
            mediaId = mediaId,
            profileId = profileId,
            title = title,
            posterUrl = posterUrl,
            backdropUrl = backdropUrl,
            mediaType = mediaType,
            rating = rating,
            year = year,
            status = status,
            addedTimestamp = now,
            isDirty = true,
            isDeleted = false,
            clientUpdatedAtMs = ts
        )
        watchlistDao.insert(entity)
        notifyCloudSync()
    }

    suspend fun updatePlaybackProgress(
        mediaId: String,
        title: String,
        episodeItem: EpisodeItem? = null,
        currentPositionMs: Long,
        durationMs: Long,
        backdropUrl: String?,
        posterUrl: String?,
        provider: String? = null,
        mediaType: String? = null,
        episodeData: String? = null,
        notifyCloud: Boolean = true,
        allowComplete: Boolean = true
    ) {
        val season = episodeItem?.seasonNumber
        val episode = episodeItem?.episodeNumber
        val epTitle = episodeItem?.title

        updatePlaybackProgressInternal(
            mediaId = mediaId,
            title = title,
            episodeTitle = epTitle,
            seasonNumber = season,
            episodeNumber = episode,
            currentPositionMs = currentPositionMs,
            durationMs = durationMs,
            backdropUrl = backdropUrl,
            posterUrl = posterUrl,
            provider = provider,
            mediaType = mediaType,
            episodeData = episodeData,
            notifyCloud = notifyCloud,
            allowComplete = allowComplete
        )
    }

    suspend fun updatePlaybackProgress(
        mediaId: String,
        title: String,
        episodeTitle: String?,
        seasonNumber: Int?,
        episodeNumber: Int?,
        currentPositionMs: Long,
        durationMs: Long,
        backdropUrl: String?,
        posterUrl: String?,
        provider: String? = null,
        mediaType: String? = null,
        episodeData: String? = null,
        notifyCloud: Boolean = true,
        allowComplete: Boolean = true
    ) {
        updatePlaybackProgressInternal(
            mediaId = mediaId,
            title = title,
            episodeTitle = episodeTitle,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            currentPositionMs = currentPositionMs,
            durationMs = durationMs,
            backdropUrl = backdropUrl,
            posterUrl = posterUrl,
            provider = provider,
            mediaType = mediaType,
            episodeData = episodeData,
            notifyCloud = notifyCloud,
            allowComplete = allowComplete
        )
    }

    private suspend fun updatePlaybackProgressInternal(
        mediaId: String,
        title: String,
        episodeTitle: String?,
        seasonNumber: Int?,
        episodeNumber: Int?,
        currentPositionMs: Long,
        durationMs: Long,
        backdropUrl: String?,
        posterUrl: String?,
        provider: String? = null,
        mediaType: String? = null,
        episodeData: String? = null,
        notifyCloud: Boolean = true,
        allowComplete: Boolean = true
    ) {
        val profileId = currentProfileId()
        val id = PlaybackHistoryEntity.buildId(provider, mediaId, seasonNumber, episodeNumber, profileId)

        val existing = playbackHistoryDao.getProgress(id)
        val wasCompleted = existing?.isCompleted == true
        val isCompleted = allowComplete && if (durationMs > 0) {
            (currentPositionMs.toFloat() / durationMs.toFloat()) >= 0.90f
        } else {
            false
        }
        val watchlistItem = watchlistDao.getWatchlistItem(mediaId, profileId)
        val isTv = seasonNumber != null || episodeNumber != null ||
            mediaType?.contains("TV", ignoreCase = true) == true ||
            mediaType?.contains("ANIME", ignoreCase = true) == true
        val cachedTmdb = if (posterUrl.isNullOrBlank() || backdropUrl.isNullOrBlank()) {
            com.catflix.core.util.TmdbBridge.getCachedEnrichedDetails(mediaId, isTv)
        } else null

        val resolvedPoster = posterUrl?.takeIf { it.isNotBlank() }
            ?: existing?.posterUrl?.takeIf { it.isNotBlank() }
            ?: watchlistItem?.posterUrl?.takeIf { it.isNotBlank() }
            ?: cachedTmdb?.posterUrl?.takeIf { it.isNotBlank() }

        val resolvedBackdrop = backdropUrl?.takeIf { it.isNotBlank() }
            ?: existing?.backdropUrl?.takeIf { it.isNotBlank() }
            ?: watchlistItem?.backdropUrl?.takeIf { it.isNotBlank() }
            ?: cachedTmdb?.backdropUrl?.takeIf { it.isNotBlank() }
            ?: resolvedPoster

        val ts = nextPlaybackTs(id, System.currentTimeMillis())
        val entity = PlaybackHistoryEntity(
            id = id,
            mediaId = mediaId,
            title = title,
            episodeTitle = episodeTitle,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            posterUrl = resolvedPoster,
            backdropUrl = resolvedBackdrop,
            currentPositionMs = currentPositionMs,
            durationMs = durationMs,
            lastWatchedTimestamp = ts,
            isCompleted = isCompleted,
            provider = provider,
            mediaType = mediaType,
            episodeData = episodeData,
            isDismissedFromContinueWatching = false,
            profileId = profileId,
            isDirty = true,
            isDeleted = false,
            clientUpdatedAtMs = ts
        )

        playbackHistoryDao.upsert(entity)
        val dropped = droppedMediaDao.get(mediaId, profileId)
        if (dropped != null && dropped.isDropped && !dropped.isDeleted) {
            droppedMediaDao.markDeleted(mediaId, profileId, ts)
        }
        if (notifyCloud) {
            notifyCloudSync()
        }
        // Progresso/assistido também sobe para a biblioteca Stremio automaticamente.
        syncManagerProvider?.invoke()?.notifyPlaybackProgress(
            mediaId = mediaId,
            title = title,
            isTv = isTv,
            season = seasonNumber,
            episode = episodeNumber,
            positionMs = currentPositionMs,
            durationMs = durationMs,
            isCompleted = isCompleted,
            posterUrl = resolvedPoster
        )
        // Avoid spamming trackers with duplicate "completed/history" events on every progress save.
        if (isCompleted && !wasCompleted) {
            syncManagerProvider?.invoke()?.notifyMediaCompleted(
                mediaId = mediaId,
                title = title,
                isTv = isTv,
                season = seasonNumber,
                episode = episodeNumber
            )
        }

        // Auto-promote watchlist status to WATCHING when user starts watching episodes of a series
        if (isTv && watchlistItem != null && watchlistItem.status == "TO_BE_WATCHED") {
            watchlistDao.updateStatus(mediaId, "WATCHING", profileId, System.currentTimeMillis())
        }

        // Playback never writes to the watchlist: "Minha lista" is purely manual, and
        // "assistindo" is derived from this history (see WatchStateResolver), so the two can never
        // drift apart.
    }

    suspend fun updateWatchlistStatus(mediaId: String, status: String) {
        val profileId = currentProfileId()
        val now = System.currentTimeMillis()
        // Read the row first so Simkl can be moved between lists with the right title/type.
        val existing = watchlistDao.getWatchlistItem(mediaId, profileId)
        watchlistDao.updateStatus(mediaId, status, profileId, now)
        if (existing != null && (status == "TO_BE_WATCHED" || status == "WATCHING") &&
            existing.status != status
        ) {
            syncManagerProvider?.invoke()?.notifySimklStatusMoved(
                mediaId = mediaId,
                title = existing.title,
                isTv = com.catflix.data.sync.TrackerReconciliationPolicy.isTvMediaType(existing.mediaType),
                status = status
            )
        }
        notifyCloudSync()
    }

    suspend fun unmarkEpisodeWatched(
        detail: MediaDetail,
        seasonNumber: Int,
        episodeNumber: Int,
        provider: String? = null
    ) {
        val profileId = currentProfileId()
        val now = System.currentTimeMillis()
        val ids = listOf(
            PlaybackHistoryEntity.buildId(provider, detail.id, seasonNumber, episodeNumber, profileId),
            PlaybackHistoryEntity.buildId(null, detail.id, seasonNumber, episodeNumber, profileId),
            "${detail.id}_s${seasonNumber}_e${episodeNumber}"
        )
        for (id in ids) {
            playbackHistoryDao.softDelete(id, now)
        }
        notifyCloudSync()
        syncManagerProvider?.invoke()?.removeEpisodeFromTraktHistory(detail, seasonNumber, episodeNumber)
    }

    suspend fun unmarkSeasonWatched(
        detail: MediaDetail,
        seasonNumber: Int,
        provider: String? = null
    ) {
        val profileId = currentProfileId()
        val now = System.currentTimeMillis()
        val seasonEps = detail.episodes.filter { it.seasonNumber == seasonNumber }
        val ids = mutableListOf<String>()
        for (ep in seasonEps) {
            ids.add(PlaybackHistoryEntity.buildId(provider, detail.id, ep.seasonNumber, ep.episodeNumber, profileId))
            ids.add(PlaybackHistoryEntity.buildId(null, detail.id, ep.seasonNumber, ep.episodeNumber, profileId))
            ids.add("${detail.id}_s${ep.seasonNumber}_e${ep.episodeNumber}")
        }
        playbackHistoryDao.softDeleteBatch(ids, now)
        notifyCloudSync()
        syncManagerProvider?.invoke()?.removeSeasonFromTraktHistory(detail, seasonNumber)
    }

    suspend fun unmarkAllEpisodesWatched(
        detail: MediaDetail,
        provider: String? = null
    ) {
        val profileId = currentProfileId()
        val now = System.currentTimeMillis()
        val ids = mutableListOf<String>()
        for (ep in detail.episodes) {
            ids.add(PlaybackHistoryEntity.buildId(provider, detail.id, ep.seasonNumber, ep.episodeNumber, profileId))
            ids.add(PlaybackHistoryEntity.buildId(null, detail.id, ep.seasonNumber, ep.episodeNumber, profileId))
            ids.add("${detail.id}_s${ep.seasonNumber}_e${ep.episodeNumber}")
        }
        ids.add(PlaybackHistoryEntity.buildId(provider, detail.id, null, null, profileId))
        ids.add(PlaybackHistoryEntity.buildId(null, detail.id, null, null, profileId))
        playbackHistoryDao.softDeleteBatch(ids, now)
        playbackHistoryDao.softDeleteByMediaId(detail.id, profileId, now)
        watchlistDao.softDelete(detail.id, profileId, now)
        notifyCloudSync()
        syncManagerProvider?.invoke()?.removeShowFromTraktHistory(detail)
    }

    suspend fun getPlaybackProgress(
        id: String,
        provider: String? = null,
        mediaId: String? = null,
        seasonNumber: Int? = null,
        episodeNumber: Int? = null
    ): PlaybackHistoryEntity? {
        val profileId = currentProfileId()
        val direct = playbackHistoryDao.getProgress(id)
        if (direct != null && direct.profileId == profileId) return direct

        if (mediaId != null) {
            val scopedId = PlaybackHistoryEntity.buildId(provider, mediaId, seasonNumber, episodeNumber, profileId)
            val scoped = playbackHistoryDao.getProgress(scopedId)
            if (scoped != null) return scoped

            val fallbackAnyProvider = playbackHistoryDao.getProgressForMediaAnyProvider(
                mediaId = mediaId,
                seasonNumber = seasonNumber,
                episodeNumber = episodeNumber,
                profileId = profileId
            )
            if (fallbackAnyProvider != null) return fallbackAnyProvider
        }
        return null
    }

    suspend fun dismissFromContinueWatching(id: String): List<String> {
        val profileId = currentProfileId()
        val now = System.currentTimeMillis()
        val target = playbackHistoryDao.getRawById(id)
        val affectedIds = if (target != null && target.profileId == profileId) {
            playbackHistoryDao.getActiveContinueWatchingIdsForMedia(target.mediaId, profileId)
                .ifEmpty { listOf(id) }
        } else {
            listOf(id)
        }
        if (target != null && target.profileId == profileId) {
            playbackHistoryDao.dismissMediaFromContinueWatching(target.mediaId, profileId, now)
            val watch = watchlistDao.getWatchlistItem(target.mediaId, profileId)
            if (watch?.status == "WATCHING") {
                watchlistDao.updateStatus(target.mediaId, "TO_BE_WATCHED", profileId, now)
            }
        } else {
            playbackHistoryDao.dismissFromContinueWatching(id, now)
        }
        notifyCloudSync()
        return affectedIds
    }

    suspend fun dismissBatchFromContinueWatching(ids: List<String>) {
        if (ids.isNotEmpty()) {
            val now = System.currentTimeMillis()
            playbackHistoryDao.dismissBatchFromContinueWatching(ids, now)
            notifyCloudSync()
        }
    }

    suspend fun clearContinueWatching(provider: String? = null): List<String> {
        val profileId = currentProfileId()
        val now = System.currentTimeMillis()
        val affectedIds = playbackHistoryDao.getActiveContinueWatchingIds(provider, profileId)
        playbackHistoryDao.clearContinueWatching(provider, profileId, now)
        notifyCloudSync()
        return affectedIds
    }

    suspend fun undismissContinueWatchingIds(ids: List<String>) {
        if (ids.isEmpty()) return
        val now = System.currentTimeMillis()
        playbackHistoryDao.undismissByIds(ids, now)
        notifyCloudSync()
    }

    suspend fun removeFromHistory(id: String) {
        val now = System.currentTimeMillis()
        playbackHistoryDao.softDelete(id, now)
        notifyCloudSync()
    }

    suspend fun removeFromHistoryBatch(ids: List<String>) {
        if (ids.isNotEmpty()) {
            val now = System.currentTimeMillis()
            playbackHistoryDao.softDeleteBatch(ids, now)
            notifyCloudSync()
        }
    }

    suspend fun removeFromHistoryByMediaIdsBatch(mediaIds: List<String>) {
        if (mediaIds.isNotEmpty()) {
            val now = System.currentTimeMillis()
            playbackHistoryDao.softDeleteBatchByMediaId(mediaIds, currentProfileId(), now)
            notifyCloudSync()
        }
    }

    /**
     * Everything the Saved section needs to know after a series completion request:
     * whether the full TMDB episode list was covered, and how many episodes were marked.
     */
    data class SeriesCompletionResult(
        val isComplete: Boolean,
        val watchedCount: Int,
        val totalCount: Int
    )

    /**
     * Marks an entire series as watched.
     *
     * The authoritative episode list comes from TMDB so seasons the user never opened are covered
     * too. Specials (season 0) are always skipped. When TMDB cannot be reached the call degrades to
     * the episodes already present in local history and reports a partial result so the caller can
     * tell the user the rest will sync once back online.
     */
    suspend fun markSeriesCompleted(
        mediaId: String,
        title: String? = null
    ): SeriesCompletionResult {
        val profileId = currentProfileId()
        val now = System.currentTimeMillis()
        val localRows = playbackHistoryDao.getAllForMedia(mediaId, profileId)
        val baseRow = localRows.firstOrNull()

        val knownKeys = localRows.mapNotNull { row ->
            val season = row.seasonNumber ?: return@mapNotNull null
            val episode = row.episodeNumber ?: return@mapNotNull null
            if (season > 0) season to episode else null
        }
        val tmdbEpisodes = resolveTmdbEpisodes(mediaId)
        val totalCount = tmdbEpisodes?.size ?: knownKeys.size
        val targetKeys = tmdbEpisodes?.keys.orEmpty() + knownKeys

        if (targetKeys.isEmpty()) {
            // No episode list available (offline/unknown metadata). There is nothing to persist in
            // history and the watchlist is manual-only, so just report the partial result.
            syncManagerProvider?.invoke()?.notifyMediaCompleted(mediaId, title.orEmpty(), true)
            notifyCloudSync()
            val result = SeriesCompletionResult(
                isComplete = tmdbEpisodes != null,
                watchedCount = 0,
                totalCount = totalCount
            )
            if (!result.isComplete) {
                _userNotices.tryEmit(
                    LibraryNotice.SeriesPartiallyCompleted(
                        watchedCount = result.watchedCount,
                        totalCount = result.totalCount
                    )
                )
            }
            return result
        }

        val rows = targetKeys.sortedWith(compareBy({ it.first }, { it.second }))
            .mapIndexed { index, (season, episode) ->
                val existing = localRows.firstOrNull {
                    it.seasonNumber == season && it.episodeNumber == episode
                }
                val template = existing ?: baseRow
                val durationMs = existing?.durationMs?.takeIf { it > 0L }
                    ?: parseRuntimeMs(tmdbEpisodes?.get(season to episode)?.duration)
                val ts = now + index
                PlaybackHistoryEntity(
                    id = existing?.id ?: PlaybackHistoryEntity.buildId(
                        provider = template?.provider,
                        mediaId = mediaId,
                        seasonNumber = season,
                        episodeNumber = episode,
                        profileId = profileId
                    ),
                    mediaId = mediaId,
                    title = template?.title ?: title.orEmpty(),
                    episodeTitle = existing?.episodeTitle ?: tmdbEpisodes?.get(season to episode)?.name,
                    seasonNumber = season,
                    episodeNumber = episode,
                    posterUrl = template?.posterUrl,
                    backdropUrl = template?.backdropUrl,
                    currentPositionMs = durationMs,
                    durationMs = durationMs,
                    lastWatchedTimestamp = ts,
                    isCompleted = true,
                    provider = template?.provider,
                    mediaType = template?.mediaType ?: "TV_SERIES",
                    episodeData = existing?.episodeData,
                    isDismissedFromContinueWatching = true,
                    profileId = profileId,
                    isDirty = true,
                    isDeleted = false,
                    clientUpdatedAtMs = ts
                )
            }

        playbackHistoryDao.upsertBatch(rows)
        syncManagerProvider?.invoke()?.notifyMediaCompleted(mediaId, title.orEmpty(), true)
        notifyCloudSync()
        val result = SeriesCompletionResult(
            isComplete = tmdbEpisodes != null,
            watchedCount = rows.size,
            totalCount = maxOf(totalCount, rows.size)
        )
        if (!result.isComplete) {
            _userNotices.tryEmit(
                LibraryNotice.SeriesPartiallyCompleted(
                    watchedCount = result.watchedCount,
                    totalCount = result.totalCount
                )
            )
        }
        return result
    }

    /**
     * Resolves the series currently in "Maratonando" / "Assistindo" state from playback history.
     * Emits a local-only estimate first, then refines it with TMDB released episode lists.
     */
    private suspend fun resolveWatchingSeriesIds(
        watchlistRows: List<WatchlistEntity>,
        historyRows: List<PlaybackHistoryEntity>,
        droppedIds: Set<String>,
        emit: suspend (Set<String>) -> Unit
    ) {
        fun isSeriesType(type: String?): Boolean {
            val t = type?.uppercase() ?: return false
            return t.contains("TV") || t.contains("SERIES") || t.contains("ANIME")
        }

        fun progressOf(row: PlaybackHistoryEntity) = com.catflix.domain.watch.WatchStateResolver.Progress(
            currentPositionMs = row.currentPositionMs,
            durationMs = row.durationMs,
            isCompleted = row.isCompleted
        )

        val watchlistMap = watchlistRows.associateBy { it.mediaId }
        val completedWatchlistIds = watchlistRows
            .filter { it.status == "COMPLETED" }
            .map { it.mediaId }
            .toSet()

        val candidates = historyRows
            .filter { !it.isDeleted && it.mediaId !in completedWatchlistIds && it.mediaId !in droppedIds }
            .groupBy { it.mediaId }
            .filter { (mediaId, rows) ->
                val watchEntity = watchlistMap[mediaId]
                val mediaTypeStr = watchEntity?.mediaType ?: rows.firstOrNull()?.mediaType
                if (mediaTypeStr != null && !isSeriesType(mediaTypeStr)) return@filter false
                val parsedType = runCatching { MediaType.valueOf(mediaTypeStr.orEmpty()) }.getOrNull()
                if (parsedType == MediaType.MOVIE || parsedType == MediaType.LIVE_TV) return@filter false
                if (!isSeriesType(mediaTypeStr) && rows.none { it.seasonNumber != null || it.episodeNumber != null }) {
                    return@filter false
                }
                rows.any { row ->
                    val season = row.seasonNumber ?: return@any false
                    val episode = row.episodeNumber ?: return@any false
                    season > 0 && episode > 0 && progressOf(row).isStarted
                }
            }
            .toList()

        if (candidates.isEmpty()) {
            emit(emptySet())
            return
        }

        fun progressMapOf(rows: List<PlaybackHistoryEntity>) = rows.mapNotNull { row ->
            val season = row.seasonNumber ?: return@mapNotNull null
            val episode = row.episodeNumber ?: return@mapNotNull null
            if (season <= 0 || episode <= 0) return@mapNotNull null
            (season to episode) to progressOf(row)
        }.toMap()

        val offlineWatching = candidates.filter { (mediaId, rows) ->
            val progressMap = progressMapOf(rows)
            progressMap.isNotEmpty() && (
                progressMap.values.any { !it.isFinished } || watchlistMap[mediaId]?.status == "WATCHING"
                )
        }.map { it.first }.toSet()
        emit(offlineWatching)

        val semaphore = Semaphore(6)
        val releasedEpisodeKeys = coroutineScope {
            candidates.map { (mediaId, _) ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        runCatching {
                            withTimeoutOrNull(4000L) { resolveTmdbEpisodes(mediaId) }
                        }.getOrNull()?.keys?.toSet()
                    }
                }
            }.awaitAll()
        }

        val refined = mutableSetOf<String>()
        candidates.forEachIndexed { index, (mediaId, rows) ->
            val progressMap = progressMapOf(rows)
            if (progressMap.isEmpty()) return@forEachIndexed
            val released = releasedEpisodeKeys[index]
            val isWatching = if (released != null && released.isNotEmpty()) {
                com.catflix.domain.watch.WatchStateResolver.resolveSeriesState(
                    seasonEpisodes = released,
                    episodeProgress = progressMap
                ) == com.catflix.domain.watch.WatchState.WATCHING
            } else {
                mediaId in offlineWatching
            }
            if (isWatching) refined += mediaId
        }
        emit(refined)
    }

    /**
     * Fetches every regular episode (season >= 1) known to TMDB, keyed by season/episode.
     * Returns null when the network or the metadata cache cannot provide the list.
     */
    suspend fun resolveTmdbEpisodes(
        mediaId: String
    ): Map<Pair<Int, Int>, com.catflix.core.util.TmdbBridge.EpisodeDetail>? {
        val client = com.catflix.core.network.DohDns.metadataClient
        val bridge = com.catflix.core.util.TmdbBridge
        val enriched = bridge.getCachedEnrichedDetails(mediaId, isTv = true)
            ?: runCatching {
                bridge.fetchEnrichedDetails(client, mediaId, isTv = true, providerName = "tmdb")
            }.getOrNull()
            ?: return null
        val seasons = enriched.seasonNumbers.filter { it > 0 }
        if (seasons.isEmpty()) return null
        val tmdbId = enriched.tmdbId.ifBlank { mediaId }
        val seasonsMap = runCatching {
            bridge.fetchTmdbSeasons(client, tmdbId, seasons)
        }.getOrNull() ?: return null

        val keys = mutableMapOf<Pair<Int, Int>, com.catflix.core.util.TmdbBridge.EpisodeDetail>()
        for ((season, episodes) in seasonsMap) {
            if (season <= 0) continue
            for ((number, detail) in episodes) {
                if (number <= 0) continue
                keys[season to number] = detail
            }
        }
        return keys.ifEmpty { null }
    }

    /** Parses TMDB runtime strings such as "45m", "1h 20m" or a bare minute count into milliseconds. */
    private fun parseRuntimeMs(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val text = raw.trim().lowercase()
        val hours = Regex("(\\d+)\\s*h").find(text)?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val minutes = Regex("(\\d+)\\s*m").find(text)?.groupValues?.get(1)?.toIntOrNull()
            ?: text.filter { it.isDigit() }.toIntOrNull()
            ?: 0
        return (hours * 60 + minutes) * 60_000L
    }

    suspend fun markAsCompleted(id: String) {
        val profileId = currentProfileId()
        val now = System.currentTimeMillis()
        val existing = playbackHistoryDao.getProgress(id)
        if (existing != null) {
            val ts = nextPlaybackTs(id, now)
            val updated = existing.copy(
                isCompleted = true,
                currentPositionMs = existing.durationMs.coerceAtLeast(existing.currentPositionMs),
                lastWatchedTimestamp = ts,
                isDeleted = false,
                isDirty = true,
                clientUpdatedAtMs = ts
            )
            playbackHistoryDao.upsert(updated)
            syncManagerProvider?.invoke()?.notifyMediaCompleted(existing.mediaId, existing.title, existing.seasonNumber != null, existing.seasonNumber, existing.episodeNumber)
            notifyCloudSync()
        } else {
            // Completion lives in playback history only; the watchlist is manual and untouched.
            syncManagerProvider?.invoke()?.notifyMediaCompleted(id, "", false)
            notifyCloudSync()
        }
    }

    suspend fun clearHistory() {
        val now = System.currentTimeMillis()
        playbackHistoryDao.softClearHistory(currentProfileId(), now)
        notifyCloudSync()
    }

    companion object {
        @Volatile
        private var instance: LibraryRepository? = null

        fun getInstance(context: Context): LibraryRepository {
            return instance ?: synchronized(this) {
                instance ?: run {
                    val db = AppDatabase.getInstance(context)
                    val profileMgr = ProfileManager.getInstance(context)
                    val appContext = context.applicationContext
                    LibraryRepository(
                        db.watchlistDao(),
                        db.playbackHistoryDao(),
                        db.droppedMediaDao(),
                        profileMgr,
                        syncManagerProvider = { com.catflix.data.sync.MediaSyncManager.getInstance(appContext) },
                        supabaseSyncManagerProvider = { com.catflix.data.sync.supabase.SupabaseSyncManager.getInstance(appContext) }
                    ).also { instance = it }
                }
            }
        }
    }
}
