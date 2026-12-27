package com.catflix.core.live

import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Tabelas do `guia.txt` do Saimo: qual chave de grade pertence a qual canal.
 *
 * O Saimo separa o guia em duas peças — a grade já montada (`epg.json`,
 * indexada por chave curta) e estas tabelas, que traduzem o nome do canal
 * para a chave. As tabelas cobrem as grafias que o catálogo usa
 * (`Band SP`, `Band Campinas`, `Globo Rio de Janeiro`), então a resolução
 * termina sempre em **uma** chave — é isso que impede dois blocos de
 * programação para o mesmo canal.
 */
data class GuideTables(
    val meuguia: Map<String, String> = emptyMap(),
    val guiadetv: Map<String, String> = emptyMap(),
    val alias: Map<String, String> = emptyMap(),
    val feeds: List<String> = emptyList(),
    val pluto: String? = null
) {
    val isEmpty: Boolean
        get() = meuguia.isEmpty() && guiadetv.isEmpty()
}

/**
 * Lê o guia no formato do Saimo.
 *
 * Tudo aqui é texto/JSON puro: baixar os arquivos é trabalho de quem chama.
 */
object SaimoGuide {

    /** Sufixos de qualidade que o Saimo descarta ao comparar nomes. */
    private val TRAILING_NOISE = setOf("hd", "sd", "fhd", "uhd", "4k", "br")

    private val COUNTRY_PREFIX = Regex("""^[A-Z]{2}\s*[-|]\s*""")

    /** `guia.txt`: linhas `tipo<TAB>nome<TAB>valor`. */
    fun tables(text: String): GuideTables {
        val meuguia = LinkedHashMap<String, String>()
        val guiadetv = LinkedHashMap<String, String>()
        val alias = LinkedHashMap<String, String>()
        val feeds = mutableListOf<String>()
        var pluto: String? = null

        for (line in text.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            val fields = trimmed.split('\t').map { it.trim() }
            val value = fields.getOrNull(2).orEmpty()
            if (value.isEmpty()) continue

            when (fields[0].lowercase(Locale.ROOT)) {
                "meuguia" -> meuguia[key(fields[1])] = value
                "guiadetv" -> guiadetv[key(fields[1])] = value
                "alias" -> alias[key(fields[1])] = key(value)
                "feed" -> if (value.startsWith("http")) feeds += value
                "pluto" -> if (pluto == null && value.startsWith("http")) pluto = value
            }
        }

        return GuideTables(meuguia, guiadetv, alias, feeds, pluto)
    }

    /**
     * `epg.json` (ou `epg-leve.json`): `{"g": {chave: [[inicio, fim, titulo, descricao]]}}`.
     *
     * `g` traz a grade normal e `m` a do meuguia.tv; as duas são lidas no mesmo
     * mapa porque as chaves de cada uma são procuradas separadamente.
     * Horários vêm em segundos e viram milissegundos.
     */
    fun schedule(json: String): Map<String, List<EpgProgram>> {
        val root = runCatching { Json.parseToJsonElement(json).jsonObject }.getOrNull() ?: return emptyMap()
        val out = LinkedHashMap<String, MutableList<EpgProgram>>()

        for (field in listOf("g", "m")) {
            val block = root[field] as? JsonObject ?: continue
            for ((channelKey, rows) in block) {
                val target = out.getOrPut(channelKey) { mutableListOf() }
                for (row in rows as? JsonArray ?: continue) {
                    val cells = row as? JsonArray ?: continue
                    val start = cells.getOrNull(0)?.jsonPrimitive?.longOrNull ?: continue
                    val stop = cells.getOrNull(1)?.jsonPrimitive?.longOrNull ?: continue
                    val title = cells.getOrNull(2)?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    if (title.isEmpty() || stop <= start) continue
                    target += EpgProgram(
                        channelId = channelKey,
                        title = title,
                        startMillis = start * 1000,
                        stopMillis = stop * 1000,
                        description = cells.getOrNull(3)?.jsonPrimitive?.contentOrNull?.trim()?.ifBlank { null }
                    )
                }
            }
        }

        return out.mapValues { (_, programs) ->
            programs.distinctBy { it.startMillis to it.title }.sortedBy { it.startMillis }
        }
    }

    /** Junta as tabelas e a grade numa consulta só. */
    fun index(tables: GuideTables, schedule: Map<String, List<EpgProgram>>): GuideIndex =
        GuideIndex(tables, schedule)

    /** Chave de comparação igual à do Saimo: sem acento, minúscula, só letras e números. */
    fun key(raw: String): String = normalize(decodeEntities(raw).replace(COUNTRY_PREFIX, ""), expandStates = true)

    /**
     * A mesma chave, mas com o estado por extenso preservado
     * (`globo rio de janeiro`). Algumas grades usam o nome longo na chave.
     */
    fun longKey(raw: String): String = normalize(decodeEntities(raw).replace(COUNTRY_PREFIX, ""), expandStates = false)

    private fun normalize(raw: String, expandStates: Boolean): String {
        val stripped = ChannelName.matchText(raw, expandStates)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()

        val words = stripped.split(' ').filter { it.isNotEmpty() }.toMutableList()
        while (words.size > 1 && words.last() in TRAILING_NOISE) words.removeAt(words.lastIndex)
        return words.joinToString(" ")
    }

    /** Entidades XML comuns nos nomes de canal (`A&amp;E`). */
    private fun decodeEntities(value: String): String {
        if ('&' !in value) return value
        return value
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
    }
}

/**
 * Resolve a programação de um canal.
 *
 * A ordem de tentativa é a mesma do app oficial: tabela do guiadetv, tabela do
 * meuguia.tv, nome direto na grade e, por último, o apelido (`alias`) antes de
 * repetir as buscas. A primeira que devolver programas vence — o canal nunca
 * recebe dois blocos.
 */
class GuideIndex(
    private val tables: GuideTables,
    private val schedule: Map<String, List<EpgProgram>>
) : GuideLookup {

    val channelCount: Int get() = schedule.size

    override fun programsFor(name: String): List<EpgProgram> {
        for (candidate in candidates(name)) {
            val hit = schedule[candidate]
            if (!hit.isNullOrEmpty()) return hit
        }
        return emptyList()
    }

    /**
     * As chaves cruas da grade (`globo-sp`, `band`) não são nomes de canal, e
     * quem chama precisa do nome para decidir se o canal já existe. Por isso o
     * index só declara o que sabe nomear — o resto entra pelo catálogo.
     */
    override fun declared(): List<Pair<String, List<EpgProgram>>> = emptyList()

    /** Chaves que podem representar [name], em ordem de preferência. */
    private fun candidates(name: String): List<String> {
        val direct = SaimoGuide.key(name)
        val long = SaimoGuide.longKey(name)
        val alias = listOfNotNull(tables.alias[direct], tables.alias[long])
        val entries = (listOf(direct, long) + alias).distinct()

        val out = LinkedHashSet<String>()
        for (entry in entries) {
            tables.guiadetv[entry]?.let(out::add)
            tables.meuguia[entry]?.let(out::add)
        }
        // Por último as chaves grafadas como o nome (`globo-rio-de-janeiro`),
        // para as grades que não passam por tabela nenhuma.
        for (entry in entries) out += entry.replace(' ', '-')
        return out.toList()
    }
}
