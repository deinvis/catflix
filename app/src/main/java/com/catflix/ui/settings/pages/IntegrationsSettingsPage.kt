package com.catflix.ui.settings.pages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import com.catflix.R
import com.catflix.ui.theme.LocalAmoledMode
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import com.catflix.ui.components.EuthopiarGlassDialog
import com.catflix.ui.settings.components.*
import com.catflix.ui.theme.AppFontFamily
import com.catflix.ui.theme.AppGlassTypography
import com.catflix.ui.theme.AppTypography
import com.catflix.ui.theme.Dimens
import com.catflix.ui.theme.EuthopiarColors
import com.catflix.ui.theme.LocalReduceMotion
import com.catflix.ui.theme.Motion
import com.catflix.ui.theme.ShapeFull
import com.catflix.ui.theme.ShapeL
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.firstOrNull

/**
 * Redesigned "Integrations" Settings Screen (formerly "External Integrations").
 *
 * Strict High-Fidelity Design Specifications:
 * - Editorial Top Bar with 40x40dp glass back button & crossfading collapsed title.
 * - Bold 32sp Medium headline ("Integrations").
 * - Removed top "CLOUD & SYNC RADAR" summary box completely; services appear in dedicated sections below.
 * - Section 1: SIMKL SYNC with solid white "Connect" pill / frosted glass "Disconnect" pill.
 *   Disconnecting confirms via shared Glass Confirmation Dialog. Simkl scrobbling toggle when linked.
 * - Section 2: TRAKT.TV TRACKING with solid white "Sign in" pill / frosted glass "Disconnect" pill.
 *   Disconnecting confirms via shared Glass Confirmation Dialog. Background scrobbling toggle when linked.
 * - 100% monochrome design language, 98% press scale on all interactive elements.
 */
@Composable
fun IntegrationsSettingsPage(
    onBack: () -> Unit,
    viewModel: IntegrationsSettingsViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val clipboardManager = LocalClipboardManager.current
    val reduceMotion = LocalReduceMotion.current

    val traktToken by viewModel.traktAccessToken.collectAsState()
    val traktUsername by viewModel.traktUsername.collectAsState()
    val traktScrobble by viewModel.traktScrobbleEnabled.collectAsState()
    val traktSyncWatchlist by viewModel.traktSyncWatchlist.collectAsState()
    val traktSyncPlayback by viewModel.traktSyncPlayback.collectAsState()
    val traktSyncHistory by viewModel.traktSyncHistory.collectAsState()
    val traktSyncLists by viewModel.traktSyncLists.collectAsState()

    val simklToken by viewModel.simklAccessToken.collectAsState()
    val simklScrobble by viewModel.simklScrobbleEnabled.collectAsState()
    val simklSyncWatchlist by viewModel.simklSyncWatchlist.collectAsState()
    val simklSyncHistory by viewModel.simklSyncHistory.collectAsState()

    val traktLastSyncTimestamp by viewModel.traktLastSyncTimestamp.collectAsState()
    val simklLastSyncTimestamp by viewModel.simklLastSyncTimestamp.collectAsState()
    val isTraktSyncing by viewModel.isTraktSyncing.collectAsState()
    val isSimklSyncing by viewModel.isSimklSyncing.collectAsState()
    val traktStatusMessage by viewModel.traktStatusMessage.collectAsState()
    val simklStatusMessage by viewModel.simklStatusMessage.collectAsState()
    val traktSyncError by viewModel.traktSyncError.collectAsState()
    val simklSyncError by viewModel.simklSyncError.collectAsState()
    var showDisconnectTraktDialog by remember { mutableStateOf(false) }
    var showDisconnectSimklDialog by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current

    // Trakt PKCE Connect states
    var showTraktConnectDialog by remember { mutableStateOf(false) }
    var isTraktValidating by remember { mutableStateOf(false) }
    var traktAuthError by remember { mutableStateOf<String?>(null) }

    val openTraktConnect: () -> Unit = {
        traktAuthError = null
        isTraktValidating = false
        showTraktConnectDialog = true
    }

    LaunchedEffect(traktToken, traktUsername) {
        if (traktToken.isNotBlank() || traktUsername.isNotBlank()) {
            showTraktConnectDialog = false
            isTraktValidating = false
        }
    }

    // Simkl Connect states
    var showSimklConnectDialog by remember { mutableStateOf(false) }
    var isSimklValidating by remember { mutableStateOf(false) }
    var simklAuthError by remember { mutableStateOf<String?>(null) }

    val openSimklConnect: () -> Unit = {
        simklAuthError = null
        isSimklValidating = false
        showSimklConnectDialog = true
    }

    LaunchedEffect(simklToken) {
        if (simklToken.isNotBlank()) {
            showSimklConnectDialog = false
            isSimklValidating = false
        }
    }

    SettingsScaffold(
        title = "Integrations",
        onBack = onBack,
        modifier = modifier
    ) { hazeState ->

        // Section 2: Simkl Watchlist & History (Primary Tracker)
        OpenSettingsSectionHeader(title = stringResource(R.string.ui_simkl_watchlist_history))

        val isSimklConnected = simklToken.isNotBlank()
        val simklSyncTelemetry = remember(isSimklConnected, isSimklSyncing, simklStatusMessage, simklLastSyncTimestamp) {
            when {
                !isSimklConnected -> "Automatic episode scrobbling, watchlist sync, and watch history for anime, series, and movies."
                isSimklSyncing -> simklStatusMessage ?: "Syncing watchlist and episode history with Simkl…"
                simklLastSyncTimestamp > 0L ->
                    "Last synced ${formatRelativeSyncTime(simklLastSyncTimestamp)} — Two-way scrobbling and watchlist sync active."
                else -> "Account linked — Ready to sync watchlist and episode history."
            }
        }

        Spacer(modifier = Modifier.height(Dimens.spacing12))

        SimklSyncSectionCard(
            isConnected = isSimklConnected,
            isValidating = isSimklValidating,
            isSyncing = isSimklSyncing,
            capabilitySummary = "Watchlist, watch history & anime",
            statusConnectedLabel = "Linked",
            telemetryText = simklSyncTelemetry,
            syncError = if (isSimklConnected) simklSyncError else null,
            hazeState = hazeState,
            onConnectClick = openSimklConnect,
            onSyncNowClick = {
                viewModel.triggerSimklSyncNow()
                try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
            },
            onDisconnectClick = { showDisconnectSimklDialog = true }
        )

        AnimatedVisibility(
            visible = isSimklConnected,
            enter = if (reduceMotion) {
                fadeIn(snap())
            } else {
                expandVertically(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint)) +
                    fadeIn(tween(Motion.DurationEnter))
            },
            exit = if (reduceMotion) {
                fadeOut(snap())
            } else {
                shrinkVertically(tween(Motion.DurationExit)) +
                    fadeOut(tween(Motion.DurationExit))
            }
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                OpenSettingsToggleRow(
                    title = stringResource(R.string.ui_live_scrobbling),
                    subtitle = stringResource(R.string.ui_mark_episodes_and_movies_watched_automatically_a),
                    checked = simklScrobble,
                    onCheckedChange = { viewModel.setSimklScrobble(it) },
                    hazeState = hazeState
                )

                OpenSettingsToggleRow(
                    title = stringResource(R.string.ui_plan_to_watch),
                    subtitle = stringResource(R.string.ui_two_way_sync_between_your_catflix_watchlist_and_),
                    checked = simklSyncWatchlist,
                    onCheckedChange = { viewModel.setSimklSyncWatchlist(it) },
                    hazeState = hazeState
                )

                OpenSettingsToggleRow(
                    title = stringResource(R.string.ui_watch_history),
                    subtitle = stringResource(R.string.ui_import_and_export_completed_series_anime_and_mov),
                    checked = simklSyncHistory,
                    onCheckedChange = { viewModel.setSimklSyncHistory(it) },
                    hazeState = hazeState
                )
            }
        }

        // Section 3: Trakt.tv Tracking
        OpenSettingsSectionHeader(title = stringResource(R.string.ui_trakt_tv_tracking))

        val isTraktConnected = traktToken.isNotBlank() || traktUsername.isNotBlank()
        val displayTraktUsername = traktUsername.ifBlank { "Trakt User" }
        val traktSyncTelemetry = remember(isTraktConnected, isTraktSyncing, traktStatusMessage, traktLastSyncTimestamp) {
            when {
                !isTraktConnected -> "Automatic episode scrobbling, two-way watchlist sync, resume points, watch history, and custom lists."
                isTraktSyncing -> traktStatusMessage ?: "Syncing watchlist, resume points, and history with Trakt…"
                traktLastSyncTimestamp > 0L ->
                    "Last synced ${formatRelativeSyncTime(traktLastSyncTimestamp)} — Resume points and scrobbling active."
                else -> "Ready to sync watchlist, resume points, and watch history."
            }
        }

        Spacer(modifier = Modifier.height(Dimens.spacing12))

        TraktSyncSectionCard(
            isConnected = isTraktConnected,
            isValidating = isTraktValidating,
            isSyncing = isTraktSyncing,
            capabilitySummary = "Watchlist, resume points, history & lists",
            statusConnectedLabel = "@$displayTraktUsername",
            telemetryText = traktSyncTelemetry,
            syncError = if (isTraktConnected) traktSyncError else null,
            hazeState = hazeState,
            onConnectClick = openTraktConnect,
            onSyncNowClick = {
                viewModel.triggerTraktSyncNow()
                try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
            },
            onDisconnectClick = { showDisconnectTraktDialog = true }
        )

        AnimatedVisibility(
            visible = isTraktConnected,
            enter = if (reduceMotion) {
                fadeIn(snap())
            } else {
                expandVertically(tween(Motion.DurationEnter, easing = Motion.EaseOutQuint)) +
                    fadeIn(tween(Motion.DurationEnter))
            },
            exit = if (reduceMotion) {
                fadeOut(snap())
            } else {
                shrinkVertically(tween(Motion.DurationExit)) +
                    fadeOut(tween(Motion.DurationExit))
            }
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                OpenSettingsToggleRow(
                    title = stringResource(R.string.ui_live_scrobbling),
                    subtitle = stringResource(R.string.ui_send_playback_progress_mark_watched_automaticall),
                    checked = traktScrobble,
                    onCheckedChange = { viewModel.setTraktScrobble(it) },
                    hazeState = hazeState
                )

                OpenSettingsToggleRow(
                    title = stringResource(R.string.ui_watchlist_two_way_sync),
                    subtitle = stringResource(R.string.ui_keep_bookmarks_synchronized_between_catflix_and_),
                    checked = traktSyncWatchlist,
                    onCheckedChange = { viewModel.setTraktSyncWatchlist(it) },
                    hazeState = hazeState
                )

                OpenSettingsToggleRow(
                    title = stringResource(R.string.ui_resume_points_sync),
                    subtitle = stringResource(R.string.ui_synchronize_continue_watching_progress_with_trak),
                    checked = traktSyncPlayback,
                    onCheckedChange = { viewModel.setTraktSyncPlayback(it) },
                    hazeState = hazeState
                )

                OpenSettingsToggleRow(
                    title = stringResource(R.string.ui_watch_history_sync),
                    subtitle = stringResource(R.string.ui_sync_completed_watch_history_and_badges_with_you),
                    checked = traktSyncHistory,
                    onCheckedChange = { viewModel.setTraktSyncHistory(it) },
                    hazeState = hazeState
                )

                OpenSettingsToggleRow(
                    title = stringResource(R.string.ui_custom_lists_playlists),
                    subtitle = stringResource(R.string.ui_sync_personal_trakt_lists_as_in_app_playlists),
                    checked = traktSyncLists,
                    onCheckedChange = { viewModel.setTraktSyncLists(it) },
                    hazeState = hazeState
                )
            }
        }

        // Trakt Connect Glass Dialog
        if (showTraktConnectDialog) {
            TraktConnectDialog(
                hazeState = hazeState,
                isTraktValidating = isTraktValidating,
                traktAuthError = traktAuthError,
                onDismiss = { showTraktConnectDialog = false },
                onClearError = { traktAuthError = null },
                onConnect = { codeOrUrl ->
                    if (!isTraktValidating) {
                        isTraktValidating = true
                        traktAuthError = null
                        coroutineScope.launch {
                            try {
                                val traktClient = com.catflix.core.sync.trakt.TraktClient.getInstance()
                                val prefs = com.catflix.data.preferences.PreferencesRepository.getInstance(context)
                                val syncVerifier = context.getSharedPreferences("trakt_auth_prefs", android.content.Context.MODE_PRIVATE)
                                    .getString("pending_code_verifier", null)
                                val storedVerifier = prefs.traktCodeVerifier.firstOrNull()?.ifBlank { null }
                                val verifier = syncVerifier ?: storedVerifier ?: traktClient.pendingCodeVerifier

                                val extractedCode = Regex("""code=([^&#]+)""").find(codeOrUrl)?.groupValues?.get(1) ?: codeOrUrl.trim()
                                val exchangeRes = traktClient.exchangeCodeForToken(extractedCode, codeVerifier = verifier)
                                if (exchangeRes.isSuccess) {
                                    val tokenResp = exchangeRes.getOrThrow()
                                    val profile = traktClient.getUserProfile(tokenResp.accessToken).getOrNull()
                                    val username = profile?.username?.ifBlank { "Trakt User" } ?: "Trakt User"
                                    viewModel.setTraktAuth(tokenResp.accessToken, tokenResp.refreshToken, username)
                                    prefs.clearTraktCodeVerifier()
                                    context.getSharedPreferences("trakt_auth_prefs", android.content.Context.MODE_PRIVATE)
                                        .edit().clear().commit()
                                    try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
                                    showTraktConnectDialog = false
                                } else {
                                    traktAuthError = exchangeRes.exceptionOrNull()?.message
                                        ?: "Unable to verify Trakt authorization code."
                                }
                            } catch (e: Exception) {
                                traktAuthError = e.message ?: "Unable to verify Trakt authorization code."
                            } finally {
                                isTraktValidating = false
                            }
                        }
                    }
                }
            )
        }

        // Simkl Connect Glass Dialog
        if (showSimklConnectDialog) {
            SimklConnectDialog(
                hazeState = hazeState,
                isSimklValidating = isSimklValidating,
                simklAuthError = simklAuthError,
                onDismiss = { showSimklConnectDialog = false },
                onClearError = { simklAuthError = null },
                onConnect = { codeOrToken ->
                    if (!isSimklValidating) {
                        isSimklValidating = true
                        simklAuthError = null
                        coroutineScope.launch {
                            val simklClient = com.catflix.core.sync.simkl.SimklClient.getInstance()
                            val prefs = com.catflix.data.preferences.PreferencesRepository.getInstance(context)
                            val syncVerifier = context.getSharedPreferences("simkl_auth_prefs", android.content.Context.MODE_PRIVATE)
                                .getString("pending_code_verifier", null)
                            val storedVerifier = prefs.simklCodeVerifier.firstOrNull()?.ifBlank { null }
                            val verifier = syncVerifier ?: storedVerifier ?: simklClient.pendingCodeVerifier

                            val extractedCode = Regex("""code=([^&#]+)""").find(codeOrToken)?.groupValues?.get(1) ?: codeOrToken.trim()
                            val exchangeRes = simklClient.exchangeCodeForToken(extractedCode, codeVerifier = verifier)
                            val resolvedToken = if (exchangeRes.isSuccess && exchangeRes.getOrThrow().accessToken.isNotBlank()) {
                                exchangeRes.getOrThrow().accessToken
                            } else {
                                extractedCode
                            }

                            val profileRes = simklClient.getUserProfile(resolvedToken)
                            isSimklValidating = false
                            if (profileRes.isSuccess) {
                                viewModel.setSimklAuth(resolvedToken)
                                prefs.clearSimklCodeVerifier()
                                context.getSharedPreferences("simkl_auth_prefs", android.content.Context.MODE_PRIVATE).edit().clear().commit()
                                try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
                                showSimklConnectDialog = false
                            } else {
                                simklAuthError = exchangeRes.exceptionOrNull()?.message
                                    ?: profileRes.exceptionOrNull()?.message
                                    ?: "Invalid Simkl authorization code or token."
                            }
                        }
                    }
                }
            )
        }

        // Confirmation Dialog for Trakt Disconnect
        if (showDisconnectTraktDialog) {
            EuthopiarGlassDialog(
                title = stringResource(R.string.ui_disconnect_trakt_tv),
                message = "Your scrobbling and playback history syncing with @$displayTraktUsername will be paused until you sign in again.",
                confirmText = "Disconnect",
                dismissText = "Cancel",
                icon = Icons.Outlined.LinkOff,
                isDestructive = true,
                hazeState = hazeState,
                onConfirm = {
                    try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
                    viewModel.disconnectTrakt()
                    showDisconnectTraktDialog = false
                },
                onDismiss = { showDisconnectTraktDialog = false }
            )
        }

        // Confirmation Dialog for Simkl Disconnect
        if (showDisconnectSimklDialog) {
            EuthopiarGlassDialog(
                title = stringResource(R.string.ui_disconnect_simkl),
                message = stringResource(R.string.ui_your_automated_watchlist_and_episode_progress_sy),
                confirmText = "Disconnect",
                dismissText = "Cancel",
                icon = Icons.Outlined.LinkOff,
                isDestructive = true,
                hazeState = hazeState,
                onConfirm = {
                    try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
                    viewModel.disconnectSimkl()
                    showDisconnectSimklDialog = false
                },
                onDismiss = { showDisconnectSimklDialog = false }
            )
        }
    }
}

private fun formatRelativeSyncTime(timestamp: Long): String {
    val diff = (System.currentTimeMillis() - timestamp).coerceAtLeast(0L)
    val mins = diff / 60_000L
    return when {
        mins < 1L -> "just now"
        mins < 60L -> "$mins min${if (mins == 1L) "" else "s"} ago"
        else -> {
            val hours = mins / 60L
            "$hours hr${if (hours == 1L) "" else "s"} ago"
        }
    }
}

private data class TrackerCardPalette(
    val amoledFill: Color,
    val lcdFill: Color,
    val borderHighlight: Color,
    val borderAccent: Color,
    val glowPrimary: Color,
    val statusActiveColor: Color,
    val statusSyncingColor: Color,
    val statusBgTint: Color,
    val statusBorderTint: Color,
    val statusLabelConnected: Color,
    val telemetryColor: Color,
    val dividerColor: Color,
    val connectLabel: String
)

private val SimklCardPalette = TrackerCardPalette(
    amoledFill = Color(0xFF05080D).copy(alpha = 0.94f),
    lcdFill = Color(0xFF0C121C).copy(alpha = 0.80f),
    borderHighlight = Color(0xFF7DD3FC),
    borderAccent = Color(0xFF38BDF8),
    glowPrimary = Color(0xFF38BDF8),
    statusActiveColor = Color(0xFF38BDF8),
    statusSyncingColor = Color(0xFF7DD3FC),
    statusBgTint = Color(0xFF38BDF8).copy(alpha = 0.13f),
    statusBorderTint = Color(0xFF7DD3FC).copy(alpha = 0.30f),
    statusLabelConnected = Color(0xFFE0F2FE),
    telemetryColor = Color(0xFFE2F1FA).copy(alpha = 0.78f),
    dividerColor = Color(0xFFBAE6FD).copy(alpha = 0.11f),
    connectLabel = "Connect Simkl"
)

private val TraktCardPalette = TrackerCardPalette(
    amoledFill = Color(0xFF0B0507).copy(alpha = 0.94f),
    lcdFill = Color(0xFF170B0E).copy(alpha = 0.80f),
    borderHighlight = Color(0xFFFF8A8E),
    borderAccent = Color(0xFFED1C24),
    glowPrimary = Color(0xFFED1C24),
    statusActiveColor = Color(0xFFFF5C62),
    statusSyncingColor = Color(0xFFFF9498),
    statusBgTint = Color(0xFFED1C24).copy(alpha = 0.14f),
    statusBorderTint = Color(0xFFFF8A8E).copy(alpha = 0.30f),
    statusLabelConnected = Color(0xFFFFECEE),
    telemetryColor = Color(0xFFFCE7E9).copy(alpha = 0.78f),
    dividerColor = Color(0xFFFECDD3).copy(alpha = 0.11f),
    connectLabel = "Connect Trakt"
)

/**
 * Architectural Frosted-Glass Surface for the Simkl Integration Section.
 */
@Composable
private fun SimklSyncSectionCard(
    isConnected: Boolean,
    isValidating: Boolean,
    isSyncing: Boolean,
    capabilitySummary: String,
    statusConnectedLabel: String,
    telemetryText: String,
    syncError: String? = null,
    hazeState: dev.chrisbanes.haze.HazeState?,
    onConnectClick: () -> Unit,
    onSyncNowClick: () -> Unit,
    onDisconnectClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TrackerSyncSectionCard(
        palette = SimklCardPalette,
        wordmark = { SimklGradientWordmark(height = 19.dp) },
        isConnected = isConnected,
        isValidating = isValidating,
        isSyncing = isSyncing,
        capabilitySummary = capabilitySummary,
        statusConnectedLabel = statusConnectedLabel,
        telemetryText = telemetryText,
        syncError = syncError,
        hazeState = hazeState,
        onConnectClick = onConnectClick,
        onSyncNowClick = onSyncNowClick,
        onDisconnectClick = onDisconnectClick,
        modifier = modifier
    )
}

/**
 * Architectural Frosted-Glass Surface for the Trakt.tv Integration Section.
 */
@Composable
private fun TraktSyncSectionCard(
    isConnected: Boolean,
    isValidating: Boolean,
    isSyncing: Boolean,
    capabilitySummary: String,
    statusConnectedLabel: String,
    telemetryText: String,
    syncError: String? = null,
    hazeState: dev.chrisbanes.haze.HazeState?,
    onConnectClick: () -> Unit,
    onSyncNowClick: () -> Unit,
    onDisconnectClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TrackerSyncSectionCard(
        palette = TraktCardPalette,
        wordmark = { TraktBrandWordmark(emblemSize = 21.dp) },
        isConnected = isConnected,
        isValidating = isValidating,
        isSyncing = isSyncing,
        capabilitySummary = capabilitySummary,
        statusConnectedLabel = statusConnectedLabel,
        telemetryText = telemetryText,
        syncError = syncError,
        hazeState = hazeState,
        onConnectClick = onConnectClick,
        onSyncNowClick = onSyncNowClick,
        onDisconnectClick = onDisconnectClick,
        modifier = modifier
    )
}

/**
 * Shared frosted-glass tracker card for Simkl and Trakt.tv.
 * Keeps unlinked surfaces neutral and reserves brand color for active/syncing status.
 */
@Composable
private fun TrackerSyncSectionCard(
    palette: TrackerCardPalette,
    wordmark: @Composable () -> Unit,
    isConnected: Boolean,
    isValidating: Boolean,
    isSyncing: Boolean,
    capabilitySummary: String,
    statusConnectedLabel: String,
    telemetryText: String,
    syncError: String? = null,
    hazeState: dev.chrisbanes.haze.HazeState?,
    onConnectClick: () -> Unit,
    onSyncNowClick: () -> Unit,
    onDisconnectClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAmoled = LocalAmoledMode.current
    val haptic = LocalHapticFeedback.current
    val cardShape = ShapeL
    val isActiveSurface = isConnected || isSyncing

    val baseFill = if (isActiveSurface) {
        if (isAmoled) palette.amoledFill else palette.lcdFill
    } else {
        if (isAmoled) EuthopiarColors.GlassFallbackAmoled else EuthopiarColors.GlassFallbackDark
    }

    val specularBorderBrush = remember(isActiveSurface, palette) {
        if (isActiveSurface) {
            Brush.linearGradient(
                0.00f to palette.borderHighlight.copy(alpha = 0.34f),
                0.50f to Color.White.copy(alpha = 0.14f),
                1.00f to palette.borderAccent.copy(alpha = 0.20f)
            )
        } else {
            Brush.linearGradient(
                0.00f to Color.White.copy(alpha = 0.18f),
                1.00f to Color.White.copy(alpha = 0.08f)
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(baseFill)
            .then(
                if (isActiveSurface) {
                    Modifier.drawBehind {
                        val glowRadius = size.width * 0.65f
                        drawRect(
                            brush = Brush.radialGradient(
                                0.00f to palette.glowPrimary.copy(alpha = 0.11f),
                                0.65f to palette.glowPrimary.copy(alpha = 0.02f),
                                1.00f to Color.Transparent,
                                center = Offset(size.width * 0.16f, size.height * 0.14f),
                                radius = glowRadius.coerceAtLeast(1f)
                            )
                        )
                    }
                } else {
                    Modifier
                }
            )
            .border(
                width = Dimens.HairlineWidth,
                brush = specularBorderBrush,
                shape = cardShape
            )
            .padding(Dimens.spacing20)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Dimens.spacing12)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(end = Dimens.spacing12)
                ) {
                    wordmark()
                }

                val statusLabel = when {
                    isSyncing -> "Syncing"
                    isConnected -> statusConnectedLabel
                    else -> "Not linked"
                }

                Row(
                    modifier = Modifier
                        .widthIn(max = 172.dp)
                        .clip(CircleShape)
                        .background(
                            if (isActiveSurface) palette.statusBgTint else Color.White.copy(alpha = 0.05f)
                        )
                        .border(
                            width = SettingsTokens.HairlineWidth,
                            color = if (isActiveSurface) palette.statusBorderTint else SettingsTokens.HairlineBorder,
                            shape = CircleShape
                        )
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when {
                        isSyncing -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(11.dp),
                                color = palette.statusSyncingColor,
                                strokeWidth = 1.6.dp
                            )
                        }
                        isConnected -> {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(palette.statusActiveColor)
                            )
                        }
                        else -> {
                            Box(
                                modifier = Modifier
                                    .size(6.5.dp)
                                    .border(
                                        width = 1.2.dp,
                                        color = Color.White.copy(alpha = 0.42f),
                                        shape = CircleShape
                                    )
                            )
                        }
                    }

                    Text(
                        text = statusLabel,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.5.sp,
                            lineHeight = 14.sp,
                            color = if (isActiveSurface) {
                                palette.statusLabelConnected
                            } else {
                                Color.White.copy(alpha = 0.62f)
                            }
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!isConnected) {
                    Text(
                        text = capabilitySummary,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = Color.White.copy(alpha = 0.84f)
                        )
                    )
                    Text(
                        text = telemetryText,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 12.5.sp,
                            lineHeight = 17.5.sp,
                            color = Color.White.copy(alpha = 0.54f)
                        )
                    )
                } else {
                    Text(
                        text = telemetryText,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 13.sp,
                            lineHeight = 18.5.sp,
                            fontFeatureSettings = "tnum",
                            color = palette.telemetryColor
                        )
                    )
                    if (!syncError.isNullOrBlank()) {
                        Text(
                            text = syncError,
                            style = AppTypography.labelMedium.copy(
                                color = EuthopiarColors.DestructiveText
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = capabilitySummary,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.5.sp,
                            lineHeight = 15.5.sp,
                            color = Color.White.copy(alpha = 0.46f)
                        )
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SettingsTokens.HairlineWidth)
                    .background(
                        if (isActiveSurface) palette.dividerColor else SettingsTokens.HairlineDivider
                    )
            )

            if (!isConnected) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .settingsPressable(
                            enabled = !isValidating,
                            scaleDown = 0.97f,
                            onClick = {
                                try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                                onConnectClick()
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(Dimens.buttonHeight)
                            .clip(ShapeFull)
                            .background(Color.White, ShapeFull)
                            .padding(horizontal = Dimens.spacing16),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isValidating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(Dimens.iconS),
                                color = EuthopiarColors.TextDark,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = palette.connectLabel,
                                style = AppGlassTypography.primaryButton,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = Dimens.minTouchTarget)
                            .settingsPressable(
                                enabled = !isSyncing,
                                scaleDown = 0.97f,
                                onClick = onSyncNowClick
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(Dimens.buttonHeight)
                                .clip(ShapeFull)
                                .background(Color.White, ShapeFull)
                                .padding(horizontal = Dimens.spacing16),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSyncing) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(Dimens.iconS),
                                        color = EuthopiarColors.TextDark,
                                        strokeWidth = 1.8.dp
                                    )
                                    Text(
                                        text = stringResource(R.string.ui_syncing_2),
                                        style = AppGlassTypography.primaryButton,
                                        maxLines = 1
                                    )
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        tint = EuthopiarColors.TextDark,
                                        modifier = Modifier.size(Dimens.iconS)
                                    )
                                    Text(
                                        text = stringResource(R.string.ui_sync_now),
                                        style = AppGlassTypography.primaryButton,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = Dimens.minTouchTarget)
                            .settingsPressable(
                                scaleDown = 0.97f,
                                onClick = {
                                    try { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) } catch (_: Exception) {}
                                    onDisconnectClick()
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(Dimens.buttonHeight)
                                .clip(ShapeFull)
                                .background(EuthopiarColors.SurfaceLow, ShapeFull)
                                .border(
                                    Dimens.HairlineWidth,
                                    EuthopiarColors.HairlineBorder,
                                    ShapeFull
                                )
                                .padding(horizontal = Dimens.spacing16),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Disconnect",
                                style = AppGlassTypography.secondaryButton,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
