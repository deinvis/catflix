package com.catflix.ui.settings.pages

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.catflix.core.addons.AddonRepository
import com.catflix.data.stremio.StremioStoreAddon
import com.catflix.ui.settings.StremioAddonStoreViewModel
import com.catflix.ui.settings.plugins.PluginsGlassCircleButton
import com.catflix.ui.settings.plugins.PluginsGlassInputField
import com.catflix.ui.settings.plugins.PluginsGlassPillButton
import com.catflix.ui.settings.plugins.PluginsGlassTokens
import com.catflix.ui.settings.plugins.PluginsGlassToast
import com.catflix.ui.settings.plugins.PluginsWhitePillButton
import com.catflix.ui.settings.plugins.pluginsPressable
import com.catflix.ui.settings.plugins.pluginsRowGlass
import com.catflix.ui.theme.AppFontFamily
import com.catflix.ui.theme.AppGlassTypography
import com.catflix.ui.theme.AppTypography
import com.catflix.ui.theme.Dimens
import com.catflix.ui.theme.EuthopiarColors
import com.catflix.ui.theme.LocalAmoledMode
import com.catflix.ui.theme.ShapeFull
import com.catflix.ui.theme.adaptiveHorizontalSafePadding
import com.catflix.ui.theme.rememberCenteredContentPadding

/**
 * Loja de addons Stremio do Catflix.
 *
 * Estrutura:
 * 1. Top bar fixa com voltar, título e atualizar.
 * 2. Carrossel horizontal com os addons em destaque (lista curada).
 * 3. Busca + filtros por categoria.
 * 4. Diretório completo em grade ou lista, alternável pelo usuário.
 */
@Composable
fun StremioAddonStoreScreen(
    onBack: () -> Unit,
    viewModel: StremioAddonStoreViewModel = viewModel(),
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val clipboardManager = LocalClipboardManager.current
    val isAmoled = LocalAmoledMode.current

    val query by viewModel.query.collectAsState()
    val category by viewModel.category.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val directory by viewModel.directory.collectAsState()
    val installedUrls by viewModel.installedUrls.collectAsState()
    val installedAddons by viewModel.installedAddons.collectAsState()
    val installingUrls by viewModel.installingUrls.collectAsState()
    val message by viewModel.message.collectAsState()

    val featured = remember { viewModel.featured }
    var isGridLayout by rememberSaveable { mutableStateOf(true) }
    var selectedAddon by remember { mutableStateOf<StremioStoreAddon?>(null) }

    val filtered = remember(directory, query, category) {
        viewModel.filter(query, category)
    }

    val pageBg = if (isAmoled) PluginsGlassTokens.AmoledBackground else PluginsGlassTokens.BaseDarkBackground
    val navBarBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Top bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .adaptiveHorizontalSafePadding(baseStart = 20.dp, baseEnd = 20.dp, includeRailClearance = false),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = Dimens.maxWideContentWidth)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PluginsGlassCircleButton(
                        icon = Icons.AutoMirrored.Outlined.ArrowBack,
                        onClick = onBack,
                        contentDescription = "Back",
                        size = 40.dp
                    )

                    Text(
                        text = "Addon Store",
                        style = TextStyle(
                            fontFamily = com.catflix.ui.theme.AppHeadingFontFamily,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )

                    PluginsGlassCircleButton(
                        icon = Icons.Outlined.Refresh,
                        onClick = {
                            try { haptic.performHapticFeedback(HapticFeedbackType.LongPress) } catch (_: Exception) {}
                            viewModel.refresh()
                        },
                        contentDescription = "Refresh store",
                        isLoading = isLoading,
                        size = 40.dp
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp + navBarBottomInset)
            ) {
                // 2. Featured carousel
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = Dimens.maxWideContentWidth)
                            .padding(top = Dimens.spacing8),
                        verticalArrangement = Arrangement.spacedBy(Dimens.spacing12)
                    ) {
                        Text(
                            text = "EM DESTAQUE",
                            style = TextStyle(
                                fontFamily = com.catflix.ui.theme.AppSmallFontFamily,
                                color = PluginsGlassTokens.TextTertiary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 1.1.sp
                            ),
                            modifier = Modifier.adaptiveHorizontalSafePadding(
                                baseStart = 20.dp,
                                baseEnd = 20.dp,
                                includeRailClearance = false
                            )
                        )

                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12)
                        ) {
                            items(featured, key = { it.id }) { addon ->
                                val normalized = AddonRepository.normalizeAddonUrl(addon.manifestUrl)
                                val installed = installedAddons[normalized]
                                FeaturedAddonCard(
                                    addon = addon,
                                    isInstalled = installedUrls.contains(normalized),
                                    isInstalling = installingUrls.contains(normalized),
                                    isDubbed = installed?.suppliesDubbedPtBr
                                        ?: viewModel.isDetectedDubbed(addon),
                                    canToggleDubbed = installed != null,
                                    onToggleDubbed = {
                                        viewModel.setDubbed(
                                            addon,
                                            !(installed?.suppliesDubbedPtBr ?: viewModel.isDetectedDubbed(addon))
                                        )
                                    },
                                    onClick = { selectedAddon = addon }
                                )
                            }
                        }
                    }
                }

                // 3. Search + categories
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = Dimens.spacing20),
                        verticalArrangement = Arrangement.spacedBy(Dimens.spacing12)
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = Dimens.maxWideContentWidth)
                                .fillMaxWidth()
                                .adaptiveHorizontalSafePadding(
                                    baseStart = 20.dp,
                                    baseEnd = 20.dp,
                                    includeRailClearance = false
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            PluginsGlassInputField(
                                value = query,
                                onValueChange = { viewModel.setQuery(it) },
                                placeholder = "Buscar addons…",
                                onPaste = {
                                    val text = clipboardManager.getText()?.text?.toString()
                                    if (!text.isNullOrBlank()) viewModel.setQuery(text.trim())
                                },
                                onClear = { viewModel.setQuery("") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .adaptiveHorizontalSafePadding(
                                    baseStart = 20.dp,
                                    baseEnd = 20.dp,
                                    includeRailClearance = false
                                ),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            viewModel.categories.forEach { cat ->
                                val selected = cat == category
                                Box(
                                    modifier = Modifier
                                        .height(Dimens.spacing32)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) Color.White else PluginsGlassTokens.GlassFill
                                        )
                                        .then(
                                            if (selected) Modifier else Modifier.border(
                                                PluginsGlassTokens.HairlineWidth,
                                                PluginsGlassTokens.HairlineBorder,
                                                CircleShape
                                            )
                                        )
                                        .pluginsPressable(scaleDown = 0.96f) {
                                            try {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            } catch (_: Exception) {}
                                            viewModel.setCategory(cat)
                                        }
                                        .padding(horizontal = Dimens.spacing12),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = cat,
                                        style = AppTypography.labelSmall.copy(
                                            color = if (selected) PluginsGlassTokens.TextDark else Color.White,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Directory header + layout toggle
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = Dimens.maxWideContentWidth)
                            .adaptiveHorizontalSafePadding(
                                baseStart = 20.dp,
                                baseEnd = 20.dp,
                                includeRailClearance = false
                            )
                            .padding(top = Dimens.spacing20, bottom = Dimens.spacing12),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (filtered.isEmpty()) "Nenhum addon" else "${filtered.size} addons",
                            style = AppGlassTypography.sectionLabel.copy(
                                color = EuthopiarColors.TextWhite45
                            )
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spacing4)) {
                            LayoutToggleButton(
                                icon = Icons.Outlined.GridView,
                                selected = isGridLayout,
                                contentDescription = "Grid layout",
                                onClick = { isGridLayout = true }
                            )
                            LayoutToggleButton(
                                icon = Icons.Outlined.ViewList,
                                selected = !isGridLayout,
                                contentDescription = "List layout",
                                onClick = { isGridLayout = false }
                            )
                        }
                    }
                }

                item {
                    if (isLoading && filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(Dimens.iconL),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        }
                    } else if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp, horizontal = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Nenhum addon encontrado para \"$query\"",
                                color = PluginsGlassTokens.TextTertiary,
                                fontSize = 14.sp
                            )
                        }
                    } else if (isGridLayout) {
                        AddonGrid(
                            addons = filtered,
                            installedUrls = installedUrls,
                            installingUrls = installingUrls,
                            isDubbed = { addon ->
                                installedAddons[AddonRepository.normalizeAddonUrl(addon.manifestUrl)]
                                    ?.suppliesDubbedPtBr ?: viewModel.isDetectedDubbed(addon)
                            },
                            canToggleDubbed = { addon ->
                                installedAddons.containsKey(AddonRepository.normalizeAddonUrl(addon.manifestUrl))
                            },
                            onToggleDubbed = { addon ->
                                val current = installedAddons[AddonRepository.normalizeAddonUrl(addon.manifestUrl)]
                                    ?.suppliesDubbedPtBr ?: viewModel.isDetectedDubbed(addon)
                                viewModel.setDubbed(addon, !current)
                            },
                            onSelect = { selectedAddon = it },
                            onInstall = { viewModel.install(it) }
                        )
                    } else {
                        AddonList(
                            addons = filtered,
                            installedUrls = installedUrls,
                            installingUrls = installingUrls,
                            isDubbed = { addon ->
                                installedAddons[AddonRepository.normalizeAddonUrl(addon.manifestUrl)]
                                    ?.suppliesDubbedPtBr ?: viewModel.isDetectedDubbed(addon)
                            },
                            canToggleDubbed = { addon ->
                                installedAddons.containsKey(AddonRepository.normalizeAddonUrl(addon.manifestUrl))
                            },
                            onToggleDubbed = { addon ->
                                val current = installedAddons[AddonRepository.normalizeAddonUrl(addon.manifestUrl)]
                                    ?.suppliesDubbedPtBr ?: viewModel.isDetectedDubbed(addon)
                                viewModel.setDubbed(addon, !current)
                            },
                            onSelect = { selectedAddon = it },
                            onInstall = { viewModel.install(it) }
                        )
                    }
                }
            }
        }

        PluginsGlassToast(
            message = message,
            onDismiss = { viewModel.clearMessage() },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        )
    }

    selectedAddon?.let { addon ->
        val normalized = AddonRepository.normalizeAddonUrl(addon.manifestUrl)
        val installed = installedAddons[normalized]
        StremioAddonDetailSheet(
            addon = addon,
            isInstalled = installedUrls.contains(normalized),
            isInstalling = installingUrls.contains(normalized),
            isDubbed = installed?.suppliesDubbedPtBr ?: viewModel.isDetectedDubbed(addon),
            canToggleDubbed = installed != null,
            onToggleDubbed = {
                val current = installed?.suppliesDubbedPtBr ?: viewModel.isDetectedDubbed(addon)
                viewModel.setDubbed(addon, !current)
            },
            onInstall = { viewModel.install(addon) },
            onUninstall = { viewModel.uninstall(addon) },
            onDismiss = { selectedAddon = null }
        )
    }
}

@Composable
private fun LayoutToggleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(Dimens.spacing32)
            .clip(CircleShape)
            .background(if (selected) Color.White else PluginsGlassTokens.GlassFill)
            .pluginsPressable(scaleDown = 0.94f, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) PluginsGlassTokens.TextDark else Color.White,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun FeaturedAddonCard(
    addon: StremioStoreAddon,
    isInstalled: Boolean,
    isInstalling: Boolean,
    isDubbed: Boolean,
    canToggleDubbed: Boolean,
    onToggleDubbed: () -> Unit,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(180.dp)
            .clip(RoundedCornerShape(PluginsGlassTokens.RadiusProviderIcon))
            .background(PluginsGlassTokens.GlassFill)
            .border(
                PluginsGlassTokens.HairlineWidth,
                PluginsGlassTokens.HairlineBorder,
                RoundedCornerShape(PluginsGlassTokens.RadiusProviderIcon)
            )
            .pluginsPressable(scaleDown = 0.97f, onClick = onClick)
            .padding(Dimens.spacing12),
        verticalArrangement = Arrangement.spacedBy(Dimens.spacing8)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
                .clip(RoundedCornerShape(PluginsGlassTokens.RadiusIcon))
                .background(Color.White.copy(alpha = 0.06f)),
            contentAlignment = Alignment.Center
        ) {
            AddonLogo(
                addon = addon,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(Dimens.spacing12)
            )
        }

        Text(
            text = addon.name,
            style = AppTypography.bodyMedium.copy(
                color = Color.White,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = addon.category,
            style = AppTypography.labelSmall.copy(color = PluginsGlassTokens.TextTertiary),
            maxLines = 1
        )

        DubbedBadge(
            isDubbed = isDubbed,
            enabled = canToggleDubbed,
            onToggle = onToggleDubbed
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.spacing32)
                .clip(CircleShape)
                .background(if (isInstalled) PluginsGlassTokens.GlassFill else Color.White)
                .border(
                    PluginsGlassTokens.HairlineWidth,
                    PluginsGlassTokens.HairlineBorder,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = when {
                    isInstalling -> "Instalando…"
                    isInstalled -> "Instalado"
                    else -> "Instalar"
                },
                style = AppTypography.labelSmall.copy(
                    color = if (isInstalled) Color.White else PluginsGlassTokens.TextDark,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DubbedBadge(
    isDubbed: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(Dimens.spacing32)
            .clip(CircleShape)
            .background(if (isDubbed) Color.White else PluginsGlassTokens.GlassFill)
            .border(
                PluginsGlassTokens.HairlineWidth,
                PluginsGlassTokens.HairlineBorder,
                CircleShape
            )
            .pluginsPressable(enabled = enabled, scaleDown = 0.96f, onClick = onToggle)
            .padding(horizontal = Dimens.spacing8),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Language,
                contentDescription = null,
                tint = when {
                    !enabled -> (if (isDubbed) PluginsGlassTokens.TextDark else Color.White).copy(alpha = 0.35f)
                    isDubbed -> PluginsGlassTokens.TextDark
                    else -> Color.White
                },
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = "DUB",
                style = AppTypography.labelSmall.copy(
                    color = when {
                        !enabled -> (if (isDubbed) PluginsGlassTokens.TextDark else Color.White).copy(alpha = 0.35f)
                        isDubbed -> PluginsGlassTokens.TextDark
                        else -> Color.White
                    },
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AddonGrid(
    addons: List<StremioStoreAddon>,
    installedUrls: Set<String>,
    installingUrls: Set<String>,
    isDubbed: (StremioStoreAddon) -> Boolean,
    canToggleDubbed: (StremioStoreAddon) -> Boolean,
    onToggleDubbed: (StremioStoreAddon) -> Unit,
    onSelect: (StremioStoreAddon) -> Unit,
    onInstall: (StremioStoreAddon) -> Unit
) {
    // Grade embutida em LazyColumn: usamos fluxo de linhas para evitar scroll aninhado.
    val rows = addons.chunked(2)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = Dimens.maxWideContentWidth)
            .adaptiveHorizontalSafePadding(
                baseStart = 20.dp,
                baseEnd = 20.dp,
                includeRailClearance = false
            ),
        verticalArrangement = Arrangement.spacedBy(Dimens.spacing12)
    ) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12)) {
                row.forEach { addon ->
                    AddonGridCard(
                        addon = addon,
                        isInstalled = installedUrls.contains(AddonRepository.normalizeAddonUrl(addon.manifestUrl)),
                        isInstalling = installingUrls.contains(AddonRepository.normalizeAddonUrl(addon.manifestUrl)),
                        isDubbed = isDubbed(addon),
                        canToggleDubbed = canToggleDubbed(addon),
                        onToggleDubbed = { onToggleDubbed(addon) },
                        onClick = { onSelect(addon) },
                        onInstall = { onInstall(addon) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (row.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun AddonGridCard(
    addon: StremioStoreAddon,
    isInstalled: Boolean,
    isInstalling: Boolean,
    isDubbed: Boolean,
    canToggleDubbed: Boolean,
    onToggleDubbed: () -> Unit,
    onClick: () -> Unit,
    onInstall: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(PluginsGlassTokens.RadiusProviderIcon))
            .background(PluginsGlassTokens.GlassFill)
            .border(
                PluginsGlassTokens.HairlineWidth,
                PluginsGlassTokens.HairlineBorder,
                RoundedCornerShape(PluginsGlassTokens.RadiusProviderIcon)
            )
            .pluginsPressable(scaleDown = 0.97f, onClick = onClick)
            .padding(Dimens.spacing12),
        verticalArrangement = Arrangement.spacedBy(Dimens.spacing8)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .clip(RoundedCornerShape(PluginsGlassTokens.RadiusIcon))
                .background(Color.White.copy(alpha = 0.06f)),
            contentAlignment = Alignment.Center
        ) {
            AddonLogo(addon = addon, modifier = Modifier.fillMaxSize().padding(Dimens.spacing8))
        }

        Text(
            text = addon.name,
            style = AppTypography.bodySmall.copy(
                color = Color.White,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = addon.description,
            style = AppTypography.labelSmall.copy(color = PluginsGlassTokens.TextTertiary),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        DubbedBadge(
            isDubbed = isDubbed,
            enabled = canToggleDubbed,
            onToggle = onToggleDubbed
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.spacing32)
                .clip(CircleShape)
                .background(if (isInstalled) PluginsGlassTokens.GlassFill else Color.White)
                .pluginsPressable(enabled = !isInstalling, scaleDown = 0.96f, onClick = onInstall),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = when {
                    isInstalling -> "…"
                    isInstalled -> "Instalado"
                    else -> "Instalar"
                },
                style = AppTypography.labelSmall.copy(
                    color = if (isInstalled) Color.White else PluginsGlassTokens.TextDark,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AddonList(
    addons: List<StremioStoreAddon>,
    installedUrls: Set<String>,
    installingUrls: Set<String>,
    isDubbed: (StremioStoreAddon) -> Boolean,
    canToggleDubbed: (StremioStoreAddon) -> Boolean,
    onToggleDubbed: (StremioStoreAddon) -> Unit,
    onSelect: (StremioStoreAddon) -> Unit,
    onInstall: (StremioStoreAddon) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = Dimens.maxWideContentWidth)
            .adaptiveHorizontalSafePadding(
                baseStart = 20.dp,
                baseEnd = 20.dp,
                includeRailClearance = false
            )
    ) {
        addons.forEach { addon ->
            val isInstalled = installedUrls.contains(AddonRepository.normalizeAddonUrl(addon.manifestUrl))
            val isInstalling = installingUrls.contains(AddonRepository.normalizeAddonUrl(addon.manifestUrl))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pluginsPressable(scaleDown = 0.99f) { onSelect(addon) }
                    .padding(vertical = Dimens.spacing12),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .pluginsRowGlass(shape = RoundedCornerShape(PluginsGlassTokens.RadiusIcon)),
                    contentAlignment = Alignment.Center
                ) {
                    AddonLogo(addon = addon, modifier = Modifier.fillMaxSize().padding(6.dp))
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(Dimens.spacing2)
                ) {
                    Text(
                        text = addon.name,
                        style = AppTypography.bodyLarge.copy(
                            color = EuthopiarColors.TextWhite96,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (addon.description.isNotBlank()) {
                        Text(
                            text = addon.description,
                            style = AppTypography.bodySmall.copy(color = EuthopiarColors.TextWhite54),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                DubbedBadge(
                    isDubbed = isDubbed(addon),
                    enabled = canToggleDubbed(addon),
                    onToggle = { onToggleDubbed(addon) }
                )

                Box(
                    modifier = Modifier
                        .height(Dimens.spacing32)
                        .clip(CircleShape)
                        .background(if (isInstalled) PluginsGlassTokens.GlassFill else Color.White)
                        .border(
                            PluginsGlassTokens.HairlineWidth,
                            PluginsGlassTokens.HairlineBorder,
                            CircleShape
                        )
                        .pluginsPressable(enabled = !isInstalling, scaleDown = 0.96f) { onInstall(addon) }
                        .padding(horizontal = Dimens.spacing12),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when {
                            isInstalling -> "…"
                            isInstalled -> "Instalado"
                            else -> "Instalar"
                        },
                        style = AppTypography.labelSmall.copy(
                            color = if (isInstalled) Color.White else PluginsGlassTokens.TextDark,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(Dimens.HairlineWidth)
                    .background(EuthopiarColors.HairlineDivider)
            )
        }
    }
}

@Composable
private fun AddonLogo(
    addon: StremioStoreAddon,
    modifier: Modifier = Modifier
) {
    if (!addon.logoUrl.isNullOrBlank()) {
        AsyncImage(
            model = addon.logoUrl,
            contentDescription = addon.name,
            contentScale = ContentScale.Fit,
            modifier = modifier
        )
    } else {
        Text(
            text = addon.name.take(2).uppercase(),
            style = AppTypography.bodyMedium.copy(
                color = Color.White,
                fontWeight = FontWeight.Medium
            ),
            modifier = modifier
        )
    }
}
