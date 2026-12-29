package com.catflix.ui.details.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.catflix.core.util.TmdbImageItem
import com.catflix.data.local.MediaArtOverrideEntity
import com.catflix.ui.theme.ShapeS

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtworkOverrideSheet(
    posterOptions: List<TmdbImageItem>,
    backdropOptions: List<TmdbImageItem>,
    currentPosterUrl: String?,
    currentBackdropUrl: String?,
    override: MediaArtOverrideEntity?,
    isLoading: Boolean,
    onSelectPoster: (String) -> Unit,
    onSelectBackdrop: (String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tab by remember { mutableIntStateOf(0) } // 0 poster, 1 banner

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF121214),
        contentColor = Color.White,
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.25f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 320.dp, max = 680.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Image, contentDescription = null, tint = Color.White.copy(alpha = 0.9f))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Personalizar imagens", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    Text(
                        "Escolha capa e banner do TMDB. Salva na sua conta.",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.62f)
                    )
                }
                if (override?.posterUrl != null || override?.backdropUrl != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onClear() }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = Color(0xFFFF8A80), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Remover", color = Color(0xFFFF8A80), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TabChip("Capa (poster)", selected = tab == 0, onClick = { tab = 0 })
                TabChip("Banner (fundo)", selected = tab == 1, onClick = { tab = 1 })
            }

            Spacer(Modifier.height(14.dp))

            if (isLoading) {
                Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(28.dp))
                }
                return@Column
            }

            val rawItems = if (tab == 0) posterOptions else backdropOptions
            val selectedUrl = if (tab == 0) (override?.posterUrl ?: currentPosterUrl) else (override?.backdropUrl ?: currentBackdropUrl)
            val selectedFilePath = selectedUrl?.substringAfterLast('/')?.takeIf { it.isNotBlank() && it != selectedUrl }
            // Mantém a imagem atualmente selecionada no topo para nunca ficar fora da grade.
            val items = if (selectedFilePath == null || rawItems.none { it.filePath == selectedFilePath }) {
                rawItems
            } else {
                listOf(rawItems.first { it.filePath == selectedFilePath }) +
                    rawItems.filterNot { it.filePath == selectedFilePath }
            }

            if (items.isEmpty()) {
                Box(Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "Nenhuma imagem encontrada no TMDB para este título.",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = if (tab == 0) 104.dp else 160.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp)
                ) {
                    items(items, key = { it.filePath ?: it.hashCode().toString() }) { img ->
                        val url = img.url(if (tab == 0) "w500" else "w780") ?: return@items
                        val selected = (selectedFilePath != null && selectedFilePath == img.filePath) || selectedUrl == url
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(if (tab == 0) 2f / 3f else 16f / 9f)
                                .clip(ShapeS)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) Color(0xFF7DD3FC) else Color.White.copy(alpha = 0.12f),
                                    shape = ShapeS
                                )
                                .clickable {
                                    if (tab == 0) onSelectPoster(url) else onSelectBackdrop(url)
                                }
                        ) {
                            AsyncImage(
                                model = url,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                            if (selected) {
                                Box(
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(22.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(Color(0xFF7DD3FC)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Outlined.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.06f))
            .border(1.dp, if (selected) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f), RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(label, color = Color.White.copy(alpha = if (selected) 0.95f else 0.72f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}
