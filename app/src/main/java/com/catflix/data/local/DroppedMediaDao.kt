package com.catflix.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DroppedMediaDao {
    @Query("SELECT * FROM dropped_media WHERE mediaId = :mediaId AND profileId = :profileId AND isDeleted = 0 LIMIT 1")
    fun observeDropped(mediaId: String, profileId: String): Flow<DroppedMediaEntity?>

    @Query("SELECT * FROM dropped_media WHERE mediaId = :mediaId AND profileId = :profileId AND isDeleted = 0 LIMIT 1")
    suspend fun get(mediaId: String, profileId: String): DroppedMediaEntity?

    @Query("SELECT mediaId FROM dropped_media WHERE profileId = :profileId AND isDropped = 1 AND isDeleted = 0")
    suspend fun getDroppedMediaIds(profileId: String): List<String>

    @Query("SELECT mediaId FROM dropped_media WHERE profileId = :profileId AND isDropped = 1 AND isDeleted = 0")
    fun observeDroppedMediaIds(profileId: String): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DroppedMediaEntity)

    @Query("UPDATE dropped_media SET isDeleted = 1, isDirty = 1, clientUpdatedAtMs = :now WHERE mediaId = :mediaId AND profileId = :profileId")
    suspend fun markDeleted(mediaId: String, profileId: String, now: Long)

    @Query("SELECT * FROM dropped_media WHERE isDirty = 1")
    suspend fun getDirtyRows(): List<DroppedMediaEntity>

    @Query("UPDATE dropped_media SET isDirty = 0 WHERE mediaId = :mediaId AND profileId = :profileId AND clientUpdatedAtMs = :clientUpdatedAtMs")
    suspend fun markCleanExact(mediaId: String, profileId: String, clientUpdatedAtMs: Long)

    @Query("SELECT * FROM dropped_media WHERE mediaId = :mediaId AND profileId = :profileId LIMIT 1")
    suspend fun getRawItem(mediaId: String, profileId: String): DroppedMediaEntity?
}
