package com.catflix.data.local

import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "dropped_media",
    primaryKeys = ["mediaId", "profileId"],
    indices = [Index(value = ["profileId", "clientUpdatedAtMs"])]
)
data class DroppedMediaEntity(
    val mediaId: String,
    val profileId: String = "default_user",
    val isDropped: Boolean = true,
    val isDirty: Boolean = true,
    val isDeleted: Boolean = false,
    val clientUpdatedAtMs: Long = System.currentTimeMillis()
)
