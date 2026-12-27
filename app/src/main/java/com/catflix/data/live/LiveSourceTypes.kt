package com.catflix.data.live

/**
 * Tipos de fonte que o editor de canais conhece.
 *
 * O nome vai para o banco como texto; [fromStorage] devolve `null` para valor
 * desconhecido (fonte criada por versão futura, por exemplo) em vez de estourar.
 */
enum class LiveSourceKind(val storage: String) {
    /** Catálogo + tabelas + `epg.json` do Saimo. */
    SAIMO("SAIMO"),

    /** Playlist M3U com `#EXTINF`. */
    M3U("M3U"),

    /** Guia XMLTV avulso, sem canais próprios. */
    GUIDE("GUIDE");

    companion object {
        fun fromStorage(value: String?): LiveSourceKind? =
            entries.firstOrNull { it.storage.equals(value, ignoreCase = true) }
    }
}

/** Formato do arquivo de grade. */
enum class GuideFormat(val storage: String) {
    /** `{"g":{chave:[[inicio,fim,titulo,descricao]]}}`, como o do Saimo. */
    JSON("JSON"),

    /** XMLTV (`<tv><channel/><programme/></tv>`). */
    XMLTV("XMLTV");

    companion object {
        fun fromStorage(value: String?): GuideFormat? =
            entries.firstOrNull { it.storage.equals(value, ignoreCase = true) }

        /** Deduz pelo endereço quando a fonte antiga não gravou o formato. */
        fun infer(url: String?): GuideFormat {
            val path = url?.substringBefore('?')?.lowercase().orEmpty()
            return if (path.endsWith(".json")) JSON else XMLTV
        }
    }
}
