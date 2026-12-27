package com.catflix.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Canal de TV ao vivo do catálogo.
 *
 * `id` é a identidade calculada por `ChannelName.identity`, não um contador:
 * ela é estável entre atualizações de lista e guia, então favoritos e
 * histórico de canais sobrevivem à troca de fonte.
 */
@Entity(
    tableName = "live_channel",
    indices = [Index("displayName"), Index("groupName")]
)
data class LiveChannelEntity(
    @PrimaryKey val id: String,
    /** Nome como veio da fonte, para volta ao original e depuração. */
    val name: String,
    /** Nome já limpo e em caixa alta — o que a tela mostra. */
    val displayName: String,
    val logoUrl: String? = null,
    val groupName: String? = null,
    /** Canal só existe no guia e não tem stream: aparece, mas não abre. */
    val playable: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)
