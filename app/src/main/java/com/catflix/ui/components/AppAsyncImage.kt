package com.catflix.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.catflix.data.repository.MediaArtRepository
import com.catflix.ui.theme.*
import kotlinx.coroutines.flow.flowOf

/**
 * Resolves a user-selected custom poster/backdrop for [mediaId], falling back to [model].
 * Observes the datastore so a local save or remote sync updates every surface immediately.
 */
@Composable
fun rememberMediaArtUrl(
    mediaId: String?,
    isBackdrop: Boolean,
    model: String?
): String? {
    val context = LocalContext.current
    val repo = remember(context) { MediaArtRepository.getInstance(context) }
    val override by remember(mediaId, context) {
        if (mediaId.isNullOrBlank()) flowOf(null) else repo.observeOverride(mediaId)
    }.collectAsState(initial = null)
    val custom = if (isBackdrop) override?.backdropUrl else override?.posterUrl
    return custom?.takeIf { it.isNotBlank() } ?: model
}

/**
 * Standard Velvet AsyncImage component ensuring:
 * 1. SurfaceLow placeholder background
 * 2. Crossfade 220ms
 * 3. Graceful fallback displaying title initial when image fails or is absent
 */
@Composable
fun AppAsyncImage(
    mediaId: String? = null,
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    titleForFallback: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
    isBackdrop: Boolean = false
) {
    val context = LocalContext.current
    val fallbackUrl = model as? String
    val overrideResolved = rememberMediaArtUrl(
        mediaId = mediaId.takeUnless { it.isNullOrBlank() || fallbackUrl == null },
        isBackdrop = isBackdrop,
        model = fallbackUrl
    )
    val resolvedModel = if (mediaId.isNullOrBlank() || fallbackUrl == null) model else overrideResolved

    val isBlankModel = resolvedModel == null || (resolvedModel is String && resolvedModel.isBlank())
    var isError by remember(resolvedModel) { mutableStateOf(isBlankModel) }
    var retryCount by remember(resolvedModel) { mutableIntStateOf(0) }

    LaunchedEffect(isError, retryCount, resolvedModel) {
        if (isError && !isBlankModel && retryCount < 2) {
            kotlinx.coroutines.delay(700L * (retryCount + 1))
            retryCount += 1
            isError = false
        }
    }

    Box(
        modifier = modifier.background(SurfaceLow),
        contentAlignment = Alignment.Center
    ) {
        if (!isError && !isBlankModel) {
            val imageRequest = remember(resolvedModel, retryCount, context) {
                if (resolvedModel is ImageRequest) {
                    resolvedModel
                } else {
                    ImageRequest.Builder(context)
                        .data(resolvedModel)
                        .crossfade(220)
                        .build()
                }
            }
            AsyncImage(
                model = imageRequest,
                contentDescription = contentDescription,
                contentScale = contentScale,
                alignment = alignment,
                onError = { isError = true },
                onSuccess = { isError = false },
                modifier = Modifier.fillMaxSize()
            )
        }

        if ((isError || isBlankModel) && !titleForFallback.isNullOrBlank()) {
            val initial = titleForFallback.trim().take(1).uppercase()
            Text(
                text = initial,
                style = AppTypography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = TextTertiary,
                textAlign = TextAlign.Center
            )
        }
    }
}
