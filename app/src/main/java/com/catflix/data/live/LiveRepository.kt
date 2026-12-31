package com.catflix.data.live

import android.content.Context
import androidx.annotation.WorkerThread
import com.catflix.core.live.EpgChannel
import com.catflix.core.live.EpgProgram
import com.catflix.core.live.GuideLookup
import com.catflix.core.live.M3uPlaylist
import com.catflix.core.live.NameGuide
import com.catflix.core.live.SaimoGuide
import com.catflix.core.live.LiveChannel
import com.catflix.core.live.LiveMerge
import com.catflix.core.live.LiveStream
import com.catflix.core.live.ChannelName
import com.catflix.core.live.XmltvGuide
import com.catflix.data.local.AppDatabase
import com.catflix.data.local.EpgProgramEntity
import com.catflix.data.local.LiveChannelEntity
import com.catflix.data.local.LiveDao
import com.catflix.data.local.LiveSourceDao
import com.catflix.data.local.LiveStreamEntity
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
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
 * Importa o catálogo de canais do EPG e mantém índice de streams sob demanda das playlists M3U.
 */
class LiveRepository private constructor(
    context: Context,
    private val fetcher: LiveFetcher = HttpLiveFetcher(cacheDir = File(context.cacheDir, "live"))
) {

    private val appContext = context.applicationContext
    private val dao: LiveDao = AppDatabase.getInstance(appContext).liveDao()
    private val sourceDao: LiveSourceDao = AppDatabase.getInstance(appContext).liveSourceDao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    private val _status = MutableStateFlow<LiveStatus>(LiveStatus.Idle)
    val status: StateFlow<LiveStatus> = _status.asStateFlow()

    /** Índice em memória de streams por identidade / baseKey de canal, unindo todas as listas M3U. */
    private val streamIndex = ConcurrentHashMap<String, MutableList<LiveStream>>()

    /** Importa em segundo plano, sem bloquear quem chamou. */
    fun refreshInBackground(force: Boolean = false) {
        scope.launch { refresh(force) }
    }

    /**
     * Importa todas as fontes ativas.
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
                val guides = mutableListOf<GuideLookup>()
                val guidesByUrl = HashMap<String, GuideLookup>()

                // Limpa o índice de streams atual antes de recolher
                streamIndex.clear()

                sources.forEachIndexed { index, source ->
                    _status.value = LiveStatus.Loading(
                        step = source.name,
                        progress = index.toFloat() / sources.size
                    )
                    try {
                        collect(source, guides, guidesByUrl)
                        safelyMarkRefreshed(source.id, null)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Throwable) {
                        val reason = when (error) {
                            is IOException -> error.message ?: "falha de rede"
                            is IllegalArgumentException -> "formato inválido"
                            is OutOfMemoryError -> "arquivo grande demais para o aparelho"
                            else -> error.message?.takeIf { it.isNotBlank() } ?: error.javaClass.simpleName
                        }
                        failures += "${source.name}: $reason"
                        safelyMarkRefreshed(source.id, reason)
                        android.util.Log.w(TAG, "Falha ao importar fonte ${source.name}", error)
                    }
                }

                if (guides.isEmpty()) {
                    _status.value = LiveStatus.Failed(
                        failures.firstOrNull() ?: "Não foi possível carregar o guia de canais (EPG)"
                    )
                    return@withLock
                }

                _status.value = LiveStatus.Loading("organizando", 0.9f)
                val merged = withContext(Dispatchers.Default) { LiveMerge.build(guides) }
                if (merged.channels.isEmpty()) {
                    _status.value = LiveStatus.Failed("As fontes responderam, mas nenhum canal válido foi encontrado no guia")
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
        } catch (error: Throwable) {
            android.util.Log.e(TAG, "Falha inesperada ao atualizar EPG e listas IPTV", error)
            _status.value = LiveStatus.Failed(
                error.message?.takeIf { it.isNotBlank() }
                    ?.let { "Falha ao atualizar listas: $it" }
                    ?: "Falha inesperada ao atualizar listas IPTV"
            )
        } finally {
            withContext(Dispatchers.IO) {
                File(appContext.cacheDir, "live").listFiles()?.forEach { it.delete() }
            }
        }
    }

    private suspend fun safelyMarkRefreshed(sourceId: String, error: String?) {
        try {
            sourceDao.markRefreshed(sourceId, System.currentTimeMillis(), error)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (dbError: Throwable) {
            android.util.Log.w(TAG, "Não foi possível salvar o status da fonte $sourceId", dbError)
        }
    }

    private suspend fun collect(
        source: LiveSourceSpec,
        guides: MutableList<GuideLookup>,
        guidesByUrl: MutableMap<String, GuideLookup>
    ) {
        val attachGuide: suspend (String?, GuideFormat) -> Unit = { url, format ->
            url?.takeIf { it.isNotBlank() }?.let { guides += guide(it, format, guidesByUrl) }
        }

        when (source.kind) {
            LiveSourceKind.SAIMO -> {
                val tables = source.tablesUrl?.let { SaimoGuide.tables(fetcher.text(it)) }
                val schedule = source.guideUrl?.let { SaimoGuide.schedule(fetcher.text(it)) }.orEmpty()
                if (schedule.isNotEmpty()) {
                    guides += SaimoGuideLookup(schedule)
                }
            }
            LiveSourceKind.M3U -> {
                source.playlistUrl?.let { url ->
                    try {
                        fetcher.open(url).use { input ->
                            M3uPlaylist.channels(input).forEach { channel ->
                                val identity = channel.identity
                                val base = ChannelName.baseKey(channel.name)
                                channel.streams.forEach { stream ->
                                    streamIndex.getOrPut(identity) { mutableListOf() } += stream
                                    streamIndex.getOrPut(base) { mutableListOf() } += stream
                                }
                            }
                        }
                    } catch (e: Throwable) {
                        android.util.Log.w(TAG, "Falha ao ler playlist ${source.name}", e)
                    }
                }
                attachGuide(source.guideUrl, source.guideFormat)
            }
            LiveSourceKind.GUIDE -> attachGuide(source.guideUrl, source.guideFormat)
        }
    }

    private suspend fun guide(
        url: String,
        format: GuideFormat,
        cache: MutableMap<String, GuideLookup>
    ): GuideLookup {
        val key = "$format::$url"
        cache[key]?.let { return it }

        val lookup = when (format) {
            GuideFormat.JSON -> {
                val schedule = SaimoGuide.schedule(fetcher.text(url))
                if (schedule.isEmpty()) NameGuide(emptyList())
                else SaimoGuideLookup(schedule)
            }
            GuideFormat.XMLTV -> {
                val now = System.currentTimeMillis()
                NameGuide(
                    fetcher.open(url).use { input ->
                        XmltvGuide.read(input, now - KEEP_PAST_MILLIS - DAY_MILLIS, now + KEEP_FUTURE_MILLIS)
                    }
                )
            }
        }
        cache[key] = lookup
        return lookup
    }

    /**
     * Resolve os streams para um canal sob demanda, unindo e desduplicando URLs entre as listas configuradas.
     */
    suspend fun streamsFor(channelId: String): List<LiveStreamEntity> = withContext(Dispatchers.IO) {
        val channel = dao.channel(channelId) ?: return@withContext emptyList()
        val identity = channel.id
        val baseKey = ChannelName.baseKey(channel.name)

        val rawStreams = mutableListOf<LiveStream>()
        streamIndex[identity]?.let { rawStreams += it }
        streamIndex[baseKey]?.let { rawStreams += it }

        if (rawStreams.isEmpty()) {
            // Se o índice em memória estiver vazio (ex: app reiniciado), lê as playlists ativas sob demanda
            val sources = sourceDao.enabledSources().filter { it.playlistUrl != null }
            for (source in sources) {
                val url = source.playlistUrl ?: continue
                try {
                    fetcher.open(url).use { input ->
                        M3uPlaylist.channels(input).forEach { pc ->
                            if (pc.identity == identity || ChannelName.baseKey(pc.name) == baseKey) {
                                rawStreams += pc.streams
                            }
                        }
                    }
                } catch (e: Throwable) {
                    android.util.Log.w(TAG, "Falha ao buscar streams sob demanda na playlist ${source.name}", e)
                }
            }
        }

        // Desduplica por URL entre as diferentes listas ("pode haver links repetidos entre uma lista e outra")
        val uniqueUrls = LinkedHashSet<String>()
        val result = mutableListOf<LiveStreamEntity>()
        var sortOrder = 0
        for (stream in rawStreams) {
            if (uniqueUrls.add(stream.url)) {
                result += LiveStreamEntity(
                    channelId = channelId,
                    url = stream.url,
                    referer = stream.referer,
                    userAgent = stream.userAgent,
                    keyId = stream.keyId,
                    key = stream.key,
                    quality = stream.quality,
                    label = stream.label,
                    sortOrder = sortOrder++
                )
            }
        }
        result
    }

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
        val programs = ArrayList<EpgProgramEntity>(merged.programs.values.sumOf { it.size })

        for (channel in merged.channels) {
            val id = channel.identity
            channels += channel.toEntity(id, now)
            merged.programs[id].orEmpty()
                .asSequence()
                .filter { it.stopMillis > from && it.startMillis < to }
                .forEach { programs += it.toEntity(id) }
        }

        // Salva apenas canais e grade (streams são buscados sob demanda das playlists)
        dao.replaceCatalog(channels, emptyList())
        dao.replaceGuide(programs.distinctBy { it.channelId to it.startMillis })
        dao.prunePrograms(from)
    }

    private fun LiveChannel.toEntity(id: String, now: Long) = LiveChannelEntity(
        id = id,
        name = name,
        displayName = displayName,
        logoUrl = logoUrl,
        groupName = group,
        playable = true, // Todos os canais do guia têm busca de stream sob demanda nas playlists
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

        private const val MAX_AGE_MILLIS = 6 * 60 * 60 * 1000L
        private const val KEEP_PAST_MILLIS = 3 * 60 * 60 * 1000L
        private const val KEEP_FUTURE_MILLIS = 48 * 60 * 60 * 1000L
        private const val DAY_MILLIS = 24 * 60 * 60 * 1000L

        @Volatile
        private var instance: LiveRepository? = null

        fun getInstance(context: Context): LiveRepository =
            instance ?: synchronized(this) {
                instance ?: LiveRepository(context).also { instance = it }
            }
    }
}

/** Helper para Saimo schedule como GuideLookup */
class SaimoGuideLookup(private val schedule: Map<String, List<EpgProgram>>) : GuideLookup {
    private val channels = schedule.map { (id, programs) -> EpgChannel(id = id, name = id, programs = programs) }

    override fun programsFor(name: String): List<EpgProgram> =
        schedule[ChannelName.identity(name)] ?: schedule[ChannelName.baseKey(name)] ?: emptyList()

    override fun declared(): List<Pair<String, List<EpgProgram>>> =
        schedule.entries.map { it.key to it.value }

    val allChannels: List<EpgChannel> get() = channels
}
