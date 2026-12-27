package com.catflix.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LiveSourceDao {

    @Query("SELECT * FROM live_source ORDER BY sortOrder, name COLLATE NOCASE")
    fun observeSources(): Flow<List<LiveSourceEntity>>

    @Query("SELECT * FROM live_source ORDER BY sortOrder, name COLLATE NOCASE")
    suspend fun observeSourcesOnce(): List<LiveSourceEntity>

    @Query("SELECT * FROM live_source WHERE enabled = 1 ORDER BY sortOrder, name COLLATE NOCASE")
    suspend fun enabledSources(): List<LiveSourceEntity>

    @Query("SELECT * FROM live_source WHERE id = :id")
    suspend fun source(id: String): LiveSourceEntity?

    @Query("SELECT COUNT(*) FROM live_source")
    suspend fun count(): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM live_source")
    suspend fun maxOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(source: LiveSourceEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(sources: List<LiveSourceEntity>)

    @Update
    suspend fun update(source: LiveSourceEntity)

    @Delete
    suspend fun delete(source: LiveSourceEntity)

    @Query("DELETE FROM live_source WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE live_source SET lastRefreshAt = :at, lastError = :error WHERE id = :id")
    suspend fun markRefreshed(id: String, at: Long, error: String?)
}
