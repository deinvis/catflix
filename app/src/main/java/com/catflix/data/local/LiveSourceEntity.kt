package com.catflix.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Uma fonte de canais e/ou de grade.
 *
 * Uma fonte pode trazer só canais (playlist M3U), só grade (XMLTV) ou as duas
 * coisas (o Saimo publica catálogo, tabelas e `epg.json` no mesmo host).
 *
 * [kind] guarda o tipo em texto para o banco não depender do enum do app na
 * hora de migrar; o valor inválido é ignorado na leitura.
 */
@Entity(tableName = "live_source", indices = [Index("sortOrder")])
data class LiveSourceEntity(
    @PrimaryKey val id: String,
    val name: String,
    /** `SAIMO`, `M3U` ou `GUIDE`. */
    val kind: String,
    /** Saimo: `catalogo.txt`. */
    val catalogUrl: String? = null,
    /** Saimo: `guia.txt`, que traduz nome de canal para chave da grade. */
    val tablesUrl: String? = null,
    /** M3U: playlist com `#EXTINF`. */
    val playlistUrl: String? = null,
    /** Grade da fonte: `epg.json`, `epg-leve.json` ou XMLTV (`.xml`/`.xml.gz`). */
    val guideUrl: String? = null,
    /** `JSON` (formato do Saimo) ou `XMLTV`. */
    val guideFormat: String? = null,
    val enabled: Boolean = true,
    val sortOrder: Int = 0,
    val lastRefreshAt: Long = 0L,
    val lastError: String? = null
)
