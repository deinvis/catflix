package com.catflix.ui.settings.pages

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.catflix.R
import com.catflix.data.update.AppUpdateConfig
import com.catflix.ui.settings.components.*
import com.catflix.ui.theme.AppGlassTypography
import com.catflix.ui.theme.AppTypography
import com.catflix.ui.theme.ApplyWindowBlurEffect
import com.catflix.ui.theme.Dimens
import com.catflix.ui.theme.EuthopiarColors
import com.catflix.ui.theme.EuthopiarGlassTokens
import com.catflix.ui.theme.EuthopiarMotionTokens
import com.catflix.ui.theme.LocalAmoledMode
import com.catflix.ui.theme.LocalReduceMotion
import com.catflix.ui.theme.Motion
import com.catflix.ui.theme.ShapeM
import com.catflix.ui.theme.ShapeDialog
import com.catflix.ui.theme.euthopiarGlassCard
import com.catflix.ui.theme.rememberWindowDimensions
import com.catflix.ui.theme.tabularNumbers

/**
 * Redesigned "About CATFLIX" Settings Screen.
 *
 * Strict High-Fidelity Design Specifications:
 * - Editorial Top Bar with 40x40dp glass back button & crossfading collapsed title.
 * - Bold 32sp Medium headline ("About CATFLIX").
 * - Hero Brand Block: 52x52dp glass emblem with 24dp pure white outline heart,
 *   EUTHOPIAR brand typography, and dynamic version glass chip.
 * - Open hairline-divided sections (COMMUNITY & SOURCE, ENGINE & BUILD STACK) with zero boxed cards.
 * - Non-colliding right-side glass chips ("Media3", "Compose", "Multi-device") with min 16dp spacing.
 * - Pure monochrome aesthetics, 98% (0.98x) tactile press scale, and accessibility font scaling.
 */
@Composable
fun AboutSettingsPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToUpdates: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val reduceMotion = LocalReduceMotion.current
    var showLicensesDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    val versionName = remember(context) {
        try {
            val name = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0.0"
            "v$name (Production)"
        } catch (_: Exception) {
            "v1.0.0 (Production)"
        }
    }

    fun openUrl(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    }

    SettingsScaffold(
        title = "About CATFLIX",
        onBack = onBack,
        modifier = modifier
    ) { hazeState ->

        // Hero Brand Block
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 22.dp)
                .drawBehind {
                    // 0.5dp white 14% hairline divider along the bottom edge
                    drawLine(
                        color = SettingsTokens.HairlineDivider,
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height),
                        strokeWidth = SettingsTokens.HairlineWidth.toPx()
                    )
                }
        ) {
            // Emblem Tile + Brand Title Row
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
                        imageVector = Icons.Outlined.FavoriteBorder,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Brand Title Column
                Column(
                    verticalArrangement = Arrangement.spacedBy(Dimens.spacing4),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "CATFLIX",
                        style = AppTypography.titleLarge.copy(
                            fontWeight = FontWeight.Medium,
                            color = EuthopiarColors.TextWhite96
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = stringResource(R.string.ui_streaming_streamlined),
                        style = AppTypography.bodySmall.copy(
                            color = EuthopiarColors.TextWhite54
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(Dimens.spacing12))

            // Metadata Chips Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsMetadataChip(
                    text = versionName,
                    hazeState = hazeState
                )
                SettingsMetadataChip(
                    text = "Build 2026.10",
                    hazeState = hazeState
                )
            }
        }

        // Section 1: App & Source
        OpenSettingsSectionHeader(title = stringResource(R.string.ui_community_source))

        OpenSettingsRow(
            title = "Application Updates",
            subtitle = stringResource(R.string.ui_check_for_newer_releases_and_view_changelog),
            onClick = { onNavigateToUpdates?.invoke() },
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
            title = stringResource(R.string.ui_github_repository),
            subtitle = stringResource(R.string.ui_source_code_issue_tracking_release_notes),
            onClick = { openUrl(AppUpdateConfig.GITHUB_REPO_URL) },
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
            title = stringResource(R.string.ui_open_source_licenses),
            subtitle = stringResource(R.string.ui_exoplayer_jetpack_compose_coil_haze_material3),
            onClick = { showLicensesDialog = true },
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
            title = stringResource(R.string.ui_privacy_architecture),
            subtitle = stringResource(R.string.ui_zero_telemetry_on_device_encrypted_keys_no_centr),
            onClick = { showPrivacyDialog = true },
            trailingContent = {
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = SettingsTokens.TextWhite42,
                    modifier = Modifier.size(16.dp)
                )
            }
        )

        // Section 2: Engine & Build Stack
        OpenSettingsSectionHeader(title = stringResource(R.string.ui_engine_build_stack))

        OpenSettingsRow(
            title = stringResource(R.string.ui_media_engine),
            subtitle = stringResource(R.string.ui_media3_exoplayer_v1_5_with_hardware_gpu_surface_),
            trailingContent = {
                SettingsMetadataChip(
                    text = stringResource(R.string.ui_media3),
                    hazeState = hazeState
                )
            }
        )

        OpenSettingsRow(
            title = stringResource(R.string.ui_ui_toolkit),
            subtitle = stringResource(R.string.ui_100_kotlin_jetpack_compose_material3_with_fluid_),
            trailingContent = {
                SettingsMetadataChip(
                    text = stringResource(R.string.ui_compose),
                    hazeState = hazeState
                )
            }
        )

        OpenSettingsRow(
            title = stringResource(R.string.ui_target_platform),
            subtitle = stringResource(R.string.ui_universal_responsive_support_for_phone_tablet_fo),
            trailingContent = {
                SettingsMetadataChip(
                    text = stringResource(R.string.ui_multi_device),
                    hazeState = hazeState
                )
            }
        )

        // In-App Open-Source Licenses Glass Dialog
        if (showLicensesDialog) {
            AboutGlassInfoDialog(
                icon = Icons.Outlined.Description,
                title = stringResource(R.string.ui_open_source_licenses),
                subtitle = stringResource(R.string.ui_third_party_libraries_notices),
                intro = "Built with open-source software under Apache 2.0 and MIT licenses:",
                items = listOf(
                    "Jetpack Compose & Material 3" to "Google LLC — Apache License 2.0",
                    "Media3 ExoPlayer v1.5" to "Google LLC — Apache License 2.0",
                    "Haze Glass Blur Library" to "Chris Banes — Apache License 2.0",
                    "Coil 3 Async Image Loader" to "Coil Contributors — Apache License 2.0",
                    "KotlinX Coroutines & Serialization" to "JetBrains s.r.o. — Apache License 2.0",
                    "OkHttp HTTP/3 Client" to "Square, Inc. — Apache License 2.0"
                ),
                secondaryActionText = "View on GitHub",
                onSecondaryAction = {
                    try {
                        openUrl("${AppUpdateConfig.GITHUB_REPO_URL}/blob/main/LICENSE")
                    } catch (_: Exception) {}
                },
                primaryActionText = "Close",
                onDismiss = { showLicensesDialog = false },
                reduceMotion = reduceMotion
            )
        }

        // In-App Privacy Architecture Glass Dialog
        if (showPrivacyDialog) {
            AboutGlassInfoDialog(
                icon = Icons.Outlined.Security,
                title = stringResource(R.string.ui_privacy_architecture),
                subtitle = stringResource(R.string.ui_zero_telemetry_local_storage),
                intro = "Built around local-first data isolation:",
                items = listOf(
                    "Zero Telemetry" to "No tracking SDKs, analytics events, or remote crash loggers.",
                    "Local-Only Database" to "Watch history, bookmarks, and playlists stay on your device.",
                    "Direct Cloud Auth" to "Credentials connect point-to-point to Trakt and Simkl over HTTPS.",
                    "On-Device Isolated Storage" to "API keys and preferences stay in sandboxed DataStore storage."
                ),
                secondaryActionText = "Read PRIVACY.md",
                onSecondaryAction = {
                    try {
                        openUrl("${AppUpdateConfig.GITHUB_REPO_URL}/blob/main/PRIVACY.md")
                    } catch (_: Exception) {}
                },
                primaryActionText = "Got it",
                onDismiss = { showPrivacyDialog = false },
                reduceMotion = reduceMotion
            )
        }
    }
}

@Composable
private fun AboutGlassInfoDialog(
    icon: ImageVector,
    title: String,
    subtitle: String,
    intro: String,
    items: List<Pair<String, String>>,
    secondaryActionText: String,
    onSecondaryAction: () -> Unit,
    primaryActionText: String,
    onDismiss: () -> Unit,
    reduceMotion: Boolean
) {
    val isAmoled = LocalAmoledMode.current
    val windowDims = rememberWindowDimensions()
    var dialogVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { dialogVisible = true }

    val scrimAlpha by animateFloatAsState(
        targetValue = if (dialogVisible) EuthopiarGlassTokens.ScrimAlpha else 0f,
        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationPopoverEnter),
        label = "aboutDialogScrim"
    )
    val cardScale by animateFloatAsState(
        targetValue = if (dialogVisible) 1f else EuthopiarMotionTokens.DialogInitialScale,
        animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringDialogScale,
        label = "aboutDialogScale"
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (dialogVisible) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationPopoverEnter),
        label = "aboutDialogAlpha"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ApplyWindowBlurEffect()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .padding(horizontal = Dimens.spacing24),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = Dimens.maxDialogWidth)
                    .fillMaxWidth()
                    .heightIn(max = windowDims.dialogMaxHeight())
                    .graphicsLayer {
                        scaleX = cardScale
                        scaleY = cardScale
                        alpha = cardAlpha
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .euthopiarGlassCard(shape = ShapeDialog, isAmoled = isAmoled)
                    .padding(Dimens.spacing24)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Dimens.spacing16)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(Dimens.spacing40)
                                .clip(ShapeM)
                                .background(EuthopiarColors.SurfaceLow)
                                .border(Dimens.HairlineWidth, EuthopiarColors.HairlineBorder, ShapeM),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = EuthopiarColors.TextWhite96,
                                modifier = Modifier.size(Dimens.iconM)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = AppGlassTypography.sectionTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(Dimens.spacing2))
                            Text(
                                text = subtitle,
                                style = AppGlassTypography.caption,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Text(
                        text = intro,
                        style = AppTypography.bodySmall.copy(color = EuthopiarColors.TextWhite72)
                    )

                    Column(modifier = Modifier.fillMaxWidth()) {
                        items.forEachIndexed { index, (heading, desc) ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = Dimens.spacing8),
                                verticalArrangement = Arrangement.spacedBy(Dimens.spacing2)
                            ) {
                                Text(
                                    text = heading,
                                    style = AppTypography.bodySmall.copy(
                                        fontWeight = FontWeight.Medium,
                                        color = EuthopiarColors.TextWhite96
                                    ).tabularNumbers()
                                )
                                Text(
                                    text = desc,
                                    style = AppTypography.labelSmall.copy(
                                        color = EuthopiarColors.TextWhite54
                                    )
                                )
                            }
                            if (index < items.lastIndex) {
                                HorizontalDivider(
                                    thickness = Dimens.HairlineWidth,
                                    color = EuthopiarColors.HairlineDividerSubtle
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsPillButton(
                            text = secondaryActionText,
                            isSolidWhite = false,
                            onClick = onSecondaryAction
                        )

                        SettingsPillButton(
                            text = primaryActionText,
                            isSolidWhite = true,
                            onClick = onDismiss
                        )
                    }
                }
            }
        }
    }
}
