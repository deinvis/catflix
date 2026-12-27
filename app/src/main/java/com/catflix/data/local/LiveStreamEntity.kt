package com.catflix.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * Um endereço reproduzível de um canal.
 *
 * A chave é `(channelId, url)` porque a mesma URL pode aparecer duas vezes na
 * lista de origem, mas nunca precisa ser tentada duas vezes pelo player.
 * `sortOrder` guarda a ordem de preferência da fonte.
 */
@Entity(
    tableName = "live_stream",
    primaryKeys = ["channelId", "url"],
    indices = [Index("channelId")],
    foreignKeys = [
        ForeignKey(
            entity = LiveChannelEntity::class,
            parentColumns = ["id"],
            childColumns = ["channelId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class LiveStreamEntity(
    val channelId: String,
    val url: String,
    val referer: String? = null,
    val userAgent: String? = null,
    val keyId: String? = null,
    val key: String? = null,
    val quality: String? = null,
    val label: String? = null,
    val sortOrder: Int = 0
)
