package com.catflix.data.stremio

import android.content.Context
import android.util.Log
import com.catflix.core.network.DohDns
import com.catflix.core.util.TmdbBridge
import com.catflix.data.local.AppDatabase
import com.catflix.data.local.PlaybackHistoryEntity
import com.catflix.data.local.WatchlistEntity
import com.catflix.data.preferences.PreferencesRepository
import com.catflix.data.profile.ProfileManager
import com.catflix.data.sync.TrackerReconciliationPolicy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import okhttp3.Request
import org.json.JSONObject
import java.time.Instant

/**
 * Sincroniza a biblioteca do Stremio (assistidos, watchlist e continuar
 * assistindo) com as tabelas locais do Catflix.
 *
 * O Stremio guarda tudo numa única coleção do datastore (`libraryItem`), então
 * um item pode ser ao mesmo tempo "salvo na biblioteca", "parcialmente visto" e
 * "assistido". As três informações são lidas/gravadas de forma independente,
 * sem inferir uma da outra, exatamente como o Stremio faz.
 *
 * Direção do merge (nunca sobrescreve cegamente):
 * - Watchlist: união dos lados; remoção remota respeita o tombstone local.
 * - Progresso: vence o maior `timeOffset`, salvo se a linha local já foi
 *   dispensada ou finalizada mais recentemente.
 * - Assistido: assistido se qualquer lado assistiu.
 */
class StremioLibrarySyncManager private constructor(
    context: Context
) {

    private val appContext = context.applicationContext
    private val prefs = PreferencesRepository.getInstance(appContext)
    private val db = AppDatabase.getInstance(appContext)
    private val watchlistDao = db.watchlistDao()
    private val playbackDao = db.playbackHistoryDao()
    private val profileManager = ProfileManager.getInstance(appContext)
    private val api = StremioAccountApi.getInstance()
    private val httpClient = DohDns.metadataClient

    /** Serializa escritas read-modify-write no datastore para não perder estado. */
    private val writeMutex = Mutex()

    /** Serializa ciclos completos de sync da biblioteca. */
    private val syncMutex = Mutex()

    private val cinemetaCache = HashMap<String, List<StremioWatchedBitfield.Video>>()

    /* ------------------------------------------------------------------ */
    /*                              PULL                                   */
    /* ------------------------------------------------------------------ */

    /**
     * Baixa a biblioteca remota e aplica em `watchlist` + `playback_history`.
     * Retorna quantos itens locais mudaram.
     */
    suspend fun pullLibrary(profileId: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val authKey = prefs.stremioAuthKey.first()
            if (authKey.isBlank()) return@runCatching 0

            val items = api.datastoreGet(authKey, "libraryItem", all = true).getOrThrow()
            var changed = 0

            for (item in items) {
                // Tombstone sem estado = removido da biblioteca e do histórico.
                val hasState = item.state.timeOffset > 0L ||
                    item.state.timeWatched > 0L ||
                    item.state.movieWatched ||
                    !item.state.watched.isNullOrBlank()

                if (item.isTempOnly && !hasState) continue

                val isTv = item.isSeries
                val remoteMeta = hydrate(item, isTv)

                if (item.isInLibrary) {
                    if (applyWatchlist(profileId, item, remoteMeta, isTv)) changed++
                } else if (!item.isTempOnly) {
                    // Tombstone: saiu da biblioteca no Stremio.
                    if (applyRemoteRemoval(profileId, remoteMeta.mediaId)) changed++
                }

                if (applyProgress(profileId, item, remoteMeta, isTv)) changed++
            }

            changed
        }
    }

    private suspend fun applyWatchlist(
        profileId: String,
        item: StremioLibraryItem,
        meta: RemoteMeta,
        isTv: Boolean
    ): Boolean {
        val existing = watchlistDao.getRawItem(meta.mediaId, profileId)
            ?: watchlistDao.getRawItem(item.id, profileId)

        val addedAt = parseInstant(item.ctime) ?: System.currentTimeMillis()
        val status = if (isWatched(item, isTv)) "COMPLETED" else "TO_BE_WATCHED"

        return when (TrackerReconciliationPolicy.decideWatchlistPull(existing, addedAt)) {
            TrackerReconciliationPolicy.WatchlistPullAction.INSERT_LOCAL -> {
                watchlistDao.insert(
                    WatchlistEntity(
                        mediaId = meta.mediaId,
                        profileId = profileId,
                        title = meta.title,
                        posterUrl = meta.poster,
                        backdropUrl = meta.backdrop,
                        mediaType = if (isTv) "TV_SERIES" else "MOVIE",
                        rating = null,
                        year = meta.year,
                        status = status,
                        addedTimestamp = addedAt,
                        isDirty = true,
                        isDeleted = false,
                        clientUpdatedAtMs = maxOf(System.currentTimeMillis(), addedAt)
                    )
                )
                true
            }
            TrackerReconciliationPolicy.WatchlistPullAction.KEEP_LOCAL -> {
                val cur = existing!!
                val needsArtwork = (cur.posterUrl.isNullOrBlank() && !meta.poster.isNullOrBlank())
                if (needsArtwork) {
                    watchlistDao.backfillArtwork(
                        mediaId = cur.mediaId,
                        profileId = profileId,
                        posterUrl = meta.poster,
                        backdropUrl = meta.backdrop,
                        rating = null,
                        year = meta.year
                    )
                }
                if (cur.status != status) {
                    watchlistDao.updateStatus(cur.mediaId, status, profileId)
                    true
                } else needsArtwork
            }
            TrackerReconciliationPolicy.WatchlistPullAction.RESURRECT_REMOTE_NEWER -> {
                val cur = existing!!
                watchlistDao.insert(
                    cur.copy(
                        isDeleted = false,
                        isDirty = true,
                        status = status,
                        addedTimestamp = addedAt,
                        posterUrl = cur.posterUrl ?: meta.poster,
                        backdropUrl = cur.backdropUrl ?: meta.backdrop,
                        clientUpdatedAtMs = maxOf(System.currentTimeMillis(), addedAt)
                    )
                )
                true
            }
            TrackerReconciliationPolicy.WatchlistPullAction.SKIP_LOCAL_TOMBSTONE_AND_REMOVE_REMOTE -> false
        }
    }

    private suspend fun applyRemoteRemoval(profileId: String, mediaId: String): Boolean {
        val existing = watchlistDao.getRawItem(mediaId, profileId) ?: return false
        if (existing.isDeleted) return false
        watchlistDao.softDelete(mediaId, profileId)
        return true
    }

    private suspend fun applyProgress(
        profileId: String,
        item: StremioLibraryItem,
        meta: RemoteMeta,
        isTv: Boolean
    ): Boolean {
        val state = item.state
        val resumeOffset = state.timeOffset
        val episode = if (isTv) state.resumeEpisode() else null
        val watched = isWatched(item, isTv)

        // Sem progresso e sem assistido: nada para aplicar no histórico.
        if (resumeOffset <= 0L && !watched) return false

        val season = episode?.first
        val episodeNumber = episode?.second

        val mediaId = meta.mediaId
        val rows = playbackDao.getAllForMedia(mediaId, profileId)
        val matching = if (isTv && season != null && episodeNumber != null) {
            rows.filter { it.seasonNumber == season && it.episodeNumber == episodeNumber }
        } else if (isTv) {
            rows
        } else {
            rows.filter { it.seasonNumber == null }
        }

        val remoteTs = parseInstant(state.lastWatched)
            ?: parseInstant(item.mtime)
            ?: System.currentTimeMillis()

        val duration = state.duration.takeIf { it > 0L }
            ?: matching.firstOrNull()?.durationMs?.takeIf { it > 0L }
            ?: meta.durationMs
            ?: DEFAULT_DURATION_MS

        val position = resumeOffset.coerceAtMost(duration)
        val isCompleted = watched || (isTv && watched) || state.finishedByRatio

        val decision = TrackerReconciliationPolicy.decidePlaybackPull(
            localRowsForMedia = matching,
            remoteEventTsMs = remoteTs,
            remoteIsCompleted = isCompleted,
            isSyntheticPlaceholder = false
        )

        return when (decision) {
            TrackerReconciliationPolicy.PlaybackPullAction.SKIP_LOCAL_DELETED_OR_DISMISSED -> false
            TrackerReconciliationPolicy.PlaybackPullAction.SKIP_LOCAL_NEWER_OR_COMPLETED -> {
                // Ainda assim marca o assistido remoto, que é informação cumulativa.
                applyWatchedOnly(profileId, item, meta, isTv, matching, mediaId, season, episodeNumber, remoteTs)
            }
            TrackerReconciliationPolicy.PlaybackPullAction.APPLY_REMOTE -> {
                val preferred = matching.firstOrNull { !it.isDeleted }
                val provider = preferred?.provider ?: PROVIDER
                val id = preferred?.id
                    ?: PlaybackHistoryEntity.buildId(provider, mediaId, season, episodeNumber, profileId)

                playbackDao.upsert(
                    PlaybackHistoryEntity(
                        id = id,
                        mediaId = mediaId,
                        title = meta.title,
                        episodeTitle = preferred?.episodeTitle,
                        seasonNumber = season,
                        episodeNumber = episodeNumber,
                        posterUrl = preferred?.posterUrl ?: meta.poster,
                        backdropUrl = preferred?.backdropUrl ?: meta.backdrop,
                        currentPositionMs = if (isCompleted) duration else position,
                        durationMs = duration,
                        lastWatchedTimestamp = maxOf(preferred?.lastWatchedTimestamp ?: 0L, remoteTs),
                        isCompleted = isCompleted,
                        provider = provider,
                        mediaType = if (isTv) "TV_SERIES" else "MOVIE",
                        isDismissedFromContinueWatching = false,
                        profileId = profileId,
                        isDirty = true,
                        isDeleted = false,
                        clientUpdatedAtMs = maxOf(
                            preferred?.clientUpdatedAtMs ?: 0L,
                            remoteTs
                        )
                    )
                )
                true
            }
        }
    }

    private suspend fun applyWatchedOnly(
        profileId: String,
        item: StremioLibraryItem,
        meta: RemoteMeta,
        isTv: Boolean,
        matching: List<PlaybackHistoryEntity>,
        mediaId: String,
        season: Int?,
        episodeNumber: Int?,
        remoteTs: Long
    ): Boolean {
        if (!isWatched(item, isTv)) return false
        val preferred = matching.firstOrNull { !it.isDeleted }
        if (preferred?.isCompleted == true) return false

        val duration = preferred?.durationMs?.takeIf { it > 0L }
            ?: item.state.duration.takeIf { it > 0L }
            ?: meta.durationMs
            ?: DEFAULT_DURATION_MS
        val provider = preferred?.provider ?: PROVIDER
        val id = preferred?.id
            ?: PlaybackHistoryEntity.buildId(provider, mediaId, season, episodeNumber, profileId)

        playbackDao.upsert(
            PlaybackHistoryEntity(
                id = id,
                mediaId = mediaId,
                title = meta.title,
                episodeTitle = preferred?.episodeTitle,
                seasonNumber = season,
                episodeNumber = episodeNumber,
                posterUrl = preferred?.posterUrl ?: meta.poster,
                backdropUrl = preferred?.backdropUrl ?: meta.backdrop,
                currentPositionMs = duration,
                durationMs = duration,
                lastWatchedTimestamp = maxOf(preferred?.lastWatchedTimestamp ?: 0L, remoteTs),
                isCompleted = true,
                provider = provider,
                mediaType = if (isTv) "TV_SERIES" else "MOVIE",
                isDismissedFromContinueWatching = false,
                profileId = profileId,
                isDirty = true,
                isDeleted = false,
                clientUpdatedAtMs = maxOf(preferred?.clientUpdatedAtMs ?: 0L, remoteTs)
            )
        )
        return true
    }

    /* ------------------------------------------------------------------ */
    /*                              PUSH                                   */
    /* ------------------------------------------------------------------ */

    /**
     * Envia a watchlist local para o Stremio: adiciona o que falta e remove
     * (tombstone) o que saiu localmente. Não mexe em progresso.
     */
    suspend fun pushWatchlist(profileId: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val authKey = prefs.stremioAuthKey.first()
            if (authKey.isBlank()) return@runCatching 0

            val remote = api.datastoreGet(authKey, "libraryItem", all = true).getOrThrow()
            val remoteById = remote.associateBy { it.id }
            val remoteResolvedIds = remote.mapNotNull { it.id.takeIf { id -> id.startsWith("tt") } }.toSet()

            val allLocal = watchlistDao.getAllWatchlistIncludingDeleted(profileId)
            val changes = mutableListOf<StremioLibraryItem>()
            var count = 0

            for (local in allLocal) {
                val isTv = local.mediaType.equals("TV_SERIES", ignoreCase = true) ||
                    local.mediaType.equals("ANIME", ignoreCase = true)
                val stremioId = resolveStremioId(local.mediaId, isTv) ?: continue
                val existing = remoteById[stremioId]

                if (local.isDeleted) {
                    if (existing != null && existing.isInLibrary) {
                        changes.add(
                            existing.copy(
                                removed = true,
                                temp = false,
                                mtime = nowIso()
                            )
                        )
                        count++
                    }
                    continue
                }

                if (existing?.isInLibrary == true) {
                    // Já está na biblioteca remota: só atualiza o nome/pôster se vazio.
                    if (existing.name.isBlank() || existing.poster.isNullOrBlank()) {
                        changes.add(
                            existing.copy(
                                name = existing.name.ifBlank { local.title },
                                poster = existing.poster ?: local.posterUrl,
                                mtime = nowIso()
                            )
                        )
                        count++
                    }
                    continue
                }

                changes.add(
                    buildLibraryItem(
                        stremioId = stremioId,
                        title = local.title,
                        poster = local.posterUrl,
                        isTv = isTv,
                        existing = existing,
                        forceInLibrary = true
                    )
                )
                count++
            }

            if (changes.isNotEmpty()) {
                api.datastorePut(authKey, "libraryItem", changes).getOrThrow()
            }
            remoteResolvedIds.size // keep reference, informational
            count
        }
    }

    /**
     * Envia o progresso/assistido de uma única mídia para o Stremio.
     * Chamado ao finalizar um item ou ao pausar (via agendador).
     */
    suspend fun pushProgress(
        mediaId: String,
        isTv: Boolean,
        season: Int? = null,
        episode: Int? = null,
        positionMs: Long,
        durationMs: Long,
        isCompleted: Boolean,
        title: String? = null,
        poster: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val authKey = prefs.stremioAuthKey.first()
            if (authKey.isBlank()) return@runCatching
            val enabled = prefs.stremioSyncEnabled.first()
            if (!enabled) return@runCatching

            val stremioId = resolveStremioId(mediaId, isTv) ?: return@runCatching

            writeMutex.withLock {
                val remote = api.datastoreGet(authKey, "libraryItem", ids = listOf(stremioId), all = false)
                    .getOrThrow()
                    .firstOrNull()
                val prev = remote?.state ?: StremioLibraryItemState()

                val effectiveDuration = durationMs.takeIf { it > 0L } ?: prev.duration
                val effectivePosition = when {
                    isCompleted -> 0L
                    positionMs >= 0L -> positionMs
                    else -> prev.timeOffset
                }.coerceAtMost(effectiveDuration.takeIf { it > 0L } ?: Long.MAX_VALUE)

                val state = if (isTv && season != null && episode != null) {
                    val videos = cinemetaVideos(stremioId)
                    val watchedKeys = StremioWatchedBitfield.decode(prev.watched, videos).toMutableSet()
                    if (isCompleted) watchedKeys.add(season to episode)
                    val encoded = if (videos.isNotEmpty()) {
                        StremioWatchedBitfield.encode(watchedKeys, videos)
                    } else {
                        prev.watched
                    }
                    prev.copy(
                        lastWatched = nowIso(),
                        timeOffset = effectivePosition,
                        timeWatched = effectivePosition.takeIf { it > 0L } ?: prev.timeWatched,
                        overallTimeWatched = maxOf(prev.overallTimeWatched, effectivePosition),
                        duration = effectiveDuration.takeIf { it > 0L } ?: prev.duration,
                        season = season,
                        episode = episode,
                        videoId = "$stremioId:$season:$episode",
                        watched = encoded,
                        timesWatched = maxOf(prev.timesWatched, watchedKeys.size)
                    )
                } else {
                    prev.copy(
                        lastWatched = nowIso(),
                        timeOffset = effectivePosition,
                        timeWatched = effectivePosition.takeIf { it > 0L } ?: prev.timeWatched,
                        overallTimeWatched = maxOf(prev.overallTimeWatched, effectivePosition),
                        duration = effectiveDuration.takeIf { it > 0L } ?: prev.duration,
                        videoId = stremioId,
                        flaggedWatched = if (isCompleted) 1 else prev.flaggedWatched,
                        timesWatched = if (isCompleted) maxOf(1, prev.timesWatched) else prev.timesWatched
                    )
                }

                val item = buildLibraryItem(
                    stremioId = stremioId,
                    title = title ?: remote?.name.orEmpty(),
                    poster = poster ?: remote?.poster,
                    isTv = isTv,
                    existing = remote,
                    forceInLibrary = false,
                    stateOverride = state
                )
                api.datastorePut(authKey, "libraryItem", listOf(item)).getOrThrow()
            }
        }
    }

    /** Sincroniza a watchlist nos dois sentidos (pull já aplicado antes). */
    suspend fun syncAll(profileId: String): Result<Unit> = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            runCatching {
                val authKey = prefs.stremioAuthKey.first()
                if (authKey.isBlank()) return@runCatching
                pullLibrary(profileId).getOrThrow()
                pushWatchlist(profileId).getOrThrow()
                Unit
            }
        }
    }

    /* ------------------------------------------------------------------ */
    /*                            HELPERS                                  */
    /* ------------------------------------------------------------------ */

    private data class RemoteMeta(
        val mediaId: String,
        val title: String,
        val poster: String?,
        val backdrop: String?,
        val year: Int?,
        val durationMs: Long?
    )

    /**
     * Converte o id do Stremio (tt…/tmdb:) para o id canônico do Catflix
     * (TMDB numérico quando possível) e completa arte/metadata.
     */
    private suspend fun hydrate(item: StremioLibraryItem, isTv: Boolean): RemoteMeta {
        val rawId = item.id
        val imdbId = rawId.takeIf { it.startsWith("tt") }
        var tmdbId: String? = rawId.removePrefix("tmdb:").takeIf { it.all(Char::isDigit) }

        if (tmdbId == null && imdbId != null) {
            tmdbId = TmdbBridge.findTmdbIdByImdb(httpClient, imdbId, isTv)
                ?: TmdbBridge.getCachedTmdbIdByImdb(imdbId)
        }

        val mediaId = tmdbId ?: imdbId ?: rawId
        val cached = tmdbId?.let { TmdbBridge.getCachedEnrichedDetails(it, isTv) }

        return RemoteMeta(
            mediaId = mediaId,
            title = cached?.title?.takeIf { it.isNotBlank() } ?: item.name,
            poster = item.poster ?: cached?.posterUrl,
            backdrop = cached?.backdropUrl ?: item.poster,
            year = cached?.year,
            durationMs = cached?.runtimeMinutes?.takeIf { it > 0 }?.let { it * 60_000L }
        )
    }

    /** Converte o id canônico do Catflix no id que o Stremio entende. */
    private suspend fun resolveStremioId(mediaId: String, isTv: Boolean): String? {
        val clean = mediaId.trim().removePrefix("tmdb:").removePrefix("tmdb/")
        if (clean.startsWith("tt")) return clean
        val numeric = clean.toLongOrNull() ?: return null
        return TmdbBridge.resolveImdbId(httpClient, numeric.toString(), isTv) ?: "tmdb:$numeric"
    }

    private fun buildLibraryItem(
        stremioId: String,
        title: String,
        poster: String?,
        isTv: Boolean,
        existing: StremioLibraryItem?,
        forceInLibrary: Boolean,
        stateOverride: StremioLibraryItemState? = null
    ): StremioLibraryItem {
        val now = nowIso()
        val removed: Boolean
        val temp: Boolean
        if (forceInLibrary) {
            removed = false
            temp = false
        } else if (existing != null) {
            removed = existing.removed
            temp = existing.temp
        } else {
            removed = true
            temp = true
        }

        return StremioLibraryItem(
            id = stremioId,
            type = if (isTv) "series" else "movie",
            name = title.ifBlank { existing?.name.orEmpty() },
            poster = poster ?: existing?.poster,
            posterShape = existing?.posterShape ?: "poster",
            removed = removed,
            temp = temp,
            ctime = existing?.ctime ?: now,
            mtime = now,
            state = stateOverride ?: existing?.state ?: StremioLibraryItemState(),
            extras = existing?.extras ?: emptyMap()
        )
    }

    private fun isWatched(item: StremioLibraryItem, isTv: Boolean): Boolean {
        if (!isTv) return item.state.movieWatched
        val resume = item.state.resumeEpisode()
        if (resume == null) return item.state.timesWatched > 0
        val videos = cinemetaCache[item.id].orEmpty()
        if (videos.isEmpty()) return item.state.timesWatched > 0
        return StremioWatchedBitfield.decode(item.state.watched, videos).contains(resume)
    }

    /** Lista de episódios do Cinemeta, necessária para ler/escrever o bitfield. */
    private suspend fun cinemetaVideos(imdbId: String): List<StremioWatchedBitfield.Video> {
        cinemetaCache[imdbId]?.let { return it }
        if (!imdbId.startsWith("tt")) return emptyList()
        val result = runCatching {
            val request = Request.Builder()
                .url("https://v3-cinemeta.strem.io/meta/series/$imdbId.json")
                .header("User-Agent", "CatFlix/1.0 (Android; Stremio Sync)")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching emptyList()
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return@runCatching emptyList()
                val videos = JSONObject(body).optJSONObject("meta")?.optJSONArray("videos")
                    ?: return@runCatching emptyList()
                val list = ArrayList<StremioWatchedBitfield.Video>(videos.length())
                for (i in 0 until videos.length()) {
                    val v = videos.optJSONObject(i) ?: continue
                    val id = v.optString("id", "")
                    if (id.isBlank()) continue
                    list.add(
                        StremioWatchedBitfield.Video(
                            id = id,
                            season = if (v.has("season") && !v.isNull("season")) v.optInt("season") else null,
                            episode = if (v.has("episode") && !v.isNull("episode")) v.optInt("episode") else null,
                            released = v.optString("released", "").takeIf { it.isNotBlank() }
                                ?: v.optString("firstAired", "").takeIf { it.isNotBlank() }
                        )
                    )
                }
                list
            }
        }.getOrDefault(emptyList())
        if (result.isNotEmpty()) cinemetaCache[imdbId] = result
        return result
    }

    private fun parseInstant(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        return runCatching { Instant.parse(raw).toEpochMilli() }
            .recoverCatching {
                java.time.OffsetDateTime.parse(raw).toInstant().toEpochMilli()
            }
            .recoverCatching {
                java.time.LocalDateTime.parse(raw.take(19))
                    .toInstant(java.time.ZoneOffset.UTC).toEpochMilli()
            }
            .getOrNull()
    }

    private fun nowIso(): String = Instant.now().toString()

    companion object {
        private const val TAG = "StremioLibrarySync"
        private const val PROVIDER = "stremio"
        private const val DEFAULT_DURATION_MS = 2_700_000L

        @Volatile
        private var instance: StremioLibrarySyncManager? = null

        fun getInstance(context: Context): StremioLibrarySyncManager =
            instance ?: synchronized(this) {
                instance ?: StremioLibrarySyncManager(context.applicationContext).also { instance = it }
            }
    }
}
