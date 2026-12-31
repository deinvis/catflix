package com.catflix.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** Canal com o que o cartão da lista mostra: agora e em seguida. */
data class LiveChannelWithNow(
    val id: String,
    val displayName: String,
    val logoUrl: String?,
    val groupName: String?,
    val playable: Boolean,
    val nowTitle: String?,
    val nowStart: Long?,
    val nowStop: Long?,
    val nextTitle: String?,
    val nextStart: Long?
)

@Dao
interface LiveDao {

    // ── Leitura ───────────────────────────────────────────────────────────

    @Query(
        """
        SELECT c.id, c.displayName, c.logoUrl, c.groupName, c.playable,
               p.title AS nowTitle, p.startMillis AS nowStart, p.stopMillis AS nowStop,
               (SELECT n.title FROM live_program n
                 WHERE n.channelId = c.id AND n.startMillis > :now
                 ORDER BY n.startMillis LIMIT 1) AS nextTitle,
               (SELECT n.startMillis FROM live_program n
                 WHERE n.channelId = c.id AND n.startMillis > :now
                 ORDER BY n.startMillis LIMIT 1) AS nextStart
        FROM live_channel c
        LEFT JOIN live_program p
               ON p.channelId = c.id AND :now >= p.startMillis AND :now < p.stopMillis
        ORDER BY c.displayName COLLATE NOCASE
        """
    )
    fun observeChannels(now: Long): Flow<List<LiveChannelWithNow>>

    @Query("SELECT DISTINCT groupName FROM live_channel WHERE groupName IS NOT NULL ORDER BY groupName COLLATE NOCASE")
    fun observeGroups(): Flow<List<String>>

    @Query("SELECT COUNT(*) FROM live_channel")
    suspend fun channelCount(): Int

    @Query("SELECT * FROM live_channel WHERE id = :channelId")
    suspend fun channel(channelId: String): LiveChannelEntity?

    @Query("SELECT * FROM live_stream WHERE channelId = :channelId ORDER BY sortOrder")
    suspend fun streamsOf(channelId: String): List<LiveStreamEntity>

    @Query("SELECT * FROM live_program WHERE stopMillis > :from")
    suspend fun allSchedules(from: Long): List<EpgProgramEntity>

    @Query(
        """
        SELECT * FROM live_program
        WHERE channelId = :channelId AND stopMillis > :from
        ORDER BY startMillis
        """
    )
    fun observeSchedule(channelId: String, from: Long): Flow<List<EpgProgramEntity>>

    @Query(
        """
        SELECT * FROM live_program
        WHERE channelId = :channelId AND stopMillis > :from
        ORDER BY startMillis
        """
    )
    suspend fun scheduleOf(channelId: String, from: Long): List<EpgProgramEntity>

    @Query(
        """
        SELECT MIN(startMillis) FROM live_program WHERE startMillis > :now
        """
    )
    suspend fun nextProgramStart(now: Long): Long?

    // ── Escrita (importação em bloco) ─────────────────────────────────────

    @Transaction
    suspend fun replaceCatalog(
        channels: List<LiveChannelEntity>,
        streams: List<LiveStreamEntity>
    ) {
        clearStreams()
        clearChannels()
        insertChannels(channels)
        insertStreams(streams)
    }

    @Transaction
    suspend fun replaceGuide(programs: List<EpgProgramEntity>) {
        clearPrograms()
        insertPrograms(programs)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannels(channels: List<LiveChannelEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStreams(streams: List<LiveStreamEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrograms(programs: List<EpgProgramEntity>)

    @Query("DELETE FROM live_channel")
    suspend fun clearChannels()

    @Query("DELETE FROM live_stream")
    suspend fun clearStreams()

    @Query("DELETE FROM live_program")
    suspend fun clearPrograms()

    @Query("DELETE FROM live_program WHERE stopMillis < :before")
    suspend fun prunePrograms(before: Long)
}
