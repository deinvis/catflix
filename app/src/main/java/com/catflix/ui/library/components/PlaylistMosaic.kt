package com.catflix.ui.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.catflix.ui.components.rememberMediaArtUrl
import com.catflix.ui.library.LibraryColors
import com.catflix.ui.theme.EuthopiarColors

/**
 * Editorial mosaic for playlist covers:
 * - 0 posters: calm muted video library glyph
 * - 1 poster: full cover
 * - 2 posters: 2 horizontal landscape bands (top/bottom) preserving faces & subjects
 * - 3 posters: 1 dominant left column + 2 stacked right columns (no duplicate 4th card)
 * - 4+ posters: balanced 2x2 mosaic
 *
 * [mediaIds] must be aligned with [posters] so user-selected custom artwork is reflected here too.
 */
@Composable
fun PlaylistMosaic(
    posters: List<String?>,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 0.dp,
    overlayAlpha: Float = 0.35f,
    mediaIds: List<String?> = emptyList(),
    isBackdrop: Boolean = false
) {
    val shape: Shape = if (cornerRadius > 0.dp) RoundedCornerShape(cornerRadius) else RectangleShape
    val tiles = posters.mapIndexedNotNull { index, url ->
        if (url.isNullOrBlank()) null else PosterTile(url, mediaIds.getOrNull(index))
    }

    Box(
        modifier = modifier
            .then(if (cornerRadius > 0.dp) Modifier.clip(shape) else Modifier)
            .background(LibraryColors.Surface)
    ) {
        if (tiles.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LibraryColors.Surface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.VideoLibrary,
                    contentDescription = null,
                    tint = LibraryColors.TextMutedDecorative,
                    modifier = Modifier.fillMaxSize(0.35f)
                )
            }
        } else if (tiles.size == 1) {
            MosaicImage(
                tile = tiles[0],
                isBackdrop = isBackdrop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (tiles.size == 2) {
            Column(modifier = Modifier.fillMaxSize()) {
                MosaicImage(
                    tile = tiles[0],
                    isBackdrop = isBackdrop,
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
                MosaicImage(
                    tile = tiles[1],
                    isBackdrop = isBackdrop,
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            }
        } else if (tiles.size == 3) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxHeight()
                ) {
                    MosaicImage(
                        tile = tiles[0],
                        isBackdrop = isBackdrop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                ) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        MosaicImage(
                            tile = tiles[1],
                            isBackdrop = isBackdrop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        MosaicImage(
                            tile = tiles[2],
                            isBackdrop = isBackdrop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        } else {
            // 4+ posters -> 2x2 mosaic
            val p0 = tiles.getOrNull(0)
            val p1 = tiles.getOrNull(1)
            val p2 = tiles.getOrNull(2)
            val p3 = tiles.getOrNull(3)

            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (p0 != null) {
                            MosaicImage(
                                tile = p0,
                                isBackdrop = isBackdrop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (p1 != null) {
                            MosaicImage(
                                tile = p1,
                                isBackdrop = isBackdrop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (p2 != null) {
                            MosaicImage(
                                tile = p2,
                                isBackdrop = isBackdrop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (p3 != null) {
                            MosaicImage(
                                tile = p3,
                                isBackdrop = isBackdrop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }

        // Soft translucent overlay across the image
        if (overlayAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(EuthopiarColors.Background.copy(alpha = overlayAlpha))
            )
        }
    }
}

private data class PosterTile(val url: String, val mediaId: String?)

@Composable
private fun MosaicImage(
    tile: PosterTile,
    isBackdrop: Boolean,
    modifier: Modifier = Modifier
) {
    val resolved = rememberMediaArtUrl(
        mediaId = tile.mediaId,
        isBackdrop = isBackdrop,
        model = tile.url
    )
    AsyncImage(
        model = resolved,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
    )
}
