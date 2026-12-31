package com.catflix.ui.details

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.request.transformations
import coil3.size.Size
import com.catflix.R
import com.catflix.core.model.MediaDetail
import com.catflix.core.model.MediaType
import com.catflix.core.util.BrandBadgeItem
import com.catflix.core.util.MediaProviderBranding
import com.catflix.data.preferences.MediaDetailsLayoutStyle
import com.catflix.ui.components.AppAsyncImage
import com.catflix.ui.components.PrimaryButton
import com.catflix.ui.components.ProgressBarThin
import com.catflix.ui.components.formatImdbScoreValue
import com.catflix.ui.components.rememberPosterTint
import com.catflix.ui.icons.LucideIcons
import com.catflix.ui.theme.AppFontFamily
import com.catflix.ui.theme.AppSmallFontFamily
import com.catflix.ui.theme.AppTypography
import com.catflix.ui.theme.Dimens
import com.catflix.ui.theme.EuthopiarColors
import com.catflix.ui.theme.EuthopiarGlassTokens
import com.catflix.ui.theme.EuthopiarMotionTokens
import com.catflix.ui.theme.LocalAmoledMode
import com.catflix.ui.theme.LocalReduceMotion
import com.catflix.ui.theme.Motion
import com.catflix.ui.theme.ShapeS
import com.catflix.ui.components.tvFocusable
import com.catflix.ui.theme.LiquidGlassVariant
import com.catflix.ui.theme.glassElevationShadow
import com.catflix.ui.theme.TextPrimary
import com.catflix.ui.theme.TextTertiary
import com.catflix.ui.theme.TextWhite54
import com.catflix.ui.theme.TextWhite72
import com.catflix.ui.theme.adaptiveGlassPressable
import com.catflix.ui.theme.adaptiveGlassSurface
import com.catflix.ui.theme.animateLiquidPressProgress
import com.catflix.ui.theme.pressable
import com.catflix.ui.theme.rememberLiquidPressState
import com.catflix.ui.theme.tabularNumbers
import com.catflix.ui.util.TrimTransparentTransformation
import dev.chrisbanes.haze.HazeState

/**
 * Yellow IMDb mark paired with tabular score, used inside Classic chips and v7 layouts.
 */
@Composable
fun ImdbGlassBadgeChip(
    rawRating: String?,
    hazeState: HazeState? = null,
    modifier: Modifier = Modifier,
    pillShape: Boolean = false
) {
    val score = remember(rawRating) { formatImdbScoreValue(rawRating) } ?: return
    val shape = if (pillShape) CircleShape else ShapeS
    Row(
        modifier = modifier
            .height(if (pillShape) 26.dp else 24.dp)
            .mediaDetailsGlassSurface(
                shape = shape,
                hazeState = hazeState,
                alphaFill = if (pillShape) 0.10f else 0.07f
            )
            .padding(horizontal = if (pillShape) 10.dp else Dimens.spacing8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_imdb_logo_badge),
            contentDescription = "IMDb",
            modifier = Modifier.height(11.dp),
            contentScale = ContentScale.Fit
        )
        Text(
            text = score,
            style = TextStyle(
                fontFamily = AppSmallFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.2.sp,
                color = TextPrimary
            ).tabularNumbers(),
            maxLines = 1
        )
    }
}

@Composable
internal fun ImdbInlineScore(
    rawRating: String?,
    rtScore: String? = null,
    showOutOfTen: Boolean = false,
    modifier: Modifier = Modifier
) {
    val score = remember(rawRating) { formatImdbScoreValue(rawRating) }
    val formattedRt = rtScore?.takeIf { it.isNotBlank() }?.let { if (it.endsWith("%")) it else "$it%" }
    if (score == null && formattedRt == null) return

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (score != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_imdb_logo_badge),
                    contentDescription = "IMDb",
                    modifier = Modifier.height(11.dp),
                    contentScale = ContentScale.Fit
                )
                Text(
                    text = if (showOutOfTen) "$score/10" else score,
                    style = AppTypography.bodySmall.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = EuthopiarColors.TextWhite96
                    ).tabularNumbers(),
                    maxLines = 1
                )
            }
        }
        if (formattedRt != null) {
            Text(
                text = stringResource(R.string.details_rt_badge, formattedRt),
                style = AppTypography.bodySmall.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal,
                    color = TextWhite72
                ).tabularNumbers(),
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpacedMetaLine(
    items: List<String>,
    imdbRating: String? = null,
    rtScore: String? = null,
    centered: Boolean = false,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(
            12.dp,
            if (centered) Alignment.CenterHorizontally else Alignment.Start
        ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { token ->
            Text(
                text = token,
                style = AppTypography.labelMedium.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Normal,
                    color = TextWhite72
                ).tabularNumbers(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!imdbRating.isNullOrBlank() || !rtScore.isNullOrBlank()) {
            ImdbInlineScore(rawRating = imdbRating, rtScore = rtScore)
        }
    }
}

internal fun isLiveTvDetail(detail: MediaDetail): Boolean =
    detail.type == MediaType.LIVE_TV ||
        detail.url.contains("stremio_type:channel", ignoreCase = true) ||
        detail.url.contains("stremio_type:tv_channel", ignoreCase = true) ||
        detail.url.contains("stremio_type:live", ignoreCase = true)

internal fun resolveDisplaySeasonCount(detail: MediaDetail): Int {
    if (detail.episodes.isEmpty()) return 0
    val distinct = detail.episodes.map { it.seasonNumber }.distinct()
    val regular = distinct.filter { it > 0 }
    return if (regular.isNotEmpty()) regular.size else distinct.size
}

@Composable
private fun resolveMetaTokens(detail: MediaDetail): Triple<Boolean, String?, List<String>> {
    val isLiveTv = isLiveTvDetail(detail)
    val isTv = !isLiveTv && (detail.type == MediaType.TV_SERIES || detail.type == MediaType.ANIME)
    val totalSeasons = if (isTv) resolveDisplaySeasonCount(detail) else 0
    val seasonsLabel = when {
        totalSeasons > 1 -> stringResource(R.string.details_seasons_many, totalSeasons)
        totalSeasons == 1 -> stringResource(R.string.details_season_one)
        else -> null
    }
    val durationOrSeasons = if (isTv && detail.episodes.isNotEmpty()) seasonsLabel else detail.duration
    val qualityLabel = when {
        detail.episodes.any { it.title.contains("4K", ignoreCase = true) } || detail.title.contains("4K", ignoreCase = true) -> "4K"
        detail.episodes.any { it.title.contains("1080", ignoreCase = true) } || detail.title.contains("1080", ignoreCase = true) -> "1080p"
        !isLiveTv && (detail.episodes.isNotEmpty() || detail.type == MediaType.MOVIE) -> "HD"
        else -> null
    }
    val liveTvLabel = if (isLiveTv) stringResource(R.string.search_type_live_tv) else null
    val tokens = buildList {
        if (isLiveTv) {
            liveTvLabel?.let { add(it) }
        } else {
            detail.year?.takeIf { it > 0 }?.let { add(it.toString()) }
            durationOrSeasons?.takeIf { it.isNotBlank() }?.let { add(it) }
        }
        detail.contentRating?.takeIf { it.isNotBlank() }?.let { add(it) }
        qualityLabel?.let { add(it) }
    }
    return Triple(isTv, durationOrSeasons, tokens)
}

/**
 * Shares a single trimmed, decoded ClearLogo bitmap across Loading, Hero, Preset, Sticky Header,
 * and Trailer Header via one Coil memory-cache key, capped to avoid unbounded software copies.
 */
@Composable
internal fun rememberSharedClearLogoRequest(
    logoUrl: String?,
    crossfadeMs: Int = 220
): ImageRequest? {
    val context = LocalContext.current
    val cleanUrl = logoUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val sharedKey = "clear_logo::$cleanUrl"
    return remember(context, cleanUrl, crossfadeMs) {
        ImageRequest.Builder(context)
            .data(cleanUrl)
            .memoryCacheKey(sharedKey)
            .placeholderMemoryCacheKey(sharedKey)
            .diskCacheKey(cleanUrl)
            .size(720, 320)
            .allowHardware(false)
            .crossfade(crossfadeMs)
            .transformations(TrimTransparentTransformation())
            .build()
    }
}

@Composable
private fun PresetTitleTextOrLogo(
    title: String,
    logoUrl: String?,
    useSerif: Boolean,
    fontSizeSp: Float,
    maxLogoHeight: Dp,
    maxLogoWidth: Dp,
    alignment: Alignment,
    textAlign: TextAlign,
    alphaProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val isLongTitle = title.length > 26
    val resolvedSize = if (isLongTitle) (fontSizeSp * 0.78f).sp else fontSizeSp.sp
    val logoRequest = rememberSharedClearLogoRequest(logoUrl)
    var isLogoFailed by remember(logoUrl) { mutableStateOf(false) }
    Box(modifier = modifier.graphicsLayer { alpha = alphaProvider() }) {
        if (logoRequest != null && !isLogoFailed) {
            AsyncImage(
                model = logoRequest,
                contentDescription = title,
                onError = { isLogoFailed = true },
                modifier = Modifier
                    .heightIn(min = 34.dp, max = maxLogoHeight)
                    .widthIn(max = maxLogoWidth),
                contentScale = ContentScale.Fit,
                alignment = alignment
            )
        } else {
            Text(
                text = title,
                style = TextStyle(
                    fontFamily = if (useSerif) FontFamily.Serif else AppFontFamily,
                    fontSize = resolvedSize,
                    lineHeight = (resolvedSize.value * 1.06f).sp,
                    fontWeight = if (useSerif) FontWeight.Normal else FontWeight.SemiBold,
                    letterSpacing = if (useSerif) (-0.3).sp else (-0.5).sp,
                    color = TextPrimary
                ),
                textAlign = textAlign,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
        }
    }
}

/**
 * Builds the localized-title aliases shown in italics under the main title.
 *
 * The details screen shows the title the provider/localized metadata delivered, so the original
 * language title (e.g. French for "Three Colors: Blue") and the English title act as searchable
 * aliases. Each candidate is dropped when it is blank, equal to the displayed title, or a duplicate
 * of an earlier candidate — this keeps "english original" titles from repeating themselves.
 */
fun resolveTitleAliases(
    title: String,
    originalTitle: String?,
    englishTitle: String?
): List<String> {
    val seen = mutableSetOf(normalizeTitleAliasKey(title))
    return listOf(originalTitle, englishTitle)
        .mapNotNull { it?.trim()?.takeIf { candidate -> candidate.isNotBlank() } }
        .filter { candidate ->
            val key = normalizeTitleAliasKey(candidate)
            key.isNotBlank() && seen.add(key)
        }
}

private fun normalizeTitleAliasKey(raw: String): String =
    raw.lowercase()
        .replace(Regex("""[^\p{L}\p{N}]+"""), " ")
        .trim()

/**
 * Italic alias line rendered under the main details title (original language + English).
 */
@Composable
fun TitleAliasText(
    title: String,
    originalTitle: String?,
    englishTitle: String?,
    textAlign: TextAlign,
    alphaProvider: () -> Float = { 1f },
    modifier: Modifier = Modifier
) {
    val aliases = remember(title, originalTitle, englishTitle) {
        resolveTitleAliases(title, originalTitle, englishTitle)
    }
    if (aliases.isEmpty()) return
    Text(
        text = aliases.joinToString(" · "),
        style = TextStyle(
            fontFamily = AppFontFamily,
            fontSize = 13.sp,
            lineHeight = 17.sp,
            fontStyle = FontStyle.Italic,
            fontWeight = FontWeight.Normal,
            letterSpacing = 0.1.sp,
            color = TextWhite54
        ),
        textAlign = textAlign,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.graphicsLayer { alpha = alphaProvider() }
    )
}

/**
 * Centered title + unboxed spaced facts rendered inside the bottom hero dissolve for KEY_ART_STAGE only.
 */
@Composable
fun KeyArtStageHeroCaption(
    detail: MediaDetail,
    cleanTitle: String,
    alphaProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val (_, _, tokens) = resolveMetaTokens(detail)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = alphaProvider() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        PresetTitleTextOrLogo(
            title = cleanTitle,
            logoUrl = detail.logoUrl,
            useSerif = false,
            fontSizeSp = 32f,
            maxLogoHeight = 62.dp,
            maxLogoWidth = 250.dp,
            alignment = Alignment.Center,
            textAlign = TextAlign.Center,
            alphaProvider = { 1f }
        )
        TitleAliasText(
            title = cleanTitle,
            originalTitle = detail.originalTitle,
            englishTitle = detail.englishTitle,
            textAlign = TextAlign.Center,
            alphaProvider = { 1f }
        )
        SpacedMetaLine(
            items = tokens,
            imdbRating = detail.rating,
            rtScore = detail.rottenTomatoesRating,
            centered = true
        )
    }
}

@Composable
private fun ClampedHookSynopsis(
    synopsis: String?,
    modifier: Modifier = Modifier
) {
    if (synopsis.isNullOrBlank()) return
    Text(
        text = synopsis,
        style = AppTypography.bodyMedium.copy(
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = TextWhite72
        ),
        textAlign = TextAlign.Start,
        modifier = modifier
    )
}

/**
 * Renders the approved v7 Media Details identity + action block for MONOGRAPH, POSTER_LEDGER,
 * SCREENING_ROOM, and KEY_ART_STAGE. Uses Euthopiar's existing glass tokens (`adaptiveGlassSurface`
 * and `mediaDetailsGlassSurface`) with zero chip soup or vertical-divider dock boxes.
 */
@Composable
fun MediaDetailsPresetBlock(
    style: MediaDetailsLayoutStyle,
    detail: MediaDetail,
    cleanTitle: String,
    primaryLabel: String?,
    resumeProgress: Float?,
    resumeMinutesLeft: Int?,
    isInWatchlist: Boolean,
    isInPlaylist: Boolean,
    isFavorite: Boolean,
    isWatched: Boolean,
    isDropped: Boolean = false,
    hasStreamEngine: Boolean,
    onPlay: () -> Unit,
    onWatchlist: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleWatched: () -> Unit,
    onLongPressWatched: (() -> Unit)? = null,
    onDownload: () -> Unit,
    alphaProvider: () -> Float,
    downloadLabel: String? = null,
    downloadIcon: ImageVector = Icons.Filled.Download,
    isDownloadActive: Boolean = false,
    isDownloading: Boolean = false,
    isDownloadPaused: Boolean = false,
    downloadProgress: Float = 0f,
    watchlistLabel: String? = null,
    watchedLabel: String? = null,
    isWatchingState: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (style == MediaDetailsLayoutStyle.CLASSIC) return

    val isLiveTv = isLiveTvDetail(detail)
    val (_, _, tokens) = resolveMetaTokens(detail)
    val ambientGlow = rememberPosterTint(
        itemId = detail.id,
        imageUrl = detail.backdropUrl ?: detail.posterUrl,
        fallbackColor = Color.White
    )
    val saveLabel: String = watchlistLabel?.takeIf { it.isNotBlank() }
        ?: stringResource(if (isInWatchlist) R.string.details_status_saved else R.string.details_add_to_watchlist)
    val dlLabel: String = downloadLabel?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.details_download)
    val watchedText: String = watchedLabel?.takeIf { it.isNotBlank() }
        ?: when {
            isDropped -> "Abandonada"
            isWatched -> stringResource(R.string.details_mark_unwatched)
            else -> stringResource(R.string.details_mark_watched)
        }
    val favoriteLabel = stringResource(
        if (isFavorite) R.string.details_favorited else R.string.details_favorite
    )
    val saveIcon = if (isInWatchlist) Icons.Outlined.Check else LucideIcons.Bookmark
    val favoriteIcon = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder
    val watchedIcon = when {
        isDropped -> LucideIcons.EyeOff
        isWatched -> Icons.Filled.CheckCircle
        isWatchingState -> LucideIcons.EyeWatching
        else -> Icons.Outlined.CheckCircle
    }
    // "Minha lista" is active once the title sits in the watchlist or in any playlist.
    val isListActive = isInWatchlist || isInPlaylist
    val isWatchedOrWatching = isWatched || isWatchingState || isDropped

    val listActiveColor = if (isInPlaylist && !isInWatchlist) Color(0xFFC084FC) else Color(0xFF38BDF8)
    val favoriteActiveColor = Color(0xFFF43F5E)
    val watchedActiveColor = when {
        isDropped -> Color(0xFFA78BFA)
        isWatched -> Color(0xFF34D399)
        isWatchingState -> Color(0xFFFB923C)
        else -> Color(0xFF34D399)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        when (style) {
            MediaDetailsLayoutStyle.MONOGRAPH -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PresetTitleTextOrLogo(
                        title = cleanTitle,
                        logoUrl = detail.logoUrl,
                        useSerif = true,
                        fontSizeSp = 34f,
                        maxLogoHeight = 62.dp,
                        maxLogoWidth = 260.dp,
                        alignment = Alignment.Center,
                        textAlign = TextAlign.Center,
                        alphaProvider = alphaProvider
                    )
                    TitleAliasText(
                        title = cleanTitle,
                        originalTitle = detail.originalTitle,
                        englishTitle = detail.englishTitle,
                        textAlign = TextAlign.Center,
                        alphaProvider = alphaProvider
                    )
                    SpacedMetaLine(items = tokens, centered = true)
                    if (!detail.rating.isNullOrBlank() || !detail.rottenTomatoesRating.isNullOrBlank()) {
                        ImdbInlineScore(rawRating = detail.rating, rtScore = detail.rottenTomatoesRating)
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PrimaryButton(
                            text = primaryLabel.orEmpty(),
                            icon = LucideIcons.Play,
                            onClick = onPlay,
                            isFaded = !hasStreamEngine,
                            ambientGlowColor = ambientGlow,
                            modifier = Modifier.weight(1f)
                        )
                        if (!isLiveTv) {
                            PresetDownloadIconAction(
                                icon = downloadIcon,
                                contentDescription = dlLabel,
                                onClick = onDownload,
                                isActive = isDownloadActive,
                                isDownloading = isDownloading,
                                isPaused = isDownloadPaused,
                                progress = downloadProgress
                            )
                        }
                    }
                    ResumeStripIfActive(resumeProgress, resumeMinutesLeft)
                }
                GhostActionRow(
                    actions = buildList {
                        add(GhostActionSpec(saveIcon, saveLabel, isListActive, onWatchlist, activeColor = listActiveColor))
                        add(GhostActionSpec(favoriteIcon, favoriteLabel, isFavorite, onToggleFavorite, activeColor = favoriteActiveColor))
                        if (!isLiveTv) {
                            add(GhostActionSpec(watchedIcon, watchedText, isWatchedOrWatching, onToggleWatched, onLongClick = onLongPressWatched, activeColor = watchedActiveColor))
                        }
                    }
                )
                ClampedHookSynopsis(
                    synopsis = detail.synopsis.orEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                )
            }

            MediaDetailsLayoutStyle.POSTER_LEDGER -> {
                // Compose-safe 0dp flush 2:3 key-art lockup (zero negative margin over hero spacer)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val posterShape = RoundedCornerShape(10.dp)
                    AppAsyncImage(
                        mediaId = detail.id,
                        model = detail.posterUrl ?: detail.backdropUrl,
                        contentDescription = cleanTitle,
                        contentScale = ContentScale.Crop,
                        titleForFallback = cleanTitle,
                        modifier = Modifier
                            .width(82.dp)
                            .aspectRatio(2f / 3f)
                            .clip(posterShape)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PresetTitleTextOrLogo(
                            title = cleanTitle,
                            logoUrl = detail.logoUrl,
                            useSerif = false,
                            fontSizeSp = 22f,
                            maxLogoHeight = 48.dp,
                            maxLogoWidth = 200.dp,
                            alignment = Alignment.CenterStart,
                            textAlign = TextAlign.Start,
                            alphaProvider = alphaProvider
                        )
                        TitleAliasText(
                            title = cleanTitle,
                            originalTitle = detail.originalTitle,
                            englishTitle = detail.englishTitle,
                            textAlign = TextAlign.Start,
                            alphaProvider = alphaProvider
                        )
                        if (detail.genres.isNotEmpty()) {
                            Text(
                                text = detail.genres.take(2).joinToString(", "),
                                style = AppTypography.labelMedium.copy(color = TextTertiary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        SpacedMetaLine(items = tokens)
                        if (!detail.rating.isNullOrBlank() || !detail.rottenTomatoesRating.isNullOrBlank()) {
                            ImdbInlineScore(rawRating = detail.rating, rtScore = detail.rottenTomatoesRating)
                        }
                    }
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PrimaryButton(
                            text = primaryLabel.orEmpty(),
                            icon = LucideIcons.Play,
                            onClick = onPlay,
                            isFaded = !hasStreamEngine,
                            ambientGlowColor = ambientGlow,
                            modifier = Modifier.weight(1f)
                        )
                        if (!isLiveTv) {
                            PresetDownloadIconAction(
                                icon = downloadIcon,
                                contentDescription = dlLabel,
                                onClick = onDownload,
                                isActive = isDownloadActive,
                                isDownloading = isDownloading,
                                isPaused = isDownloadPaused,
                                progress = downloadProgress
                            )
                        }
                    }
                    ResumeStripIfActive(resumeProgress, resumeMinutesLeft)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .adaptiveGlassSurface(
                            shape = RoundedCornerShape(12.dp),
                            cornerRadius = 12.dp,
                            hazeState = null,
                            appleHazeMaterial = EuthopiarGlassTokens.AppleHazeMaterial.ULTRA_THIN,
                            isAmoled = LocalAmoledMode.current
                        )
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    InlineUtilityCell(saveIcon, saveLabel, isListActive, onWatchlist, Modifier.weight(1f), activeColor = listActiveColor)
                    InlineUtilityCell(favoriteIcon, favoriteLabel, isFavorite, onToggleFavorite, Modifier.weight(1f), activeColor = favoriteActiveColor)
                    if (!isLiveTv) {
                        InlineUtilityCell(watchedIcon, watchedText, isWatchedOrWatching, onToggleWatched, Modifier.weight(1f), activeColor = watchedActiveColor)
                    }
                }
                ClampedHookSynopsis(synopsis = detail.synopsis.orEmpty(), modifier = Modifier.fillMaxWidth())
            }

            MediaDetailsLayoutStyle.SCREENING_ROOM -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PresetTitleTextOrLogo(
                        title = cleanTitle,
                        logoUrl = detail.logoUrl,
                        useSerif = false,
                        fontSizeSp = 26f,
                        maxLogoHeight = 56.dp,
                        maxLogoWidth = 260.dp,
                        alignment = Alignment.CenterStart,
                        textAlign = TextAlign.Start,
                        alphaProvider = alphaProvider
                    )
                    TitleAliasText(
                        title = cleanTitle,
                        originalTitle = detail.originalTitle,
                        englishTitle = detail.englishTitle,
                        textAlign = TextAlign.Start,
                        alphaProvider = alphaProvider
                    )
                    SpacedMetaLine(
                        items = tokens,
                        imdbRating = detail.rating,
                        rtScore = detail.rottenTomatoesRating
                    )
                }
                ClampedHookSynopsis(synopsis = detail.synopsis.orEmpty(), modifier = Modifier.fillMaxWidth())
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PrimaryButton(
                            text = primaryLabel.orEmpty(),
                            icon = LucideIcons.Play,
                            onClick = onPlay,
                            isFaded = !hasStreamEngine,
                            ambientGlowColor = ambientGlow,
                            modifier = Modifier.weight(1f)
                        )
                        if (!isLiveTv) {
                            PresetDownloadIconAction(
                                icon = downloadIcon,
                                contentDescription = dlLabel,
                                onClick = onDownload,
                                isActive = isDownloadActive,
                                isDownloading = isDownloading,
                                isPaused = isDownloadPaused,
                                progress = downloadProgress
                            )
                        }
                    }
                    ResumeStripIfActive(resumeProgress, resumeMinutesLeft)
                }
                GhostActionRow(
                    actions = buildList {
                        add(GhostActionSpec(saveIcon, saveLabel, isListActive, onWatchlist, activeColor = listActiveColor))
                        add(GhostActionSpec(favoriteIcon, favoriteLabel, isFavorite, onToggleFavorite, activeColor = favoriteActiveColor))
                        if (!isLiveTv) {
                            add(GhostActionSpec(watchedIcon, watchedText, isWatchedOrWatching, onToggleWatched, onLongClick = onLongPressWatched, activeColor = watchedActiveColor))
                        }
                    }
                )
            }

            MediaDetailsLayoutStyle.KEY_ART_STAGE -> {
                // Title & meta already live cleanly inside the bottom hero dissolve (KeyArtStageHeroCaption)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PrimaryButton(
                            text = primaryLabel.orEmpty(),
                            icon = LucideIcons.Play,
                            onClick = onPlay,
                            isFaded = !hasStreamEngine,
                            ambientGlowColor = ambientGlow,
                            modifier = Modifier.weight(1f)
                        )
                        if (!isLiveTv) {
                            PresetDownloadIconAction(
                                icon = downloadIcon,
                                contentDescription = dlLabel,
                                onClick = onDownload,
                                isActive = isDownloadActive,
                                isDownloading = isDownloading,
                                isPaused = isDownloadPaused,
                                progress = downloadProgress
                            )
                        }
                    }
                    ResumeStripIfActive(resumeProgress, resumeMinutesLeft)
                }
                GhostActionRow(
                    actions = buildList {
                        add(GhostActionSpec(saveIcon, saveLabel, isListActive, onWatchlist, activeColor = listActiveColor))
                        add(GhostActionSpec(favoriteIcon, favoriteLabel, isFavorite, onToggleFavorite, activeColor = favoriteActiveColor))
                        if (!isLiveTv) {
                            add(GhostActionSpec(watchedIcon, watchedText, isWatchedOrWatching, onToggleWatched, onLongClick = onLongPressWatched, activeColor = watchedActiveColor))
                        }
                    }
                )
                ClampedHookSynopsis(
                    synopsis = detail.synopsis.orEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                )
            }

            MediaDetailsLayoutStyle.CLASSIC -> Unit
        }
    }
}

private data class GhostActionSpec(
    val icon: ImageVector,
    val label: String,
    val isActive: Boolean,
    val onClick: () -> Unit,
    val onLongClick: (() -> Unit)? = null,
    val showDot: Boolean = false,
    val activeColor: Color = Color.White
)

@Composable
private fun GhostActionRow(actions: List<GhostActionSpec>) {
    val reduceMotion = LocalReduceMotion.current
    val isCompactFiveUp = actions.size >= 5
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        actions.forEach { action ->
            val interactionSource = remember { MutableInteractionSource() }
            val isPressed by interactionSource.collectIsPressedAsState()
            val iconTint by animateColorAsState(
                targetValue = when {
                    isPressed -> action.activeColor
                    action.isActive -> action.activeColor
                    else -> Color.White.copy(alpha = 0.80f)
                },
                animationSpec = if (reduceMotion) snap() else tween(Motion.DurationFast, easing = Motion.EaseOutQuint),
                label = "ghostActionIconTint"
            )
            val labelColor by animateColorAsState(
                targetValue = if (isPressed || action.isActive) action.activeColor.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.68f),
                animationSpec = if (reduceMotion) snap() else tween(Motion.DurationFast, easing = Motion.EaseOutQuint),
                label = "ghostActionLabelColor"
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .pressable(
                        onClick = action.onClick,
                        onLongClick = action.onLongClick,
                        role = Role.Button,
                        onClickLabel = action.label,
                        interactionSource = interactionSource
                    )
                    .padding(vertical = 8.dp, horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    AnimatedContent(
                        targetState = action.icon,
                        transitionSpec = {
                            if (reduceMotion) {
                                fadeIn(snap()) togetherWith fadeOut(snap())
                            } else {
                                (scaleIn(tween(Motion.DurationFast, easing = Motion.EaseOutQuint), initialScale = 0.95f) +
                                    fadeIn(tween(Motion.DurationFast)))
                                    .togetherWith(
                                        scaleOut(tween(Motion.DurationExit, easing = Motion.DrawerCurve), targetScale = 0.95f) +
                                            fadeOut(tween(Motion.DurationExit))
                                    )
                            }
                        },
                        label = "ghostActionIconSwap"
                    ) { targetIcon ->
                        Icon(
                            imageVector = targetIcon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = action.showDot,
                        enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(Motion.DurationFast)) + scaleIn(tween(Motion.DurationFast), initialScale = 0.5f),
                        exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(Motion.DurationExit)) + scaleOut(tween(Motion.DurationExit), targetScale = 0.5f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(action.activeColor)
                        )
                    }
                }
                Text(
                    text = action.label,
                    style = AppTypography.labelSmall.copy(
                        fontSize = if (isCompactFiveUp) 10.5.sp else 11.sp,
                        lineHeight = 12.sp,
                        letterSpacing = if (isCompactFiveUp) (-0.1).sp else 0.sp,
                        fontWeight = if (action.isActive) FontWeight.SemiBold else FontWeight.Normal,
                        color = labelColor
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun InlineUtilityCell(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDot: Boolean = false,
    activeColor: Color = Color.White
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val iconTint by animateColorAsState(
        targetValue = if (isPressed || isActive) activeColor else Color.White.copy(alpha = 0.80f),
        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationFast, easing = Motion.EaseOutQuint),
        label = "utilityCellIconTint"
    )
    val labelColor by animateColorAsState(
        targetValue = if (isPressed || isActive) activeColor.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.78f),
        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationFast, easing = Motion.EaseOutQuint),
        label = "utilityCellLabelColor"
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .pressable(
                onClick = onClick,
                role = Role.Button,
                onClickLabel = label,
                interactionSource = interactionSource
            )
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            AnimatedContent(
                targetState = icon,
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    } else {
                        (scaleIn(tween(Motion.DurationFast, easing = Motion.EaseOutQuint), initialScale = 0.95f) +
                            fadeIn(tween(Motion.DurationFast)))
                            .togetherWith(
                                scaleOut(tween(Motion.DurationExit, easing = Motion.DrawerCurve), targetScale = 0.95f) +
                                    fadeOut(tween(Motion.DurationExit))
                            )
                    }
                },
                label = "utilityCellIconSwap"
            ) { targetIcon ->
                Icon(
                    imageVector = targetIcon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(15.dp)
                )
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = showDot,
                enter = if (reduceMotion) fadeIn(snap()) else fadeIn(tween(Motion.DurationFast)) + scaleIn(tween(Motion.DurationFast), initialScale = 0.5f),
                exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(Motion.DurationExit)) + scaleOut(tween(Motion.DurationExit), targetScale = 0.5f)
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
        }
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = AppTypography.labelSmall.copy(
                fontSize = 11.5.sp,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                color = labelColor
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PresetDownloadIconAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    isActive: Boolean,
    isDownloading: Boolean,
    isPaused: Boolean,
    progress: Float
) {
    val reduceMotion = LocalReduceMotion.current
    val isAmoled = LocalAmoledMode.current
    val pressState = rememberLiquidPressState()
    val pressProgress = animateLiquidPressProgress(isPressed = pressState.isPressed, enabled = true)
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (reduceMotion) snap() else tween(Motion.DurationEnter, easing = Motion.EaseOutQuint),
        label = "presetDlProgress"
    )
    // Mesmo tratamento do botão de download da tela de detalhes: círculo pérola claro
    // com glifos escuros em todos os estados.
    val shape = CircleShape
    val iconTint = EuthopiarColors.TextDark
    val trackTint = iconTint.copy(alpha = 0.22f)
    Box(
        modifier = Modifier
            .size(52.dp)
            .adaptiveGlassPressable(
                pressState = pressState,
                enabled = true,
                liquidSwellScale = EuthopiarMotionTokens.LiquidButtonSwellScaleCircle,
                frostedScaleDown = EuthopiarMotionTokens.PressScaleCompact,
                onClickLabel = contentDescription,
                onClick = onClick
            )
            .tvFocusable(shape = shape)
            .glassElevationShadow(cornerRadius = 26.dp, elevationAlpha = if (isActive) 0.20f else 0.14f)
            .adaptiveGlassSurface(
                shape = shape,
                cornerRadius = 26.dp,
                hazeState = null,
                appleHazeMaterial = EuthopiarGlassTokens.AppleHazeMaterial.REGULAR,
                pressProgress = pressProgress,
                isAmoled = isAmoled,
                variant = LiquidGlassVariant.PROMINENT_LIGHT,
                touchPointNormalized = pressState.touchNormalized,
                pressState = pressState
            ),
        contentAlignment = Alignment.Center
    ) {
        when {
            isDownloading -> {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { animatedProgress.coerceAtLeast(0.04f) },
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = iconTint,
                        trackColor = trackTint,
                        strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                    Icon(LucideIcons.Pause, contentDescription = null, tint = iconTint, modifier = Modifier.size(10.dp))
                }
            }
            isPaused -> {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { animatedProgress.coerceAtLeast(0.04f) },
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = iconTint.copy(alpha = 0.55f),
                        trackColor = trackTint,
                        strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                    Icon(LucideIcons.Play, contentDescription = null, tint = iconTint, modifier = Modifier.size(11.dp))
                }
            }
            else -> {
                Icon(icon, contentDescription = contentDescription, tint = iconTint, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun ResumeStripIfActive(progress: Float?, minutesLeft: Int?) {
    if (progress == null || minutesLeft == null) return
    Spacer(modifier = Modifier.height(Dimens.spacing8))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing8),
        modifier = Modifier.fillMaxWidth()
    ) {
        ProgressBarThin(
            progress = progress,
            modifier = Modifier.weight(1f),
            color = Color.White.copy(alpha = 0.88f),
            trackColor = Color.White.copy(alpha = 0.14f)
        )
        Text(
            text = stringResource(R.string.hero_minutes_left, minutesLeft),
            style = AppTypography.timeLabel.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Normal,
                color = Color.White.copy(alpha = 0.62f)
            )
        )
    }
}

/**
 * Tailored Information section per preset:
 * - SCREENING_ROOM: single-column key/value hairline rows (zero truncation on long credits)
 * - KEY_ART_STAGE: upgraded 3-fact strip (Release/Seasons/Total or Release/Runtime/Rated) + 2-column credits
 * - CLASSIC / MONOGRAPH / POSTER_LEDGER: 2-column hairline `<dl>` grid
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RedesignedInformationSection(
    detail: MediaDetail,
    hazeState: HazeState?,
    style: MediaDetailsLayoutStyle = MediaDetailsLayoutStyle.CLASSIC,
    branding: MediaProviderBranding? = null,
    modifier: Modifier = Modifier,
    onCrewClick: ((String) -> Unit)? = null
) {
    val isLiveTv = isLiveTvDetail(detail)
    val isTv = !isLiveTv && (detail.type == MediaType.TV_SERIES || detail.type == MediaType.ANIME)
    val reduceMotion = LocalReduceMotion.current
    val seasonCount = if (isTv) resolveDisplaySeasonCount(detail) else 0
    val episodeCount = if (isTv) detail.episodes.size else 0
    val releaseYear = if (isLiveTv) null else detail.year?.takeIf { it > 0 }
    val formatText = when {
        isLiveTv -> null
        isTv && seasonCount > 0 && episodeCount > 0 -> {
            val sLabel = if (seasonCount == 1) {
                stringResource(R.string.details_season_one)
            } else {
                stringResource(R.string.details_seasons_many, seasonCount)
            }
            "$sLabel, $episodeCount ${stringResource(R.string.details_info_eps_short)}"
        }
        !detail.duration.isNullOrBlank() -> detail.duration
        else -> null
    }
    val leadNames = if (isLiveTv) emptyList() else detail.directors.distinct()
    val creatorOrDirector = leadNames.joinToString(", ").takeIf { it.isNotBlank() }
    val yearLabel = stringResource(if (isTv) R.string.details_info_first_aired else R.string.details_info_release)
    val formatLabel = stringResource(if (isTv) R.string.details_info_format else R.string.details_info_runtime)
    val leadLabel = stringResource(if (isTv) R.string.details_info_creator else R.string.details_info_director)
    val hasScores = formatImdbScoreValue(detail.rating) != null || !detail.rottenTomatoesRating.isNullOrBlank()
    var keyArtClosedWithoutCredits = false

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.spacing16)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.details_information),
                style = AppTypography.titleMedium,
                color = TextPrimary,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = stringResource(
                    when {
                        isLiveTv -> R.string.search_type_live_tv
                        isTv -> R.string.details_info_type_series
                        else -> R.string.details_info_type_film
                    }
                ),
                style = AppTypography.labelSmall.copy(fontSize = 11.5.sp),
                color = TextTertiary
            )
        }

        Spacer(modifier = Modifier.height(Dimens.spacing8))

        when (style) {
            MediaDetailsLayoutStyle.KEY_ART_STAGE -> {
                // Upgraded 3-fact strip + clean 2-column credits
                val factCols = buildList {
                    releaseYear?.let { add(it.toString() to yearLabel) }
                    if (isTv && seasonCount > 0) {
                        add(
                            (if (seasonCount == 1) stringResource(R.string.details_season_one) else stringResource(R.string.details_seasons_many, seasonCount)) to
                                stringResource(R.string.details_info_format)
                        )
                    } else if (!isLiveTv && !detail.duration.isNullOrBlank()) {
                        add(detail.duration!! to formatLabel)
                    }
                    if (isTv && episodeCount > 0) {
                        add("$episodeCount ${stringResource(R.string.details_info_eps_short)}" to stringResource(R.string.details_fact_total))
                    } else if (!detail.contentRating.isNullOrBlank()) {
                        add(detail.contentRating!! to stringResource(R.string.details_fact_rated))
                    }
                }
                if (factCols.isNotEmpty()) {
                    HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.14f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        factCols.forEach { (value, label) ->
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = value,
                                    style = AppTypography.titleSmall.copy(fontSize = 15.sp).tabularNumbers(),
                                    color = EuthopiarColors.TextWhite96,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = label,
                                    style = AppTypography.labelSmall.copy(fontSize = 11.sp),
                                    color = TextTertiary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.14f))
                }
                val creditPairs = buildList<Pair<String, @Composable () -> Unit>> {
                    creatorOrDirector?.let {
                        add(leadLabel to { SpecValueText(it, names = leadNames, onNameClick = onCrewClick) })
                    }
                    if (hasScores) {
                        add(stringResource(R.string.details_info_audience_score) to {
                            ImdbInlineScore(rawRating = detail.rating, rtScore = detail.rottenTomatoesRating)
                        })
                    }
                    if (isTv && episodeCount > 0) {
                        detail.contentRating?.takeIf { it.isNotBlank() }?.let {
                            add(stringResource(R.string.details_meta_content_rating) to { SpecValueText(it) })
                        }
                    }
                }
                keyArtClosedWithoutCredits = factCols.isNotEmpty() && creditPairs.isEmpty()
                creditPairs.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing16)
                    ) {
                        pair.forEach { (lbl, content) ->
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(text = lbl, style = AppTypography.labelSmall.copy(fontSize = 11.sp), color = TextTertiary, maxLines = 1)
                                content()
                            }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            MediaDetailsLayoutStyle.SCREENING_ROOM -> {
                // Single-column hairline ledger: zero truncation on long directors or formats
                val rows = buildList<Pair<String, @Composable () -> Unit>> {
                    creatorOrDirector?.let {
                        add(leadLabel to { SpecValueText(it, TextAlign.End, onNameClick = onCrewClick, names = leadNames) })
                    }
                    releaseYear?.let { add(yearLabel to { SpecValueText(it.toString(), TextAlign.End) }) }
                    formatText?.let { add(formatLabel to { SpecValueText(it, TextAlign.End) }) }
                    detail.contentRating?.takeIf { it.isNotBlank() }?.let {
                        add(stringResource(R.string.details_meta_content_rating) to { SpecValueText(it, TextAlign.End) })
                    }
                    if (hasScores) {
                        add(stringResource(R.string.details_info_rating) to {
                            ImdbInlineScore(rawRating = detail.rating, rtScore = detail.rottenTomatoesRating)
                        })
                    }
                    if (detail.genres.isNotEmpty()) {
                        add(stringResource(R.string.details_meta_genres) to {
                            SpecValueText(detail.genres.joinToString(", "), TextAlign.End)
                        })
                    }
                }
                rows.forEach { (label, content) ->
                    HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.08f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            style = AppTypography.labelMedium.copy(color = TextTertiary),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(0.4f, fill = false)
                                .padding(end = 12.dp)
                        )
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                            content()
                        }
                    }
                }
            }

            else -> {
                val specs = buildList<Pair<String, @Composable () -> Unit>> {
                    creatorOrDirector?.let {
                        add(leadLabel to { SpecValueText(it, names = leadNames, onNameClick = onCrewClick) })
                    }
                    releaseYear?.let { add(yearLabel to { SpecValueText(it.toString()) }) }
                    formatText?.let { add(formatLabel to { SpecValueText(it) }) }
                    detail.contentRating?.takeIf { it.isNotBlank() }?.let {
                        add(stringResource(R.string.details_meta_content_rating) to { SpecValueText(it) })
                    }
                    if (hasScores) {
                        add(stringResource(R.string.details_info_rating) to {
                            ImdbInlineScore(rawRating = detail.rating, rtScore = detail.rottenTomatoesRating, showOutOfTen = true)
                        })
                    }
                }
                specs.chunked(2).forEach { pair ->
                    HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.08f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spacing16)
                    ) {
                        pair.forEach { (label, content) ->
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(text = label, style = AppTypography.labelSmall.copy(fontSize = 11.sp), color = TextTertiary, maxLines = 1)
                                content()
                            }
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        if (detail.genres.isNotEmpty() && style != MediaDetailsLayoutStyle.SCREENING_ROOM) {
            if (!keyArtClosedWithoutCredits) {
                HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.08f))
            }
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                detail.genres.forEach { genre ->
                    Text(
                        text = genre,
                        style = AppTypography.labelMedium.copy(fontSize = 12.sp, color = TextWhite54)
                    )
                }
            }
        }

        val studioBadges = if (isTv) {
            branding?.networks?.takeIf { it.isNotEmpty() } ?: branding?.studios.orEmpty()
        } else {
            branding?.studios.orEmpty()
        }
        val ottBadges = branding?.watchProviders.orEmpty()
        val hasBranding = studioBadges.isNotEmpty() || ottBadges.isNotEmpty()

        AnimatedVisibility(
            visible = hasBranding,
            enter = if (reduceMotion) {
                fadeIn(snap())
            } else {
                fadeIn(tween(200)) + expandVertically(spring(dampingRatio = 0.86f, stiffness = 360f))
            },
            exit = if (reduceMotion) {
                fadeOut(snap())
            } else {
                fadeOut(tween(150)) + shrinkVertically(spring(dampingRatio = 0.88f, stiffness = 360f))
            }
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (style == MediaDetailsLayoutStyle.SCREENING_ROOM) {
                    if (studioBadges.isNotEmpty()) {
                        HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.08f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(if (isTv) R.string.details_info_network else R.string.details_info_studio),
                                style = AppTypography.labelMedium.copy(color = TextTertiary),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(0.4f, fill = false)
                                    .padding(end = 12.dp)
                            )
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                                StudioLogoRow(badges = studioBadges, alignEnd = true)
                            }
                        }
                    }
                    if (ottBadges.isNotEmpty()) {
                        HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.08f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(0.4f, fill = false)
                                    .padding(end = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.details_info_streaming_on),
                                    style = AppTypography.labelMedium.copy(color = TextTertiary),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                branding?.region?.takeIf { it.length == 2 }?.let { regionCode ->
                                    Text(
                                        text = regionCode,
                                        style = AppTypography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            color = TextTertiary.copy(alpha = 0.72f),
                                            letterSpacing = 0.4.sp
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                                OttPlatformRow(badges = ottBadges, alignEnd = true)
                            }
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(10.dp))
                    if (detail.genres.isNotEmpty() || !keyArtClosedWithoutCredits) {
                        HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.08f))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    if (studioBadges.isNotEmpty()) {
                        Text(
                            text = stringResource(if (isTv) R.string.details_info_network else R.string.details_info_studio),
                            style = AppTypography.labelSmall.copy(fontSize = 11.sp),
                            color = TextTertiary,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        StudioLogoRow(badges = studioBadges, alignEnd = false)
                    }
                    if (studioBadges.isNotEmpty() && ottBadges.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                    if (ottBadges.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.details_info_streaming_on),
                                style = AppTypography.labelSmall.copy(fontSize = 11.sp),
                                color = TextTertiary,
                                maxLines = 1
                            )
                            branding?.region?.takeIf { it.length == 2 }?.let { regionCode ->
                                Text(
                                    text = regionCode,
                                    style = AppTypography.labelSmall.copy(
                                        fontSize = 9.5.sp,
                                        color = TextTertiary.copy(alpha = 0.72f),
                                        letterSpacing = 0.4.sp
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        OttPlatformRow(badges = ottBadges, alignEnd = false)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "${stringResource(R.string.details_meta_source_provider)}: ${detail.provider ?: stringResource(R.string.details_provider_default)}",
            style = AppTypography.labelSmall.copy(fontSize = 11.sp, color = TextTertiary)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioLogoRow(
    badges: List<BrandBadgeItem>,
    alignEnd: Boolean
) {
    val context = LocalContext.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, if (alignEnd) Alignment.End else Alignment.Start),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        badges.forEach { badge ->
            val cleanLogo = badge.logoUrl?.takeIf { it.isNotBlank() }
            var isLogoFailed by remember(cleanLogo) { mutableStateOf(false) }
            if (cleanLogo != null && !isLogoFailed) {
                val request = remember(context, cleanLogo) {
                    val key = "brand_logo::$cleanLogo"
                    ImageRequest.Builder(context)
                        .data(cleanLogo)
                        .memoryCacheKey(key)
                        .placeholderMemoryCacheKey(key)
                        .diskCacheKey(cleanLogo)
                        .size(Size.ORIGINAL)
                        .crossfade(160)
                        .transformations(TrimTransparentTransformation())
                        .build()
                }
                Box(
                    modifier = Modifier
                        .heightIn(min = 26.dp)
                        .widthIn(min = 42.dp, max = 82.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color(0xFFECEEF2))
                        .border(0.5.dp, Color.Black.copy(alpha = 0.08f), RoundedCornerShape(7.dp))
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = request,
                        contentDescription = badge.name,
                        onError = { isLogoFailed = true },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.height(18.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .heightIn(min = 26.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color.White.copy(alpha = 0.07f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(7.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badge.name,
                        style = AppTypography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = TextWhite72
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OttPlatformRow(
    badges: List<BrandBadgeItem>,
    alignEnd: Boolean
) {
    val context = LocalContext.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, if (alignEnd) Alignment.End else Alignment.Start),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        badges.forEach { badge ->
            val shape = RoundedCornerShape(8.dp)
            val cleanLogo = badge.logoUrl?.takeIf { it.isNotBlank() }
            var isLogoFailed by remember(cleanLogo) { mutableStateOf(false) }
            val showLogo = cleanLogo != null && !isLogoFailed
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .heightIn(min = 28.dp)
                    .clip(shape)
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.14f), shape)
                    .padding(start = if (showLogo) 4.dp else 9.dp, end = 9.dp, top = 4.dp, bottom = 4.dp)
            ) {
                if (showLogo) {
                    val request = remember(context, cleanLogo) {
                        val key = "ott_logo::$cleanLogo"
                        ImageRequest.Builder(context)
                            .data(cleanLogo)
                            .memoryCacheKey(key)
                            .placeholderMemoryCacheKey(key)
                            .diskCacheKey(cleanLogo)
                            .size(Size.ORIGINAL)
                            .crossfade(160)
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = null,
                        onError = { isLogoFailed = true },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(5.dp))
                    )
                }
                Text(
                    text = badge.name,
                    style = AppTypography.labelSmall.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = EuthopiarColors.TextWhite96
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SpecValueText(
    value: String,
    textAlign: TextAlign = TextAlign.Start,
    onNameClick: ((String) -> Unit)? = null,
    names: List<String> = emptyList()
) {
    if (onNameClick != null && names.isNotEmpty()) {
        CrewNameRow(names = names, onClick = onNameClick, textAlign = textAlign)
        return
    }
    Text(
        text = value,
        style = AppTypography.bodyMedium.copy(
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        ).tabularNumbers(),
        color = EuthopiarColors.TextWhite96,
        textAlign = textAlign,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

/**
 * Nomes da equipe clicáveis, separados por vírgula, com sublinhado sutil no
 * toque. Abre o mesmo dialog do elenco (`openCrewMember`).
 */
@Composable
private fun CrewNameRow(
    names: List<String>,
    onClick: (String) -> Unit,
    textAlign: TextAlign = TextAlign.Start
) {
    val displayed = names
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.Start),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        displayed.forEachIndexed { index, name ->
            val isPerson = true
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val color by animateColorAsState(
                targetValue = when {
                    !isPerson -> EuthopiarColors.TextWhite96
                    pressed -> Color.White
                    else -> EuthopiarColors.TextWhite96
                },
                animationSpec = tween(Motion.DurationFast),
                label = "crewNameColor"
            )
            Text(
                text = name + if (index < displayed.lastIndex) "," else "",
                style = AppTypography.bodyMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    textDecoration = if (isPerson) TextDecoration.Underline else TextDecoration.None
                ).tabularNumbers(),
                color = color,
                textAlign = textAlign,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = if (isPerson) {
                    Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .pressable(
                            onClick = { onClick(names[index]) },
                            role = Role.Button,
                            onClickLabel = name,
                            interactionSource = interaction
                        )
                } else {
                    Modifier
                }
            )
        }
    }
}
