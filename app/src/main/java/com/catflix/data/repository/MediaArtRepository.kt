package com.catflix.data.repository

import android.content.Context
import com.catflix.data.local.AppDatabase
import com.catflix.data.local.MediaArtOverrideEntity
import com.catflix.data.profile.ProfileManager
import com.catflix.data.sync.supabase.SupabaseSyncManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

class MediaArtRepository private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val dao = AppDatabase.getInstance(appContext).mediaArtOverrideDao()
    private val profileManager = ProfileManager.getInstance(appContext)

    private fun normalizeProfileId(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        return if (trimmed.isBlank() || trimmed == "primary_profile") "default_user" else trimmed
    }

    private fun profileId(): String = normalizeProfileId(profileManager.activeProfile.value.id)

    fun observeOverride(mediaId: String): Flow<MediaArtOverrideEntity?> =
        profileManager.activeProfile.flatMapLatest { profile ->
            dao.observe(mediaId, normalizeProfileId(profile.id))
        }.map { row -> row?.takeUnless { it.isDeleted } }

    suspend fun getOverride(mediaId: String): MediaArtOverrideEntity? {
        val row = dao.get(mediaId, profileId())
        return row?.takeUnless { it.isDeleted }
    }

    suspend fun saveOverride(mediaId: String, mediaType: String, posterUrl: String?, backdropUrl: String?): MediaArtOverrideEntity {
        val now = System.currentTimeMillis()
        val existing = dao.get(mediaId, profileId())
        val entity = MediaArtOverrideEntity(
            mediaId = mediaId,
            profileId = profileId(),
            mediaType = mediaType,
            posterUrl = posterUrl ?: existing?.posterUrl,
            backdropUrl = backdropUrl ?: existing?.backdropUrl,
            isDeleted = false,
            isDirty = true,
            clientUpdatedAtMs = maxOf(now, (existing?.clientUpdatedAtMs ?: 0L) + 1L)
        )
        dao.upsert(entity)
        try {
            val loader = coil3.SingletonImageLoader.get(appContext)
            posterUrl?.let { loader.diskCache?.remove(it); loader.memoryCache?.remove(coil3.memory.MemoryCache.Key(it)) }
            backdropUrl?.let { loader.diskCache?.remove(it); loader.memoryCache?.remove(coil3.memory.MemoryCache.Key(it)) }
        } catch (_: Throwable) {}
        SupabaseSyncManager.getInstance(appContext).scheduleSync()
        return entity
    }

    suspend fun clearOverride(mediaId: String, mediaType: String) {
        val now = System.currentTimeMillis()
        val existing = dao.get(mediaId, profileId())
        dao.upsert(
            MediaArtOverrideEntity(
                mediaId = mediaId,
                profileId = profileId(),
                mediaType = mediaType,
                posterUrl = null,
                backdropUrl = null,
                isDeleted = true,
                isDirty = true,
                clientUpdatedAtMs = maxOf(now, (existing?.clientUpdatedAtMs ?: 0L) + 1L)
            )
        )
        try {
            val loader = coil3.SingletonImageLoader.get(appContext)
            existing?.posterUrl?.let { loader.diskCache?.remove(it); loader.memoryCache?.remove(coil3.memory.MemoryCache.Key(it)) }
            existing?.backdropUrl?.let { loader.diskCache?.remove(it); loader.memoryCache?.remove(coil3.memory.MemoryCache.Key(it)) }
        } catch (_: Throwable) {}
        SupabaseSyncManager.getInstance(appContext).scheduleSync()
    }

    suspend fun refreshFromCloud(mediaId: String, mediaTypeHint: String? = null): MediaArtOverrideEntity? {
        val supabase = SupabaseSyncManager.getInstance(appContext)
        val session = supabase.sessionFlow.first() ?: return getOverride(mediaId)
        val remote = supabase.restClient.pullMediaArtForItem(session.userId, profileId(), mediaId).getOrNull() ?: return getOverride(mediaId)
        val local = dao.get(mediaId, profileId())
        val shouldApply = local == null ||
            remote.clientUpdatedAtMs > local.clientUpdatedAtMs ||
            (remote.clientUpdatedAtMs == local.clientUpdatedAtMs && !local.isDirty)
        if (shouldApply) {
            val merged = MediaArtOverrideEntity(
                mediaId = mediaId,
                profileId = profileId(),
                mediaType = remote.mediaType.ifBlank { mediaTypeHint ?: local?.mediaType ?: "MOVIE" },
                posterUrl = remote.posterUrl,
                backdropUrl = remote.backdropUrl,
                isDeleted = remote.isDeleted,
                isDirty = false,
                clientUpdatedAtMs = remote.clientUpdatedAtMs
            )
            dao.upsert(merged)
        }
        return getOverride(mediaId)
    }

    companion object {
        @Volatile private var instance: MediaArtRepository? = null
        fun getInstance(context: Context): MediaArtRepository = instance ?: synchronized(this) {
            instance ?: MediaArtRepository(context).also { instance = it }
        }
    }
}
