package com.catflix.core.live

import java.text.Normalizer
import java.util.Locale

/** Nome de canal decomposto: marca, região (UF), qualidade e país. */
data class ChannelParts(
    val name: String,
    val region: String? = null,
    val quality: String? = null,
    val country: String? = null
) {
    /** Rótulo para o seletor de variantes do mesmo canal. */
    val variantLabel: String
        get() = listOfNotNull(region, quality).joinToString(" - ").ifBlank { "Padrão" }
}

/**
 * Lê nomes de canais como chegam das listas IPTV e dos guias XMLTV.
 *
 * Uma regra só para as duas fontes: tira ruído (qualidade, codec, tags de
 * áudio, decoração) e identifica a região do canal. A região **continua no
 * nome** — `GLOBO RJ` e `GLOBO SP` são canais diferentes —, mas é normalizada
 * para casar grafias (`Globo SP` ≡ `Globo São Paulo`).
 *
 * Formas reconhecidas:
 * - `A&E FHD H265`, `ESPN 1 SD`, `Canal Brasil HD`   → qualidade/codec no fim
 * - `AXN FHD [L]`, `Telecine (HD)`                   → ruído entre marcadores
 * - `BAND SP FHD`, `SBT RS`, `Globo São Paulo`       → UF ou estado por extenso
 * - `Globo RJ: Rio de Janeiro FHD`                   → UF antes dos dois-pontos
 * - `São Paulo/SP Record News`                       → prefixo do guia (descartado)
 * - `AR: ESPN 1`                                     → país explícito
 * - `RedeTV!`, `#E!`, `+sbt kids`, `Telecine²`       → decoração e ruído
 */
object ChannelName {

    private val UFS = setOf(
        "AC", "AL", "AP", "AM", "BA", "CE", "DF", "ES", "GO", "MA", "MT", "MS",
        "MG", "PA", "PB", "PR", "PE", "PI", "RJ", "RN", "RS", "RO", "RR",
        "SC", "SP", "SE", "TO"
    )

    /**
     * Estados escritos por extenso, mais longos primeiro para que
     * `mato grosso do sul` ganhe de `mato grosso`.
     *
     * Só os de duas ou mais palavras entram: `TV Bahia`, `RPC Paraná` e afins
     * usam o nome do estado como marca, e não como localização.
     */
    private val STATES = listOf(
        "mato grosso do sul" to "MS",
        "rio grande do norte" to "RN",
        "rio grande do sul" to "RS",
        "espirito santo" to "ES",
        "distrito federal" to "DF",
        "mato grosso" to "MT",
        "minas gerais" to "MG",
        "rio de janeiro" to "RJ",
        "santa catarina" to "SC",
        "sao paulo" to "SP"
    ).map { normalizeWord(it.first) to it.second }
        .sortedByDescending { (phrase, _) -> phrase.count { c -> c == ' ' } }

    /** Conteúdo de `[]`/`()` que é ruído e não parte do nome. */
    private val NOISE_IN_BRACKETS = Regex(
        "^(?:4k|8k|uhd|fhd|hd|sd|h\\.? ?26[45]|hevc|avc|hdr10?|\\d{3,4}[pi]|" +
            "l|leg|legendado|dub|dublado|multi|nacional|pt-br|eng|" +
            "jogos?|esportes?|ao vivo|aovivo|espelho|mirror|backup|antiga.*)$",
        RegexOption.IGNORE_CASE
    )

    private val BRACKETED = Regex("""[\[(]([^\])]{0,30})[\])]""")
    private val QUALITY = Regex(
        """\b(?:4k|8k|uhd|fhd|hd|sd|h\.? ?26[45]|hevc|avc|hdr10?|\d{3,4}[pi])\b""",
        RegexOption.IGNORE_CASE
    )
    private val SUPERSCRIPTS = Regex("[\u00B2\u00B3\u00B9\u2070-\u2089]")
    private val SEPARATORS = Regex("""[._|/\\]+""")
    private val DECORATION = Regex("""^[#*+]+|!+""")
    private val COUNTRY_PREFIX = Regex("""^([A-Za-z]{2})\s*:\s*""")
    private val CITY_PREFIX = Regex("""^\s*[^/:]{2,40}/\s*([A-Z]{2})\s+""")
    private val SPACE = Regex("""\s+""")

    private val LEADING_WORDS = setOf("tv", "rede")
    private val TRAILING_WORDS = setOf("tv", "rede", "channel", "canal")

    fun parts(raw: String): ChannelParts {
        var s = raw.trim()

        // "São Paulo/SP " na frente é endereço do guia, não parte da marca.
        CITY_PREFIX.find(s)?.let { s = s.substring(it.range.last + 1) }

        s = SUPERSCRIPTS.replace(s, " ")
        s = SEPARATORS.replace(s, " ")
        s = BRACKETED.replace(s) { match ->
            if (NOISE_IN_BRACKETS.matches(match.groupValues[1].trim())) " " else match.value
        }
        s = DECORATION.replace(s, "")

        var country: String? = null
        COUNTRY_PREFIX.find(s)?.let { match ->
            country = match.groupValues[1].uppercase(Locale.ROOT)
            s = s.substring(match.range.last + 1)
        }

        // Qualidade/codec sai do nome, mas vira rótulo da variante. Antes dos
        // dois-pontos, porque pode vir depois da afiliada ("Globo RJ: ... FHD").
        val quality = QUALITY.find(s)?.value?.uppercase(Locale.ROOT)?.replace(" ", "")
        s = QUALITY.replace(s, " ")

        // Depois dos dois-pontos vem afiliada/cidade.
        s = s.substringBefore(':')
        s = SPACE.replace(s, " ").trim().trimEnd(',', '-', ':')

        return ChannelParts(
            name = s.ifBlank { raw.trim() },
            region = findRegion(s),
            quality = quality,
            country = country
        )
    }

    /**
     * Nome para exibir e gravar: sempre em caixa alta, como o resto das telas
     * de canais usam. A identidade interna é que normaliza caixa e acento.
     */
    fun display(raw: String): String = parts(raw).name.uppercase(Locale.ROOT)

    /**
     * Chave de identidade para casar playlist e guia:
     *
     * - região e qualidade não separam grafias (`Globo SP` ≡ `Globo São Paulo`,
     *   `Globo HD` ≡ `Globo 4K`), mas separam estados diferentes
     *   (`Globo RJ` ≠ `Globo SP`);
     * - o país separa (`ESPN` ≠ `ESPN Argentina`).
     */
    fun identity(raw: String): String {
        val p = parts(raw)
        return buildString {
            p.country?.let { append(it).append('|') }
            append(brandKey(p.name))
            p.region?.let { append('|').append(it) }
        }
    }

    /**
     * Marca sem região: `Globo SP`, `Globo São Paulo` e `TV Globo` caem na mesma
     * base. É o que permite decidir depois se duas grafias são o mesmo canal.
     */
    fun baseKey(raw: String): String {
        val p = parts(raw)
        return buildString {
            p.country?.let { append(it).append('|') }
            append(brandKey(p.name))
        }
    }

    /**
     * Texto para comparar nomes entre fontes: sem acento e minúsculo.
     *
     * Com [expandStates], estados por extenso viram UF (`Globo São Paulo` →
     * `globo sp`), que é a grafia das chaves do guia. Sem isso, o texto
     * continua literal (`Globo Rio de Janeiro`), útil para as chaves que usam
     * o nome longo (`globo-rio-de-janeiro`).
     */
    fun matchText(raw: String, expandStates: Boolean = true): String {
        val text = stripAccents(raw)
        if (!expandStates) return text
        var out = text
        for ((phrase, uf) in STATES) {
            out = out.replace(Regex("""\b${Regex.escape(phrase)}\b"""), uf.lowercase(Locale.ROOT))
        }
        return out
    }

    /** Só letras e dígitos, sem acento nem caixa. */
    fun slug(raw: String): String =
        stripAccents(raw)
            .replace("&", "e")
            .replace("+", "plus")
            .filter { it.isLetterOrDigit() }

    // ── Região ────────────────────────────────────────────────────────────

    /** Primeira UF (sigla) ou estado por extenso encontrado no nome. */
    private fun findRegion(text: String): String? {
        val words = text.split(SPACE).filter { it.isNotBlank() }
        for (index in words.indices) {
            if (isUf(words[index])) return words[index].uppercase(Locale.ROOT)
            stateAt(words, index)?.let { return it.second }
        }
        return null
    }

    private fun isUf(word: String) = word.uppercase(Locale.ROOT) in UFS

    /**
     * Estado por extenso começando em [index]: devolve o índice seguinte e a
     * UF, ou `null` quando não bate.
     */
    private fun stateAt(words: List<String>, index: Int): Pair<Int, String>? {
        for ((phrase, uf) in STATES) {
            val parts = phrase.split(' ')
            if (index + parts.size > words.size) continue
            val matches = parts.indices.all { offset ->
                normalizeWord(words[index + offset]) == parts[offset]
            }
            if (matches) return (index + parts.size) to uf
        }
        return null
    }

    // ── Marca ─────────────────────────────────────────────────────────────

    /**
     * Chave da marca: remove região, palavras genéricas (`TV`, `Rede`,
     * `Channel`) e normaliza o resto. Uma tabela de aliases não é necessária —
     * "TV Globo" e "Globo" caem na mesma chave por construção.
     */
    private fun brandKey(name: String): String {
        val words = name.split(SPACE).filter { it.isNotBlank() }
        val kept = mutableListOf<String>()
        var index = 0
        while (index < words.size) {
            if (isUf(words[index])) {
                index++
                continue
            }
            val state = stateAt(words, index)
            if (state != null) {
                index = state.first
                continue
            }
            kept += words[index]
            index++
        }

        val trimmed = kept
            .dropWhile { it.lowercase(Locale.ROOT) in LEADING_WORDS }
            .dropLastWhile { it.lowercase(Locale.ROOT) in TRAILING_WORDS }
        return slug((trimmed.ifEmpty { kept }).joinToString(" "))
    }

    // ── Texto ─────────────────────────────────────────────────────────────

    /** Minúsculas e sem acento. */
    private fun normalizeWord(word: String): String = stripAccents(word)

    /** Minúsculas, sem acento e sem caracteres combinantes. */
    private fun stripAccents(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD)
            .filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
            .lowercase(Locale.ROOT)
}
