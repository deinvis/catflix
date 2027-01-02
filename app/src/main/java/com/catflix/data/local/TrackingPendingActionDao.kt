package com.catflix.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackingPendingActionDao {
    @Query("SELECT * FROM tracking_pending_actions WHERE profileId = :profileId ORDER BY updatedAt ASC")
    fun observePendingActions(profileId: String): Flow<List<TrackingPendingActionEntity>>

    @Query("SELECT * FROM tracking_pending_actions WHERE profileId = :profileId ORDER BY updatedAt ASC")
    suspend fun getPendingActions(profileId: String): List<TrackingPendingActionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAction(action: TrackingPendingActionEntity)

    @Query("DELETE FROM tracking_pending_actions WHERE id = :id")
    suspend fun deleteAction(id: Long)

    @Query("DELETE FROM tracking_pending_actions WHERE profileId = :profileId AND itemKey = :itemKey")
    suspend fun deleteByItemKey(profileId: String, itemKey: String)

    @Query("DELETE FROM tracking_pending_actions")
    suspend fun clearAll()
}
