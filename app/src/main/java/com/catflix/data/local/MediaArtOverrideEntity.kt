package com.catflix.data.local

import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "media_art_override",
    primaryKeys = ["mediaId", "profileId"],
    indices = [Index(value = ["profileId", "clientUpdatedAtMs"])]
)
data class MediaArtOverrideEntity(
    val mediaId: String,
    val profileId: String = "default_user",
    val mediaType: String = "MOVIE",
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val isDeleted: Boolean = false,
    val isDirty: Boolean = true,
    val clientUpdatedAtMs: Long = System.currentTimeMillis()
)
