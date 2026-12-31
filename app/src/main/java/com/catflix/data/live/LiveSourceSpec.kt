package com.catflix.data.live

import com.catflix.data.local.LiveSourceEntity

/**
 * Uma fonte já validada, pronta para o importador.
 *
 * Existe para o importador não saber nada de Room: a entidade é convertida aqui
 * ([from]) e o resto do fluxo trabalha só com o que faz sentido.
 */
data class LiveSourceSpec(
    val id: String,
    val name: String,
    val kind: LiveSourceKind,
    val catalogUrl: String? = null,
    val tablesUrl: String? = null,
    val playlistUrl: String? = null,
    val guideUrl: String? = null,
    val guideFormat: GuideFormat = GuideFormat.XMLTV
) {
    /** A fonte consegue oferecer canais reproduzíveis. */
    val hasChannels: Boolean
        get() = when (kind) {
            LiveSourceKind.SAIMO -> !catalogUrl.isNullOrBlank()
            LiveSourceKind.M3U -> !playlistUrl.isNullOrBlank()
            LiveSourceKind.GUIDE -> false
        }

    val hasGuide: Boolean get() = !guideUrl.isNullOrBlank()

    companion object {
        /** `null` para fonte incompleta, que o importador apenas ignora. */
        fun from(entity: LiveSourceEntity): LiveSourceSpec? {
            val kind = LiveSourceKind.fromStorage(entity.kind) ?: return null
            return LiveSourceSpec(
                id = entity.id,
                name = entity.name,
                kind = kind,
                catalogUrl = entity.catalogUrl?.ifBlank { null },
                tablesUrl = entity.tablesUrl?.ifBlank { null },
                playlistUrl = entity.playlistUrl?.ifBlank { null },
                guideUrl = entity.guideUrl?.ifBlank { null },
                guideFormat = GuideFormat.fromStorage(entity.guideFormat)
                    ?: GuideFormat.infer(entity.guideUrl)
            )
        }
    }
}

/** O que o importador precisa para baixar uma fonte. */
interface LiveFetcher {

    /** Texto do arquivo em [url]. Lança [java.io.IOException] em falha. */
    suspend fun text(url: String): String

    /**
     * Baixa [url] para um arquivo temporário, sem passar pelo heap.
     *
     * É o caminho usado por playlists e guias XMLTV, que passam de dezenas de
     * megabytes descomprimidos. O padrão delega para [text] e atende a
     * implementações simples (testes, fontes pequenas).
     */
    suspend fun open(url: String): Downloaded {
        val body = text(url)
        val file = java.io.File.createTempFile("live-", ".src")
        file.writeText(body)
        return Downloaded(file)
    }
}
