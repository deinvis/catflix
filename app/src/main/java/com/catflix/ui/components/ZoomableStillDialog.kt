package com.catflix.ui.components

import android.content.Context
import android.content.Intent
import android.webkit.MimeTypeMap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.math.max

@Composable
fun ZoomableStillDialog(
    images: List<String>,
    initialImage: String,
    onDismiss: () -> Unit
) {
    if (images.isEmpty()) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val initialPage = max(0, images.indexOf(initialImage))
    val pagerState = rememberPagerState(initialPage = initialPage) { images.size }
    val currentImage = images[pagerState.currentPage.coerceIn(0, images.lastIndex)]

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                ZoomableImagePage(url = images[page])
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Fechar", tint = Color.White)
            }

            IconButton(
                onClick = {
                    scope.launch { shareStillImage(context, currentImage) }
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
            ) {
                Icon(Icons.Filled.Share, contentDescription = "Compartilhar cena", tint = Color.White)
            }

            if (images.size > 1) {
                Text(
                    text = "${pagerState.currentPage + 1} / ${images.size}",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(12.dp)
                        .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                )
            }
        }
    }
}

private suspend fun shareStillImage(context: Context, url: String) {
    val intent = withContext(Dispatchers.IO) {
        val file = downloadStill(context, url)
        if (file != null) {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            Intent(Intent.ACTION_SEND).apply {
                type = mimeTypeFor(url)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, url)
            }
        }
    }
    context.startActivity(Intent.createChooser(intent, "Compartilhar imagem"))
}

private fun downloadStill(context: Context, url: String): File? {
    return try {
        val dir = File(context.cacheDir, "still_shares")
        if (!dir.exists()) dir.mkdirs()
        val extension = url.substringAfterLast('.', "jpg").substringBefore('?').lowercase()
        val cleanExt = if (extension.length in 2..5 && extension.all { it.isLetterOrDigit() }) extension else "jpg"
        val file = File(dir, "still_${md5(url)}.$cleanExt")
        if (!file.exists() || file.length() == 0L) {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 15_000
            }
            try {
                connection.inputStream.use { input ->
                    file.outputStream().use { output -> input.copyTo(output) }
                }
            } finally {
                connection.disconnect()
            }
        }
        dir.listFiles()?.forEach {
            if (it != file && System.currentTimeMillis() - it.lastModified() > 24L * 60 * 60 * 1000) {
                it.delete()
            }
        }
        if (file.exists() && file.length() > 0L) file else null
    } catch (e: Exception) {
        null
    }
}

private fun mimeTypeFor(url: String): String {
    val extension = url.substringAfterLast('.', "").substringBefore('?').lowercase()
    if (extension.isEmpty()) return "image/*"
    return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "image/*"
}

private fun md5(input: String): String {
    val bytes = MessageDigest.getInstance("MD5").digest(input.toByteArray())
    return bytes.joinToString("") { "%02x".format(it) }
}
