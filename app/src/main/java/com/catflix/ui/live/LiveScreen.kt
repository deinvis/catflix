package com.catflix.ui.live

import android.content.pm.ActivityInfo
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.catflix.data.local.LiveChannelWithNow
import com.catflix.data.live.LiveStatus
import com.catflix.ui.components.AppAsyncImage
import com.catflix.ui.icons.LucideIcons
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

/**
 * Aba Live: lista de canais com o que está passando agora.
 *
 * O vídeo começa num mini player e, ao toque, expande por cima da própria
 * lista — nada de rota nova, então o canal nunca reinicia ao alternar.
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

    // A aba Live ocupa a tela toda (sem navbar), então o voltar do sistema
    // precisa sair dela explicitamente em vez de fechar o app.
    BackHandler(enabled = !expanded) { onExit() }

    Box(modifier.fillMaxSize().background(Background)) {
        Column(Modifier.fillMaxSize()) {
            LiveHeader(
                status = status,
                query = query,
                onQueryChange = viewModel::setQuery,
                onRefresh = viewModel::refresh,
                onExit = onExit,
            )
            if (groups.isNotEmpty()) {
                GroupRow(
                    groups = groups,
                    selected = selectedGroup,
                    onSelect = viewModel::selectGroup,
                )
            }

            when {
                status is LiveStatus.Failed && channels.isEmpty() -> LiveMessage(
                    title = "Não foi possível carregar os canais",
                    detail = (status as LiveStatus.Failed).message,
                    actionLabel = "Tentar de novo",
                    onAction = viewModel::refresh,
                )
                status is LiveStatus.Loading && channels.isEmpty() -> LiveMessage(
                    title = "Carregando canais",
                    detail = (status as LiveStatus.Loading).step,
                )
                visible.isEmpty() -> LiveMessage(
                    title = "Nenhum canal encontrado",
                    detail = "Tente outro nome ou categoria.",
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(
                        start = Dimens.spacing16,
                        end = Dimens.spacing16,
                        top = Dimens.spacing8,
                        // Espaço para o mini player não cobrir o último cartão.
                        bottom = if (playing != null) 220.dp else Dimens.spacing96,
                    ),
                    verticalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                ) {
                    items(visible, key = { it.id }) { channel ->
                        ChannelRow(
                            channel = channel,
                            isPlaying = playing?.id == channel.id,
                            onClick = { viewModel.play(channel) },
                        )
                    }
                }
            }
        }

        // Mini player: vive por cima da lista e não rouba o foco dela.
        AnimatedVisibility(
            visible = playing != null && !expanded,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = Dimens.spacing16, bottom = 96.dp),
        ) {
            MiniPlayer(
                player = viewModel.exoPlayer,
                title = playing?.displayName.orEmpty(),
                subtitle = playing?.nowTitle,
                isBuffering = playback.isBuffering,
                isPlaying = playback.isPlaying,
                onTogglePlay = viewModel::togglePlayPause,
                onExpand = { viewModel.setExpanded(true) },
                onClose = viewModel::stop,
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

// ── Cabeçalho ─────────────────────────────────────────────────────────────

@Composable
private fun LiveHeader(
    status: LiveStatus,
    query: String,
    onQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onExit: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onExit) {
            Icon(LucideIcons.ArrowBack, contentDescription = "Voltar", tint = TextPrimary)
        }
        Text(
            text = "Ao vivo",
            color = TextPrimary,
            fontSize = 28.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onRefresh, enabled = status !is LiveStatus.Loading) {
            Icon(
                imageVector = androidx.compose.material.icons.Icons.Outlined.Refresh,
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
            if (query.isEmpty()) Text("Buscar canal ou programa", color = TextTertiary, fontSize = 15.sp)
            inner()
        },
    )

    if (status is LiveStatus.Loading) {
        LinearProgress(progress = status.progress, label = status.step)
    }
}

@Composable
private fun LinearProgress(progress: Float, label: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing8)) {
        Box(
            Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(SurfaceHigh)
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .background(Accent)
            )
        }
        Text(label, color = TextTertiary, fontSize = 12.sp)
    }
}

@Composable
private fun GroupRow(groups: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = Dimens.spacing16),
        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
        modifier = Modifier.padding(top = Dimens.spacing12),
    ) {
        item {
            GroupChip(label = "Todos", selected = selected == null, onClick = { onSelect(null) })
        }
        items(groups) { group ->
            GroupChip(label = group, selected = selected == group, onClick = { onSelect(group) })
        }
    }
}

@Composable
private fun GroupChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        color = if (selected) Background else TextSecondary,
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) TextPrimary else SurfaceLow)
            .clickable(onClick = onClick)
            .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing8),
    )
}

// ── Lista ─────────────────────────────────────────────────────────────────

@Composable
private fun ChannelRow(channel: LiveChannelWithNow, isPlaying: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isPlaying) SurfaceHigh else SurfaceLow)
            .clickable(onClick = onClick)
            .padding(Dimens.spacing12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppAsyncImage(
            model = channel.logoUrl,
            contentDescription = null,
            titleForFallback = channel.displayName,
            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)),
        )
        Spacer(Modifier.width(Dimens.spacing12))
        Column(Modifier.weight(1f)) {
            Text(
                text = channel.displayName,
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val now = channel.nowTitle
            if (now != null) {
                Text(
                    text = now,
                    color = TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                NowProgress(channel.nowStart, channel.nowStop)
            } else {
                Text("Sem guia", color = TextTertiary, fontSize = 13.sp)
            }
            channel.nextTitle?.let {
                Text(
                    text = "Em seguida: $it",
                    color = TextTertiary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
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
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .height(2.dp)
            .clip(CircleShape)
            .background(SurfaceHigh)
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).background(Accent))
    }
}

// ── Mini player ───────────────────────────────────────────────────────────

@OptIn(UnstableApi::class)
@Composable
private fun MiniPlayer(
    player: androidx.media3.exoplayer.ExoPlayer,
    title: String,
    subtitle: String?,
    isBuffering: Boolean,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onExpand: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        Modifier
            .width(280.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceHigh)
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
            .clickable(onClick = onExpand),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .background(Color.Black),
        ) {
            VideoSurface(player = player, modifier = Modifier.fillMaxSize())
            if (isBuffering) {
                Text(
                    "Carregando…",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.Center).background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd).size(32.dp)) {
                Icon(LucideIcons.Close, contentDescription = "Fechar", tint = TextPrimary, modifier = Modifier.size(16.dp))
            }
        }
        Row(Modifier.padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing8), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                subtitle?.let {
                    Text(it, color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            IconButton(onClick = onTogglePlay, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = if (isPlaying) LucideIcons.Pause else LucideIcons.Play,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

// ── Tela cheia ────────────────────────────────────────────────────────────

@OptIn(UnstableApi::class)
@Composable
private fun ExpandedPlayer(
    viewModel: LiveViewModel,
    channel: LiveChannelWithNow,
    channels: List<LiveChannelWithNow>,
    streams: List<com.catflix.data.local.LiveStreamEntity>,
    streamIndex: Int,
    schedule: List<com.catflix.data.local.EpgProgramEntity>,
    isBuffering: Boolean,
    isPlaying: Boolean,
    error: String?,
    onCollapse: () -> Unit,
    onBack: () -> Unit,
) {
    val activity = LocalContext.current.findActivity()
    var showPicker by remember { mutableStateOf(false) }

    // Paisagem só enquanto a tela cheia está aberta.
    DisposableEffect(activity) {
        val original = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose { activity?.requestedOrientation = original }
    }

    BackHandler {
        if (showPicker) showPicker = false else onCollapse()
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        VideoSurface(
            player = viewModel.exoPlayer,
            modifier = Modifier.fillMaxSize().pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { onCollapse() })
            },
        )

        Column(
            Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent)))
                .padding(Dimens.spacing16),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCollapse) {
                    Icon(LucideIcons.ChevronDown, contentDescription = "Recolher", tint = TextPrimary)
                }
                Column(Modifier.weight(1f)) {
                    Text(channel.displayName, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = nextInSchedule(schedule) ?: channel.nowTitle.orEmpty(),
                        color = TextSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { showPicker = !showPicker }) {
                    Icon(LucideIcons.ListPlus, contentDescription = "Canais", tint = TextPrimary)
                }
                IconButton(onClick = onBack) {
                    Icon(LucideIcons.Close, contentDescription = "Fechar", tint = TextPrimary)
                }
            }
        }

        if (error != null) {
            Text(
                text = error,
                color = TextPrimary,
                fontSize = 14.sp,
                modifier = Modifier.align(Alignment.Center).background(Color.Black.copy(alpha = 0.7f))
                    .padding(Dimens.spacing16),
            )
        } else if (isBuffering) {
            Text(
                text = "Carregando",
                color = TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))))
                .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = viewModel::togglePlayPause) {
                Icon(
                    imageVector = if (isPlaying) LucideIcons.Pause else LucideIcons.Play,
                    contentDescription = null,
                    tint = TextPrimary,
                )
            }
            VolumeControls(player = viewModel.exoPlayer)
            Spacer(Modifier.weight(1f))
            if (streams.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)) {
                    items(streams.size) { index ->
                        GroupChip(
                            label = streams[index].label ?: streams[index].quality ?: "Fonte ${index + 1}",
                            selected = index == streamIndex,
                            onClick = { viewModel.selectStream(index) },
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = showPicker, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f))
                        .clickable(onClick = { showPicker = false })
                )
                LazyColumn(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(320.dp)
                        .background(SurfaceLow)
                        .padding(Dimens.spacing16),
                ) {
                    items(channels, key = { it.id }) { item ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (item.id == channel.id) SurfaceHigh else Color.Transparent)
                                .clickable {
                                    showPicker = false
                                    viewModel.play(item)
                                }
                                .padding(vertical = Dimens.spacing8, horizontal = Dimens.spacing8),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                item.displayName,
                                color = if (item.id == channel.id) TextPrimary else TextSecondary,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VolumeControls(player: androidx.media3.exoplayer.ExoPlayer) {
    var volume by remember { mutableStateOf(player.volume) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = {
            volume = (volume - 0.1f).coerceAtLeast(0f)
            player.volume = volume
        }) {
            Icon(LucideIcons.VolumeDown, contentDescription = "Diminuir volume", tint = TextPrimary)
        }
        IconButton(onClick = {
            volume = if (volume > 0f) 0f else 1f
            player.volume = volume
        }) {
            Icon(
                imageVector = if (volume == 0f) LucideIcons.VolumeMute else LucideIcons.VolumeUp,
                contentDescription = null,
                tint = TextPrimary,
            )
        }
        IconButton(onClick = {
            volume = (volume + 0.1f).coerceAtMost(1f)
            player.volume = volume
        }) {
            Icon(LucideIcons.VolumeUp, contentDescription = "Aumentar volume", tint = TextPrimary)
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoSurface(player: androidx.media3.exoplayer.ExoPlayer, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            PlayerView(context).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                setShutterBackgroundColor(android.graphics.Color.BLACK)
                this.player = player
            }
        },
        update = { it.player = player },
    )
}

// ── Textos auxiliares ─────────────────────────────────────────────────────

@Composable
private fun LiveMessage(
    title: String,
    detail: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        Modifier.fillMaxSize().padding(Dimens.spacing24),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(Dimens.spacing8))
        Text(detail, color = TextSecondary, fontSize = 13.sp)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(Dimens.spacing16))
            Text(
                actionLabel,
                color = Background,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(TextPrimary)
                    .clickable(onClick = onAction)
                    .padding(horizontal = Dimens.spacing20, vertical = Dimens.spacing12),
            )
        }
    }
}

/** "Agora: X" quando a grade já cobre o horário atual. */
private fun nextInSchedule(schedule: List<com.catflix.data.local.EpgProgramEntity>): String? {
    val now = System.currentTimeMillis()
    val current = schedule.firstOrNull { now in it.startMillis until it.stopMillis } ?: return null
    val next = schedule.firstOrNull { it.startMillis > now }
    return if (next != null) "${current.title} · ${formatTime(next.startMillis)} ${next.title}" else current.title
}

private fun formatTime(millis: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))
