package com.catflix.ui.player

import com.catflix.core.streams.PtBrSignal
import com.catflix.core.streams.StreamLanguageDetector
import java.util.Locale

/**
 * Metadados de idioma de uma fonte individual, sem usar o nome do addon como prova.
 *
 * Addons como Torrentio e Sessao Fechada PODEM devolver conteudo dublado, mas tambem
 * devolvem releases em ingles/other. O nome do addon serve apenas como dica fraca
 * quando o stream nao declara idioma algum — nunca para superar um "eng"/"EN"/bandeira.
 */
object StreamLanguageMetadata {

    /** Idiomas declarados pelo proprio stream (badges, titulo, descricao, tags, URL). */
    fun languages(opt: ServerSourceOption): Set<String> =
        StreamLanguageDetector.detectLanguages(
            opt.languageBadge,
            opt.audioBadge,
            opt.description,
            opt.label,
            opt.serverName,
            opt.technicalTags.joinToString(" "),
            StreamLanguageDetector.extractUrlLanguageHints(opt.streamSource.url)
        )

    fun ptBrSignal(opt: ServerSourceOption): PtBrSignal =
        StreamLanguageDetector.ptBrSignal(languages(opt))

    fun isFromDubbedAddon(opt: ServerSourceOption, dubbedKeys: Set<String>): Boolean {
        if (dubbedKeys.isEmpty()) return false
        val keys = dubbedKeys.map { it.trim().lowercase(Locale.US) }.filter { it.isNotBlank() }
        return opt.addonNames.any { name ->
            val normalized = name.trim().lowercase(Locale.US)
            normalized.isNotBlank() && keys.any { key ->
                normalized.contains(key) || key.contains(normalized)
            }
        }
    }

    private val DUBBED_RULE_CATEGORIES = setOf("dubbed", "dub", "pt", "pt-br", "por")

    /** Regra manual do usuario ("palavra-chave:categoria") tem prioridade sobre a heuristica. */
    private fun userRuleCategory(opt: ServerSourceOption, userRules: String): String? {
        if (userRules.isBlank()) return null
        val combined = "${opt.serverName} ${opt.description.orEmpty()} ${opt.label} " +
            opt.addonNames.joinToString(" ")
        val lower = combined.lowercase(Locale.US)
        for (rule in userRules.split(',')) {
            val parts = rule.split(':')
            if (parts.size == 2) {
                val keyword = parts[0].trim().lowercase(Locale.US)
                val category = parts[1].trim().lowercase(Locale.US)
                if (keyword.isNotBlank() && lower.contains(keyword)) return category
            }
        }
        return null
    }

    /**
     * Ordem de preferencia para quem quer audio dublado PT-BR (menor = melhor):
     *  0 -> explicito PT-BR / dublado / dual / bandeira BR (ou regra manual "dubbed")
     *  1 -> sem idioma declarado, de addon marcado como dublado (dica fraca; torrents nao entram)
     *  2 -> sem idioma declarado, de addon nao marcado
     *  3 -> explicito outro idioma (eng, en, fra, bandeira UK/EUA...) ou regra "subtitled"
     */
    fun dubbedOrderRank(
        opt: ServerSourceOption,
        dubbedKeys: Set<String>,
        userRules: String = ""
    ): Int {
        userRuleCategory(opt, userRules)?.let { category ->
            return if (category in DUBBED_RULE_CATEGORIES) 0 else 3
        }
        return when (ptBrSignal(opt)) {
            PtBrSignal.EXPLICIT -> 0
            PtBrSignal.UNKNOWN -> when {
                !opt.isTorrent && isFromDubbedAddon(opt, dubbedKeys) -> 1
                else -> 2
            }
            PtBrSignal.FOREIGN -> 3
        }
    }

    /**
     * `true` quando a fonte deve aparecer no filtro "Portugues / Dublado".
     * Stream explicito em outro idioma nunca entra, mesmo vindo de addon marcado.
     * Torrent sem pista de BR/PT/dublado tambem fica de fora.
     */
    fun matchesPtBrFilter(
        opt: ServerSourceOption,
        dubbedKeys: Set<String>,
        userRules: String = ""
    ): Boolean {
        userRuleCategory(opt, userRules)?.let { category ->
            return category in DUBBED_RULE_CATEGORIES
        }
        return when (ptBrSignal(opt)) {
            PtBrSignal.EXPLICIT -> true
            PtBrSignal.FOREIGN -> false
            PtBrSignal.UNKNOWN -> !opt.isTorrent && isFromDubbedAddon(opt, dubbedKeys)
        }
    }
}
