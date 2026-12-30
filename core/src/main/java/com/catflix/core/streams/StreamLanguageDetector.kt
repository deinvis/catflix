package com.catflix.core.streams

import java.net.URLDecoder
import java.util.Locale

/**
 * Sinal de audio PT-BR encontrado nos metadados de uma fonte individual.
 *
 * Um addon marcado como "pode ter conteudo dublado" (ex.: Torrentio, Sessao Fechada)
 * NAO garante que todos os seus resultados sejam dublados. Por isso a decisao final
 * de prioridade/filtro e tomada por stream, a partir de codigos, palavras e bandeiras.
 */
enum class PtBrSignal {
    /** Metadados citam explicitamente PT-BR / portugues / dublado / dual / bandeira BR. */
    EXPLICIT,

    /** Metadados citam outro idioma (eng, en, fra, fr, bandeira UK/EUA, etc.) sem citar PT. */
    FOREIGN,

    /** Nenhuma pista de idioma nos metadados. */
    UNKNOWN
}

/**
 * Reconhece idiomas em metadados de streams: codigos ISO-639-1/3 (pt, ptbr, pt-BR, por,
 * eng, en, fra, fr, esp, es, jpn, ja...), palavras (dublado, portugues, english...),
 * tokens de cena (DUAL, MULTI) e bandeiras Unicode (BR, PT, UK, EUA, FR, DE, IT, JP...).
 *
 * Nao usa substring solta: "en" nao casa com "open"/"seen" e "br" nao casa com "BRRip".
 */
object StreamLanguageDetector {

    private val FLAG_LANGUAGES: Map<String, String> = mapOf(
        "\uD83C\uDDE7\uD83C\uDDF7" to "pt", // Brazil
        "\uD83C\uDDF5\uD83C\uDDF9" to "pt", // Portugal
        "\uD83C\uDDEC\uD83C\uDDE7" to "en", // UK
        "\uD83C\uDDFA\uD83C\uDDF8" to "en", // US
        "\uD83C\uDDE8\uD83C\uDDE6" to "en", // Canada
        "\uD83C\uDDE6\uD83C\uDDFA" to "en", // Australia
        "\uD83C\uDDEE\uD83C\uDDEA" to "en", // Ireland
        "\uD83C\uDDEA\uD83C\uDDF8" to "es", // Spain
        "\uD83C\uDDF2\uD83C\uDDFD" to "es", // Mexico
        "\uD83C\uDDE6\uD83C\uDDF7" to "es", // Argentina
        "\uD83C\uDDE8\uD83C\uDDF4" to "es", // Colombia
        "\uD83C\uDDE8\uD83C\uDDE9" to "es", // Chile
        "\uD83C\uDDF0\uD83C\uDDF2" to "es", // Peru
        "\uD83C\uDDEB\uD83C\uDDF7" to "fr", // France
        "\uD83C\uDDE9\uD83C\uDDEA" to "de", // Germany
        "\uD83C\uDDE6\uD83C\uDDF9" to "de", // Austria
        "\uD83C\uDDE8\uD83C\uDDED" to "de", // Switzerland
        "\uD83C\uDDEE\uD83C\uDDF9" to "it", // Italy
        "\uD83C\uDDEF\uD83C\uDDF5" to "ja", // Japan
        "\uD83C\uDDF0\uD83C\uDDF7" to "kr", // South Korea
        "\uD83C\uDDF7\uD83C\uDDFA" to "ru", // Russia
        "\uD83C\uDDE8\uD83C\uDDF3" to "zh", // China
        "\uD83C\uDDF9\uD83C\uDDF9" to "zh", // Taiwan
        "\uD83C\uDDEE\uD83C\uDDF3" to "hi", // India
        "\uD83C\uDDE6\uD83C\uDDE8" to "ar", // UAE
        "\uD83C\uDDF8\uD83C\uDDE6" to "ar", // Saudi Arabia
        "\uD83C\uDDF9\uD83C\uDDF1" to "tr", // Turkey
        "\uD83C\uDDF5\uD83C\uDDF1" to "pl", // Poland
        "\uD83C\uDDF3\uD83C\uDDF1" to "nl", // Netherlands
        "\uD83C\uDDF8\uD83C\uDDEA" to "se", // Sweden
        "\uD83C\uDDE9\uD83C\uDDF0" to "dk", // Denmark
        "\uD83C\uDDF3\uD83C\uDDF4" to "no", // Norway
        "\uD83C\uDDEB\uD83C\uDDEE" to "fi", // Finland
        "\uD83C\uDDF0\uD83C\uDDE7" to "th", // Thailand
        "\uD83C\uDDFB\uD83C\uDDF3" to "vi", // Vietnam
        "\uD83C\uDDEE\uD83C\uDDE9" to "id"  // Indonesia
    )

    private val TOKEN_LANGUAGES: Map<String, String> = buildMap {
        // Nao inclui "dub"/"dual"/"multi"/"leg": "ENG DUB", "MULTI" e "LEG" nao provam
        // audio PT-BR. Para torrents, so marcas explicitas de BR/PT/dublado contam.
        val pt = listOf(
            "pt", "pt-br", "pt_br", "ptbr", "ptb", "por", "pob", "pb", "br", "bra",
            "brazil", "brasil", "brasileiro", "brasileira", "portugues", "portuguese",
            "dublado", "dublagem", "dobra", "dobrado", "dobragem"
        )
        val en = listOf("en", "eng", "english", "en-us", "en-gb", "en-au", "us", "uk", "gb", "usa")
        val es = listOf("es", "esp", "spa", "spanish", "es-es", "espanol", "espa\u00f1ol", "lat", "latino", "castellano")
        val fr = listOf("fr", "fra", "fre", "french", "fr-fr", "francais", "fran\u00e7ais", "vostfr")
        val de = listOf("de", "deu", "ger", "german", "de-de", "deutsch")
        val it = listOf("it", "ita", "italian", "it-it", "italiano")
        val ja = listOf("ja", "jpn", "japanese", "japones", "japon\u00eas")
        val ko = listOf("ko", "kor", "korean")
        val ru = listOf("ru", "rus", "russian")
        val zh = listOf("zh", "chi", "zho", "chinese", "mandarin")
        val hi = listOf("hi", "hin", "hindi")
        val ar = listOf("ar", "ara", "arabic")
        val tr = listOf("tr", "tur", "turkish")
        val pl = listOf("pl", "pol", "polish")
        val nl = listOf("nl", "dut", "nld", "dutch")
        val th = listOf("th", "tha", "thai")
        val vi = listOf("vi", "vie", "vietnamese")
        val id = listOf("id", "ind", "indonesian")
        val ta = listOf("ta", "tam", "tamil")
        val te = listOf("te", "tel", "telugu")

        listOf(
            "pt" to pt, "en" to en, "es" to es, "fr" to fr, "de" to de, "it" to it,
            "ja" to ja, "ko" to ko, "ru" to ru, "zh" to zh, "hi" to hi, "ar" to ar,
            "tr" to tr, "pl" to pl, "nl" to nl, "th" to th, "vi" to vi, "id" to id,
            "ta" to ta, "te" to te
        ).forEach { (lang, words) -> words.forEach { put(it, lang) } }
    }

    /** Separadores tipicos de release: [PT-BR], (ENG), /en/, pt|br, DUAL.PT, etc. */
    private val TOKEN_REGEX = Regex("""[a-z\u00c0-\u024f]+(?:[-_][a-z\u00c0-\u024f]+)*""")

    private val LANG_QUERY_KEYS = setOf("lang", "language", "audio", "dub", "idioma", "langs", "audios")

    /** Idiomas explicitamente declarados nos metadados fornecidos. */
    fun detectLanguages(vararg parts: String?): Set<String> {
        val text = parts.filterNot { it.isNullOrBlank() }.joinToString(" ")
        if (text.isBlank()) return emptySet()
        val found = linkedSetOf<String>()
        FLAG_LANGUAGES.forEach { (flag, lang) ->
            if (text.contains(flag)) found.add(lang)
        }
        TOKEN_REGEX.findAll(text.lowercase(Locale.US)).forEach { match ->
            TOKEN_LANGUAGES[match.value]?.let { found.add(it) }
        }
        return found
    }

    /** Sinal PT-BR de uma fonte, dado o conjunto de idiomas detectados. */
    fun ptBrSignal(languages: Set<String>): PtBrSignal = when {
        "pt" in languages -> PtBrSignal.EXPLICIT
        languages.isNotEmpty() -> PtBrSignal.FOREIGN
        else -> PtBrSignal.UNKNOWN
    }

    fun ptBrSignal(vararg parts: String?): PtBrSignal = ptBrSignal(detectLanguages(*parts))

    /** `true` se os metadados declaram explicitamente o idioma pedido ("pt", "en", ...). */
    fun hasLanguageTag(languages: Set<String>, code: String): Boolean {
        val normalized = TOKEN_LANGUAGES[code.trim().lowercase(Locale.US)] ?: code.trim().lowercase(Locale.US)
        return normalized in languages
    }

    /**
     * Extrai apenas pistas explicitas de idioma de uma URL (parametros lang/audio/dub e
     * segmentos de path que sao codigos puros), sem expor o resto da URL a falsos positivos.
     */
    fun extractUrlLanguageHints(url: String?): String {
        if (url.isNullOrBlank()) return ""
        val hints = mutableListOf<String>()
        val query = url.substringAfter('?', "").substringBefore('#')
        for (param in query.split('&')) {
            val key = param.substringBefore('=').lowercase(Locale.US)
            if (key in LANG_QUERY_KEYS) {
                val value = param.substringAfter('=', "")
                hints.add(decodeSafe(value))
            }
        }
        val path = url.substringBefore('?').substringBefore('#')
        for (segment in path.split('/', '_', '.', '-')) {
            val clean = segment.lowercase(Locale.US)
            if (clean in TOKEN_LANGUAGES) hints.add(clean)
        }
        return hints.joinToString(" ")
    }

    private fun decodeSafe(value: String): String =
        try { URLDecoder.decode(value, "UTF-8") } catch (_: Throwable) { value }
}
