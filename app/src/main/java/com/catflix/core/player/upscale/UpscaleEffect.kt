package com.catflix.core.player.upscale

import android.content.Context
import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.first

/**
 * Efeito de upscaling em tempo real: o frame é renderizado numa textura do
 * tamanho da tela física do aparelho e reamostrado com o algoritmo de [mode]
 * (bicúbico, Lanczos-3, Spline36, CAS Saimo ou FSR).
 *
 * O alvo ([targetWidth] x [targetHeight]) deve vir de [physicalDisplaySize].
 * Quando a fonte já é maior que o alvo, o frame passa sem redimensionar.
 */
@UnstableApi
class UpscaleEffect(
    private val mode: UpscaleMode,
    private val targetWidth: Int,
    private val targetHeight: Int
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return when (mode) {
            UpscaleMode.FSR -> FsrShaderProgram(context, targetWidth, targetHeight)
            UpscaleMode.CAS_SAIMO -> CasSaimoShaderProgram(
                context = context,
                targetWidth = targetWidth,
                targetHeight = targetHeight,
                intensidade = CAS_INTENSITY,
                ultra4k = targetHeight >= ULTRA_4K_HEIGHT
            )
            else -> UpscaleShaderProgram(
                context = context,
                targetWidth = targetWidth,
                targetHeight = targetHeight,
                modeIdentificador = modeIdentificador(mode)
            )
        }
    }

    companion object {
        /** Intensidade do CAS. 1.0 = sharpen máximo com anti-halo do shader. */
        const val CAS_INTENSITY = 1.0f

        /** A partir desta altura de tela, o CAS entra no modo 4K (mais forte). */
        private const val ULTRA_4K_HEIGHT = 2000

        private fun modeIdentificador(mode: UpscaleMode): Float = when (mode) {
            UpscaleMode.BICUBIC -> 2f
            UpscaleMode.LANCZOS3 -> 5f
            UpscaleMode.SPLINE36 -> 7f
            else -> 2f
        }
    }
}

/**
 * Lista de efeitos de vídeo a aplicar no player para o [mode] escolhido.
 * Retorna lista vazia quando o upscaling está desligado, para que o player
 * siga renderizando direto na superfície (sem custo de GPU).
 */
@UnstableApi
fun buildUpscaleEffects(
    mode: UpscaleMode,
    targetWidth: Int,
    targetHeight: Int
): List<Effect> {
    if (!mode.isEnabled) return emptyList()
    return listOf(UpscaleEffect(mode, targetWidth, targetHeight))
}

/**
 * Lê a preferência de upscaling e aplica os efeitos no [player].
 *
 * Chamado logo após a criação do ExoPlayer, tanto no player de filmes/séries
 * (`PlayerViewModel`) quanto no ao vivo (`LiveViewModel`). Qualquer falha
 * (preferência corrompida, GPU sem suporte a efeitos GL) é registrada e
 * ignorada — o vídeo continua tocando na resolução original em vez de quebrar.
 */
@UnstableApi
fun readUpscaleMode(context: Context): UpscaleMode = runCatching {
    UpscaleMode.fromPreference(
        kotlinx.coroutines.runBlocking {
            com.catflix.data.preferences.PreferencesRepository
                .getInstance(context)
                .videoUpscaleMode
                .first()
        }
    )
}.getOrDefault(UpscaleMode.OFF)

/**
 * Aplica [mode] diretamente ao [player], permitindo alternar o algoritmo sem
 * recriar o player. Retorna `true` quando os efeitos foram aplicados (ou
 * removidos, no caso de [UpscaleMode.OFF]) com sucesso.
 */
@UnstableApi
fun applyUpscaleModeToPlayer(context: Context, player: ExoPlayer, mode: UpscaleMode): Boolean {
    return runCatching {
        val display = physicalDisplaySize(context)
        player.setVideoEffects(
            buildUpscaleEffects(
                mode = mode,
                targetWidth = display.width,
                targetHeight = display.height
            )
        )
        android.util.Log.i("Upscale", "Modo: ${mode.prefValue} -> ${display.width}x${display.height}")
        true
    }.onFailure {
        android.util.Log.w("Upscale", "Upscaling indisponível: ${it.message}")
    }.getOrDefault(false)
}

@UnstableApi
fun applyUpscaleToPlayer(context: Context, player: ExoPlayer) {
    val mode = readUpscaleMode(context)
    if (!mode.isEnabled) return
    applyUpscaleModeToPlayer(context, player, mode)
}
