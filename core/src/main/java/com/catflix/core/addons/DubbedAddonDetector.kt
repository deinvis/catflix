package com.catflix.core.addons

/**
 * Detecção automática de addons que entregam conteúdo dublado em PT-BR.
 *
 * O Stremio não padroniza metadados de áudio no manifesto, então a única pista confiável
 * é o nome/descrição do addon. Usuários preferem dublado e não querem escolher a fonte
 * manualmente a cada título, por isso o addon é pré-marcado e pode ser corrigido na UI.
 */
object DubbedAddonDetector {

    /** Termos explícitos de dublagem. Buscados em nome + descrição. */
    private val DUBBED_KEYWORDS: List<String> = listOf(
        "dublado",
        "dublad",
        "dublagem",
        "duble",
        "dobragem",
        "dobrado",
        "froststream",
        "pt-br dublado",
        "ptbr dublado"
    )

    /** Termos regionais que indicam catálogo brasileiro. */
    private val BRAZIL_KEYWORDS: List<String> = listOf(
        "brasil",
        "brasileir",
        "nacional",
        "portugues",
        "português",
        "pt-br",
        "pt_br",
        "ptbr"
    )

    /** Sinais de que o addon é legendado, não dublado. */
    private val SUBTITLED_KEYWORDS: List<String> = listOf(
        "legendado",
        "legendas",
        "subtitles",
        "subtitled"
    )

    /**
     * Retorna `true` quando o nome/descrição do addon indicam conteúdo dublado PT-BR.
     */
    fun detect(addon: ManagedAddon): Boolean {
        val manifest = addon.manifest
        return detect(manifest?.name ?: addon.userSetName, manifest?.description)
    }

    fun detect(name: String?, description: String?): Boolean {
        val haystack = listOfNotNull(name, description)
            .joinToString(" ")
            .lowercase()
            .trim()
        if (haystack.isEmpty()) return false

        val strongDub = DUBBED_KEYWORDS.any { haystack.contains(it) }
        val brazilSignal = BRAZIL_KEYWORDS.any { haystack.contains(it) }
        val subtitledSignal = SUBTITLED_KEYWORDS.any { haystack.contains(it) }

        if (strongDub) return true
        // "Brasil"/"PT-BR" só conta como dublado quando o addon não se anuncia como legendado.
        return brazilSignal && !subtitledSignal
    }

    /**
     * Aplica a detecção em um addon já instalado, preservando a escolha explícita do usuário.
     */
    fun withDetection(addon: ManagedAddon): ManagedAddon {
        val detected = detect(addon)
        return if (detected == addon.dubbedPtBrDetected) addon else addon.copy(dubbedPtBrDetected = detected)
    }
}
