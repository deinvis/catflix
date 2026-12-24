package com.catflix.ui.settings.pages

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.catflix.R
import com.catflix.data.preferences.PreferencesRepository
import com.catflix.data.update.AppUpdateConfig
import com.catflix.data.update.AppUpdateManager
import com.catflix.data.update.ReleaseInfo
import com.catflix.data.update.UpdateCheckState
import com.catflix.ui.components.UpdateInfoDialog
import com.catflix.ui.settings.components.*
import com.catflix.ui.theme.AppTypography
import com.catflix.ui.theme.Dimens
import com.catflix.ui.theme.EuthopiarColors
import com.catflix.ui.theme.tabularNumbers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UpdateSettingsPage(
    onBack: () -> Unit,
    onNavigateHome: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val updateManager = remember(context) { AppUpdateManager.getInstance(context) }
    val updateState by updateManager.updateState.collectAsState()
    val downloadState by updateManager.downloadState.collectAsState()

    val preferencesRepository = remember(context) { PreferencesRepository.getInstance(context) }
    val autoCheckUpdates by preferencesRepository.autoCheckUpdates.collectAsState(initial = true)
    val includePrereleases by preferencesRepository.includePrereleases.collectAsState(initial = false)
    val lastUpdateCheckTimestamp by preferencesRepository.lastUpdateCheckTimestamp.collectAsState(initial = 0L)

    val currentVersion = remember(context) { updateManager.getCurrentVersionName() }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var activeDialogRelease by remember { mutableStateOf<ReleaseInfo?>(null) }

    val isChecking = updateState is UpdateCheckState.Checking

    val formattedLastCheckTime = remember(lastUpdateCheckTimestamp) {
        if (lastUpdateCheckTimestamp <= 0L) {
            "Never"
        } else {
            try {
                val sdf = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
                sdf.format(Date(lastUpdateCheckTimestamp))
            } catch (_: Exception) {
                "Recent"
            }
        }
    }

    val availableRelease = (updateState as? UpdateCheckState.UpdateAvailable)?.release
    val upToDateRelease = (updateState as? UpdateCheckState.UpToDate)?.latestRelease
    val displayRelease = availableRelease ?: upToDateRelease

    fun openUrl(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    val dialogRelease = activeDialogRelease ?: availableRelease ?: upToDateRelease

    SettingsScaffold(
        title = "Application Updates",
        onBack = onBack,
        modifier = modifier,
        overlay = { hazeState ->
            if (showUpdateDialog && dialogRelease != null) {
                UpdateInfoDialog(
                    release = dialogRelease,
                    currentVersion = currentVersion,
                    downloadState = downloadState,
                    hazeState = hazeState,
                    onDismiss = { showUpdateDialog = false },
                    onDownloadAndInstall = { rel -> updateManager.downloadAndInstallUpdate(rel) },
                    onTriggerInstall = { file, fallbackUrl -> updateManager.triggerInstallApk(file, fallbackUrl) },
                    onSkipVersion = { ver ->
                        updateManager.skipVersion(ver)
                        showUpdateDialog = false
                    }
                )
            }
        }
    ) { hazeState ->

        // Hero Status Block (Hairline-divided at bottom matching AboutSettingsPage)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 22.dp)
                .drawBehind {
                    drawLine(
                        color = SettingsTokens.HairlineDivider,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = SettingsTokens.HairlineWidth.toPx()
                    )
                }
        ) {
            // Glass Emblem Tile + Headline / Subtitle Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // 52x52dp Glass Emblem Tile
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .settingsGlass(
                            shape = RoundedCornerShape(SettingsTokens.RadiusTileEmblem),
                            hazeState = hazeState,
                            blurRadius = 18.dp
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SystemUpdateAlt,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Dynamic Status Column
                Column(
                    verticalArrangement = Arrangement.spacedBy(Dimens.spacing4),
                    modifier = Modifier.weight(1f)
                ) {
                    val statusHeadline = when (val state = updateState) {
                        is UpdateCheckState.Checking -> "Checking for updates..."
                        is UpdateCheckState.UpdateAvailable -> "Update v${state.release.versionName} Available"
                        is UpdateCheckState.UpToDate -> "CATFLIX is up to date"
                        is UpdateCheckState.Error -> "Update check failed"
                        is UpdateCheckState.Idle -> "Current Version: v$currentVersion"
                    }

                    val errorMessage = (updateState as? UpdateCheckState.Error)?.message

                    Text(
                        text = statusHeadline,
                        style = AppTypography.titleMedium.copy(
                            fontWeight = FontWeight.Medium,
                            color = if (errorMessage != null) EuthopiarColors.DestructiveText else EuthopiarColors.TextWhite96
                        ).tabularNumbers()
                    )

                    Text(
                        text = errorMessage ?: "Installed v$currentVersion — Checked $formattedLastCheckTime",
                        style = AppTypography.bodySmall.copy(
                            color = if (errorMessage != null) EuthopiarColors.DestructiveText.copy(alpha = 0.85f) else EuthopiarColors.TextWhite54
                        ).tabularNumbers(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(Dimens.spacing12))

            // Metadata Chips Row (wraps cleanly on narrow screens)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                verticalArrangement = Arrangement.spacedBy(Dimens.spacing8)
            ) {
                SettingsMetadataChip(
                    text = "v$currentVersion",
                    hazeState = hazeState
                )
                SettingsMetadataChip(
                    text = if (includePrereleases) "Pre-release Channel" else "Stable Channel",
                    hazeState = hazeState
                )
                SettingsMetadataChip(
                    text = stringResource(R.string.ui_github_releases),
                    hazeState = hazeState
                )
            }

            Spacer(modifier = Modifier.height(Dimens.spacing16))

            // Action Buttons Row inside the Hero Block
            Row(
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                SettingsPillButton(
                    text = when {
                        isChecking -> "Checking..."
                        availableRelease != null -> "Refresh"
                        else -> "Check for Updates"
                    },
                    onClick = {
                        scope.launch {
                            updateManager.checkForUpdates(forceManual = true)
                        }
                    },
                    isSolidWhite = updateState !is UpdateCheckState.UpdateAvailable,
                    isLoading = isChecking,
                    enabled = !isChecking,
                    hazeState = hazeState,
                    modifier = if (availableRelease != null) Modifier.weight(0.85f) else Modifier.weight(1f)
                )

                if (availableRelease != null) {
                    SettingsPillButton(
                        text = "Install v${availableRelease.versionName}",
                        onClick = {
                            activeDialogRelease = availableRelease
                            showUpdateDialog = true
                        },
                        isSolidWhite = true,
                        hazeState = hazeState,
                        modifier = Modifier.weight(1.15f)
                    )
                }
            }
        }

        // Section 1: Update Preferences
        OpenSettingsSectionHeader(title = stringResource(R.string.ui_update_preferences))

        OpenSettingsToggleRow(
            title = stringResource(R.string.ui_automatic_update_checks),
            subtitle = stringResource(R.string.ui_check_github_releases_automatically_when_launchi),
            checked = autoCheckUpdates,
            onCheckedChange = { enabled ->
                scope.launch {
                    preferencesRepository.setAutoCheckUpdates(enabled)
                }
            },
            hazeState = hazeState
        )

        OpenSettingsToggleRow(
            title = stringResource(R.string.ui_receive_pre_release_updates),
            subtitle = stringResource(R.string.ui_include_beta_and_release_candidate_builds_from_g),
            checked = includePrereleases,
            onCheckedChange = { enabled ->
                scope.launch {
                    preferencesRepository.setIncludePrereleases(enabled)
                    updateManager.checkForUpdates(forceManual = true)
                }
            },
            hazeState = hazeState
        )

        // Section 2: Latest Release Information
        OpenSettingsSectionHeader(title = stringResource(R.string.ui_latest_release_information))

        if (displayRelease != null) {
            OpenSettingsRow(
                title = stringResource(R.string.ui_latest_github_release),
                subtitle = "${displayRelease.releaseTitle} (${displayRelease.tagName}) — ${displayRelease.publishedAt}",
                onClick = {
                    activeDialogRelease = displayRelease
                    showUpdateDialog = true
                },
                trailingContent = {
                    SettingsMetadataChip(
                        text = displayRelease.tagName,
                        hazeState = hazeState
                    )
                }
            )

            val changelogFirstLine = displayRelease.changelog.lines().firstOrNull { it.isNotBlank() }
                ?: "Tap to read full release notes"

            OpenSettingsRow(
                title = stringResource(R.string.ui_release_notes_changelog),
                subtitle = changelogFirstLine,
                onClick = {
                    activeDialogRelease = displayRelease
                    showUpdateDialog = true
                },
                trailingContent = {
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = SettingsTokens.TextWhite42,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )

            OpenSettingsRow(
                title = stringResource(R.string.ui_direct_apk_asset),
                subtitle = if (displayRelease.apkDownloadUrl != null) {
                    "Universal Release APK available for in-app install"
                } else {
                    "Open release page on GitHub"
                },
                onClick = {
                    activeDialogRelease = displayRelease
                    showUpdateDialog = true
                },
                trailingContent = {
                    SettingsPillButton(
                        text = if (displayRelease.apkDownloadUrl != null) "Download" else "Open",
                        isSolidWhite = false,
                        onClick = {
                            activeDialogRelease = displayRelease
                            showUpdateDialog = true
                        },
                        hazeState = hazeState
                    )
                }
            )
        } else {
            OpenSettingsRow(
                title = stringResource(R.string.ui_release_feed),
                subtitle = stringResource(R.string.ui_tap_check_for_updates_above_to_query_github_rele),
                trailingContent = {
                    SettingsMetadataChip(
                        text = stringResource(R.string.ui_github_api),
                        hazeState = hazeState
                    )
                }
            )
        }

        // Section 3: Source & Releases
        OpenSettingsSectionHeader(title = stringResource(R.string.ui_source_releases))

        OpenSettingsRow(
            title = stringResource(R.string.ui_github_releases_page),
            subtitle = stringResource(R.string.ui_browse_all_historical_versions_and_apks_on_githu),
            onClick = { openUrl(AppUpdateConfig.GITHUB_RELEASES_URL) },
            trailingContent = {
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = SettingsTokens.TextWhite42,
                    modifier = Modifier.size(16.dp)
                )
            }
        )

        // Section 4: Setup & Onboarding
        OpenSettingsSectionHeader(title = stringResource(R.string.ui_setup_onboarding))

        OpenSettingsRow(
            title = stringResource(R.string.ui_replay_setup_walkthrough),
            subtitle = stringResource(R.string.ui_test_the_3_step_interactive_spotlight_guide),
            onClick = {
                onNavigateHome?.invoke() ?: onBack()
                com.catflix.ui.walkthrough.WalkthroughCoordinator.instance.start(isFreshInstall = false)
            },
            trailingContent = {
                SettingsMetadataChip(
                    text = stringResource(R.string.ui_guide),
                    hazeState = hazeState
                )
            }
        )
    }
}
