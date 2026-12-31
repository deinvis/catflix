package com.catflix.ui.live

import android.app.Application
import android.content.Context
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.catflix.core.network.PlayerPlaybackNetworking
import com.catflix.data.live.LiveRepository
import com.catflix.data.live.LiveStatus
import com.catflix.data.local.AppDatabase
import com.catflix.data.local.EpgProgramEntity
import com.catflix.data.local.LiveChannelWithNow
import com.catflix.data.local.LiveStreamEntity
import com.catflix.ui.player.ResponseHeaderOverridingDataSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** O que a tela precisa saber do canal aberto. */
data class LivePlaybackState(
    val channelId: String? = null,
    val isBuffering: Boolean = false,
    val isPlaying: Boolean = false,
    val error: String? = null
)

/**
 * Estado da aba Live e o player que a alimenta.
 *
 * O player mora aqui porque precisa sobreviver à troca entre o mini player e a
 * tela cheia: a lista só muda o tamanho da superfície, nunca a recria.
 */
@OptIn(UnstableApi::class)
@ExperimentalCoroutinesApi
class LiveViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = LiveRepository.getInstance(appContext)
    private val dao = AppDatabase.getInstance(appContext).liveDao()

    val status: StateFlow<LiveStatus> = repository.status

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _selectedGroup = MutableStateFlow<String?>(null)
    val selectedGroup: StateFlow<String?> = _selectedGroup.asStateFlow()

    val groups: StateFlow<List<String>> = dao.observeGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Canais com "agora" e "em seguida", filtrados por busca. */
    val channels: StateFlow<List<LiveChannelWithNow>> = _query
        .flatMapLatest { text ->
            dao.observeChannels(System.currentTimeMillis()).map { list ->
                val needle = text.trim()
                if (needle.isEmpty()) list
                else list.filter {
                    it.displayName.contains(needle, ignoreCase = true) ||
                        it.nowTitle?.contains(needle, ignoreCase = true) == true
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _playback = MutableStateFlow(LivePlaybackState())
    val playback: StateFlow<LivePlaybackState> = _playback.asStateFlow()

    private val _channel = MutableStateFlow<LiveChannelWithNow?>(null)
    val channel: StateFlow<LiveChannelWithNow?> = _channel.asStateFlow()

    private val _streams = MutableStateFlow<List<LiveStreamEntity>>(emptyList())
    val streams: StateFlow<List<LiveStreamEntity>> = _streams.asStateFlow()

    private val _streamIndex = MutableStateFlow(0)
    val streamIndex: StateFlow<Int> = _streamIndex.asStateFlow()

    private val _schedule = MutableStateFlow<List<EpgProgramEntity>>(emptyList())
    val schedule: StateFlow<List<EpgProgramEntity>> = _schedule.asStateFlow()

    /** Tela cheia: a superfície do vídeo ocupa tudo. */
    private val _expanded = MutableStateFlow(false)
    val expanded: StateFlow<Boolean> = _expanded.asStateFlow()

    private var player: ExoPlayer? = null

    val exoPlayer: ExoPlayer get() = player ?: createPlayer().also { player = it }

    init {
        repository.refreshInBackground()
    }

    fun refresh() = viewModelScope.launch { repository.refresh(force = true) }

    fun setQuery(text: String) {
        _query.value = text
    }

    fun selectGroup(group: String?) {
        _selectedGroup.value = group
    }

    fun setExpanded(value: Boolean) {
        _expanded.value = value
    }

    /** Abre o canal: carrega os endereços, a grade e começa a tocar. */
    fun play(channel: LiveChannelWithNow) = viewModelScope.launch {
        _channel.value = channel
        val streams = repository.streamsFor(channel.id)
        _streams.value = streams
        _schedule.value = dao.scheduleOf(channel.id, System.currentTimeMillis() - HOUR)
        _streamIndex.value = 0
        openStream(streams.firstOrNull())
    }

    fun selectStream(index: Int) {
        if (index !in _streams.value.indices) return
        _streamIndex.value = index
        viewModelScope.launch { openStream(_streams.value[index]) }
    }

    fun togglePlayPause() {
        val p = player ?: return
        if (p.isPlaying) p.pause() else p.play()
    }

    /** Fecha o canal e libera o vídeo. */
    fun stop() {
        player?.stop()
        player?.clearMediaItems()
        _channel.value = null
        _streams.value = emptyList()
        _schedule.value = emptyList()
        _playback.value = LivePlaybackState()
        _expanded.value = false
    }

    private suspend fun openStream(stream: LiveStreamEntity?) {
        val p = exoPlayer
        if (stream == null) {
            _playback.value = _playback.value.copy(error = "Canal sem endereço de transmissão")
            return
        }
        _playback.value = _playback.value.copy(isBuffering = true, error = null)
        p.setMediaSource(mediaSource(stream))
        p.prepare()
        p.playWhenReady = true
    }

    private fun mediaSource(stream: LiveStreamEntity) = run {
        val headers = buildMap {
            stream.referer?.takeIf { it.isNotBlank() }?.let { put("Referer", it) }
            stream.userAgent?.takeIf { it.isNotBlank() }?.let { put("User-Agent", it) }
        }
        val okHttp = OkHttpDataSource.Factory(PlayerPlaybackNetworking.playbackHttpClient)
        if (headers.isNotEmpty()) okHttp.setDefaultRequestProperties(headers)
        // Muitos canais entregam segmento com Content-Type genérico; o wrapper
        // corrige para o extractor não desistir no meio do stream.
        val factory = ResponseHeaderOverridingDataSource.Factory(okHttp)
        DefaultMediaSourceFactory(appContext)
            .setDataSourceFactory(DefaultDataSource.Factory(appContext, factory))
            .createMediaSource(
                MediaItem.Builder()
                    .setUri(stream.url)
                    .setMediaId(stream.channelId)
                    .build()
            )
    }

    private fun createPlayer(): ExoPlayer {
        // Buffer de entrada maior que o de uma VOD: o canal pode travar por
        // alguns segundos e o espectador não percebe. O play só começa com
        // ~10 s prontos, então qualquer soluço cabe nessa folga.
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 15_000,
                /* maxBufferMs = */ 45_000,
                /* bufferForPlaybackMs = */ START_BUFFER_MS,
                /* bufferForPlaybackAfterRebufferMs = */ REBUFFER_START_MS
            )
            .setBackBuffer(0, false)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val exo = ExoPlayer.Builder(appContext)
            .setLoadControl(loadControl)
            .setHandleAudioBecomingNoisy(true)
            .build()

        // O player do ao vivo vive enquanto a aba existir e troca só a mídia,
        // então o upscaling é aplicado uma vez aqui (vale para todos os canais).
        com.catflix.core.player.upscale.applyUpscaleToPlayer(appContext, exo)

        exo.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                _playback.value = _playback.value.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    isPlaying = exo.isPlaying
                )
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _playback.value = _playback.value.copy(isPlaying = isPlaying)
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                // Um endereço da fonte pode estar fora: tenta o próximo antes
                // de mostrar erro.
                val next = _streamIndex.value + 1
                if (next < _streams.value.size) {
                    selectStream(next)
                } else {
                    _playback.value = _playback.value.copy(
                        isBuffering = false,
                        error = "Não foi possível abrir este canal"
                    )
                }
            }
        })

        return exo
    }

    override fun onCleared() {
        player?.release()
        player = null
        super.onCleared()
    }

    private companion object {
        /** Entrada mais rápida ao trocar de canal, mantendo margem para rede instável. */
        const val START_BUFFER_MS = 3_000
        const val REBUFFER_START_MS = 5_000

        const val HOUR = 60 * 60 * 1000L
    }
}
