package com.catflix.data.live

import android.content.Context
import androidx.annotation.WorkerThread
import com.catflix.core.live.EpgProgram
import com.catflix.core.live.GuideIndex
import com.catflix.core.live.GuideTables
import com.catflix.core.live.LiveCatalog
import com.catflix.core.live.LiveChannel
import com.catflix.core.live.SaimoCatalog
import com.catflix.core.live.SaimoGuide
import com.catflix.data.local.AppDatabase
import com.catflix.data.local.EpgProgramEntity
import com.catflix.data.local.LiveChannelEntity
import com.catflix.data.local.LiveDao
import com.catflix.data.local.LiveStreamEntity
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
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/** O que a tela de canais precisa saber sobre a importação. */
sealed interface LiveStatus {
    data object Idle : LiveStatus

    /** [step] é o arquivo que está sendo baixado; [progress] vai de 0 a 1. */
    data class Loading(val step: String, val progress: Float) : LiveStatus

    data class Ready(
        val channels: Int,
        val withGuide: Int,
        val programs: Int,
        val updatedAtMillis: Long
    ) : LiveStatus

    data class Failed(val message: String) : LiveStatus

    val isReady: Boolean get() = this is Ready
}

/**
 * Baixa o catálogo de canais e a grade, e grava tudo no banco em bloco.
 *
 * A regra de "quando atualizar" fica aqui: o catálogo muda pouco, a grade muda
 * todo dia. Uma importação completa custa três requisições (~3,6 MB), então
 * ela só roda quando o dado está velho, quando o usuário pede ou quando a tela
 * abre sem nada gravado.
 *
 * O trabalho pesado (parse, merge, escrita) acontece fora da main thread; a
 * tela observa [status] e o banco ao mesmo tempo.
 */
class LiveRepository private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val dao: LiveDao = AppDatabase.getInstance(appContext).liveDao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val _status = MutableStateFlow<LiveStatus>(LiveStatus.Idle)
    val status: StateFlow<LiveStatus> = _status.asStateFlow()

    /** Importa em segundo plano, sem bloquear quem chamou. */
    fun refreshInBackground(force: Boolean = false) {
        scope.launch { refresh(force) }
    }

    /**
     * Importa catálogo e grade.
     *
     * [force] ignora o cache: sem ele, uma importação só acontece quando o
     * último sucesso passou de [MAX_AGE_MILLIS] ou quando o banco está vazio.
     */
    suspend fun refresh(force: Boolean = false) = mutex.withLock {
        val last = lastSuccessAt()
        val stale = System.currentTimeMillis() - last > MAX_AGE_MILLIS
        if (!force && !stale && last > 0L) return@withLock

        try {
            val catalogText = download(LiveSources.CATALOG, "catálogo")
            _status.value = LiveStatus.Loading("guia", 0.4f)
            val tablesText = download(LiveSources.GUIDE_TABLES, "tabelas do guia")
            _status.value = LiveStatus.Loading("grade", 0.6f)
            val guideText = download(LiveSources.GUIDE, "grade")

            _status.value = LiveStatus.Loading("organizando", 0.85f)
            val result = withContext(Dispatchers.Default) {
                build(catalogText, tablesText, guideText)
            }
            withContext(Dispatchers.IO) { write(result, System.currentTimeMillis()) }
            _status.value = LiveStatus.Ready(
                channels = result.channels.size,
                withGuide = result.guided,
                programs = result.programs.size,
                updatedAtMillis = System.currentTimeMillis()
            )
        } catch (e: IOException) {
            _status.value = LiveStatus.Failed(e.message ?: "Não foi possível carregar os canais")
        } catch (e: IllegalStateException) {
            _status.value = LiveStatus.Failed(e.message ?: "Resposta inesperada do servidor")
        }
    }

    private suspend fun download(url: String, label: String): String {
        _status.value = LiveStatus.Loading(label, 0.2f)
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", LiveSources.USER_AGENT)
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("$label: HTTP ${response.code}")
            }
            val body = response.body ?: throw IOException("$label: resposta vazia")
            val contentType = body.contentType()?.toString().orEmpty()
            // O host devolve a SPA (HTML) para caminhos que não existem; sem
            // isso o JSON falharia com uma mensagem sem sentido.
            if (contentType.startsWith("text/html")) {
                throw IOException("$label: arquivo não encontrado")
            }
            return body.string()
        }
    }

    private fun build(catalogText: String, tablesText: String, guideText: String): Result {
        val catalog = LiveCatalog.build(SaimoCatalog.channels(catalogText))
        val tables: GuideTables = SaimoGuide.tables(tablesText)
        val guide: GuideIndex = GuideIndex(tables, SaimoGuide.schedule(guideText))

        val now = System.currentTimeMillis()
        val from = now - KEEP_PAST_MILLIS
        val to = now + KEEP_FUTURE_MILLIS

        val channels = ArrayList<LiveChannelEntity>(catalog.size)
        val streams = ArrayList<LiveStreamEntity>(catalog.size * 2)
        val programs = ArrayList<EpgProgramEntity>(catalog.size * 8)

        for (channel in catalog) {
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
            LiveCatalog.schedule(guide, channel)
                .asSequence()
                .filter { it.stopMillis > from && it.startMillis < to }
                .forEach { programs += it.toEntity(id) }
        }

        return Result(
            channels = channels,
            streams = streams,
            programs = programs.distinctBy { it.channelId to it.startMillis },
            guided = catalog.count { channel -> LiveCatalog.schedule(guide, channel).isNotEmpty() }
        )
    }

    @WorkerThread
    private suspend fun write(result: Result, now: Long) {
        dao.replaceCatalog(result.channels, result.streams)
        dao.replaceGuide(result.programs)
        dao.prunePrograms(now - KEEP_PAST_MILLIS)
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_SUCCESS, now)
            .apply()
    }

    private fun lastSuccessAt(): Long =
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_SUCCESS, 0L)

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

    private data class Result(
        val channels: List<LiveChannelEntity>,
        val streams: List<LiveStreamEntity>,
        val programs: List<EpgProgramEntity>,
        val guided: Int
    )

    companion object {
        private const val PREFS = "live_sources"
        private const val KEY_LAST_SUCCESS = "last_success_at"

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
