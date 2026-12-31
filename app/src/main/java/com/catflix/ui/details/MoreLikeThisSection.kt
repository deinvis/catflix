package com.catflix.ui.details

import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.catflix.R
import com.catflix.core.addons.CatalogMetadataMediator
import com.catflix.core.model.MediaDetail
import com.catflix.core.model.MediaItem
import com.catflix.core.model.MediaType
import com.catflix.core.repository.ProviderRepository
import com.catflix.core.util.TmdbBridge
import com.catflix.ui.components.AppAsyncImage
import com.catflix.ui.components.ReleaseStatusBadge
import com.catflix.ui.components.formatImdbScoreValue
import com.catflix.ui.components.tvFocusable
import com.catflix.ui.library.sanitizeTitle
import com.catflix.ui.theme.AppSmallFontFamily
import com.catflix.ui.theme.AppTypography
import com.catflix.ui.theme.Dimens
import com.catflix.ui.theme.EuthopiarMotionTokens
import com.catflix.ui.theme.LocalReduceMotion
import com.catflix.ui.theme.Motion
import com.catflix.ui.theme.SurfaceLow
import com.catflix.ui.theme.TextPrimary
import com.catflix.ui.theme.TextTertiary
import com.catflix.ui.theme.TextWhite72
import com.catflix.ui.theme.tabularNumbers
import kotlinx.coroutines.delay

private val SceneCardWidth = 212.dp
private val SceneCardCorner = 12.dp
private val SceneFooterHeight = 42.dp

internal enum class SceneBackdropMode {
    LANDSCAPE,
    PORTRAIT_FALLBACK,
    EMPTY
}

internal fun resolveSceneBackdropMode(
    backdropUrl: String?,
    posterUrl: String?
): SceneBackdropMode {
    val cleanBackdrop = backdropUrl?.takeIf { it.isNotBlank() }
    val cleanPoster = posterUrl?.takeIf { it.isNotBlank() }
    return when {
        cleanBackdrop != null && cleanBackdrop != cleanPoster -> SceneBackdropMode.LANDSCAPE
        cleanPoster != null -> SceneBackdropMode.PORTRAIT_FALLBACK
        cleanBackdrop != null -> SceneBackdropMode.LANDSCAPE
        else -> SceneBackdropMode.EMPTY
    }
}

internal fun formatRelatedSubMeta(year: Int?, typeLabel: String): String =
    buildList {
        year?.takeIf { it > 0 }?.let { add(it.toString()) }
        if (typeLabel.isNotBlank()) add(typeLabel)
    }.joinToString(" · ")

internal fun shouldShowSceneCardLogo(
    backdropMode: SceneBackdropMode,
    logoUrl: String?,
    logoFailed: Boolean
): Boolean = backdropMode == SceneBackdropMode.LANDSCAPE && !logoUrl.isNullOrBlank() && !logoFailed

@Composable
internal fun MoreLikeThisSection(
    detail: MediaDetail,
    recommendations: List<MediaItem>,
    onNavigateToMedia: ((MediaItem) -> Unit)?,
    onAddToPlaylistMedia: ((MediaItem) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (recommendations.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.spacing16)
                .padding(top = Dimens.spacing20, bottom = Dimens.spacing8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.details_tab_more_like_this),
                style = AppTypography.titleMedium,
                color = TextPrimary,
                modifier = Modifier.semantics { heading() }
            )
            if (recommendations.size > 1) {
                Text(
                    text = recommendations.size.toString(),
                    style = AppTypography.labelSmall.copy(fontSize = 11.5.sp).tabularNumbers(),
                    color = TextTertiary
                )
            }
        }

        if (recommendations.isEmpty()) {
            Text(
                text = stringResource(R.string.details_no_related),
                style = AppTypography.bodySmall,
                color = TextTertiary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.spacing16, vertical = Dimens.spacing8)
            )
            return
        }

        // Play the subtle arrival stagger only once per title so scrolling never replays items
        var hasRailEntered by rememberSaveable(detail.id) { mutableStateOf(false) }
        LaunchedEffect(detail.id) {
            if (!hasRailEntered) {
                withFrameNanos { }
                hasRailEntered = true
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = Dimens.spacing16),
            horizontalArrangement = Arrangement.spacedBy(Dimens.spacing12),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(
                items = recommendations,
                key = { index, item -> "${item.id}_$index" }
            ) { index, item ->
                val itemStaggerIndex = remember(detail.id, item.id, index) {
                    if (!hasRailEntered && index < 5) index else null
                }
                RelatedSceneCard(
                    item = item,
                    staggerIndex = itemStaggerIndex,
                    onClick = { onNavigateToMedia?.invoke(item) },
                    onLongClick = onAddToPlaylistMedia?.let { cb -> { cb(item) } }
                )
            }
        }
    }
}

/**
 * Wide 16:9 scene card matching TrailersRail width (212dp) for consistent horizontal rhythm.
 * Falls back cleanly to a blurred-backdrop + centered 2:3 poster frame when `backdropUrl` is absent.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RelatedSceneCard(
    item: MediaItem,
    staggerIndex: Int?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?
) {
    val reduceMotion = LocalReduceMotion.current
    val haptic = LocalHapticFeedback.current
    val cardShape = RoundedCornerShape(SceneCardCorner)
    val cleanTitle = remember(item.title) { sanitizeTitle(item.title) }
    val imdbScore = remember(item.rating) { formatImdbScoreValue(item.rating) }
    val typeLabel = when (item.type) {
        MediaType.TV_SERIES -> stringResource(R.string.details_info_type_series)
        MediaType.ANIME -> stringResource(R.string.search_type_anime)
        MediaType.LIVE_TV -> stringResource(R.string.search_type_live_tv)
        MediaType.MOVIE -> stringResource(R.string.details_info_type_film)
    }
    val subMeta = remember(item.year, typeLabel) {
        formatRelatedSubMeta(item.year, typeLabel)
    }
    val a11yDescription = remember(cleanTitle, imdbScore, item.year, typeLabel) {
        buildString {
            append(cleanTitle)
            if (imdbScore != null) append(", IMDb $imdbScore out of 10")
            item.year?.takeIf { it > 0 }?.let { append(", $it") }
            if (typeLabel.isNotBlank()) append(", $typeLabel")
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressProgress by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else EuthopiarMotionTokens.SpringPress,
        label = "relatedScenePress"
    )

    val revealProgress = remember(item.id, staggerIndex) {
        Animatable(if (reduceMotion || staggerIndex == null) 1f else 0f)
    }
    LaunchedEffect(item.id, staggerIndex, reduceMotion) {
        if (reduceMotion || staggerIndex == null || revealProgress.value >= 1f) {
            revealProgress.snapTo(1f)
            return@LaunchedEffect
        }
        delay(staggerIndex * Motion.DurationStaggerStep.toLong())
        revealProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = Motion.DurationEnter, easing = Motion.EaseOutQuint)
        )
    }

    val lastClickMs = remember { longArrayOf(-100_000L) }
    val debouncedClick: () -> Unit = {
        val now = SystemClock.elapsedRealtime()
        if (now - lastClickMs[0] >= 300L) {
            lastClickMs[0] = now
            try {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            } catch (_: Throwable) {}
            onClick()
        }
    }
    val longClickHandler: (() -> Unit)? = onLongClick?.let { handler ->
        {
            try {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            } catch (_: Throwable) {}
            handler()
        }
    }

    val backdropMode = remember(item.backdropUrl, item.posterUrl) {
        resolveSceneBackdropMode(item.backdropUrl, item.posterUrl)
    }
    val posterFallbackUrl = item.posterUrl?.takeIf { it.isNotBlank() }
    val isTv = item.type == MediaType.TV_SERIES || item.type == MediaType.ANIME
    val initialLogoUrl = remember(item.id, item.logoUrl, isTv) {
        item.logoUrl?.takeIf { it.isNotBlank() }
            ?: TmdbBridge.getCachedLogo(item.id, isTv)
            ?: CatalogMetadataMediator.getCachedLogoUrl(item.id)
    }
    var resolvedLogoUrl by remember(item.id, initialLogoUrl) { mutableStateOf(initialLogoUrl) }
    var isLogoLoaded by remember(resolvedLogoUrl) { mutableStateOf(false) }
    var logoLoadFailed by remember(resolvedLogoUrl) { mutableStateOf(false) }
    LaunchedEffect(item.id, isTv, backdropMode) {
        if (backdropMode == SceneBackdropMode.LANDSCAPE && resolvedLogoUrl.isNullOrBlank()) {
            resolvedLogoUrl = ProviderRepository.Default.resolveLogoUrlZeroCloudflare(item.id, isTv)
        }
    }
    val showLogoOverlay = shouldShowSceneCardLogo(backdropMode, resolvedLogoUrl, logoLoadFailed)
    val logoRequest = rememberSharedClearLogoRequest(
        logoUrl = if (showLogoOverlay) resolvedLogoUrl else null,
        crossfadeMs = 200
    )
    val logoScrimAlpha by animateFloatAsState(
        targetValue = if (logoRequest != null && isLogoLoaded && !logoLoadFailed) 1f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = Motion.DurationEnter, easing = Motion.EaseOutQuint),
        label = "relatedSceneLogoScrim"
    )

    Column(
        modifier = Modifier
            .width(SceneCardWidth)
            .semantics(mergeDescendants = true) {
                contentDescription = a11yDescription
            }
            .graphicsLayer {
                val r = revealProgress.value
                val p = pressProgress
                val sc = if (reduceMotion) 1f else 1f - 0.032f * p
                scaleX = sc
                scaleY = sc
                translationY = if (reduceMotion) 0f else (1f - r) * 8.dp.toPx()
                alpha = (0.85f + 0.15f * r) * (if (reduceMotion && isPressed) 0.88f else 1f)
            }
            .tvFocusable(shape = cardShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = debouncedClick,
                onLongClick = longClickHandler
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(cardShape)
                .background(SurfaceLow)
                .drawWithCache {
                    val outline = cardShape.createOutline(size, layoutDirection, this)
                    val path = Path().apply { addOutline(outline) }
                    val strokePx = 0.85.dp.toPx()
                    val topCatchlight = Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = 0.15f),
                        0.28f to Color.White.copy(alpha = 0.03f),
                        1.0f to Color.Transparent
                    )
                    onDrawWithContent {
                        drawContent()
                        clipPath(path) {
                            drawPath(
                                path = path,
                                brush = topCatchlight,
                                style = Stroke(width = strokePx * 2f)
                            )
                        }
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val zoom = if (reduceMotion) 1f else 1f + 0.038f * pressProgress
                        scaleX = zoom
                        scaleY = zoom
                    }
            ) {
                when (backdropMode) {
                    SceneBackdropMode.LANDSCAPE -> {
                        AppAsyncImage(
                            mediaId = item.id,
                            model = item.backdropUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            titleForFallback = cleanTitle,
                            isBackdrop = true,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    SceneBackdropMode.PORTRAIT_FALLBACK -> {
                        // Ambient dimmed backdrop + uncropped centered 2:3 poster avoids chopping heads when landscape art is missing
                        AppAsyncImage(
                            mediaId = item.id,
                            model = posterFallbackUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            isBackdrop = true,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        Modifier.blur(20.dp)
                                    } else Modifier
                                )
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.54f))
                        )
                        val innerPosterShape = RoundedCornerShape(6.dp)
                        AppAsyncImage(
                            mediaId = item.id,
                            model = posterFallbackUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            titleForFallback = cleanTitle,
                            isBackdrop = false,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .fillMaxHeight()
                                .padding(vertical = 8.dp)
                                .aspectRatio(2f / 3f)
                                .clip(innerPosterShape)
                                .border(0.5.dp, Color.White.copy(alpha = 0.22f), innerPosterShape)
                        )
                    }
                    SceneBackdropMode.EMPTY -> {
                        AppAsyncImage(
                            mediaId = item.id,
                            model = null,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            titleForFallback = cleanTitle,
                            isBackdrop = true,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Bottom legibility scrim fades in only when a landscape ClearLogo loads cleanly
            if (logoScrimAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = logoScrimAlpha }
                        .drawWithCache {
                            val scrim = Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.42f to Color.Transparent,
                                0.74f to Color.Black.copy(alpha = 0.42f),
                                1.0f to Color.Black.copy(alpha = 0.74f)
                            )
                            onDrawBehind { drawRect(scrim) }
                        }
                )
            }

            if (logoRequest != null) {
                AsyncImage(
                    model = logoRequest,
                    contentDescription = null,
                    onSuccess = { isLogoLoaded = true },
                    onError = { logoLoadFailed = true },
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.BottomStart,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 10.dp, bottom = 9.dp, end = 10.dp)
                        .heightIn(max = 28.dp)
                        .widthIn(max = 112.dp)
                )
            }

            // Quiet hairline border brightening subtly on press
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = 0.14f + 0.14f * pressProgress }
                    .border(0.6.dp, Color.White, cardShape)
            )

            ReleaseStatusBadge(
                status = item.releaseStatus,
                releaseDate = item.releaseDate,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(Dimens.spacing8)
            )
        }

        Spacer(modifier = Modifier.height(7.dp))

        // Fixed footer height locks the rail area across titles with/without IMDb scores or years
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(SceneFooterHeight),
            verticalArrangement = Arrangement.Top
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = cleanTitle,
                    style = AppTypography.bodyMedium.copy(
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (imdbScore != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_imdb_logo_badge),
                            contentDescription = "IMDb",
                            modifier = Modifier.height(10.dp),
                            contentScale = ContentScale.Fit
                        )
                        Text(
                            text = imdbScore,
                            style = TextStyle(
                                fontFamily = AppSmallFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.15.sp,
                                color = TextWhite72
                            ).tabularNumbers(),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = subMeta,
                style = TextStyle(
                    fontFamily = AppSmallFontFamily,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    letterSpacing = 0.15.sp,
                    color = TextTertiary
                ).tabularNumbers(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
