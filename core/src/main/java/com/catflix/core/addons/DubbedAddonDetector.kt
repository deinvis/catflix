package com.catflix.core.addons

/**
 * Detecção automática de addons que entregam conteúdo dublado em PT-BR.
 *
 * O Stremio não padroniza metadados de áudio no manifesto, então a única pista confiável
 * é o nome/descrição do addon. Usuários preferem dublado e não querem escolher a fonte
 * manualmente a cada título, por isso o addon é pré-marcado e pode ser corrigido na UI.
 */
object DubbedAddonDetector {

    /** Termos explícitos de dublagem. Buscados em nome + descrição + URL de configuração. */
    private val DUBBED_KEYWORDS: List<String> = listOf(
        "dublado",
        "dublad",
        "dublagem",
        "duble",
        "dobragem",
        "dobrado",
        "froststream",
        "frost stream",
        "frost",
        "pt-br dublado",
        "ptbr dublado",
        // Configurações de addon que pedem áudio dublado explicitamente
        "alternativo=dublado",
        "audio=dublado"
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

    /**
     * Nomes de addons brasileiros/traduzidos que entregam stream em PT-BR mas não se
     * anunciam como "dublado" no manifesto. Servem apenas como pré-marca: o usuário
     * continua podendo desmarcar na tela de plugins.
     */
    private val KNOWN_BRAZILIAN_ADDONS: List<String> = listOf(
        "mico-leão",
        "mico-leao",
        "brazuca",
        "betor",
        "cinelivre",
        "cinetorrent",
        "diretoflix",
        "seedoca",
        "fenixflix",
        "pleiades",
        "sessão fechada",
        "sessao fechada",
        "animesfhd",
        "fastcine",
        "redecanais",
        "rede canais",
        "nuvibox",
        "cinebiel",
        "froststream",
        "frost stream"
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
        // Catálogos/metadados/legendas não entregam vídeo: nunca são "fonte de conteúdo dublado".
        if (manifest != null && !manifest.resources.any { it.name.equals("stream", ignoreCase = true) }) {
            return false
        }
        return detect(
            name = manifest?.name ?: addon.userSetName,
            description = manifest?.description,
            manifestUrl = addon.manifestUrl
        )
    }

    fun detect(name: String?, description: String?, manifestUrl: String? = null): Boolean {
        val haystack = listOfNotNull(name, description, manifestUrl?.decodeForHints())
            .joinToString(" ")
            .lowercase(java.util.Locale.US)
            .trim()
        if (haystack.isEmpty()) return false

        val strongDub = DUBBED_KEYWORDS.any { haystack.contains(it) }
        if (strongDub) return true

        val brazilSignal = BRAZIL_KEYWORDS.any { haystack.contains(it) }
        val subtitledSignal = SUBTITLED_KEYWORDS.any { haystack.contains(it) }
        // "Brasil"/"PT-BR" só conta como dublado quando o addon não se anuncia como legendado.
        if (brazilSignal && !subtitledSignal) return true

        // Addons brasileiros conhecidos, sem sinal contrário de legendado.
        return !subtitledSignal && KNOWN_BRAZILIAN_ADDONS.any { haystack.contains(it) }
    }

    /** URL de configuração costuma carregar JSON percent-encoded com o idioma escolhido. */
    private fun String.decodeForHints(): String =
        try { java.net.URLDecoder.decode(this, "UTF-8") } catch (_: Throwable) { this }

    /**
     * Aplica a detecção em um addon já instalado, preservando a escolha explícita do usuário.
     *
     * `dubbedPtBrDetected` e o override são persistidos no `addons.json`, então a marca
     * sobrevive a reinícios e não depende de recalcular a heurística a cada abertura.
     */
    fun withDetection(addon: ManagedAddon): ManagedAddon {
        val detected = detect(addon)
        return if (detected == addon.dubbedPtBrDetected) {
            addon
        } else {
            addon.copy(dubbedPtBrDetected = detected)
        }
    }
}
