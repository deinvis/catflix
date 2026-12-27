package com.catflix.data.local

import androidx.room.Entity
import androidx.room.Index

/**
 * Programa da grade.
 *
 * Sem chave estrangeira para `live_channel` de propósito: a grade é trocada
 * em bloco e pode citar canais que o catálogo atual não tem (o guia só serve
 * de referência). Filtrar por canal com `INNER JOIN` já resolve a exibição.
 */
@Entity(
    tableName = "live_program",
    primaryKeys = ["channelId", "startMillis"],
    indices = [Index("startMillis"), Index("stopMillis")]
)
data class EpgProgramEntity(
    /** Identidade do canal, igual a [LiveChannelEntity.id]. */
    val channelId: String,
    val title: String,
    val description: String? = null,
    val category: String? = null,
    val startMillis: Long,
    val stopMillis: Long
)
