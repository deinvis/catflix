package com.catflix.data.live

import android.content.Context
import com.catflix.core.live.M3uPlaylist
import com.catflix.core.live.SaimoCatalog
import com.catflix.core.live.SaimoGuide
import com.catflix.core.live.XmltvGuide
import com.catflix.data.local.AppDatabase
import com.catflix.data.local.LiveSourceDao
import com.catflix.data.local.LiveSourceEntity
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/** O que o teste de conexão encontrou numa fonte. */
data class LiveSourceProbe(
    val channels: Int = 0,
    val programs: Int = 0,
    /** Avisos que não impedem salvar (ex.: guia vazio). */
    val notes: List<String> = emptyList()
) {
    val isEmpty: Boolean get() = channels == 0 && programs == 0
}

/**
 * Leitura e escrita das fontes de canais.
 *
 * Fica separado do [LiveRepository] de propósito: aqui é o cadastro (a fonte
 * existe? está ligada? em que ordem?), lá é a importação. O editor de
 * Configurações usa só esta classe, então mexer no cadastro nunca dispara um
 * download sem querer.
 */
class LiveSourceRepository private constructor(context: Context) {

    private val dao: LiveSourceDao = AppDatabase.getInstance(context).liveSourceDao()
    private val fetcher: LiveFetcher = HttpLiveFetcher()

    fun observe(): Flow<List<LiveSourceEntity>> = dao.observeSources()

    suspend fun all(): List<LiveSourceEntity> = withContext(Dispatchers.IO) {
        ensureDefaultSourcesExist()
        dao.enabledSources()
    }

    suspend fun ensureDefaultSourcesExist() = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val guideOpenEpg = "https://www.open-epg.com/files/brazil.xml.gz"

        val defaultSources = listOf(
            LiveSourceEntity("saimo", "Saimo", LiveSourceKind.SAIMO.storage, catalogUrl = "https://canais-saimo.pages.dev/catalogo.txt", tablesUrl = "https://canais-saimo.pages.dev/guia.txt", guideUrl = "https://canais-saimo.pages.dev/epg.json", guideFormat = "JSON", enabled = true, sortOrder = 0, lastRefreshAt = now),
            LiveSourceEntity("saimo-mix-canais", "Saimo - Mix Canais", LiveSourceKind.SAIMO.storage, catalogUrl = "https://mix-canais.pages.dev/catalogo.txt", enabled = true, sortOrder = 1, lastRefreshAt = now),
            LiveSourceEntity("saimo-mix-filmes", "Saimo - Mix Filmes & Séries", LiveSourceKind.SAIMO.storage, catalogUrl = "https://mix-filmes.pages.dev/catalogo.txt", enabled = true, sortOrder = 2, lastRefreshAt = now),
            LiveSourceEntity("iptv-brasil", "IPTV Brasil", LiveSourceKind.M3U.storage, playlistUrl = "https://github.com/iptv-com/iptv/raw/refs/heads/main/lists/brazil.m3u", guideUrl = "https://iptv-epg.org/files/epg-br.xml.gz", guideFormat = "XMLTV", enabled = true, sortOrder = 3, lastRefreshAt = now),
            LiveSourceEntity("ramys-canais", "Ramys - Canais", LiveSourceKind.M3U.storage, playlistUrl = "https://raw.githubusercontent.com/Ramys/Iptv-Brasil-2027/main/Canais.m3u8", guideUrl = guideOpenEpg, guideFormat = "XMLTV", enabled = true, sortOrder = 4, lastRefreshAt = now),
            LiveSourceEntity("ramys-br01", "Ramys - Canais BR 01", LiveSourceKind.M3U.storage, playlistUrl = "https://raw.githubusercontent.com/Ramys/Iptv-Brasil-2027/main/CanaisBR01.m3u8", guideUrl = guideOpenEpg, guideFormat = "XMLTV", enabled = true, sortOrder = 5, lastRefreshAt = now),
            LiveSourceEntity("ramys-br02", "Ramys - Canais BR 02", LiveSourceKind.M3U.storage, playlistUrl = "https://raw.githubusercontent.com/Ramys/Iptv-Brasil-2027/main/CanaisBR02.m3u8", guideUrl = guideOpenEpg, guideFormat = "XMLTV", enabled = true, sortOrder = 6, lastRefreshAt = now),
            LiveSourceEntity("ramys-br03", "Ramys - Canais BR 03", LiveSourceKind.M3U.storage, playlistUrl = "https://raw.githubusercontent.com/Ramys/Iptv-Brasil-2027/main/CanaisBR03.m3u8", guideUrl = guideOpenEpg, guideFormat = "XMLTV", enabled = true, sortOrder = 7, lastRefreshAt = now),
            LiveSourceEntity("ramys-br04", "Ramys - Canais BR 04", LiveSourceKind.M3U.storage, playlistUrl = "https://raw.githubusercontent.com/Ramys/Iptv-Brasil-2027/main/CanaisBR04.m3u8", guideUrl = guideOpenEpg, guideFormat = "XMLTV", enabled = true, sortOrder = 8, lastRefreshAt = now),
            LiveSourceEntity("ramys-so-canais", "Ramys - Só Canais", LiveSourceKind.M3U.storage, playlistUrl = "https://raw.githubusercontent.com/Ramys/Iptv-Brasil-2027/main/S%C3%B3-Canais.m3u8", guideUrl = guideOpenEpg, guideFormat = "XMLTV", enabled = true, sortOrder = 9, lastRefreshAt = now),
            LiveSourceEntity("ramys-so-canais-2", "Ramys - Só Canais 2", LiveSourceKind.M3U.storage, playlistUrl = "https://raw.githubusercontent.com/Ramys/Iptv-Brasil-2027/main/S%C3%B3-Canais%20(2).m3u8", guideUrl = guideOpenEpg, guideFormat = "XMLTV", enabled = true, sortOrder = 10, lastRefreshAt = now),
            LiveSourceEntity("ramys-filmes-series", "Ramys - Filmes & Séries", LiveSourceKind.M3U.storage, playlistUrl = "https://raw.githubusercontent.com/Ramys/Iptv-Brasil-2027/main/Filmes-Series.m3u8", guideUrl = guideOpenEpg, guideFormat = "XMLTV", enabled = true, sortOrder = 11, lastRefreshAt = now),
            LiveSourceEntity("ramys-filmes-series-2", "Ramys - Filmes & Séries 2", LiveSourceKind.M3U.storage, playlistUrl = "https://raw.githubusercontent.com/Ramys/Iptv-Brasil-2027/main/Filmes-Series-2.m3u8", guideUrl = guideOpenEpg, guideFormat = "XMLTV", enabled = true, sortOrder = 12, lastRefreshAt = now),
            LiveSourceEntity("free-epg-de", "Free-EPG DE Brasil", LiveSourceKind.M3U.storage, playlistUrl = "https://free-epg.de/api/playlists/br.m3u", guideUrl = "https://free-epg.de/api/epg/br.xml.gz", guideFormat = "XMLTV", enabled = true, sortOrder = 13, lastRefreshAt = now),
            LiveSourceEntity("iptv-epg-org", "IPTV-EPG Org Brasil", LiveSourceKind.GUIDE.storage, guideUrl = "https://iptv-epg.org/files/epg-br.xml", guideFormat = "XMLTV", enabled = true, sortOrder = 14, lastRefreshAt = now)
        )

        for (source in defaultSources) {
            if (dao.source(source.id) == null) {
                dao.insert(source)
            }
        }
    }

    /**
     * Salva a fonte: cria quando [id] é nulo, atualiza quando existe.
     *
     * O `id` nunca muda, porque é dele que a tela de canais tira o "de qual
     * fonte veio este canal". Renomear é seguro; trocar o tipo também — os
     * campos que não pertencem ao novo tipo são limpos para não ficarem
     * esquecidos no banco.
     */
    suspend fun save(
        id: String?,
        name: String,
        kind: LiveSourceKind,
        catalogUrl: String? = null,
        tablesUrl: String? = null,
        playlistUrl: String? = null,
        guideUrl: String? = null,
        guideFormat: GuideFormat = GuideFormat.XMLTV
    ): String = withContext(Dispatchers.IO) {
        val existing = id?.let { dao.source(it) }
        val sourceId = existing?.id ?: "source-${UUID.randomUUID()}"
        val cleaned = LiveSourceEntity(
            id = sourceId,
            name = name.trim().ifBlank { defaultName(kind) },
            kind = kind.storage,
            catalogUrl = catalogUrl.takeIf { kind == LiveSourceKind.SAIMO }?.trim()?.ifBlank { null },
            tablesUrl = tablesUrl.takeIf { kind == LiveSourceKind.SAIMO }?.trim()?.ifBlank { null },
            playlistUrl = playlistUrl.takeIf { kind == LiveSourceKind.M3U }?.trim()?.ifBlank { null },
            guideUrl = guideUrl?.trim()?.ifBlank { null },
            guideFormat = guideFormat.storage,
            enabled = existing?.enabled ?: true,
            sortOrder = existing?.sortOrder ?: (dao.maxOrder() + 1),
            lastRefreshAt = existing?.lastRefreshAt ?: 0L,
            lastError = existing?.lastError
        )
        dao.insert(cleaned)
        sourceId
    }

    suspend fun setEnabled(id: String, enabled: Boolean) = withContext(Dispatchers.IO) {
        dao.source(id)?.let { dao.update(it.copy(enabled = enabled)) }
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) { dao.deleteById(id) }

    /**
     * Move uma fonte para cima ou para baixo.
     *
     * A ordem é a lista inteira reescrita: trocar `sortOrder` de duas linhas
     * com valores repetidos (o que acontece depois de apagar uma fonte do
     * meio) deixaria a ordem indefinida.
     */
    suspend fun move(id: String, up: Boolean) = withContext(Dispatchers.IO) {
        val ordered = dao.observeSourcesOnce()
        val index = ordered.indexOfFirst { it.id == id }
        if (index < 0) return@withContext
        val target = if (up) index - 1 else index + 1
        if (target !in ordered.indices) return@withContext
        val reordered = ordered.toMutableList().apply {
            val moved = removeAt(index)
            add(target, moved)
        }
        reordered.forEachIndexed { order, source ->
            if (source.sortOrder != order) dao.update(source.copy(sortOrder = order))
        }
    }

    /**
     * Baixa a fonte sem gravar nada, para o editor poder avisar antes de salvar
     * ("0 canais" é quase sempre URL errada).
     */
    suspend fun probe(
        kind: LiveSourceKind,
        catalogUrl: String?,
        tablesUrl: String?,
        playlistUrl: String?,
        guideUrl: String?,
        guideFormat: GuideFormat
    ): LiveSourceProbe = withContext(Dispatchers.IO) {
        var channels = 0
        var programs = 0
        val notes = mutableListOf<String>()

        when (kind) {
            LiveSourceKind.SAIMO -> {
                val catalog = catalogUrl?.ifBlank { null } ?: throw IOException("informe o catálogo")
                channels = SaimoCatalog.channels(fetcher.text(catalog)).size
                guideUrl?.ifBlank { null }?.let { url ->
                    val schedule = SaimoGuide.schedule(fetcher.text(url))
                    programs = schedule.values.sumOf { it.size }
                    when {
                        schedule.isEmpty() -> notes += "o guia respondeu, mas veio sem programas"
                        tablesUrl.isNullOrBlank() -> notes += "sem a tabela de nomes, o guia não casa com os canais"
                    }
                }
            }
            LiveSourceKind.M3U -> {
                val playlist = playlistUrl?.ifBlank { null } ?: throw IOException("informe a playlist")
                channels = M3uPlaylist.channels(fetcher.text(playlist)).size
                guideUrl?.ifBlank { null }?.let { url ->
                    programs = when (guideFormat) {
                        GuideFormat.XMLTV -> XmltvGuide.read(fetcher.text(url).byteInputStream())
                            .sumOf { it.programs.size }
                        GuideFormat.JSON -> SaimoGuide.schedule(fetcher.text(url))
                            .values.sumOf { it.size }
                    }
                }
            }
            LiveSourceKind.GUIDE -> {
                val url = guideUrl?.ifBlank { null } ?: throw IOException("informe o guia")
                programs = when (guideFormat) {
                    GuideFormat.XMLTV -> XmltvGuide.read(fetcher.text(url).byteInputStream())
                        .sumOf { it.programs.size }
                    GuideFormat.JSON -> SaimoGuide.schedule(fetcher.text(url))
                        .values.sumOf { it.size }
                }
            }
        }

        LiveSourceProbe(channels = channels, programs = programs, notes = notes)
    }

    private fun defaultName(kind: LiveSourceKind): String = when (kind) {
        LiveSourceKind.SAIMO -> "Saimo"
        LiveSourceKind.M3U -> "Playlist IPTV"
        LiveSourceKind.GUIDE -> "Guia XMLTV"
    }

    companion object {
        @Volatile
        private var instance: LiveSourceRepository? = null

        fun getInstance(context: Context): LiveSourceRepository =
            instance ?: synchronized(this) {
                instance ?: LiveSourceRepository(context.applicationContext).also { instance = it }
            }
    }
}
