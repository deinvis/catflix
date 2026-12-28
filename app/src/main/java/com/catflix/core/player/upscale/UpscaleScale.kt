package com.catflix.core.player.upscale

import android.content.Context
import android.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import kotlin.math.max
import kotlin.math.min

/**
 * Resolução física da tela em orientação paisagem, usada como alvo do upscaling.
 *
 * Vídeos são tipicamente em paisagem, então a maior dimensão vira a largura e a
 * menor a altura, independente da orientação atual do aparelho.
 *
 * Usa [Util.getCurrentDisplayModeSize] (modo físico atual) em vez de
 * `displayMetrics`, porque em TV Box com interface em 1080p e saída em 4K o
 * `displayMetrics` reporta 1080p e o upscaling nunca chegaria a 2160p.
 */
@UnstableApi
fun physicalDisplaySize(context: Context): Size {
    return runCatching {
        val current = Util.getCurrentDisplayModeSize(context)
        Size(max(current.x, current.y), min(current.x, current.y))
    }.getOrDefault(Size(1920, 1080))
}

/**
 * Fator de escala do upscaling.
 *
 * Só amplia: se a fonte já é maior ou igual à tela, o frame passa sem
 * redimensionar (`computeUpscaleScale` nunca retorna < 1). O `min` entre os
 * dois eixos preserva o aspect ratio da fonte.
 */
fun computeUpscaleScale(
    targetWidth: Int,
    targetHeight: Int,
    inputWidth: Int,
    inputHeight: Int
): Float {
    if (targetWidth <= 0 || targetHeight <= 0 || inputWidth <= 0 || inputHeight <= 0) return 1f
    val fit = minOf(
        targetWidth.toFloat() / inputWidth,
        targetHeight.toFloat() / inputHeight
    )
    return if (fit > 1f) fit else 1f
}
