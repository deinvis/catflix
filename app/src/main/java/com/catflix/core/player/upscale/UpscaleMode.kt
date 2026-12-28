package com.catflix.core.player.upscale

/**
 * Algoritmo de upscaling aplicado à reprodução. Todos, exceto [OFF], reamostram
 * o frame numa textura de saída do tamanho da tela física do aparelho.
 *
 * O objetivo é converter conteúdo de baixa resolução (ex.: 480p) para a
 * resolução nativa do display (1080p/1440p/4K) com qualidade melhor do que o
 * escalonamento bilinear padrão do player.
 *
 *  - [BICUBIC]: Catmull-Rom 4x4 — mais nítido que o bilinear, bom padrão.
 *  - [LANCZOS3]: kernel Lanczos-3 de 6x6 — máximo de nitidez sem ringing.
 *  - [SPLINE36]: spline 6x6 do mpv — qualidade próxima do Lanczos, mais suave.
 *  - [CAS_SAIMO]: CAS (Contrast Adaptive Sharpening) sobre luminância Rec.709,
 *    com noise gate e trava anti-halo — melhor para IPTV/baixa qualidade.
 *  - [FSR]: FidelityFX Super Resolution 1.0 (EASU + RCAS) em tempo real.
 */
enum class UpscaleMode(val prefValue: String) {
    OFF("off"),
    BICUBIC("bicubic"),
    LANCZOS3("lanczos3"),
    SPLINE36("spline36"),
    CAS_SAIMO("cas_saimo"),
    FSR("fsr");

    val isEnabled: Boolean get() = this != OFF

    companion object {
        fun fromPreference(value: String?): UpscaleMode = when (value?.trim()?.lowercase()) {
            "bicubic" -> BICUBIC
            "lanczos3", "lanczos" -> LANCZOS3
            "spline36", "spline" -> SPLINE36
            "cas_saimo", "cas" -> CAS_SAIMO
            "fsr" -> FSR
            else -> OFF
        }
    }
}
