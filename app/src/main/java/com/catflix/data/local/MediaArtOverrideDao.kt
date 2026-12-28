package com.catflix.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaArtOverrideDao {
    @Query("SELECT * FROM media_art_override WHERE mediaId = :mediaId AND profileId = :profileId LIMIT 1")
    fun observe(mediaId: String, profileId: String): Flow<MediaArtOverrideEntity?>

    @Query("SELECT * FROM media_art_override WHERE mediaId = :mediaId AND profileId = :profileId LIMIT 1")
    suspend fun get(mediaId: String, profileId: String): MediaArtOverrideEntity?

    @Query("SELECT * FROM media_art_override WHERE isDirty = 1 ORDER BY clientUpdatedAtMs DESC")
    suspend fun getDirtyRows(): List<MediaArtOverrideEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MediaArtOverrideEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<MediaArtOverrideEntity>)

    @Query("UPDATE media_art_override SET isDirty = 0 WHERE mediaId = :mediaId AND profileId = :profileId AND clientUpdatedAtMs = :clientUpdatedAtMs")
    suspend fun markCleanExact(mediaId: String, profileId: String, clientUpdatedAtMs: Long)

    @Query("DELETE FROM media_art_override WHERE mediaId = :mediaId AND profileId = :profileId")
    suspend fun delete(mediaId: String, profileId: String)
}
