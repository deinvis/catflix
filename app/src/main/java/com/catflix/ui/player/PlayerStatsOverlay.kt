package com.catflix.ui.player

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.catflix.core.player.upscale.UpscaleMode
import com.catflix.ui.theme.AppFontFamily
import java.util.Locale

/**
 * Overlay com estatísticas detalhadas de reprodução ("Estatísticas para Nerds"),
 * exibindo dados de conexão, buffer, bitrate, decodificador e upscaling em tempo real.
 */
@Composable
fun PlayerStatsOverlay(
    visible: Boolean,
    onClose: () -> Unit,
    videoWidth: Int,
    videoHeight: Int,
    surfaceWidth: Int,
    surfaceHeight: Int,
    frameRate: Float,
    videoCodec: String?,
    audioCodec: String?,
    audioLanguage: String?,
    audioChannels: Int,
    audioSampleRate: Int,
    bitrateKbps: Int,
    bufferDurationMs: Long,
    droppedFrames: Int,
    totalFrames: Int,
    downloadSpeedBytesPerSec: Long,
    isP2pStream: Boolean,
    p2pPeers: Int,
    p2pSeeds: Int,
    upscaleMode: UpscaleMode,
    providerName: String,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .padding(top = 64.dp, start = 20.dp)
                .width(320.dp)
                .heightIn(max = 480.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black.copy(alpha = 0.88f))
                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Analytics,
                            contentDescription = null,
                            tint = Color(0xFF7DD3FC),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Estatísticas para Nerds",
                            style = TextStyle(
                                fontFamily = AppFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Color.White
                            )
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Fechar",
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.12f))
                )

                // 1. Video & Upscaling Stats
                Text(
                    text = "VÍDEO & UPSCALE",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = Color(0xFF7DD3FC)
                    )
                )

                val baseRes = if (videoWidth > 0 && videoHeight > 0) "${videoWidth}x${videoHeight}" else "Detectando..."
                StatRow("Resolução base:", baseRes)
                
                val finalRes = if (surfaceWidth > 0 && surfaceHeight > 0) "${surfaceWidth}x${surfaceHeight}" else baseRes
                StatRow("Resolução tela:", finalRes)

                val fpsText = if (frameRate > 0) String.format(Locale.US, "%.1ffps", frameRate) else "-"
                StatRow("FPS:", fpsText)
                StatRow("Codec Vídeo:", videoCodec?.takeIf { it.isNotBlank() } ?: "H.264 / AVC")

                val bitrateText = if (bitrateKbps > 0) {
                    if (bitrateKbps >= 1000) String.format(Locale.US, "%.2f Mbps", bitrateKbps / 1000f)
                    else "$bitrateKbps Kbps"
                } else "Variável (Adaptive)"
                StatRow("Bitrate:", bitrateText)
                StatRow("Quadros perdidos:", "$droppedFrames / ${totalFrames.coerceAtLeast(droppedFrames)}")

                val upscaleName = when (upscaleMode) {
                    UpscaleMode.OFF -> "Desativado (Bilinear)"
                    UpscaleMode.BICUBIC -> "Bicúbico (Catmull-Rom)"
                    UpscaleMode.LANCZOS3 -> "Lanczos-3 (Alta Nitidez)"
                    UpscaleMode.SPLINE36 -> "Spline 36"
                    UpscaleMode.CAS_SAIMO -> "CAS (SaimoTV Sharpener)"
                    UpscaleMode.FSR -> "FSR 1.0 (Super Resolution)"
                }
                StatRow("Upscaling:", upscaleName)

                if (videoWidth > 0 && videoHeight > 0 && surfaceWidth > 0 && surfaceHeight > 0) {
                    val scaleX = surfaceWidth.toFloat() / videoWidth.toFloat()
                    val scaleY = surfaceHeight.toFloat() / videoHeight.toFloat()
                    val avgScale = (scaleX + scaleY) / 2f
                    StatRow("Ampliação:", String.format(Locale.US, "%.2fx", avgScale))
                }
                val pipelineText = if (upscaleMode.isEnabled) "OpenGL ES 2.0 (GLSL)" else "Hardware Composer"
                StatRow("Pipeline Render:", pipelineText)

                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.12f))
                )

                // 2. Audio Stats
                Text(
                    text = "ÁUDIO",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = Color(0xFFF6C76E)
                    )
                )

                StatRow("Codec Áudio:", audioCodec?.takeIf { it.isNotBlank() } ?: "AAC / PCM")
                StatRow("Idioma:", audioLanguage?.takeIf { it.isNotBlank() } ?: "Padrão")
                StatRow("Canais:", if (audioChannels > 0) "$audioChannels canais" else "Estéreo / 2.0")
                if (audioSampleRate > 0) {
                    StatRow("Sample Rate:", "${audioSampleRate / 1000} kHz")
                }

                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.12f))
                )

                // 3. Network & Connection Stats
                Text(
                    text = "REDE & CONEXÃO",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = Color(0xFF86EFAC)
                    )
                )

                StatRow("Provedor:", providerName)
                val bufferSec = (bufferDurationMs / 1000f).coerceAtLeast(0f)
                StatRow("Buffer em RAM:", String.format(Locale.US, "%.1fs", bufferSec))

                if (downloadSpeedBytesPerSec > 0) {
                    StatRow("Velocidade:", formatBytes(downloadSpeedBytesPerSec) + "/s")
                }
                if (isP2pStream) {
                    StatRow("Modo P2P:", "Ativo")
                    StatRow("Peers / Seeds:", "$p2pPeers / $p2pSeeds")
                }

                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.12f))
                )

                // 4. System & Memory Stats
                Text(
                    text = "SISTEMA & MEMÓRIA",
                    style = TextStyle(
                        fontFamily = AppFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = Color(0xFFF472B6)
                    )
                )

                val runtime = Runtime.getRuntime()
                val usedMem = runtime.totalMemory() - runtime.freeMemory()
                val maxMem = runtime.maxMemory()
                val arch = if (Build.SUPPORTED_ABIS.any { it.contains("64", ignoreCase = true) }) "64-bit" else "32-bit"

                StatRow("Arquitetura:", arch)
                StatRow("ABIs:", Build.SUPPORTED_ABIS.firstOrNull() ?: "-")
                StatRow("Heap do App:", "${formatBytes(usedMem)} / ${formatBytes(maxMem)}")
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.US, "%.2f GB", gb)
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = Color.White.copy(alpha = 0.65f)
            )
        )
        Text(
            text = value,
            style = TextStyle(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                color = Color.White
            )
        )
    }
}
