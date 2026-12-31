package com.catflix.ui.library.tabs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.catflix.R
import com.catflix.core.model.MediaType
import com.catflix.download.DownloadItem
import com.catflix.download.DownloadState
import com.catflix.ui.components.AppAsyncImage
import com.catflix.ui.icons.LucideIcons
import com.catflix.ui.library.LibraryColors
import com.catflix.ui.library.LibraryDimens
import com.catflix.ui.library.LibraryItem
import com.catflix.ui.library.LibraryViewModel
import com.catflix.ui.library.SavedFilter
import com.catflix.ui.library.SavedMediaKind
import com.catflix.ui.library.LibrarySortOrder
import com.catflix.ui.library.LibraryTypography
import com.catflix.ui.library.components.LibraryGlassDropdown
import com.catflix.ui.library.components.LibraryGlassIconTile
import com.catflix.ui.library.components.LibraryGlassPill
import com.catflix.ui.library.components.LibraryGlassToggle
import com.catflix.ui.library.components.LibraryProgressBar
import com.catflix.ui.library.components.OfflinePosterBadge
import com.catflix.ui.library.components.SelectionIndicator
import com.catflix.ui.library.sanitizeTitle
import com.catflix.ui.theme.AppFontFamily
import com.catflix.ui.theme.Dimens
import com.catflix.ui.theme.EuthopiarColors
import com.catflix.ui.theme.EuthopiarGlassTokens
import com.catflix.ui.theme.EuthopiarMotionTokens
import com.catflix.ui.theme.ItemRemovalVisualState
import com.catflix.ui.theme.LocalNavigationLayout
import com.catflix.ui.theme.LocalReduceMotion
import com.catflix.ui.theme.LocalUiBlurEnabled
import com.catflix.ui.theme.LocalWindowDimensions
import com.catflix.ui.theme.QuietRecedeMotionTokens
import com.catflix.ui.theme.ShapeS
import com.catflix.ui.theme.gpuStaggeredEntrance
import com.catflix.ui.theme.isLowEndHardware
import com.catflix.ui.theme.pressable
import com.catflix.ui.theme.quietRecedeArtworkEffect
import com.catflix.ui.theme.rememberAdaptiveHorizontalPadding
import com.catflix.ui.theme.rememberQuietRecedeFrame
import com.catflix.ui.theme.tabularNumbers
import dev.chrisbanes.haze.HazeState
import java.util.Locale

@Composable
fun SavedWallTab(
    items: List<LibraryItem>,
    downloadsMap: Map<String, DownloadItem>,
    isOfflineOnly: Boolean,
    onToggleOfflineOnly: () -> Unit,
    sortOrder: LibrarySortOrder,
    onSelectSortOrder: (LibrarySortOrder) -> Unit,
    savedMediaKind: SavedMediaKind,
    onSelectMediaKind: (SavedMediaKind) -> Unit,
    savedFilter: SavedFilter,
    onSelectSavedFilter: (SavedFilter) -> Unit,
    savedCounts: LibraryViewModel.SavedFilterCounts,
    isSelectionMode: Boolean,
    selectedIds: Set<String>,
    onToggleSelect: (String) -> Unit,
    onStartSelect: (String) -> Unit,
    onItemClick: (LibraryItem) -> Unit,
    onExploreClick: (() -> Unit)?,
    gridState: LazyGridState,
    removalStates: Map<String, ItemRemovalVisualState> = emptyMap(),
    isDataLoaded: Boolean = true,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null
) {
    var showSortMenu by remember { mutableStateOf(false) }
    val revealedKeys = remember { mutableSetOf<Any>() }
    val reduceMotion = LocalReduceMotion.current

    // Filter by offline only if toggled
    val displayedItems = remember(items, isOfflineOnly, downloadsMap) {
        if (!isOfflineOnly) {
            items
        } else {
            items.filter { item ->
                val dl = downloadsMap[item.mediaId] ?: downloadsMap[item.id]
                dl?.state == DownloadState.COMPLETED
            }
        }
    }

    val windowDimensions = LocalWindowDimensions.current
    val navLayout = LocalNavigationLayout.current
    val gridColumns = windowDimensions.posterGridColumns(
        minItemWidth = 155.dp,
        gap = Dimens.spacing12,
        minCols = 2,
        maxCols = 6,
        reservedStartDp = navLayout.sideRailStartClearance
    )

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(gridColumns),
        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12),
        verticalArrangement = Arrangement.spacedBy(Dimens.spacing16),
        contentPadding = rememberAdaptiveHorizontalPadding(
            baseStart = windowDimensions.horizontalMargin,
            baseEnd = windowDimensions.horizontalMargin,
            top = Dimens.spacing8,
            bottom = navLayout.recommendedBottomContentPadding
        ),
        modifier = modifier.fillMaxSize()
    ) {
        // 1. Header: sort dropdown left, offline-only toggle right. Always visible so the
        //    filter chips below remain reachable even when the current bucket is empty.
        item(
            key = "filter_row",
            span = { GridItemSpan(maxLineSpan) }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Dimens.spacing4),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val sortPairs = LibrarySortOrder.entries.map { it to stringResource(it.labelRes) }
                val selectedSortLabel = sortPairs.firstOrNull { it.first == sortOrder }?.second ?: sortOrder.label
                LibraryGlassDropdown(
                    selectedLabel = selectedSortLabel,
                    options = sortPairs.map { it.second },
                    onSelect = { label ->
                        sortPairs.firstOrNull { it.second == label }?.first?.let(onSelectSortOrder)
                    },
                    isExpanded = showSortMenu,
                    onToggleExpand = { showSortMenu = !showSortMenu },
                    onDismiss = { showSortMenu = false },
                    hazeState = null
                )

                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = Dimens.minTouchTarget)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Switch,
                            onClick = onToggleOfflineOnly
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.library_offline_only),
                        style = TextStyle(
                            fontFamily = AppFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 12.5.sp,
                            color = if (isOfflineOnly) LibraryColors.TextWhite else EuthopiarColors.TextWhite54
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(Dimens.spacing4))
                    LibraryGlassToggle(
                        checked = isOfflineOnly,
                        onCheckedChange = { onToggleOfflineOnly() }
                    )
                }
            }
        }

        // 2. First level: media kind (Filmes | Séries), always fully visible side by side.
        item(
            key = "saved_media_kind_row",
            span = { GridItemSpan(maxLineSpan) }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SavedMediaKind.entries.forEach { kind ->
                    SavedFilterChip(
                        label = stringResource(kind.labelRes),
                        count = savedCounts.kindCount(kind),
                        isSelected = savedMediaKind == kind,
                        emphasis = ChipEmphasis.Primary,
                        onClick = { onSelectMediaKind(kind) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3. Second level: watched state inside the selected kind.
        item(
            key = "saved_filter_row",
            span = { GridItemSpan(maxLineSpan) }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val availableFilters = if (savedMediaKind == SavedMediaKind.SERIES) SavedFilter.entries else SavedFilter.entries.filter { it != SavedFilter.DROPPED }
                availableFilters.forEach { filter ->
                    SavedFilterChip(
                        label = stringResource(filter.labelRes),
                        count = savedCounts.filterCount(savedMediaKind, filter),
                        isSelected = savedFilter == filter,
                        emphasis = ChipEmphasis.Secondary,
                        onClick = { onSelectSavedFilter(filter) }
                    )
                }
            }
        }

        // 2. Loading skeleton vs Offline-only, filter-specific, and default empty states
        if (!isDataLoaded) {
            items(
                count = gridColumns * 2,
                key = { idx -> "saved_skeleton_$idx" }
            ) {
                SavedPosterSkeletonItem()
            }
        } else if (isOfflineOnly && displayedItems.isEmpty()) {
            item(
                key = "empty_offline_state",
                span = { GridItemSpan(maxLineSpan) }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = Dimens.spacing48, horizontal = Dimens.spacing24),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    LibraryGlassIconTile(
                        icon = Icons.Outlined.Download,
                        contentDescription = null,
                        size = Dimens.spacing48,
                        radius = 16.dp,
                        iconSize = Dimens.iconL,
                        hazeState = hazeState
                    )

                    Spacer(modifier = Modifier.height(Dimens.spacing16))

                    Text(
                        text = stringResource(R.string.library_empty_offline_title),
                        style = LibraryTypography.title15,
                        color = LibraryColors.TextWhite,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing8))
                    Text(
                        text = stringResource(R.string.library_empty_offline_subtitle),
                        style = LibraryTypography.metadata11,
                        color = EuthopiarColors.TextWhite54,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else if (!isOfflineOnly && displayedItems.isEmpty()) {
            item(
                key = "empty_saved_state",
                span = { GridItemSpan(maxLineSpan) }
            ) {
                // An empty kind is a different message than an empty bucket inside a kind: the
                // first means "nothing saved here yet", the second only means "this filter is empty".
                val isKindEmpty = savedCounts.kindCount(savedMediaKind) == 0
                val (emptyTitle, emptySubtitle) = when {
                    isKindEmpty -> stringResource(R.string.library_empty_saved_title) to
                        stringResource(R.string.library_empty_saved_subtitle)
                    savedFilter == SavedFilter.WATCHING -> stringResource(R.string.library_empty_watching_title) to
                        stringResource(R.string.library_empty_watching_subtitle)
                    savedFilter == SavedFilter.WATCHED -> stringResource(R.string.library_empty_completed_title) to
                        stringResource(R.string.library_empty_completed_subtitle)
                    savedFilter == SavedFilter.WATCHLIST -> stringResource(R.string.library_empty_watchlist_title) to
                        stringResource(R.string.library_empty_watchlist_subtitle)
                    savedFilter == SavedFilter.DROPPED -> "Nenhuma série abandonada" to
                        "Séries que você decidir abandonar aparecerão aqui."
                    else -> stringResource(R.string.library_empty_favorites_title) to
                        stringResource(R.string.library_empty_favorites_subtitle)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = Dimens.spacing48, horizontal = Dimens.spacing24),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    LibraryGlassIconTile(
                        icon = LucideIcons.Bookmark,
                        contentDescription = null,
                        size = Dimens.spacing48,
                        radius = 16.dp,
                        iconSize = Dimens.iconL,
                        hazeState = hazeState
                    )

                    Spacer(modifier = Modifier.height(Dimens.spacing16))

                    Text(
                        text = emptyTitle,
                        style = LibraryTypography.title15,
                        color = LibraryColors.TextWhite,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing8))
                    Text(
                        text = emptySubtitle,
                        style = LibraryTypography.metadata11,
                        color = EuthopiarColors.TextWhite54,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = Dimens.spacing20)
                    )

                    // Discovery shortcut only when the selected kind has nothing saved at all;
                    // an empty bucket inside a populated kind just means "pick another filter".
                    if (onExploreClick != null && isKindEmpty) {
                        Spacer(modifier = Modifier.height(Dimens.spacing20))
                        LibraryGlassPill(
                            text = stringResource(R.string.library_explore_titles),
                            onClick = onExploreClick,
                            hazeState = hazeState
                        )
                    }
                }
            }
        }

        // 4. Poster Grid Items
        itemsIndexed(
            items = displayedItems,
            key = { _, item -> item.id }
        ) { index, item ->
            val matchingDownload = downloadsMap[item.mediaId] ?: downloadsMap[item.id]
            val visualState = removalStates[item.id] ?: ItemRemovalVisualState.Idle
            Box(
                modifier = Modifier.animateItem(
                    fadeInSpec = null,
                    fadeOutSpec = null,
                    placementSpec = if (reduceMotion) {
                        QuietRecedeMotionTokens.ReduceMotionPlacementSpec
                    } else {
                        QuietRecedeMotionTokens.GridPlacementSpring
                    }
                )
            ) {
                StaggeredPosterItem(
                    index = index,
                    item = item,
                    downloadItem = matchingDownload,
                    isSelectionMode = isSelectionMode,
                    isSelected = item.id in selectedIds,
                    visualState = visualState,
                    revealedKeys = revealedKeys,
                    onToggleSelect = { onToggleSelect(item.id) },
                    onStartSelect = { onStartSelect(item.id) },
                    onItemClick = { onItemClick(item) }
                )
            }
        }
    }
}

/**
 * Editorial poster item for the Saved Wall grid:
 * - 2:3 poster with 8dp radius and 0.5dp hairline border
 * - Offline badge at top-right (8dp inset)
 * - GPU-animated multi-select indicator at top-left
 * - Title 14sp Medium under poster
 * - Sub-line 11.5sp tabular muted white
 * - Thin 2dp GPU-scaled white progress bar
 */
@Composable
private fun StaggeredPosterItem(
    index: Int,
    item: LibraryItem,
    downloadItem: DownloadItem?,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    visualState: ItemRemovalVisualState = ItemRemovalVisualState.Idle,
    revealedKeys: MutableSet<Any>,
    onToggleSelect: () -> Unit,
    onStartSelect: () -> Unit,
    onItemClick: () -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    val uiBlurEnabled = LocalUiBlurEnabled.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val isLowEnd = remember(context) { context.isLowEndHardware() }
    val recedeFrame = rememberQuietRecedeFrame(visualState = visualState)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .gpuStaggeredEntrance(
                key = "saved_${item.id}",
                index = index,
                revealedKeys = revealedKeys
            )
            .pressable(
                enabled = visualState is ItemRemovalVisualState.Idle,
                scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                onClick = {
                    if (isSelectionMode) onToggleSelect() else onItemClick()
                },
                onLongClick = {
                    if (!isSelectionMode) onStartSelect() else onToggleSelect()
                }
            )
    ) {
        // 2:3 Poster Box with 0.5dp hairline border decoupled from optical artwork recede
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(Dimens.posterAspectRatio)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .quietRecedeArtworkEffect(
                        frame = recedeFrame,
                        blurEnabled = uiBlurEnabled,
                        isLowEnd = isLowEnd
                    )
                    .clip(ShapeS)
                    .background(LibraryColors.Surface)
            ) {
                val posterUrl = item.posterUrl ?: item.backdropUrl
                AppAsyncImage(
                    mediaId = item.mediaId,
                    model = posterUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    titleForFallback = sanitizeTitle(item.title),
                    isBackdrop = false,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Crisp 0.5dp hairline border releasing cleanly before artwork fades
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (recedeFrame.isActive) {
                            Modifier.graphicsLayer { alpha = recedeFrame.hairlineAlpha }
                        } else {
                            Modifier
                        }
                    )
                    .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, ShapeS)
            )

            // Top-right: Offline status badge (8dp inset)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(Dimens.spacing8)
                    .then(
                        if (recedeFrame.isActive) {
                            Modifier.graphicsLayer { alpha = recedeFrame.badgeAlpha }
                        } else {
                            Modifier
                        }
                    )
            ) {
                OfflinePosterBadge(downloadItem = downloadItem)
            }

            // Top-left: Selection circle (in select mode), sheds crisply in 0..85ms on removal
            androidx.compose.animation.AnimatedVisibility(
                visible = isSelectionMode,
                enter = if (reduceMotion) fadeIn(snap()) else (scaleIn(tween(160), initialScale = 0.85f) + fadeIn(tween(160))),
                exit = if (reduceMotion) fadeOut(snap()) else (scaleOut(tween(85), targetScale = 0.85f) + fadeOut(tween(85))),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(Dimens.spacing8)
            ) {
                SelectionIndicator(isSelected = isSelected)
            }
        }

        Column(
            modifier = if (recedeFrame.isActive) {
                val driftPx = with(density) { recedeFrame.metadataOffsetYDpx.dp.toPx() }
                Modifier.graphicsLayer {
                    alpha = recedeFrame.metadataAlpha
                    translationY = driftPx
                }
            } else {
                Modifier
            }
        ) {
            Spacer(modifier = Modifier.height(Dimens.spacing8))

            Text(
                text = sanitizeTitle(item.title),
                style = LibraryTypography.title14,
                color = LibraryColors.TextWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(Dimens.spacing2))

            val movieTypeLabel = stringResource(R.string.library_type_movie)
            val subline = buildString {
                if (item.mediaType == MediaType.TV_SERIES) {
                    val s = item.seasonNumber ?: 1
                    val e = item.episodeNumber ?: 1
                    append("S$s:E$e")
                    if (item.progress > 0f) {
                        val pct = (item.progress * 100).toInt()
                        append(" · $pct%")
                    }
                } else {
                    append(movieTypeLabel)
                    if (item.year != null) {
                        append(" · ${item.year}")
                    }
                }
                if (downloadItem != null && downloadItem.state == DownloadState.COMPLETED) {
                    val gb = downloadItem.bytesDownloaded / (1024.0 * 1024.0 * 1024.0)
                    if (gb >= 1.0) {
                        append(" · ${String.format(Locale.US, "%.1f GB", gb)}")
                    } else if (downloadItem.bytesDownloaded > 0) {
                        append(" · ${downloadItem.bytesDownloaded / (1024 * 1024)} MB")
                    }
                }
            }

            Text(
                text = subline,
                style = LibraryTypography.metadata11.tabularNumbers(),
                color = EuthopiarColors.TextWhite54,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(Dimens.spacing4))
            LibraryProgressBar(
                progress = item.progress.coerceIn(0f, 1f),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Visual weight of a Saved filter chip: level 1 is the primary choice, level 2 the refinement. */
private enum class ChipEmphasis {
    Primary,
    Secondary
}

/**
 * Pill chip used by both Saved filter levels.
 *
 * The count is rendered inline in a lighter weight so the label stays the dominant element, and
 * the number is hidden at zero to avoid noisy "0" badges on every empty bucket.
 */
@Composable
private fun SavedFilterChip(
    label: String,
    count: Int,
    isSelected: Boolean,
    emphasis: ChipEmphasis,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val horizontalPadding = if (emphasis == ChipEmphasis.Primary) Dimens.spacing16 else Dimens.spacing12
    val fontSize = if (emphasis == ChipEmphasis.Primary) 13.sp else 12.5.sp
    val contentColor = if (isSelected) EuthopiarColors.TextDark else EuthopiarColors.TextWhite72
    val countColor = if (isSelected) EuthopiarColors.TextDark.copy(alpha = 0.64f) else EuthopiarColors.TextWhite54

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = Dimens.minTouchTarget)
            .pressable(
                scaleDown = EuthopiarMotionTokens.PressScaleCompact,
                role = Role.Tab,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CircleShape)
                .then(
                    if (isSelected) {
                        Modifier.background(Color.White)
                    } else {
                        Modifier
                            .background(EuthopiarColors.SurfaceSubtle)
                            .border(
                                EuthopiarGlassTokens.HairlineWidth,
                                EuthopiarGlassTokens.HairlineBorder,
                                CircleShape
                            )
                    }
                )
                .padding(horizontal = horizontalPadding, vertical = Dimens.spacing8),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = TextStyle(
                    fontFamily = AppFontFamily,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = fontSize,
                    color = contentColor
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (count > 0) {
                Spacer(modifier = Modifier.width(Dimens.spacing4))
                Text(
                    text = count.toString(),
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 11.5.sp,
                        color = countColor
                    ).tabularNumbers(),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SavedPosterSkeletonItem() {
    val scaleMode = com.catflix.ui.components.LocalCardScaleMode.current
    val cardShape = RoundedCornerShape(com.catflix.ui.components.CardDimensions.posterCornerRadius(scaleMode))
    val reduceMotion = LocalReduceMotion.current
    val alpha = if (reduceMotion) {
        0.08f
    } else {
        val infiniteTransition = androidx.compose.animation.core.rememberInfiniteTransition(label = "savedSkeleton")
        val anim by infiniteTransition.animateFloat(
            initialValue = 0.04f,
            targetValue = 0.12f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = tween(1000, easing = androidx.compose.animation.core.LinearEasing),
                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
            ),
            label = "skeletonAlpha"
        )
        anim
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(Dimens.posterAspectRatio)
                .clip(cardShape)
                .background(Color.White.copy(alpha = alpha))
                .border(Dimens.HairlineWidth, EuthopiarColors.HairlineDividerSubtle, cardShape)
        )
        Spacer(modifier = Modifier.height(com.catflix.ui.components.CardDimensions.titleTopSpacing(scaleMode)))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .height(13.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.White.copy(alpha = alpha * 0.85f))
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth(0.45f)
                .height(11.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.White.copy(alpha = alpha * 0.55f))
        )
    }
}
