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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.LiveTv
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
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
import com.catflix.ui.theme.ShapeM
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

    val stremioAuthKey by viewModel.stremioAuthKey.collectAsState()
    val stremioUserEmail by viewModel.stremioUserEmail.collectAsState()
    val stremioSyncEnabled by viewModel.stremioSyncEnabled.collectAsState()
    val stremioLastSyncTimestamp by viewModel.stremioLastSyncTimestamp.collectAsState()
    val isStremioSyncing by viewModel.isStremioSyncing.collectAsState()
    val stremioStatusMessage by viewModel.stremioStatusMessage.collectAsState()
    val stremioSyncError by viewModel.stremioSyncError.collectAsState()
    val stremioSyncedAddonCount by viewModel.stremioSyncedAddonCount.collectAsState()
    val stremioSyncAddons by viewModel.stremioSyncAddons.collectAsState()
    val stremioSyncLibrary by viewModel.stremioSyncLibrary.collectAsState()
    val stremioSyncHistory by viewModel.stremioSyncHistory.collectAsState()
    val simklItemCount by viewModel.simklItemCount.collectAsState()
    val traktItemCount by viewModel.traktItemCount.collectAsState()
    var showDisconnectTraktDialog by remember { mutableStateOf(false) }
    var showDisconnectSimklDialog by remember { mutableStateOf(false) }
    var showDisconnectStremioDialog by remember { mutableStateOf(false) }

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
        val simklSyncTelemetry = remember(isSimklConnected, isSimklSyncing, simklStatusMessage, simklLastSyncTimestamp, simklItemCount) {
            when {
                !isSimklConnected -> "Automatic episode scrobbling, watchlist sync, and watch history for anime, series, and movies."
                isSimklSyncing -> simklStatusMessage ?: "Syncing watchlist and episode history with Simkl…"
                simklLastSyncTimestamp > 0L ->
                    "Last synced ${formatRelativeSyncTime(simklLastSyncTimestamp)} — $simklItemCount item(s) sincronizados (watchlist e histórico)."
                else -> "Account linked — Ready to sync $simklItemCount item(s)."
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
        val traktSyncTelemetry = remember(isTraktConnected, isTraktSyncing, traktStatusMessage, traktLastSyncTimestamp, traktItemCount) {
            when {
                !isTraktConnected -> "Automatic episode scrobbling, two-way watchlist sync, resume points, watch history, and custom lists."
                isTraktSyncing -> traktStatusMessage ?: "Syncing watchlist, resume points, and history with Trakt…"
                traktLastSyncTimestamp > 0L ->
                    "Last synced ${formatRelativeSyncTime(traktLastSyncTimestamp)} — $traktItemCount item(s) sincronizados (watchlist, histórico e resume)."
                else -> "Ready to sync $traktItemCount item(s)."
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

        // Section 4: Stremio Addon Sync
        OpenSettingsSectionHeader(title = "Conta Stremio")

        val isStremioConnected = stremioAuthKey.isNotBlank()
        val stremioTelemetry = remember(
            isStremioConnected,
            isStremioSyncing,
            stremioStatusMessage,
            stremioLastSyncTimestamp,
            stremioSyncedAddonCount
        ) {
            when {
                !isStremioConnected ->
                    "Entre com sua conta Stremio para importar seus addons. O que você instalar aqui também vai para o Stremio."
                isStremioSyncing -> stremioStatusMessage ?: "Sincronizando addons com o Stremio…"
                stremioLastSyncTimestamp > 0L ->
                    "Sincronizado ${formatRelativeSyncTime(stremioLastSyncTimestamp)} — $stremioSyncedAddonCount addon(s) na sua coleção."
                else -> "Conta conectada — pronto para sincronizar addons."
            }
        }

        Spacer(modifier = Modifier.height(Dimens.spacing12))

        StremioSyncSectionCard(
            isConnected = isStremioConnected,
            isSyncing = isStremioSyncing,
            isSyncEnabled = stremioSyncEnabled,
            isSyncAddons = stremioSyncAddons,
            isSyncLibrary = stremioSyncLibrary,
            isSyncHistory = stremioSyncHistory,
            accountEmail = stremioUserEmail,
            capabilitySummary = "Addons, catálogos e streams em dois sentidos",
            telemetryText = stremioTelemetry,
            syncError = if (isStremioConnected) stremioSyncError else null,
            statusConnectedLabel = "Conectado",
            hazeState = hazeState,
            onConnect = { email, password, onResult -> viewModel.connectStremio(email, password, onResult) },
            onSyncNowClick = {
                viewModel.triggerStremioSyncNow()
                try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
            },
            onSyncEnabledChange = { viewModel.setStremioSyncEnabled(it) },
            onSyncAddonsChange = { viewModel.setStremioSyncAddons(it) },
            onSyncLibraryChange = { viewModel.setStremioSyncLibrary(it) },
            onSyncHistoryChange = { viewModel.setStremioSyncHistory(it) },
            onDisconnectClick = { showDisconnectStremioDialog = true }
        )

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

        // Confirmation Dialog for Stremio Disconnect
        if (showDisconnectStremioDialog) {
            EuthopiarGlassDialog(
                title = "Desconectar Stremio?",
                message = "Os addons que você já instalou continuam no Catflix. A sincronização automática com o Stremio será desativada.",
                confirmText = "Desconectar",
                dismissText = "Cancelar",
                icon = Icons.Outlined.LinkOff,
                isDestructive = true,
                hazeState = hazeState,
                onConfirm = {
                    try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
                    viewModel.disconnectStremio()
                    showDisconnectStremioDialog = false
                },
                onDismiss = { showDisconnectStremioDialog = false }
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

private val StremioCardPalette = TrackerCardPalette(
    amoledFill = Color(0xFF07070A).copy(alpha = 0.94f),
    lcdFill = Color(0xFF101014).copy(alpha = 0.82f),
    borderHighlight = Color.White.copy(alpha = 0.40f),
    borderAccent = Color.White.copy(alpha = 0.22f),
    glowPrimary = Color.White,
    statusActiveColor = Color.White,
    statusSyncingColor = Color.White.copy(alpha = 0.86f),
    statusBgTint = Color.White.copy(alpha = 0.10f),
    statusBorderTint = Color.White.copy(alpha = 0.24f),
    statusLabelConnected = Color.White,
    telemetryColor = Color.White.copy(alpha = 0.80f),
    dividerColor = Color.White.copy(alpha = 0.12f),
    connectLabel = "Conectar Stremio"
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
 * Frosted-glass card for the Stremio account with inline email/password sign-in.
 *
 * Unlinked: card stays neutral and reveals the two credential fields plus a white
 * "Conectar Stremio" pill. Linked: shows the account email, sync telemetry, the
 * automatic-sync toggle, "Sync now" and "Disconnect".
 */
@Composable
private fun StremioSyncSectionCard(
    isConnected: Boolean,
    isSyncing: Boolean,
    isSyncEnabled: Boolean,
    isSyncAddons: Boolean,
    isSyncLibrary: Boolean,
    isSyncHistory: Boolean,
    accountEmail: String,
    capabilitySummary: String,
    telemetryText: String,
    statusConnectedLabel: String,
    syncError: String? = null,
    hazeState: dev.chrisbanes.haze.HazeState?,
    onConnect: (String, String, (String?) -> Unit) -> Unit,
    onSyncNowClick: () -> Unit,
    onSyncEnabledChange: (Boolean) -> Unit,
    onSyncAddonsChange: (Boolean) -> Unit,
    onSyncLibraryChange: (Boolean) -> Unit,
    onSyncHistoryChange: (Boolean) -> Unit,
    onDisconnectClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAmoled = LocalAmoledMode.current
    val haptic = LocalHapticFeedback.current
    val palette = StremioCardPalette
    val cardShape = ShapeL
    val isActiveSurface = isConnected || isSyncing

    val baseFill = if (isActiveSurface) {
        if (isAmoled) palette.amoledFill else palette.lcdFill
    } else {
        if (isAmoled) EuthopiarColors.GlassFallbackAmoled else EuthopiarColors.GlassFallbackDark
    }

    val specularBorderBrush = remember(isActiveSurface) {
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

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isConnecting by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    val busy = isConnecting || isSyncing

    val submit = {
        val e = email.trim()
        if (e.isNotEmpty() && password.isNotEmpty() && !busy) {
            try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
            isConnecting = true
            authError = null
            onConnect(e, password) { error ->
                isConnecting = false
                if (error != null) {
                    authError = error
                } else {
                    password = ""
                    email = ""
                }
            }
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
                                0.00f to palette.glowPrimary.copy(alpha = 0.09f),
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
            .border(width = Dimens.HairlineWidth, brush = specularBorderBrush, shape = cardShape)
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
                Row(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LiveTv,
                        contentDescription = null,
                        tint = if (isActiveSurface) Color.White else EuthopiarColors.TextWhite72,
                        modifier = Modifier.size(Dimens.iconM)
                    )
                    Text(
                        text = "Stremio",
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 17.sp,
                            letterSpacing = (-0.2).sp,
                            color = Color.White
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val statusLabel = when {
                    isSyncing -> "Sincronizando"
                    isConnected -> statusConnectedLabel
                    else -> "Não conectado"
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
                        isSyncing -> CircularProgressIndicator(
                            modifier = Modifier.size(11.dp),
                            color = palette.statusSyncingColor,
                            strokeWidth = 1.6.dp
                        )
                        isConnected -> Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(palette.statusActiveColor)
                        )
                        else -> Box(
                            modifier = Modifier
                                .size(6.5.dp)
                                .border(1.2.dp, Color.White.copy(alpha = 0.42f), CircleShape)
                        )
                    }

                    Text(
                        text = statusLabel,
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.5.sp,
                            lineHeight = 14.sp,
                            color = if (isActiveSurface) palette.statusLabelConnected else Color.White.copy(alpha = 0.62f)
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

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

                Spacer(modifier = Modifier.height(Dimens.spacing4))

                // Inline credentials
                StremioCredentialField(
                    value = email,
                    onValueChange = {
                        email = it
                        if (authError != null) authError = null
                    },
                    hint = "Email da conta Stremio",
                    enabled = !busy,
                    isPassword = false
                )

                StremioCredentialField(
                    value = password,
                    onValueChange = {
                        password = it
                        if (authError != null) authError = null
                    },
                    hint = "Senha",
                    enabled = !busy,
                    isPassword = true,
                    onSubmit = { submit() }
                )

                AnimatedVisibility(
                    visible = !authError.isNullOrBlank(),
                    enter = fadeIn(tween(Motion.DurationPopoverEnter)) + expandVertically(),
                    exit = fadeOut(tween(Motion.DurationPopoverExit)) + shrinkVertically()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ShapeM)
                            .background(EuthopiarColors.DestructiveSurface)
                            .border(
                                Dimens.HairlineWidth,
                                EuthopiarColors.DestructiveText.copy(alpha = 0.35f),
                                ShapeM
                            )
                            .padding(Dimens.spacing12),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = EuthopiarColors.DestructiveText,
                            modifier = Modifier.size(Dimens.iconS)
                        )
                        Text(
                            text = authError.orEmpty(),
                            style = AppTypography.bodySmall.copy(color = EuthopiarColors.DestructiveText)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = Dimens.minTouchTarget)
                        .settingsPressable(
                            enabled = !busy && email.isNotBlank() && password.isNotEmpty(),
                            scaleDown = 0.97f,
                            onClick = submit
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(Dimens.buttonHeight)
                            .clip(ShapeFull)
                            .background(
                                if (email.isNotBlank() && password.isNotEmpty()) Color.White
                                else Color.White.copy(alpha = 0.35f),
                                ShapeFull
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isConnecting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(Dimens.iconS),
                                color = EuthopiarColors.TextDark,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = palette.connectLabel,
                                style = AppGlassTypography.primaryButton,
                                maxLines = 1
                            )
                        }
                    }
                }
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
                        style = AppTypography.labelMedium.copy(color = EuthopiarColors.DestructiveText),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = if (accountEmail.isNotBlank()) accountEmail else capabilitySummary,
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.5.sp,
                        lineHeight = 15.5.sp,
                        color = Color.White.copy(alpha = 0.46f)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                OpenSettingsToggleRow(
                    title = "Sincronização automática",
                    subtitle = "Mantém seus dados e addons atualizados",
                    checked = isSyncEnabled,
                    onCheckedChange = onSyncEnabledChange,
                    hazeState = hazeState
                )

                OpenSettingsToggleRow(
                    title = "Sincronizar addons",
                    subtitle = "Sincroniza a coleção de addons instalados",
                    checked = isSyncAddons,
                    onCheckedChange = onSyncAddonsChange,
                    hazeState = hazeState
                )

                OpenSettingsToggleRow(
                    title = "Sincronizar biblioteca e watchlist",
                    subtitle = "Sincroniza seus favoritos e itens salvos",
                    checked = isSyncLibrary,
                    onCheckedChange = onSyncLibraryChange,
                    hazeState = hazeState
                )

                OpenSettingsToggleRow(
                    title = "Sincronizar histórico e progresso",
                    subtitle = "Sincroniza o que foi assistido e progresso de reprodução",
                    checked = isSyncHistory,
                    onCheckedChange = onSyncHistoryChange,
                    hazeState = hazeState
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(SettingsTokens.HairlineWidth)
                        .background(palette.dividerColor)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = Dimens.minTouchTarget)
                            .settingsPressable(enabled = !isSyncing, scaleDown = 0.97f, onClick = onSyncNowClick),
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
                            .settingsPressable(scaleDown = 0.97f, onClick = onDisconnectClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(Dimens.buttonHeight)
                                .clip(ShapeFull)
                                .background(EuthopiarColors.SurfaceLow, ShapeFull)
                                .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeFull),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LinkOff,
                                    contentDescription = null,
                                    tint = EuthopiarColors.TextWhite82,
                                    modifier = Modifier.size(Dimens.iconS)
                                )
                                Text(
                                    text = "Desconectar",
                                    style = AppTypography.bodyMedium.copy(color = EuthopiarColors.TextWhite82),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Minimal monochrome credential field used by the Stremio sign-in card.
 */
@Composable
private fun StremioCredentialField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    enabled: Boolean,
    isPassword: Boolean,
    onSubmit: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(Dimens.buttonHeight)
            .clip(ShapeM)
            .background(EuthopiarColors.SurfaceSubtle)
            .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeM)
            .padding(horizontal = Dimens.spacing16),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) {
            Text(
                text = hint,
                style = AppTypography.bodyMedium.copy(color = EuthopiarColors.TextWhite42),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            textStyle = AppTypography.bodyMedium.copy(color = EuthopiarColors.TextWhite96),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                keyboardType = if (isPassword) androidx.compose.ui.text.input.KeyboardType.Password
                else androidx.compose.ui.text.input.KeyboardType.Email,
                imeAction = androidx.compose.ui.text.input.ImeAction.Next
            ),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onSubmit() }),
            visualTransformation = if (isPassword) androidx.compose.ui.text.input.PasswordVisualTransformation()
            else androidx.compose.ui.text.input.VisualTransformation.None,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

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
