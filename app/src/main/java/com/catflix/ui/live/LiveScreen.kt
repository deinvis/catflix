package com.catflix.ui.live

import android.content.res.Configuration
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.catflix.data.local.EpgProgramEntity
import com.catflix.data.local.LiveChannelWithNow
import com.catflix.data.local.LiveStreamEntity
import com.catflix.data.live.LiveStatus
import com.catflix.ui.components.AppAsyncImage
import com.catflix.ui.icons.LucideIcons
import com.catflix.ui.navigation.LocalNavbarVisible
import com.catflix.ui.theme.Accent
import com.catflix.ui.theme.Background
import com.catflix.ui.theme.Dimens
import com.catflix.ui.theme.SurfaceHigh
import com.catflix.ui.theme.SurfaceLow
import com.catflix.ui.theme.TextPrimary
import com.catflix.ui.theme.TextSecondary
import com.catflix.ui.theme.TextTertiary
import com.catflix.ui.util.findActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * Aba Live: lista de canais com o que está passando agora.
 *
 * Em pé: mini player fixo no topo + guia compacto, lista de canais embaixo.
 * Deitado: lista de canais à esquerda; mini player no topo direito e, abaixo,
 * sinopse e programação do canal selecionado. A navbar continua presente e
 * se esconde apenas ao rolar a lista.
 */
@OptIn(UnstableApi::class)
@Composable
fun LiveScreen(
    modifier: Modifier = Modifier,
    onExit: () -> Unit = {},
    viewModel: LiveViewModel = viewModel()
) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    val channels by viewModel.channels.collectAsStateWithLifecycle()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val selectedGroup by viewModel.selectedGroup.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val playing by viewModel.channel.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val streams by viewModel.streams.collectAsStateWithLifecycle()
    val streamIndex by viewModel.streamIndex.collectAsStateWithLifecycle()
    val schedule by viewModel.schedule.collectAsStateWithLifecycle()
    val expanded by viewModel.expanded.collectAsStateWithLifecycle()

    val visible = remember(channels, selectedGroup) {
        val group = selectedGroup
        if (group == null) channels else channels.filter { it.groupName == group }
    }

    val playingId = playing?.id
    val miniGuide = remember(visible, playingId) {
        if (playingId == null) {
            emptyList()
        } else {
            val current = visible.firstOrNull { it.id == playingId }
            val others = visible.filter { it.id != playingId }
            (listOfNotNull(current) + others).take(8)
        }
    }

    val listState = rememberLazyListState()
    val navbarVisible = LocalNavbarVisible.current
    LaunchedEffect(listState) {
        var lastIndex = 0
        var lastOffset = 0
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (index, offset) ->
                val scrollingDown = index > lastIndex || (index == lastIndex && offset > lastOffset + 12)
                val scrollingUp = index < lastIndex || (index == lastIndex && offset < lastOffset - 12)
                if (scrollingDown) navbarVisible.value = false
                if (scrollingUp || (index == 0 && offset == 0)) navbarVisible.value = true
                lastIndex = index
                lastOffset = offset
            }
    }
    DisposableEffect(Unit) { onDispose { navbarVisible.value = true } }

    BackHandler(enabled = expanded) { viewModel.setExpanded(false) }

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Box(modifier.fillMaxSize().background(Background)) {
        if (isLandscape) {
            LandscapeLiveLayout(
                status = status,
                query = query,
                onQueryChange = viewModel::setQuery,
                onRefresh = viewModel::refresh,
                onExit = onExit,
                groups = groups,
                selectedGroup = selectedGroup,
                onSelectGroup = viewModel::selectGroup,
                visible = visible,
                listState = listState,
                playing = playing,
                playback = playback,
                schedule = schedule,
                onPlay = viewModel::play,
                onTogglePlay = viewModel::togglePlayPause,
                onExpand = { viewModel.setExpanded(true) },
                onClose = viewModel::stop,
                player = viewModel.exoPlayer,
                expanded = expanded,
            )
        } else {
            PortraitLiveLayout(
                status = status,
                query = query,
                onQueryChange = viewModel::setQuery,
                onRefresh = viewModel::refresh,
                onExit = onExit,
                groups = groups,
                selectedGroup = selectedGroup,
                onSelectGroup = viewModel::selectGroup,
                visible = visible,
                listState = listState,
                playing = playing,
                playback = playback,
                miniGuide = miniGuide,
                onPlay = viewModel::play,
                onTogglePlay = viewModel::togglePlayPause,
                onExpand = { viewModel.setExpanded(true) },
                onClose = viewModel::stop,
                player = viewModel.exoPlayer,
                expanded = expanded,
            )
        }

        if (expanded && playing != null) {
            ExpandedPlayer(
                viewModel = viewModel,
                channel = playing!!,
                channels = visible,
                streams = streams,
                streamIndex = streamIndex,
                schedule = schedule,
                isBuffering = playback.isBuffering,
                isPlaying = playback.isPlaying,
                error = playback.error,
                onCollapse = { viewModel.setExpanded(false) },
                onBack = {
                    viewModel.setExpanded(false)
                    viewModel.stop()
                },
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun PortraitLiveLayout(
    status: LiveStatus,
    query: String,
    onQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onExit: () -> Unit,
    groups: List<String>,
    selectedGroup: String?,
    onSelectGroup: (String?) -> Unit,
    visible: List<LiveChannelWithNow>,
    listState: LazyListState,
    playing: LiveChannelWithNow?,
    playback: LivePlaybackState,
    miniGuide: List<LiveChannelWithNow>,
    onPlay: (LiveChannelWithNow) -> Unit,
    onTogglePlay: () -> Unit,
    onExpand: () -> Unit,
    onClose: () -> Unit,
    player: ExoPlayer,
    expanded: Boolean,
) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        // Mini player fixo no topo; a lista rola livremente embaixo.
        if (playing != null) {
            MiniPlayer(
                player = player,
                channel = playing,
                isBuffering = playback.isBuffering,
                isPlaying = playback.isPlaying,
                error = playback.error,
                expanded = expanded,
                onTogglePlay = onTogglePlay,
                onExpand = onExpand,
                onClose = onClose,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.spacing16)
                    .padding(top = 8.dp),
            )
        }

        LiveTopBar(status = status, query = query, onQueryChange = onQueryChange, onRefresh = onRefresh, onExit = onExit)

        if (playing != null && miniGuide.isNotEmpty()) {
            MiniGuideRow(
                channels = miniGuide,
                playingId = playing.id,
                onSelect = onPlay,
            )
        }

        if (groups.isNotEmpty()) {
            GroupRow(groups = groups, selected = selectedGroup, onSelect = onSelectGroup)
        }

        ChannelList(
            status = status,
            visible = visible,
            playing = playing,
            listState = listState,
            onPlay = onPlay,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun LandscapeLiveLayout(
    status: LiveStatus,
    query: String,
    onQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onExit: () -> Unit,
    groups: List<String>,
    selectedGroup: String?,
    onSelectGroup: (String?) -> Unit,
    visible: List<LiveChannelWithNow>,
    listState: LazyListState,
    playing: LiveChannelWithNow?,
    playback: LivePlaybackState,
    schedule: List<EpgProgramEntity>,
    onPlay: (LiveChannelWithNow) -> Unit,
    onTogglePlay: () -> Unit,
    onExpand: () -> Unit,
    onClose: () -> Unit,
    player: ExoPlayer,
    expanded: Boolean,
) {
    Row(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(
            modifier = Modifier
                .weight(0.42f)
                .fillMaxHeight()
        ) {
            LiveTopBar(status = status, query = query, onQueryChange = onQueryChange, onRefresh = onRefresh, onExit = onExit, compact = true)
            if (groups.isNotEmpty()) {
                GroupRow(groups = groups, selected = selectedGroup, onSelect = onSelectGroup)
            }
            ChannelList(
                status = status,
                visible = visible,
                playing = playing,
                listState = listState,
                onPlay = onPlay,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Column(
            modifier = Modifier
                .weight(0.58f)
                .fillMaxHeight()
                .padding(start = Dimens.spacing12, end = Dimens.spacing16, top = 4.dp, bottom = 4.dp)
        ) {
            if (playing != null) {
                MiniPlayer(
                    player = player,
                    channel = playing,
                    isBuffering = playback.isBuffering,
                    isPlaying = playback.isPlaying,
                    error = playback.error,
                    expanded = expanded,
                    onTogglePlay = onTogglePlay,
                    onExpand = onExpand,
                    onClose = onClose,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                )
                Spacer(Modifier.height(10.dp))
                ChannelProgramPanel(
                    channel = playing,
                    schedule = schedule,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceLow),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Selecione um canal para assistir",
                        color = TextSecondary,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveTopBar(
    status: LiveStatus,
    query: String,
    onQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onExit: () -> Unit,
    compact: Boolean = false,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.spacing8, vertical = if (compact) 2.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onExit) {
                Icon(LucideIcons.ArrowBack, contentDescription = "Voltar", tint = TextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Canais ao vivo",
                    color = TextPrimary,
                    fontSize = if (compact) 20.sp else 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                val subtitle = when (status) {
                    is LiveStatus.Loading -> "Carregando canais..."
                    is LiveStatus.Ready -> "Atualizado ${formatTime(status.updatedAtMillis)}"
                    is LiveStatus.Failed -> "Falha ao atualizar"
                    LiveStatus.Idle -> "Importe uma fonte nas configurações"
                }
                Text(text = subtitle, color = TextSecondary, fontSize = 12.sp)
            }
            IconButton(onClick = onRefresh, enabled = status !is LiveStatus.Loading) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Atualizar",
                    tint = if (status is LiveStatus.Loading) TextTertiary else TextSecondary,
                )
            }
        }

        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = TextStyle(color = TextPrimary, fontSize = 15.sp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.spacing16)
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceLow)
                .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing12),
            decorationBox = { inner ->
                if (query.isBlank()) {
                    Text("Buscar canal...", color = TextTertiary, fontSize = 15.sp)
                }
                inner()
            },
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ChannelList(
    status: LiveStatus,
    visible: List<LiveChannelWithNow>,
    playing: LiveChannelWithNow?,
    listState: LazyListState,
    onPlay: (LiveChannelWithNow) -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        status is LiveStatus.Failed && visible.isEmpty() -> LiveMessage(
            title = "Não foi possível carregar os canais",
            detail = status.message,
            modifier = modifier,
        )
        status is LiveStatus.Loading && visible.isEmpty() -> LiveMessage(
            title = "Carregando canais",
            detail = "Baixando e lendo a lista M3U...",
            modifier = modifier,
        )
        visible.isEmpty() -> LiveMessage(
            title = "Nenhum canal aqui",
            detail = "Ajuste a busca, o grupo ou a fonte em Configurações > Live TV.",
            modifier = modifier,
        )
        else -> {
            LazyColumn(
                state = listState,
                modifier = modifier,
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                itemsIndexed(visible, key = { _, channel -> channel.id }) { index, ch ->
                    ChannelRow(
                        channel = ch,
                        channelNumber = index + 1,
                        isPlaying = ch.id == playing?.id,
                        onClick = { onPlay(ch) },
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupRow(groups: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = Dimens.spacing16, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            GroupChip(label = "Todos", selected = selected == null, onClick = { onSelect(null) })
        }
        items(groups, key = { it }) { group ->
            GroupChip(label = group, selected = group == selected, onClick = { onSelect(group) })
        }
    }
}

@Composable
private fun GroupChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) Accent.copy(alpha = 0.2f) else SurfaceLow
    val border = if (selected) Accent.copy(alpha = 0.6f) else androidx.compose.ui.graphics.Color.Transparent
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            color = if (selected) TextPrimary else TextSecondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ChannelRow(
    channel: LiveChannelWithNow,
    channelNumber: Int,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(13.dp)
    val bg = if (isPlaying) Accent.copy(alpha = 0.13f) else SurfaceLow.copy(alpha = 0.42f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 3.dp)
            .clip(shape)
            .background(bg)
            .border(
                width = if (isPlaying) 1.dp else 0.5.dp,
                color = if (isPlaying) Accent.copy(alpha = 0.52f) else SurfaceHigh.copy(alpha = 0.35f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = channelNumber.toString().padStart(2, '0'),
            color = if (isPlaying) Accent else TextTertiary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(24.dp)
        )
        AppAsyncImage(
            model = channel.logoUrl,
            contentDescription = channel.displayName,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(SurfaceHigh),
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = channel.displayName,
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = if (isPlaying) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val now = channel.nowTitle
            val next = channel.nextTitle
            Text(
                text = when {
                    !now.isNullOrBlank() && !next.isNullOrBlank() -> "$now  •  Depois: $next"
                    !now.isNullOrBlank() -> now
                    !channel.groupName.isNullOrBlank() -> channel.groupName
                    else -> "Sem guia de programação"
                },
                color = if (now.isNullOrBlank()) TextTertiary else TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            NowProgress(start = channel.nowStart, stop = channel.nowStop)
        }
        if (isPlaying) {
            Icon(LucideIcons.Pause, contentDescription = null, tint = Accent, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun NowProgress(start: Long?, stop: Long?) {
    if (start == null || stop == null || stop <= start) return
    val now = System.currentTimeMillis()
    val fraction = ((now - start).toFloat() / (stop - start)).coerceIn(0f, 1f)
    if (fraction <= 0f) return
    Box(
        modifier = Modifier
            .padding(top = 6.dp)
            .fillMaxWidth()
            .height(3.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(SurfaceHigh),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .fillMaxHeight()
                .background(Accent),
        )
    }
}

@Composable
private fun ChannelProgramPanel(
    channel: LiveChannelWithNow,
    schedule: List<EpgProgramEntity>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceLow)
            .padding(14.dp)
    ) {
        Text(
            text = channel.displayName,
            color = TextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val nowTitle = channel.nowTitle
        val nextTitle = channel.nextTitle
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (!nowTitle.isNullOrBlank()) "Agora: $nowTitle" else "Sem informação do programa atual",
            color = if (!nowTitle.isNullOrBlank()) TextPrimary else TextSecondary,
            fontSize = 14.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (!nextTitle.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Em seguida: $nextTitle",
                color = TextSecondary,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        NowProgress(start = channel.nowStart, stop = channel.nowStop)

        Spacer(Modifier.height(10.dp))
        Text("Programação", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))

        val items = schedule.take(12)
        if (items.isEmpty()) {
            Text(
                text = "Sem guia de programação para este canal.",
                color = TextTertiary,
                fontSize = 13.sp,
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(items, key = { it.channelId + "|" + it.startMillis }) { epg ->
                    val now = System.currentTimeMillis()
                    val active = now in epg.startMillis until epg.stopMillis
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(
                            text = "${formatTime(epg.startMillis)} - ${formatTime(epg.stopMillis)}",
                            color = if (active) Accent else TextTertiary,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        )
                        Text(
                            text = epg.title,
                            color = if (active) TextPrimary else TextSecondary,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val desc = epg.description
                        if (active && !desc.isNullOrBlank()) {
                            Text(
                                text = desc,
                                color = TextTertiary,
                                fontSize = 12.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun MiniPlayer(
    player: ExoPlayer,
    channel: LiveChannelWithNow,
    isBuffering: Boolean,
    isPlaying: Boolean,
    error: String?,
    expanded: Boolean,
    onTogglePlay: () -> Unit,
    onExpand: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager }
    var osdText by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun showOsd(text: String) {
        osdText = text
        scope.launch {
            delay(900)
            osdText = null
        }
    }
    fun adjustVolume(delta: Int) {
        val max = audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
        val current = audioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
        val next = (current + delta).coerceIn(0, max)
        audioManager.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, next, 0)
        showOsd("Volume ${(next * 100 / max.coerceAtLeast(1))}%")
    }
    fun adjustBrightness(delta: Float) {
        val activity = context.findActivity() ?: return
        val lp = activity.window.attributes
        val current = if (lp.screenBrightness in 0f..1f) lp.screenBrightness
        else android.provider.Settings.System.getInt(activity.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS, 128) / 255f
        val next = (current + delta).coerceIn(0.05f, 1f)
        lp.screenBrightness = next
        activity.window.attributes = lp
        showOsd("Brilho ${(next * 100).toInt()}%")
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceLow)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { onExpand() },
                        onDoubleTap = { offset ->
                            if (offset.x < size.width / 2f) adjustBrightness(-0.08f) else adjustVolume(+1)
                        },
                    )
                },
        ) {
            if (!expanded) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            this.player = player
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            setShutterBackgroundColor(android.graphics.Color.BLACK)
                            setBackgroundColor(android.graphics.Color.BLACK)
                        }
                    },
                    update = { it.player = player },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (isBuffering) {
                Text(
                    text = "Carregando...",
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            if (error != null && !isBuffering) {
                Text(
                    text = error,
                    color = Color(0xFFFFB4AB.toInt()),
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(8.dp),
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                MiniIconButton(onClick = onTogglePlay) {
                    Icon(
                        if (isPlaying) LucideIcons.Pause else LucideIcons.Play,
                        contentDescription = if (isPlaying) "Pausar" else "Reproduzir",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
                MiniIconButton(onClick = onExpand) {
                    Icon(LucideIcons.Fullscreen, contentDescription = "Expandir", tint = Color.White, modifier = Modifier.size(18.dp))
                }
                MiniIconButton(onClick = onClose) {
                    Icon(LucideIcons.Close, contentDescription = "Fechar", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = osdText != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center),
            ) {
                Text(
                    text = osdText ?: "",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.displayName,
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val now = channel.nowTitle
                Text(
                    text = now?.takeIf { it.isNotBlank() } ?: "Ao vivo",
                    color = if (now.isNullOrBlank()) TextTertiary else TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MiniIconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun MiniGuideRow(
    channels: List<LiveChannelWithNow>,
    playingId: String,
    onSelect: (LiveChannelWithNow) -> Unit,
) {
    Column(modifier = Modifier.padding(top = 8.dp)) {
        Text(
            text = "Agora na TV",
            color = TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = Dimens.spacing16, vertical = 4.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = Dimens.spacing16),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(channels, key = { "mini_${it.id}" }) { ch ->
                MiniGuideCard(
                    channel = ch,
                    isCurrent = ch.id == playingId,
                    onClick = { onSelect(ch) },
                )
            }
        }
    }
}

@Composable
private fun MiniGuideCard(channel: LiveChannelWithNow, isCurrent: Boolean, onClick: () -> Unit) {
    val border = if (isCurrent) Accent.copy(alpha = 0.8f) else androidx.compose.ui.graphics.Color.Transparent
    Column(
        modifier = Modifier
            .width(168.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (isCurrent) Accent.copy(alpha = 0.10f) else SurfaceLow)
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        Text(
            text = channel.displayName,
            color = TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = channel.nowTitle?.takeIf { it.isNotBlank() } ?: "Sem guia",
            color = if (channel.nowTitle.isNullOrBlank()) TextTertiary else TextSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        channel.nextTitle?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = "Depois: $it",
                color = TextTertiary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun ExpandedPlayer(
    viewModel: LiveViewModel,
    channel: LiveChannelWithNow,
    channels: List<LiveChannelWithNow>,
    streams: List<LiveStreamEntity>,
    streamIndex: Int,
    schedule: List<EpgProgramEntity>,
    isBuffering: Boolean,
    isPlaying: Boolean,
    error: String?,
    onCollapse: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    DisposableEffect(activity) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        val previousColorMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) window?.colorMode else null
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        @Suppress("DEPRECATION")
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            @Suppress("DEPRECATION")
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller?.show(WindowInsetsCompat.Type.systemBars())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && previousColorMode != null) {
                window?.colorMode = previousColorMode
            }
        }
    }

    var controlsVisible by remember { mutableStateOf(true) }
    val audioManager = remember { context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager }
    var osdText by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun showOsd(text: String) {
        osdText = text
        scope.launch {
            delay(900)
            osdText = null
        }
    }
    fun adjustVolume(delta: Int) {
        val max = audioManager.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
        val current = audioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
        val next = (current + delta).coerceIn(0, max)
        audioManager.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, next, 0)
        showOsd("Volume ${(next * 100 / max.coerceAtLeast(1))}%")
    }
    fun adjustBrightness(delta: Float) {
        val act = activity ?: return
        val lp = act.window.attributes
        val current = if (lp.screenBrightness in 0f..1f) lp.screenBrightness
        else android.provider.Settings.System.getInt(act.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS, 128) / 255f
        val next = (current + delta).coerceIn(0.05f, 1f)
        lp.screenBrightness = next
        act.window.attributes = lp
        showOsd("Brilho ${(next * 100).toInt()}%")
    }

    fun switchChannel(delta: Int) {
        if (channels.isEmpty()) return
        val currentIndex = channels.indexOfFirst { it.id == channel.id }
        val nextIndex = (currentIndex + delta).coerceIn(0, channels.lastIndex)
        viewModel.play(channels[nextIndex])
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { controlsVisible = !controlsVisible },
                    onDoubleTap = { offset ->
                        if (offset.x < size.width / 2f) adjustBrightness(-0.08f) else adjustVolume(+1)
                    },
                )
            },
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = viewModel.exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    setBackgroundColor(android.graphics.Color.BLACK)
                    setKeepContentOnPlayerReset(true)
                }
            },
            update = { it.player = viewModel.exoPlayer },
            modifier = Modifier.fillMaxSize(),
        )

        if (isBuffering) {
            Text(
                text = "Carregando...",
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent, Color.Black.copy(alpha = 0.75f))
                        )
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .align(Alignment.TopStart),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onCollapse) {
                        Icon(LucideIcons.ChevronDown, contentDescription = "Minimizar", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(channel.displayName, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val now = channel.nowTitle
                        if (!now.isNullOrBlank()) {
                            Text(now, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    IconButton(onClick = onBack) {
                        Icon(LucideIcons.Close, contentDescription = "Fechar", tint = Color.White)
                    }
                }

                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LargePlayerButton(onClick = { switchChannel(-1) }) {
                        Icon(LucideIcons.ArrowBack, contentDescription = "Canal anterior", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                    LargePlayerButton(onClick = viewModel::togglePlayPause, size = 68.dp) {
                        Icon(
                            if (isPlaying) LucideIcons.Pause else LucideIcons.Play,
                            contentDescription = if (isPlaying) "Pausar" else "Reproduzir",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    LargePlayerButton(onClick = { switchChannel(+1) }) {
                        Icon(LucideIcons.ArrowForward, contentDescription = "Próximo canal", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(16.dp),
                ) {
                    if (error != null) {
                        Text(error, color = Color(0xFFFFB4AB.toInt()), fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(6.dp))
                    }
                    if (streams.size > 1) {
                        Text(
                            "Fonte ${streamIndex + 1}/${streams.size} (toque para trocar)",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            modifier = Modifier.clickable { viewModel.selectStream(streamIndex + 1) }.padding(vertical = 4.dp),
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    val nowProg = schedule.firstOrNull { System.currentTimeMillis() in it.startMillis until it.stopMillis }
                    val next = schedule.firstOrNull { it.startMillis > System.currentTimeMillis() }
                    if (nowProg != null) {
                        Text("Agora: ${nowProg.title}", color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (next != null) {
                        Text("${formatTime(next.startMillis)}  ${next.title}", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = osdText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Text(
                text = osdText ?: "",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun LargePlayerButton(size: Dp = 56.dp, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.35f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun LiveMessage(title: String, detail: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Text(title, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(detail, color = TextSecondary, fontSize = 14.sp)
        }
    }
}

private fun formatTime(ms: Long): String {
    val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    return fmt.format(Date(ms))
}
