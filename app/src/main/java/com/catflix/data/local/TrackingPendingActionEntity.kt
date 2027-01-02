package com.catflix.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tracking_pending_actions",
    indices = [Index("itemKey")]
)
data class TrackingPendingActionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: String,
    val provider: String?,
    val action: String,
    val itemKey: String,
    val mediaKind: String,
    val tmdbId: Int?,
    val imdbId: String?,
    val title: String?,
    val posterUrl: String?,
    val year: Int?,
    val season: Int?,
    val episode: Int?,
    val favorite: Boolean?,
    val watched: Boolean?,
    val progress: Float?,
    val durationMs: Long?,
    val scrobbleKind: String?,
    val updatedAt: Long,
    val attempts: Int = 0,
    val lastError: String? = null
)
