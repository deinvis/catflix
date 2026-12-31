package com.catflix.ui.library.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.catflix.R
import com.catflix.data.repository.Playlist
import com.catflix.ui.components.AnchoredInWindowGlassPopup
import com.catflix.ui.components.EuthopiarGlassDialog
import com.catflix.ui.library.LibraryColors
import com.catflix.ui.library.LibraryTypography
import com.catflix.ui.library.components.LibraryGlassIconTile
import com.catflix.ui.library.components.LibraryGlassPill
import com.catflix.ui.library.components.PlaylistMosaic
import com.catflix.ui.library.sanitizeTitle
import com.catflix.ui.theme.Dimens
import com.catflix.ui.theme.EuthopiarColors
import com.catflix.ui.theme.EuthopiarGlassTokens
import com.catflix.ui.theme.EuthopiarMotionTokens
import com.catflix.ui.theme.LocalAmoledMode
import com.catflix.ui.theme.LocalNavigationLayout
import com.catflix.ui.theme.LocalWindowDimensions
import com.catflix.ui.theme.ShapeCard
import com.catflix.ui.theme.ShapeM
import com.catflix.ui.theme.euthopiarGlassCard
import com.catflix.ui.theme.gpuStaggeredEntrance
import com.catflix.ui.theme.pressable
import com.catflix.ui.theme.rememberAdaptiveHorizontalPadding
import com.catflix.ui.theme.tabularNumbers
import dev.chrisbanes.haze.HazeState

@Composable
fun PlaylistsTab(
    playlists: List<Playlist>,
    onSelectPlaylist: (Playlist) -> Unit,
    onCreatePlaylistClick: () -> Unit,
    gridState: LazyGridState,
    onDeletePlaylist: ((String) -> Unit)? = null,
    onEditPlaylist: ((Playlist) -> Unit)? = null,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null
) {
    var playlistToDelete by remember { mutableStateOf<Playlist?>(null) }
    var menuPlaylist by remember { mutableStateOf<Playlist?>(null) }
    val tileBounds = remember { mutableStateMapOf<String, Rect>() }
    val revealedKeys = remember { mutableSetOf<Any>() }
    val isAmoled = LocalAmoledMode.current
    val density = LocalDensity.current

    if (menuPlaylist != null) {
        val target = menuPlaylist!!
        AnchoredInWindowGlassPopup(
            overlayKey = "playlists_tile_menu",
            visible = true,
            triggerBoundsInRoot = tileBounds[target.id],
            alignment = Alignment.TopEnd,
            verticalOffsetPx = with(density) { Dimens.minTouchTarget.roundToPx() },
            onDismissRequest = { menuPlaylist = null }
        ) { inWindowHaze ->
            Column(
                modifier = Modifier
                    .widthIn(min = 196.dp)
                    .euthopiarGlassCard(
                        shape = ShapeM,
                        hazeState = inWindowHaze ?: hazeState,
                        isAmoled = isAmoled,
                        useSpecularBrush = true
                    )
                    .padding(vertical = Dimens.spacing4)
            ) {
                if (onEditPlaylist != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressable(
                                scaleDown = 0.98f,
                                role = Role.Button,
                                onClickLabel = stringResource(R.string.library_edit_playlist),
                                onClick = {
                                    menuPlaylist = null
                                    onEditPlaylist(target)
                                }
                            )
                            .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing12),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(Dimens.iconM)
                        )
                        Text(
                            text = stringResource(R.string.library_edit_playlist),
                            style = LibraryTypography.metadata11.copy(fontSize = 13.sp, color = Color.White)
                        )
                    }
                }

                if (onDeletePlaylist != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressable(
                                scaleDown = 0.98f,
                                role = Role.Button,
                                onClickLabel = stringResource(R.string.ui_delete_playlist),
                                onClick = {
                                    menuPlaylist = null
                                    playlistToDelete = target
                                }
                            )
                            .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing12),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = EuthopiarColors.DestructiveText,
                            modifier = Modifier.size(Dimens.iconM)
                        )
                        Text(
                            text = stringResource(R.string.ui_delete_playlist),
                            style = LibraryTypography.metadata11.copy(
                                fontSize = 13.sp,
                                color = EuthopiarColors.DestructiveText
                            )
                        )
                    }
                }
            }
        }
    }

    if (playlistToDelete != null) {
        val target = playlistToDelete!!
        EuthopiarGlassDialog(
            onDismissRequest = { playlistToDelete = null },
            title = stringResource(R.string.library_delete_playlist_title),
            message = stringResource(R.string.library_delete_playlist_message, sanitizeTitle(target.title)),
            confirmText = stringResource(R.string.library_action_delete),
            dismissText = stringResource(R.string.action_cancel),
            icon = Icons.Outlined.DeleteOutline,
            isDestructive = true,
            hazeState = hazeState,
            onConfirm = {
                val id = target.id
                playlistToDelete = null
                onDeletePlaylist?.invoke(id)
            },
            onDismiss = { playlistToDelete = null }
        )
    }

    val windowDimensions = LocalWindowDimensions.current
    val navLayout = LocalNavigationLayout.current
    val gridColumns = windowDimensions.posterGridColumns(
        minItemWidth = 165.dp,
        gap = Dimens.spacing16,
        minCols = 2,
        maxCols = 5,
        reservedStartDp = navLayout.sideRailStartClearance
    )

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(gridColumns),
        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing16),
        verticalArrangement = Arrangement.spacedBy(Dimens.spacing16),
        contentPadding = rememberAdaptiveHorizontalPadding(
            baseStart = windowDimensions.horizontalMargin,
            baseEnd = windowDimensions.horizontalMargin,
            top = Dimens.spacing12,
            bottom = navLayout.recommendedBottomContentPadding
        ),
        modifier = modifier.fillMaxSize()
    ) {
        if (playlists.isEmpty()) {
            item(
                key = "empty_playlists_state",
                span = { GridItemSpan(maxLineSpan) }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = Dimens.spacing48, horizontal = Dimens.spacing24),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    LibraryGlassIconTile(
                        icon = Icons.Outlined.VideoLibrary,
                        contentDescription = null,
                        size = Dimens.spacing48,
                        radius = 16.dp,
                        iconSize = Dimens.iconL,
                        hazeState = hazeState
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing16))
                    Text(
                        text = stringResource(R.string.library_playlists_empty_title),
                        style = LibraryTypography.title15,
                        color = LibraryColors.TextWhite
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing8))
                    Text(
                        text = stringResource(R.string.library_playlists_empty_subtitle),
                        style = LibraryTypography.metadata11,
                        color = EuthopiarColors.TextWhite54,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = Dimens.spacing24)
                    )
                    Spacer(modifier = Modifier.height(Dimens.spacing20))
                    LibraryGlassPill(
                        text = stringResource(R.string.library_create_playlist),
                        icon = Icons.Outlined.Add,
                        isPrimary = true,
                        onClick = onCreatePlaylistClick,
                        hazeState = hazeState
                    )
                }
            }
        }

        itemsIndexed(
            items = playlists,
            key = { _, pl -> "playlist_${pl.id}" }
        ) { index, playlist ->
            StaggeredPlaylistTile(
                index = index,
                playlist = playlist,
                revealedKeys = revealedKeys,
                onClick = { onSelectPlaylist(playlist) },
                onLongClick = if (!playlist.isSystem && (onDeletePlaylist != null || onEditPlaylist != null)) {
                    { menuPlaylist = playlist }
                } else null,
                onBoundsChanged = { rect -> tileBounds[playlist.id] = rect }
            )
        }

        if (playlists.isNotEmpty()) {
            item(key = "new_playlist_tile") {
                NewPlaylistTile(
                    onClick = onCreatePlaylistClick,
                    hazeState = null
                )
            }
        }
    }
}

/**
 * Uniform Square Playlist tile:
 * - Square cover with 16dp radius and 0.5dp hairline border (clean artwork, no redundant badge duplicate)
 * - 2x2 collage of first 4 posters
 * - Title 15sp Medium white
 * - Subline 12sp tabular muted white
 */
@Composable
private fun StaggeredPlaylistTile(
    index: Int,
    playlist: Playlist,
    revealedKeys: MutableSet<Any>,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onBoundsChanged: ((Rect) -> Unit)? = null
) {
    val posterTiles = remember(playlist.items) {
        playlist.items.mapNotNull { item ->
            val url = item.posterUrl ?: item.backdropUrl
            if (url.isNullOrBlank()) null else url to item.mediaId
        }.take(4)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coordinates ->
                if (onLongClick != null) onBoundsChanged?.invoke(coordinates.boundsInRoot())
            }
            .gpuStaggeredEntrance(
                key = "pl_${playlist.id}",
                index = index,
                revealedKeys = revealedKeys
            )
            .pressable(
                scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(ShapeCard)
                .border(EuthopiarGlassTokens.HairlineWidth, EuthopiarGlassTokens.HairlineBorder, ShapeCard)
                .background(LibraryColors.Surface)
        ) {
            PlaylistMosaic(
                posters = posterTiles.map { it.first },
                mediaIds = posterTiles.map { it.second },
                cornerRadius = 0.dp,
                overlayAlpha = 0.28f,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(modifier = Modifier.height(Dimens.spacing8))

        Text(
            text = sanitizeTitle(playlist.title),
            style = LibraryTypography.title15,
            color = LibraryColors.TextWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(Dimens.spacing2))

        val countLabel = if (playlist.items.size == 1) {
            stringResource(R.string.library_titles_one)
        } else {
            stringResource(R.string.library_titles_many, playlist.items.size)
        }
        Text(
            text = countLabel,
            style = LibraryTypography.rowSubline.copy(color = EuthopiarColors.TextWhite54).tabularNumbers(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Trailing "New playlist" tile with dashed 0.5dp hairline border.
 */
@Composable
private fun NewPlaylistTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null
) {
    val createPlaylistLabel = stringResource(R.string.library_new_playlist_desc)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .pressable(
                scaleDown = EuthopiarMotionTokens.PressScaleLarge,
                role = Role.Button,
                onClickLabel = createPlaylistLabel,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(ShapeCard)
                .background(Color.White.copy(alpha = 0.05f))
                .drawBehind {
                    val strokeWidth = EuthopiarGlassTokens.HairlineWidth.toPx()
                    val cornerRadiusPx = 16.dp.toPx()
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.25f),
                        style = Stroke(
                            width = strokeWidth,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                        ),
                        cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx)
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            LibraryGlassIconTile(
                icon = Icons.Outlined.Add,
                contentDescription = null,
                size = Dimens.spacing40,
                radius = 12.dp,
                iconSize = Dimens.iconM,
                hazeState = hazeState
            )
        }

        Spacer(modifier = Modifier.height(Dimens.spacing8))

        Text(
            text = stringResource(R.string.library_new_playlist),
            style = LibraryTypography.title15,
            color = LibraryColors.TextWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(Dimens.spacing2))

        Text(
            text = stringResource(R.string.library_create_collection),
            style = LibraryTypography.rowSubline.copy(color = EuthopiarColors.TextWhite54),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
