package com.catflix.data.live

import android.content.Context
import androidx.annotation.WorkerThread
import com.catflix.core.live.EpgProgram
import com.catflix.core.live.GuideIndex
import com.catflix.core.live.GuideLookup
import com.catflix.core.live.M3uPlaylist
import com.catflix.core.live.NameGuide
import com.catflix.core.live.SaimoCatalog
import com.catflix.core.live.SaimoGuide
import com.catflix.core.live.LiveChannel
import com.catflix.core.live.LiveMerge
import com.catflix.core.live.XmltvGuide
import com.catflix.data.local.AppDatabase
import com.catflix.data.local.EpgProgramEntity
import com.catflix.data.local.LiveChannelEntity
import com.catflix.data.local.LiveDao
import com.catflix.data.local.LiveSourceDao
import com.catflix.data.local.LiveStreamEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

/** O que a tela de canais precisa saber sobre a importação. */
sealed interface LiveStatus {
    data object Idle : LiveStatus

    /** [step] é o arquivo que está sendo baixado; [progress] vai de 0 a 1. */
    data class Loading(val step: String, val progress: Float) : LiveStatus

    data class Ready(
        val channels: Int,
        val withGuide: Int,
        val programs: Int,
        val updatedAtMillis: Long,
        /** Fontes que falharam nesta rodada, com o motivo. */
        val failures: List<String> = emptyList()
    ) : LiveStatus

    data class Failed(val message: String) : LiveStatus

    val isReady: Boolean get() = this is Ready
}

/**
 * Importa todas as fontes de canais e de grade configuradas.
 *
 * A regra de "quando atualizar" fica aqui: o catálogo muda pouco, a grade muda
 * todo dia. Uma importação baixa uma vez cada arquivo das fontes ativas e só
 * roda quando o dado está velho, quando o usuário pede ([refresh] com
 * `force`), ou quando o banco está vazio.
 *
 * O trabalho pesado (download, parse, merge, escrita) acontece fora da main
 * thread; a tela observa [status] e o banco ao mesmo tempo.
 */
class LiveRepository private constructor(
    context: Context,
    private val fetcher: LiveFetcher = HttpLiveFetcher()
) {

    private val appContext = context.applicationContext
    private val dao: LiveDao = AppDatabase.getInstance(appContext).liveDao()
    private val sourceDao: LiveSourceDao = AppDatabase.getInstance(appContext).liveSourceDao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    private val _status = MutableStateFlow<LiveStatus>(LiveStatus.Idle)
    val status: StateFlow<LiveStatus> = _status.asStateFlow()

    /** Importa em segundo plano, sem bloquear quem chamou. */
    fun refreshInBackground(force: Boolean = false) {
        scope.launch { refresh(force) }
    }

    /**
     * Importa todas as fontes ativas.
     *
     * [force] ignora o cache: sem ele, uma importação só acontece quando a
     * última passou de [MAX_AGE_MILLIS] ou quando o banco está vazio.
     */
    suspend fun refresh(force: Boolean = false) {
        try {
            mutex.withLock {
                val sources = sourceDao.enabledSources()
                    .mapNotNull(LiveSourceSpec::from)
                    .filter { it.hasChannels || it.hasGuide }

                val cachedChannels = dao.channelCount()
                if (!force && cachedChannels > 0 && !isStale(sources)) return@withLock
                if (sources.isEmpty()) {
                    _status.value = LiveStatus.Failed("Nenhuma fonte ativa em Configurações → Canais ao vivo")
                    return@withLock
                }

                val failures = mutableListOf<String>()
                val playlists = mutableListOf<LiveChannel>()
                val guides = mutableListOf<GuideLookup>()

                sources.forEachIndexed { index, source ->
                    _status.value = LiveStatus.Loading(
                        step = source.name,
                        progress = index.toFloat() / sources.size
                    )
                    try {
                        collect(source, playlists, guides)
                        safelyMarkRefreshed(source.id, null)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        // Uma fonte quebrada não pode derrubar a atualização inteira.
                        val reason = when (error) {
                            is IOException -> error.message ?: "falha de rede"
                            is IllegalArgumentException -> "formato inválido"
                            else -> error.message?.takeIf { it.isNotBlank() } ?: error.javaClass.simpleName
                        }
                        failures += "${source.name}: $reason"
                        safelyMarkRefreshed(source.id, reason)
                        android.util.Log.w(TAG, "Falha ao importar fonte ${source.name}", error)
                    }
                }

                if (playlists.isEmpty() && guides.isEmpty()) {
                    _status.value = LiveStatus.Failed(
                        failures.firstOrNull() ?: "Não foi possível carregar os canais"
                    )
                    return@withLock
                }

                _status.value = LiveStatus.Loading("organizando", 0.9f)
                val merged = withContext(Dispatchers.Default) { LiveMerge.build(playlists, guides) }
                if (merged.channels.isEmpty()) {
                    _status.value = LiveStatus.Failed("As fontes responderam, mas nenhuma transmissão válida foi encontrada")
                    return@withLock
                }
                withContext(Dispatchers.IO) { write(merged) }

                _status.value = LiveStatus.Ready(
                    channels = merged.channels.size,
                    withGuide = merged.programs.size,
                    programs = merged.programs.values.sumOf { it.size },
                    updatedAtMillis = System.currentTimeMillis(),
                    failures = failures
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            // Também cobre falhas de banco/merge fora do download. A exceção não
            // deve escapar do ViewModelScope e encerrar o processo do aplicativo.
            android.util.Log.e(TAG, "Falha inesperada ao atualizar listas IPTV", error)
            _status.value = LiveStatus.Failed(
                error.message?.takeIf { it.isNotBlank() }
                    ?.let { "Falha ao atualizar listas: $it" }
                    ?: "Falha inesperada ao atualizar listas IPTV"
            )
        }
    }

    private suspend fun safelyMarkRefreshed(sourceId: String, error: String?) {
        try {
            sourceDao.markRefreshed(sourceId, System.currentTimeMillis(), error)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (dbError: Exception) {
            android.util.Log.w(TAG, "Não foi possível salvar o status da fonte $sourceId", dbError)
        }
    }

    /** Baixa o que a fonte oferece e anexa ao que já foi coletado. */
    private suspend fun collect(
        source: LiveSourceSpec,
        playlists: MutableList<LiveChannel>,
        guides: MutableList<GuideLookup>
    ) {
        when (source.kind) {
            LiveSourceKind.SAIMO -> {
                source.catalogUrl?.let { playlists += SaimoCatalog.channels(fetcher.text(it)) }
                val tables = source.tablesUrl?.let { SaimoGuide.tables(fetcher.text(it)) }
                val schedule = source.guideUrl?.let {
                    SaimoGuide.schedule(fetcher.text(it))
                }.orEmpty()
                if (schedule.isNotEmpty()) {
                    guides += GuideIndex(tables ?: SaimoGuide.tables(""), schedule)
                }
            }
            LiveSourceKind.M3U -> {
                source.playlistUrl?.let { playlists += M3uPlaylist.channels(fetcher.text(it)) }
                source.guideUrl?.let { guides += readGuide(it, source.guideFormat) }
            }
            LiveSourceKind.GUIDE -> {
                source.guideUrl?.let { guides += readGuide(it, source.guideFormat) }
            }
        }
    }

    /** Lê a grade da fonte no formato que ela declara. */
    private suspend fun readGuide(url: String, format: GuideFormat): GuideLookup {
        val text = fetcher.text(url)
        return when (format) {
            GuideFormat.JSON -> {
                val schedule = SaimoGuide.schedule(text)
                if (schedule.isEmpty()) NameGuide(emptyList())
                else GuideIndex(SaimoGuide.tables(""), schedule)
            }
            GuideFormat.XMLTV -> NameGuide(
                XmltvGuide.read(text.byteInputStream()).map { it.name to it.programs }
            )
        }
    }

    /** O dado é velho quando a fonte mais antiga passou do limite. */
    private suspend fun isStale(sources: List<LiveSourceSpec>): Boolean {
        val now = System.currentTimeMillis()
        val stamps = sources.map { sourceDao.source(it.id)?.lastRefreshAt ?: 0L }
        return stamps.isEmpty() || stamps.any { now - it > MAX_AGE_MILLIS }
    }

    @WorkerThread
    private suspend fun write(merged: LiveMerge.Result) {
        val now = System.currentTimeMillis()
        val from = now - KEEP_PAST_MILLIS
        val to = now + KEEP_FUTURE_MILLIS

        val channels = ArrayList<LiveChannelEntity>(merged.channels.size)
        val streams = ArrayList<LiveStreamEntity>(merged.channels.size * 2)
        val programs = ArrayList<EpgProgramEntity>(merged.programs.values.sumOf { it.size })

        for (channel in merged.channels) {
            val id = channel.identity
            channels += channel.toEntity(id, now)
            channel.streams.forEachIndexed { index, stream ->
                streams += LiveStreamEntity(
                    channelId = id,
                    url = stream.url,
                    referer = stream.referer,
                    userAgent = stream.userAgent,
                    keyId = stream.keyId,
                    key = stream.key,
                    quality = stream.quality,
                    label = stream.label,
                    sortOrder = index
                )
            }
            merged.programs[id].orEmpty()
                .asSequence()
                .filter { it.stopMillis > from && it.startMillis < to }
                .forEach { programs += it.toEntity(id) }
        }

        dao.replaceCatalog(channels, streams)
        dao.replaceGuide(programs.distinctBy { it.channelId to it.startMillis })
        dao.prunePrograms(from)
    }

    private fun LiveChannel.toEntity(id: String, now: Long) = LiveChannelEntity(
        id = id,
        name = name,
        displayName = displayName,
        logoUrl = logoUrl,
        groupName = group,
        playable = streams.isNotEmpty(),
        updatedAt = now
    )

    private fun EpgProgram.toEntity(channelId: String) = EpgProgramEntity(
        channelId = channelId,
        title = title,
        description = description,
        category = category,
        startMillis = startMillis,
        stopMillis = stopMillis
    )

    companion object {
        private const val TAG = "LiveRepository"

        /** Seis horas: a grade não muda mais rápido que isso. */
        private const val MAX_AGE_MILLIS = 6 * 60 * 60 * 1000L

        /** Guarda o que já passou para o "agora" nunca ficar sem programa. */
        private const val KEEP_PAST_MILLIS = 3 * 60 * 60 * 1000L

        /** Dois dias é o bastante para a lista rolar sem buracos. */
        private const val KEEP_FUTURE_MILLIS = 48 * 60 * 60 * 1000L

        @Volatile
        private var instance: LiveRepository? = null

        fun getInstance(context: Context): LiveRepository =
            instance ?: synchronized(this) {
                instance ?: LiveRepository(context).also { instance = it }
            }
    }
}
