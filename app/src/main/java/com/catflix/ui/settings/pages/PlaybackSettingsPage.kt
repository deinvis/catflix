package com.catflix.ui.settings.pages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import com.catflix.R
import com.catflix.core.player.upscale.UpscaleMode
import com.catflix.ui.player.subtitles.AnimatedCaptionCue
import com.catflix.ui.player.subtitles.CaptionAnimationStyle
import com.catflix.ui.player.subtitles.CaptionBackgroundStyle
import com.catflix.ui.player.subtitles.CaptionEdgeStyle
import com.catflix.ui.player.subtitles.CaptionFontStyle
import com.catflix.ui.player.subtitles.CaptionHorizontalAlign
import com.catflix.ui.player.subtitles.CaptionStyleConfig
import com.catflix.ui.player.subtitles.CaptionVerticalPosition
import com.catflix.ui.player.subtitles.SubtitlePreset
import com.catflix.ui.theme.SubtitleColors
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.catflix.ui.components.EuthopiarGlassDialog
import com.catflix.ui.settings.components.*
import com.catflix.ui.settings.plugins.PluginsGlassInputField
import com.catflix.ui.settings.plugins.PluginsWhitePillButton
import com.catflix.ui.theme.AppFontFamily
import com.catflix.ui.theme.AppGlassTypography
import com.catflix.ui.theme.AppTypography
import com.catflix.ui.theme.Dimens
import com.catflix.ui.theme.EuthopiarColors
import com.catflix.ui.theme.LocalReduceMotion
import com.catflix.ui.theme.Motion
import com.catflix.ui.theme.ShapeL
import com.catflix.ui.theme.ShapeM
import com.catflix.ui.theme.ShapeS
import com.catflix.ui.theme.tabularNumbers
import dev.chrisbanes.haze.HazeState

/**
 * Redesigned "Playback" Settings Screen (formerly "Playback & Subtitles").
 *
 * Strict High-Fidelity Design Specifications:
 * - Editorial Top Bar with 40x40dp glass back button & crossfading collapsed title.
 * - Bold 32sp Medium headline ("Playback").
 * - Upgraded "LIVE CINEMA & CAPTION STAGE" preview card:
 *   - Architectural glass container with resolution badge and GPU HW ACCEL indicator (monochrome glass chips).
 *   - Live caption viewport centered with sample dialogue reacting live to size, color, background box, and shadow outline.
 *   - Bottom telemetry with 2dp animated buffer meter and live seek readout chip.
 * - Section 1: STREAMING & QUALITY with Frosted Glass Dropdowns, Monochrome Segmented Buffer Row, and HW Acceleration toggle.
 * - Section 2: CONTROLS & AUTOMATIONS with Seek Interval popover, Auto-play toggle, Custom Glass Steppers, and smooth auto-skip sub-rows.
 * - Section 3: SUBTITLES & CAPTIONS with font size stepper, color dropdown with swatches, and high-contrast toggles.
 * - Bottom "Reset playback defaults" glass pill wired to shared Glass Confirmation Dialog.
 * - 100% monochrome design language, 98% press scale on all interactive elements.
 */
@Composable
fun PlaybackSettingsPage(
    onBack: () -> Unit,
    viewModel: PlaybackSettingsViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val reduceMotion = LocalReduceMotion.current

    val defaultQuality by viewModel.defaultQuality.collectAsState()
    val autoPlayNext by viewModel.autoPlayNext.collectAsState()
    val autoSkipIntro by viewModel.autoSkipIntro.collectAsState()
    val skipIntroDuration by viewModel.skipIntroDuration.collectAsState()
    val skipOutroDuration by viewModel.skipOutroDuration.collectAsState()
    val countdownDuration by viewModel.countdownDuration.collectAsState()
    val seekInterval by viewModel.seekInterval.collectAsState()
    val subtitleSize by viewModel.subtitleSize.collectAsState()
    val captionStyle by viewModel.captionStyle.collectAsState()
    val externalSubtitlesEnabled by viewModel.externalSubtitlesEnabled.collectAsState()
    val bufferSizeMb by viewModel.bufferSizeMb.collectAsState()
    val hardwareAccel by viewModel.hardwareAcceleration.collectAsState()
    val upscaleMode by viewModel.upscaleMode.collectAsState()
    val upscaleTargetLabel = remember { viewModel.displayTargetLabel }
    val smartFailover by viewModel.smartFailover.collectAsState()
    val audioPassthrough by viewModel.audioPassthrough.collectAsState()
    val audioDecoderMode by viewModel.audioDecoderMode.collectAsState()
    val preferredAudioLanguage by viewModel.preferredAudioLanguage.collectAsState()
    val preferredAudioMode by viewModel.preferredAudioMode.collectAsState()
    val preferredSubtitleLanguage by viewModel.preferredSubtitleLanguage.collectAsState()
    val dubbedSourcePriority by viewModel.dubbedSourcePriority.collectAsState()
    val subtitledSourcePriority by viewModel.subtitledSourcePriority.collectAsState()
    val userSourceClassifications by viewModel.userSourceClassifications.collectAsState()
    val p2pStreamsEnabled by viewModel.p2pStreamsEnabled.collectAsState()

    var showResetDialog by remember { mutableStateOf(false) }
    var showCustomClassificationDialog by remember { mutableStateOf(false) }
    var tempCustomClassificationInput by remember { mutableStateOf(userSourceClassifications) }
    var captionReplayKey by remember { mutableIntStateOf(0) }

    val dubbedPriorityOptions = remember {
        listOf(
            PopoverOption("froststream,torrent,direct", "FrostStream → Torrents → Direct", "Prioriza FrostStream, depois Torrents e Direct"),
            PopoverOption("torrent,froststream,direct", "Torrents → FrostStream → Direct", "Prioriza Torrents, depois FrostStream e Direct"),
            PopoverOption("direct,froststream,torrent", "Direct → FrostStream → Torrents", "Prioriza Direct, depois FrostStream e Torrents")
        )
    }

    val subtitledPriorityOptions = remember {
        listOf(
            PopoverOption("remux,webdl,torrent,direct", "REMUX → WEB-DL → Torrents", "Prioriza REMUX, depois WEB-DL e Torrents"),
            PopoverOption("webdl,remux,torrent,direct", "WEB-DL → REMUX → Torrents", "Prioriza WEB-DL, depois REMUX e Torrents"),
            PopoverOption("torrent,remux,webdl,direct", "Torrents → REMUX → WEB-DL", "Prioriza Torrents, depois REMUX e WEB-DL")
        )
    }

    val qualityOptions = remember {
        listOf(
            PopoverOption("Auto", "Auto", "Adaptive resolution based on connection"),
            PopoverOption("1080p", "1080p FHD", "High-definition for Wi-Fi"),
            PopoverOption("720p", "720p HD", "Balanced for data saving"),
            PopoverOption("480p", "480p SD", "Low bandwidth on mobile")
        )
    }

    val audioDecoderOptions = remember { com.catflix.ui.player.AudioDecoderMode.entries }

    val preferredAudioOptions = remember {
        com.catflix.ui.player.PlaybackLanguageOptions.audioLanguages.map { (code, label) ->
            PopoverOption(code, label, if (code == "auto") "Use stream default track" else "Prefer $label audio when available")
        }
    }

    val preferredAudioModeOptions = remember {
        listOf(
            PopoverOption("dubbed", "Dublado (PT-BR)", "Prioriza FrostStream e fontes dubladas no topo"),
            PopoverOption("original", "Legendado / Áudio Original", "Prioriza áudio original e legendas"),
            PopoverOption("auto", "Automático", "Ordem padrão de fontes")
        )
    }

    val preferredSubtitleOptions = remember {
        com.catflix.ui.player.PlaybackLanguageOptions.subtitleLanguages.map { (code, label) ->
            val desc = when (code) {
                "off" -> "Keep subtitles off unless manually turned on"
                "auto" -> "Use stream default subtitle track"
                else -> "Prefer $label subtitles; stay off if unavailable"
            }
            PopoverOption(code, label, desc)
        }
    }

    val seekOptions = remember {
        listOf(
            PopoverOption(5, "5 Seconds", "Precise scrub for short jumps"),
            PopoverOption(10, "10 Seconds", "Default double-tap jump"),
            PopoverOption(15, "15 Seconds", "Quick scene skip"),
            PopoverOption(30, "30 Seconds", "Extended jump")
        )
    }

    val fontOptions = remember {
        listOf(
            PopoverOption(CaptionFontStyle.SANS, "Clean Sans", "Modern crisp movie subtitles"),
            PopoverOption(CaptionFontStyle.SERIF, "Cinema Serif", "Classic arthouse editorial look"),
            PopoverOption(CaptionFontStyle.CONDENSED, "Condensed", "Bold tight theatrical style"),
            PopoverOption(CaptionFontStyle.MONO, "Typewriter", "Clean closed-caption mono")
        )
    }

    val edgeOptions = remember {
        listOf(
            PopoverOption(CaptionEdgeStyle.NONE, "None", "No shadow or border around text"),
            PopoverOption(CaptionEdgeStyle.DROP_SHADOW, "Soft Shadow", "Subtle cinema drop shadow"),
            PopoverOption(CaptionEdgeStyle.CRISP_OUTLINE, "Crisp Outline", "Sharp black outline for bright scenes"),
            PopoverOption(CaptionEdgeStyle.SOFT_GLOW, "Soft Glow", "Wide dark halo behind dialogue")
        )
    }

    val backgroundOptions = remember {
        listOf(
            PopoverOption(CaptionBackgroundStyle.NONE, "Transparent", "No box behind caption text"),
            PopoverOption(CaptionBackgroundStyle.SOFT_PILL, "Dark Pill", "Rounded smoked pill behind lines"),
            PopoverOption(CaptionBackgroundStyle.GLASS_PILL, "Glass Pill", "Translucent cinema glass with rim"),
            PopoverOption(CaptionBackgroundStyle.SOLID_BOX, "Solid Box", "High-contrast matte cinema bar")
        )
    }

    val animationOptions = remember {
        listOf(
            PopoverOption(CaptionAnimationStyle.NONE, "Off", "Instant swap with no transition"),
            PopoverOption(CaptionAnimationStyle.FADE, "Soft Fade", "Gentle cinema crossfade"),
            PopoverOption(CaptionAnimationStyle.SLIDE_UP, "Slide Up", "Smooth upward glide into view"),
            PopoverOption(CaptionAnimationStyle.SCALE_POP, "Soft Pop", "Subtle focus-in lift"),
            PopoverOption(CaptionAnimationStyle.OPTICAL_FOCUS, "Cinema Focus", "Gentle settle from slightly larger"),
            PopoverOption(CaptionAnimationStyle.SMOOTH_WIPE, "Smooth Wipe", "Clean left-to-right reveal")
        )
    }

    val bufferOptions = remember { listOf(25, 50, 75, 100) }

    val upscaleModeOptions = remember { UpscaleMode.entries }
    val upscaleModeLabels = remember {
        mapOf(
            UpscaleMode.OFF to "Desligado",
            UpscaleMode.BICUBIC to "Bicúbico",
            UpscaleMode.LANCZOS3 to "Lanczos-3",
            UpscaleMode.SPLINE36 to "Spline36",
            UpscaleMode.CAS_SAIMO to "CAS Saimo",
            UpscaleMode.FSR to "FSR 1.0"
        )
    }
    val upscaleModeDescription = when (upscaleMode) {
        UpscaleMode.OFF -> "Vídeo reproduzido na resolução original da fonte."
        UpscaleMode.BICUBIC -> "Ampliação suave com mais definição que o bilinear padrão."
        UpscaleMode.LANCZOS3 -> "Máxima nitidez em bordas e detalhes finos (6x6 taps)."
        UpscaleMode.SPLINE36 -> "Qualidade próxima do Lanczos com menos artefatos."
        UpscaleMode.CAS_SAIMO -> "Nitidez adaptativa com proteção contra halos — ideal para IPTV."
        UpscaleMode.FSR -> "FidelityFX Super Resolution 1.0 (EASU + RCAS)."
    }

    SettingsScaffold(
        title = "Playback",
        onBack = onBack,
        modifier = modifier
    ) { hazeState ->

        // Upgraded Top Preview Card — "LIVE CINEMA & CAPTION STAGE"
        LiveCinemaCaptionStageCard(
            quality = defaultQuality,
            hardwareAcceleration = hardwareAccel,
            captionStyle = captionStyle,
            replayKey = captionReplayKey,
            onReplay = { captionReplayKey++ },
            bufferSizeMb = bufferSizeMb,
            seekInterval = seekInterval,
            hazeState = hazeState
        )

        // Section 1: Streaming & Quality
        OpenSettingsSectionHeader(title = stringResource(R.string.ui_streaming_quality))

        // 1. Default Stream Quality Row
        OpenSettingsRow(
            title = stringResource(R.string.ui_default_stream_quality),
            subtitle = stringResource(R.string.ui_preferred_video_resolution_when_playback_begins),
            trailingContent = {
                FrostedGlassDropdown(
                    options = qualityOptions,
                    selected = defaultQuality,
                    onSelected = { viewModel.setDefaultQuality(it) },
                    hazeState = hazeState,
                    popoverWidth = 240.dp
                )
            }
        )

        // 2. Video Buffer Size Row
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawLine(
                        color = SettingsTokens.HairlineDivider,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = SettingsTokens.HairlineWidth.toPx()
                    )
                }
                .padding(vertical = 15.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                    Text(
                        text = stringResource(R.string.ui_video_buffer_size),
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                            lineHeight = 19.sp,
                            color = SettingsTokens.TextWhite96
                        )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.ui_pre_loads_forward_video_stream_into_memory),
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = SettingsTokens.TextWhite54
                        )
                    )
                }

                SettingsMetadataChip(
                    text = "${bufferSizeMb} MB",
                    hazeState = hazeState
                )
            }

            MonochromeSegmentedPillRow(
                options = bufferOptions,
                selected = bufferSizeMb,
                onSelected = { viewModel.setBufferSizeMb(it) },
                hazeState = hazeState,
                labelProvider = { "${it}M" },
                isAllowed = { it <= viewModel.maxSupportedBufferSizeMb }
            )
        }

        // 3. Hardware Video Acceleration Row
        OpenSettingsToggleRow(
            title = stringResource(R.string.ui_hardware_video_acceleration),
            titleBadge = {
                SettingsMetadataChip(
                    text = stringResource(R.string.ui_restart_required),
                    hazeState = hazeState
                )
            },
            subtitle = stringResource(R.string.ui_enables_gpu_surface_decoding_for_4k_hevc),
            checked = hardwareAccel,
            onCheckedChange = { viewModel.setHardwareAcceleration(it) },
            hazeState = hazeState
        )

        // 3b. Video Upscaling Row — reamostra o frame até a resolução nativa.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawLine(
                        color = SettingsTokens.HairlineDivider,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = SettingsTokens.HairlineWidth.toPx()
                    )
                }
                .padding(vertical = 15.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                    Text(
                        text = "Upscaling de vídeo",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                            lineHeight = 19.sp,
                            color = SettingsTokens.TextWhite96
                        )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = upscaleModeDescription,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = SettingsTokens.TextWhite54
                        )
                    )
                }

                SettingsMetadataChip(
                    text = if (upscaleMode.isEnabled) "até $upscaleTargetLabel" else "nativo",
                    hazeState = hazeState
                )
            }

            MonochromeWrappedPillRow(
                options = upscaleModeOptions,
                selected = upscaleMode,
                onSelected = { viewModel.setUpscaleMode(it) },
                hazeState = hazeState,
                labelProvider = { upscaleModeLabels[it] ?: it.name }
            )

            if (upscaleMode.isEnabled) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Aplica-se a partir da próxima reprodução. Em telas 4K com saída " +
                        "1080p o ganho é menor — o alvo é sempre a resolução física do display.",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = SettingsTokens.TextWhite40
                    )
                )
            }
        }

        // 4. Smart Stream Failover Row
        OpenSettingsToggleRow(
            title = stringResource(R.string.ui_smart_stream_failover),
            subtitle = stringResource(R.string.ui_switch_to_backup_streams_on_stalls_or_dead_links),
            checked = smartFailover,
            onCheckedChange = { viewModel.setSmartFailover(it) },
            hazeState = hazeState
        )

        // 5. Audio Passthrough Row
        OpenSettingsToggleRow(
            title = stringResource(R.string.ui_audio_passthrough),
            subtitle = stringResource(R.string.ui_send_dolby_and_dts_audio_directly_to_receivers),
            checked = audioPassthrough,
            onCheckedChange = { viewModel.setAudioPassthrough(it) },
            hazeState = hazeState
        )

        // 5b. Audio Decoder Engine Row (Auto / System / FFmpeg)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawLine(
                        color = SettingsTokens.HairlineDivider,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = SettingsTokens.HairlineWidth.toPx()
                    )
                }
                .padding(vertical = 15.dp)
        ) {
            Text(
                text = stringResource(R.string.ui_audio_decoder_2),
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    lineHeight = 19.sp,
                    color = SettingsTokens.TextWhite96
                )
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.ui_ffmpeg_decodes_ac3_eac3_dts_truehd_multi_channel),
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    color = SettingsTokens.TextWhite54
                )
            )
            Spacer(modifier = Modifier.height(10.dp))
            MonochromeSegmentedPillRow(
                options = audioDecoderOptions,
                selected = audioDecoderMode,
                onSelected = { viewModel.setAudioDecoderMode(it) },
                hazeState = hazeState,
                labelProvider = { it.label }
            )
        }

        // 5c. Default Audio Language Row
        OpenSettingsRow(
            title = stringResource(R.string.ui_default_audio_language),
            subtitle = stringResource(R.string.ui_preferred_audio_track_when_multiple_languages_ex),
            trailingContent = {
                FrostedGlassDropdown(
                    options = preferredAudioOptions,
                    selected = preferredAudioLanguage,
                    onSelected = { viewModel.setPreferredAudioLanguage(it) },
                    hazeState = hazeState,
                    popoverWidth = 240.dp
                )
            }
        )

        // 5d. Preferred Audio Content Mode (Dubbed vs Original)
        OpenSettingsRow(
            title = "Preferência de Áudio / Conteúdo",
            subtitle = "Exibir FrostStream e fontes dubladas no topo quando dublado",
            trailingContent = {
                FrostedGlassDropdown(
                    options = preferredAudioModeOptions,
                    selected = preferredAudioMode,
                    onSelected = { viewModel.setPreferredAudioMode(it) },
                    hazeState = hazeState,
                    popoverWidth = 260.dp
                )
            }
        )

        // 5e. Dubbed Sources Priority Order
        OpenSettingsRow(
            title = "Prioridade de Fontes Dubladas",
            subtitle = "Ordem de preferência entre fontes dubladas e FrostStream",
            trailingContent = {
                FrostedGlassDropdown(
                    options = dubbedPriorityOptions,
                    selected = dubbedSourcePriority,
                    onSelected = { viewModel.setDubbedSourcePriority(it) },
                    hazeState = hazeState,
                    popoverWidth = 280.dp
                )
            }
        )

        // 5f. Subtitled Sources Priority Order
        OpenSettingsRow(
            title = "Prioridade de Fontes Legendadas",
            subtitle = "Ordem de preferência entre REMUX, WEB-DL e Torrents",
            trailingContent = {
                FrostedGlassDropdown(
                    options = subtitledPriorityOptions,
                    selected = subtitledSourcePriority,
                    onSelected = { viewModel.setSubtitledSourcePriority(it) },
                    hazeState = hazeState,
                    popoverWidth = 280.dp
                )
            }
        )

        // 5g. User Custom Source Classifications
        OpenSettingsRow(
            title = "Classificação Personalizada de Fontes",
            subtitle = if (userSourceClassifications.isBlank()) "Nenhuma regra personalizada configurada" else userSourceClassifications,
            trailingContent = {
                PluginsWhitePillButton(
                    text = "Editar Regras",
                    onClick = {
                        tempCustomClassificationInput = userSourceClassifications
                        showCustomClassificationDialog = true
                    }
                )
            }
        )

        // 6. Allow P2P Torrent Streams Row
        OpenSettingsToggleRow(
            title = stringResource(R.string.ui_allow_p2p_torrent_streams),
            subtitle = stringResource(R.string.ui_include_bittorrent_and_magnet_sources),
            checked = p2pStreamsEnabled,
            onCheckedChange = { viewModel.setP2pStreamsEnabled(it) },
            hazeState = hazeState
        )

        // Section 2: Controls & Automations
        OpenSettingsSectionHeader(title = stringResource(R.string.ui_controls_automations))

        // 1. Seek Interval Row
        OpenSettingsRow(
            title = stringResource(R.string.ui_seek_interval),
            subtitle = stringResource(R.string.ui_double_tap_to_forward_rewind_interval),
            trailingContent = {
                val currentSeekOption = seekOptions.firstOrNull { it.value == seekInterval }
                FrostedGlassDropdown(
                    options = seekOptions,
                    selected = seekInterval,
                    onSelected = { viewModel.setSeekInterval(it) },
                    hazeState = hazeState,
                    popoverWidth = 230.dp
                )
            }
        )

        // 2. Auto-Play Next Episode Row
        OpenSettingsToggleRow(
            title = "Auto-play next episode",
            subtitle = stringResource(R.string.ui_plays_the_subsequent_chapter_automatically),
            checked = autoPlayNext,
            onCheckedChange = { viewModel.setAutoPlayNext(it) },
            hazeState = hazeState
        )

        // 3. Next Episode Countdown Row
        OpenSettingsRow(
            title = stringResource(R.string.ui_next_episode_countdown),
            subtitle = stringResource(R.string.ui_seconds_before_next_episode_automatically_starts),
            enabled = autoPlayNext,
            modifier = Modifier.alpha(if (autoPlayNext) 1f else 0.45f),
            trailingContent = {
                CustomGlassStepper(
                    value = countdownDuration,
                    unit = "s",
                    onValueChange = { viewModel.setCountdownDuration(it) },
                    min = 3,
                    max = 30,
                    step = 1,
                    enabled = autoPlayNext,
                    hazeState = hazeState
                )
            }
        )

        // 4. Auto-Skip Intro Row
        OpenSettingsToggleRow(
            title = stringResource(R.string.ui_auto_skip_intro),
            subtitle = stringResource(R.string.ui_jumps_past_opening_sequence_automatically),
            checked = autoSkipIntro,
            onCheckedChange = { viewModel.setAutoSkipIntro(it) },
            hazeState = hazeState
        )

        // Sub-settings for Auto-Skip Intro (smooth spring expand/collapse)
        AnimatedVisibility(
            visible = autoSkipIntro,
            enter = if (reduceMotion) fadeIn(snap()) else expandVertically(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint)) + fadeIn(tween(Motion.DurationEnter)),
            exit = if (reduceMotion) fadeOut(snap()) else shrinkVertically(tween(Motion.DurationExit)) + fadeOut(tween(Motion.DurationExit))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                OpenSettingsRow(
                    title = stringResource(R.string.ui_intro_duration),
                    subtitle = stringResource(R.string.ui_seconds_skipped_on_opening_theme),
                    trailingContent = {
                        CustomGlassStepper(
                            value = skipIntroDuration,
                            unit = "s",
                            onValueChange = { viewModel.setSkipIntroDuration(it) },
                            min = 10,
                            max = 180,
                            step = 5,
                            hazeState = hazeState
                        )
                    }
                )

                OpenSettingsRow(
                    title = stringResource(R.string.ui_outro_duration),
                    subtitle = stringResource(R.string.ui_seconds_skipped_at_end_credits),
                    trailingContent = {
                        CustomGlassStepper(
                            value = skipOutroDuration,
                            unit = "s",
                            onValueChange = { viewModel.setSkipOutroDuration(it) },
                            min = 10,
                            max = 180,
                            step = 5,
                            hazeState = hazeState
                        )
                    }
                )
            }
        }

        // Section 3: Subtitles & Captions
        OpenSettingsSectionHeader(title = stringResource(R.string.ui_subtitles_captions))

        // 0. Quick 1-Tap Presets Strip
        val matchedPreset = remember(captionStyle) { SubtitlePreset.matchingPreset(captionStyle) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.spacing8)
        ) {
            Text(
                text = stringResource(R.string.ui_quick_presets),
                style = AppTypography.bodyLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                color = EuthopiarColors.TextWhite96
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
            ) {
                SubtitlePreset.entries.forEach { preset ->
                    val active = matchedPreset == preset
                    SettingsCaptionChip(
                        label = preset.label,
                        selected = active,
                        onClick = {
                            try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                            viewModel.applyCaptionPreset(preset)
                            captionReplayKey++
                        }
                    )
                }
            }
        }

        // 1. Caption Font Size Row
        OpenSettingsRow(
            title = stringResource(R.string.ui_caption_font_size),
            subtitle = stringResource(R.string.ui_display_scale_for_dialogue_text),
            trailingContent = {
                CustomGlassStepper(
                    value = subtitleSize,
                    unit = "sp",
                    onValueChange = { viewModel.setSubtitleSize(it) },
                    min = CaptionStyleConfig.MIN_FONT_SIZE_SP,
                    max = CaptionStyleConfig.MAX_FONT_SIZE_SP,
                    step = 2,
                    hazeState = hazeState
                )
            }
        )

        // 2. Font Style Row
        OpenSettingsRow(
            title = stringResource(R.string.ui_caption_font),
            subtitle = stringResource(R.string.ui_typography_style_for_dialogue_lines),
            trailingContent = {
                FrostedGlassDropdown(
                    options = fontOptions,
                    selected = captionStyle.fontStyle,
                    onSelected = { viewModel.setCaptionFontStyle(it) },
                    hazeState = hazeState,
                    popoverWidth = 240.dp
                )
            }
        )

        // 3. Bold Weight Toggle
        OpenSettingsToggleRow(
            title = stringResource(R.string.ui_bold_caption_text),
            subtitle = stringResource(R.string.ui_makes_dialogue_thicker_and_easier_to_scan),
            checked = captionStyle.isBold,
            onCheckedChange = { viewModel.setCaptionBold(it) },
            hazeState = hazeState
        )

        // 4. Text Color Swatches Row (6 cinema colors)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.spacing8)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.ui_text_color),
                    style = AppTypography.bodyLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                    color = EuthopiarColors.TextWhite96
                )
                Text(
                    text = SubtitleColors.displayLabel(captionStyle.color),
                    style = AppTypography.labelSmall,
                    color = EuthopiarColors.TextWhite54
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SubtitleColors.allPresets.forEach { (key, color) ->
                    val selected = captionStyle.color.equals(key, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.RadioButton,
                                onClickLabel = SubtitleColors.displayLabel(key),
                                onClick = {
                                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                                    viewModel.setSubtitleColor(key)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (selected) 32.dp else 26.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (selected) 2.2.dp else 0.75.dp,
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                    shape = CircleShape
                                )
                        )
                    }
                }
            }
        }

        // 5. Text Edge / Outline Style Row
        OpenSettingsRow(
            title = stringResource(R.string.ui_text_edge_outline),
            subtitle = stringResource(R.string.ui_crisp_outline_or_shadow_for_bright_scenes),
            trailingContent = {
                FrostedGlassDropdown(
                    options = edgeOptions,
                    selected = captionStyle.edgeStyle,
                    onSelected = { viewModel.setCaptionEdgeStyle(it) },
                    hazeState = hazeState,
                    popoverWidth = 240.dp
                )
            }
        )

        // 6. Background Style + Conditional Opacity Slider
        OpenSettingsRow(
            title = stringResource(R.string.ui_caption_background),
            subtitle = stringResource(R.string.ui_pill_cinema_glass_or_solid_box_behind_text),
            trailingContent = {
                FrostedGlassDropdown(
                    options = backgroundOptions,
                    selected = captionStyle.backgroundStyle,
                    onSelected = { viewModel.setCaptionBackgroundStyle(it) },
                    hazeState = hazeState,
                    popoverWidth = 240.dp
                )
            }
        )

        AnimatedVisibility(
            visible = captionStyle.backgroundStyle != CaptionBackgroundStyle.NONE,
            enter = if (reduceMotion) fadeIn(snap()) else expandVertically(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint)) + fadeIn(tween(Motion.DurationEnter)),
            exit = if (reduceMotion) fadeOut(snap()) else shrinkVertically(tween(Motion.DurationExit)) + fadeOut(tween(Motion.DurationExit))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Dimens.spacing8),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.ui_background_opacity),
                        style = AppTypography.bodyLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                        color = EuthopiarColors.TextWhite88
                    )
                    Text(
                        text = "${captionStyle.safeBackgroundOpacityPercent}%",
                        style = AppTypography.labelMedium.tabularNumbers(),
                        color = EuthopiarColors.TextWhite72
                    )
                }
                Slider(
                    value = captionStyle.safeBackgroundOpacityPercent.toFloat(),
                    onValueChange = { viewModel.setCaptionBackgroundOpacity(it.toInt().coerceIn(15, 95)) },
                    valueRange = 15f..95f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White.copy(alpha = 0.78f),
                        inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 7. Caption Animation Row (auto-replays live preview stage on change!)
        OpenSettingsRow(
            title = stringResource(R.string.ui_caption_animation),
            subtitle = stringResource(R.string.ui_smooth_transition_whenever_a_new_line_appears),
            trailingContent = {
                FrostedGlassDropdown(
                    options = animationOptions,
                    selected = captionStyle.animationStyle,
                    onSelected = {
                        viewModel.setCaptionAnimationStyle(it)
                        captionReplayKey++
                    },
                    hazeState = hazeState,
                    popoverWidth = 240.dp
                )
            }
        )

        // 8. Caption Placement: Vertical Zone + Horizontal Alignment + Height Slider
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.spacing12)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.ui_caption_position),
                    style = AppTypography.bodyLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                    color = EuthopiarColors.TextWhite96
                )
                SettingsCaptionSegmentedRow(
                    options = CaptionVerticalPosition.entries,
                    selected = captionStyle.verticalPosition,
                    labelFor = { it.label },
                    onSelect = {
                        try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                        viewModel.setCaptionVerticalPosition(it)
                    }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.ui_horizontal_alignment),
                    style = AppTypography.bodyLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                    color = EuthopiarColors.TextWhite96
                )
                SettingsCaptionSegmentedRow(
                    options = CaptionHorizontalAlign.entries,
                    selected = captionStyle.horizontalAlign,
                    labelFor = { it.label },
                    onSelect = {
                        try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                        viewModel.setCaptionHorizontalAlign(it)
                    }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (captionStyle.verticalPosition == CaptionVerticalPosition.TOP) {
                            "Distance from top"
                        } else {
                            "Height from bottom"
                        },
                        style = AppTypography.bodyLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                        color = EuthopiarColors.TextWhite96
                    )
                    Text(
                        text = "${captionStyle.safeVerticalOffsetPercent}%",
                        style = AppTypography.labelMedium.tabularNumbers(),
                        color = EuthopiarColors.TextWhite72
                    )
                }
                Text(
                    text = stringResource(R.string.ui_nudge_captions_into_black_letterbox_bars_or_abov),
                    style = AppTypography.bodySmall,
                    color = EuthopiarColors.TextWhite54
                )
                Slider(
                    value = captionStyle.safeVerticalOffsetPercent.toFloat(),
                    onValueChange = { viewModel.setCaptionVerticalOffsetPercent((it / 2f).toInt() * 2) },
                    valueRange = 0f..CaptionStyleConfig.MAX_VERTICAL_OFFSET_PERCENT.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White.copy(alpha = 0.78f),
                        inactiveTrackColor = Color.White.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // 9. External Online Subtitles Row
        OpenSettingsToggleRow(
            title = stringResource(R.string.ui_external_online_subtitles),
            subtitle = stringResource(R.string.ui_auto_downloads_opensubtitles_subdl_matching_trac),
            checked = externalSubtitlesEnabled,
            onCheckedChange = { viewModel.setExternalSubtitlesEnabled(it) },
            hazeState = hazeState
        )

        // 10. Default Subtitle Language Row
        OpenSettingsRow(
            title = stringResource(R.string.ui_default_subtitle_language),
            subtitle = stringResource(R.string.ui_preferred_subtitle_language_stays_off_if_unavail),
            trailingContent = {
                FrostedGlassDropdown(
                    options = preferredSubtitleOptions,
                    selected = preferredSubtitleLanguage,
                    onSelected = { viewModel.setPreferredSubtitleLanguage(it) },
                    hazeState = hazeState,
                    popoverWidth = 240.dp
                )
            }
        )

        // Bottom "Reset playback defaults" pill
        SettingsResetPill(
            text = stringResource(R.string.ui_reset_playback_defaults),
            onClick = { showResetDialog = true },
            hazeState = hazeState
        )

        // Shared Glass Confirmation Dialog
        if (showResetDialog) {
            EuthopiarGlassDialog(
                title = stringResource(R.string.ui_reset_playback_defaults_2),
                message = stringResource(R.string.ui_this_will_return_video_stream_quality_buffer_mem),
                confirmText = "Reset defaults",
                dismissText = "Cancel",
                onConfirm = {
                    try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
                    viewModel.resetDefaults()
                    showResetDialog = false
                },
                onDismiss = { showResetDialog = false }
            )
        }

        if (showCustomClassificationDialog) {
            EuthopiarGlassDialog(
                title = "Classificação Personalizada",
                message = "Insira regras no formato palavra-chave:categoria (ex: myaddon:dubbed,otherkeyword:subtitled), separadas por vírgula.",
                confirmText = "Salvar",
                dismissText = "Cancelar",
                onConfirm = {
                    try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
                    viewModel.setUserSourceClassifications(tempCustomClassificationInput)
                    showCustomClassificationDialog = false
                },
                onDismiss = { showCustomClassificationDialog = false },
                itemPreview = {
                    PluginsGlassInputField(
                        value = tempCustomClassificationInput,
                        onValueChange = { tempCustomClassificationInput = it },
                        placeholder = "ex: froststream:dubbed, special:subtitled",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            )
        }
    }
}

/**
 * Cinema Viewport Glass Card — "LIVE CINEMA & CAPTION STAGE"
 * Reflects live typography, color, outline, backdrop, animation replay, and placement inside a 16:9 frame.
 */
@Composable
private fun LiveCinemaCaptionStageCard(
    quality: String,
    hardwareAcceleration: Boolean,
    captionStyle: CaptionStyleConfig,
    replayKey: Int,
    onReplay: () -> Unit,
    bufferSizeMb: Int,
    seekInterval: Int,
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current

    // Smooth buffer progress fraction
    val targetBufferProgress = (bufferSizeMb.coerceIn(0, 100) / 100f)
    val animatedBufferProgress by animateFloatAsState(
        targetValue = targetBufferProgress,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.85f, stiffness = 400f),
        label = "bufferProgress"
    )

    // Hardware acceleration chip opacity
    val hwChipAlpha by animateFloatAsState(
        targetValue = if (hardwareAcceleration) 1f else 0.38f,
        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationPopoverEnter),
        label = "hwChipAlpha"
    )

    val previewLine = if (replayKey % 2 == 0) {
        "\"I'm going to make him an offer he can't refuse.\""
    } else {
        "\"We'll always have Paris.\""
    }

    val stageAlignment = when (captionStyle.verticalPosition) {
        CaptionVerticalPosition.TOP -> when (captionStyle.horizontalAlign) {
            CaptionHorizontalAlign.START -> Alignment.TopStart
            CaptionHorizontalAlign.CENTER -> Alignment.TopCenter
            CaptionHorizontalAlign.END -> Alignment.TopEnd
        }
        CaptionVerticalPosition.LOWER_THIRD,
        CaptionVerticalPosition.BOTTOM -> when (captionStyle.horizontalAlign) {
            CaptionHorizontalAlign.START -> Alignment.BottomStart
            CaptionHorizontalAlign.CENTER -> Alignment.BottomCenter
            CaptionHorizontalAlign.END -> Alignment.BottomEnd
        }
    }
    val isTop = captionStyle.verticalPosition == CaptionVerticalPosition.TOP

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(ShapeL)
            .background(EuthopiarColors.SurfaceLow)
            .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeL)
            .padding(Dimens.spacing16)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Dimens.spacing12)
        ) {
            LiveCinemaTopTelemetryRow(
                quality = quality,
                hwChipAlpha = hwChipAlpha,
                hazeState = hazeState,
                onReplay = onReplay,
            )

            // Center Live Interactive Cinema Caption Viewport (142dp dark cinema frame with live placement!)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(142.dp)
                    .clip(ShapeM)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF0A0C12),
                                Color(0xFF171C28),
                                Color(0xFF0D1017)
                            )
                        )
                    )
                    .border(
                        Dimens.HairlineWidth,
                        EuthopiarColors.HairlineDividerSubtle,
                        ShapeM
                    )
                    .padding(horizontal = Dimens.spacing12, vertical = Dimens.spacing8)
            ) {
                val frameHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                val baseFraction = captionStyle.safeVerticalOffsetPercent / 100f
                val lowerThirdBonus = if (captionStyle.verticalPosition == CaptionVerticalPosition.LOWER_THIRD) 0.14f else 0f
                val shiftPx = frameHeightPx * (baseFraction + lowerThirdBonus).coerceAtMost(0.50f)

                AnimatedCaptionCue(
                    text = previewLine,
                    config = captionStyle,
                    fontSizeOverrideSp = (captionStyle.safeFontSizeSp * 0.85f).toInt().coerceIn(12, 26),
                    maxLines = 2,
                    replayKey = replayKey,
                    modifier = Modifier
                        .align(stageAlignment)
                        .graphicsLayer {
                            translationY = if (isTop) shiftPx else -shiftPx
                        }
                )
            }

            LiveCinemaBottomTelemetryRow(
                animatedBufferProgress = animatedBufferProgress,
                bufferSizeMb = bufferSizeMb,
                seekInterval = seekInterval,
            )
        }
    }
}

@Composable
private fun LiveCinemaTopTelemetryRow(
    quality: String,
    hwChipAlpha: Float,
    hazeState: HazeState,
    onReplay: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsMetadataChip(
            text = if (quality == "Auto") "Auto (1080p)" else "$quality HD",
            hazeState = hazeState
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
        ) {
            Row(
                modifier = Modifier
                    .clip(ShapeS)
                    .background(EuthopiarColors.SurfaceMid)
                    .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeS)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClickLabel = "Replay caption animation",
                        onClick = onReplay
                    )
                    .padding(horizontal = Dimens.spacing8, vertical = Dimens.spacing4),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = null,
                    tint = EuthopiarColors.TextWhite88,
                    modifier = Modifier.size(Dimens.iconXS)
                )
                Text(
                    text = stringResource(R.string.ui_replay),
                    style = AppTypography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        color = EuthopiarColors.TextWhite82
                    )
                )
            }

            Box(
                modifier = Modifier
                    .graphicsLayer { alpha = hwChipAlpha }
                    .clip(ShapeS)
                    .background(EuthopiarColors.SurfaceMid)
                    .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeS)
                    .padding(horizontal = Dimens.spacing8, vertical = Dimens.spacing4),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Memory,
                        contentDescription = null,
                        tint = EuthopiarColors.TextWhite96,
                        modifier = Modifier.size(Dimens.iconXS)
                    )
                    Text(
                        text = stringResource(R.string.ui_hw_accel),
                        style = AppTypography.labelSmall.copy(
                            fontWeight = FontWeight.Medium,
                            color = EuthopiarColors.TextWhite82
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveCinemaBottomTelemetryRow(
    animatedBufferProgress: Float,
    bufferSizeMb: Int,
    seekInterval: Int,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
        ) {
            Text(
                text = stringResource(R.string.ui_buffer),
                style = AppGlassTypography.sectionLabel.copy(
                    color = EuthopiarColors.TextWhite45
                )
            )

            Box(
                modifier = Modifier
                    .width(Dimens.spacing56)
                    .height(Dimens.spacing2)
                    .clip(CircleShape)
                    .background(EuthopiarColors.HairlineBorder)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = animatedBufferProgress
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .clip(CircleShape)
                        .background(EuthopiarColors.TextWhite88)
                )
            }

            Text(
                text = "$bufferSizeMb MB",
                style = AppTypography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    color = EuthopiarColors.TextWhite88
                ).tabularNumbers()
            )
        }

        Box(
            modifier = Modifier
                .clip(ShapeS)
                .background(EuthopiarColors.SurfaceMid)
                .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeS)
                .padding(horizontal = Dimens.spacing8, vertical = Dimens.spacing4),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Speed,
                    contentDescription = null,
                    tint = EuthopiarColors.TextWhite72,
                    modifier = Modifier.size(Dimens.iconXS)
                )
                Text(
                    text = "Seek ±${seekInterval}s",
                    style = AppTypography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        color = EuthopiarColors.TextWhite82
                    ).tabularNumbers()
                )
            }
        }
    }
}

@Composable
private fun SettingsCaptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(shape)
            .background(if (selected) Color.White else EuthopiarColors.SurfaceMid)
            .border(
                width = Dimens.HairlineWidth,
                color = if (selected) Color.White else EuthopiarColors.HairlineBorder,
                shape = shape
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick
            )
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = AppTypography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) Color(0xFF0A0B0E) else EuthopiarColors.TextWhite88
            ),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun <T> SettingsCaptionSegmentedRow(
    options: List<T>,
    selected: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit
) {
    val trackShape = RoundedCornerShape(12.dp)
    val cellShape = RoundedCornerShape(9.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(trackShape)
            .background(EuthopiarColors.SurfaceLow)
            .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, trackShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEach { option ->
            val active = option == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(cellShape)
                    .background(if (active) Color.White else Color.Transparent)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.RadioButton,
                        onClickLabel = labelFor(option),
                        onClick = { onSelect(option) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = labelFor(option),
                    style = AppTypography.labelMedium.copy(
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) Color(0xFF0A0B0E) else EuthopiarColors.TextWhite72
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
