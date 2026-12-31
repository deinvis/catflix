package com.catflix.core.live

import java.io.BufferedInputStream
import java.io.InputStream
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.zip.GZIPInputStream
import org.kxml2.io.KXmlParser
import org.xmlpull.v1.XmlPullParser

/**
 * Lê guias XMLTV (`<tv><channel/><programme/></tv>`).
 *
 * Usa kxml2 em vez de `android.util.Xml` para rodar também em testes de JVM.
 * Aceita gzip, porque os guias reais chegam comprimidos.
 *
 * O parser consome o stream conforme chega: nada de `readBytes()`. Um guia
 * brasileiro passa de 15 MB descomprimido e, com várias fontes apontando para
 * o mesmo arquivo, materializar o texto inteiro (e depois uma lista de
 * programas para cada cópia) estourava o heap do aparelho.
 *
 * [fromMillis]/[toMillis] descartam programas fora da janela que o app guarda;
 * eles são pulados sem virar objeto, o que reduz muito a memória nos guias
 * que trazem vários dias de grade.
 *
 * Os programas são anexados ao canal no fim: os guias não garantem que os
 * `<channel>` venham antes dos `<programme>`. Programas de canais ausentes do
 * arquivo são descartados.
 */
object XmltvGuide {

    /** Teto de segurança: guia malformado não pode virar consumo infinito. */
    private const val MAX_PROGRAMS = 400_000

    fun read(input: InputStream): List<EpgChannel> =
        read(input, Long.MIN_VALUE, Long.MAX_VALUE)

    /**
     * Lê o guia mantendo apenas os programas que **encostam** a janela
     * `fromMillis..toMillis` (inclusive nas pontas).
     */
    fun read(input: InputStream, fromMillis: Long, toMillis: Long): List<EpgChannel> {
        val channels = LinkedHashMap<String, EpgChannel>()
        val programmes = ArrayList<EpgProgram>()

        val parser = KXmlParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(uncompressed(input), null)
        }

        var event = parser.next()
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.name) {
                    "channel" -> parser.channel()?.let { channels[it.id] = it }
                    "programme" -> if (programmes.size < MAX_PROGRAMS) {
                        parser.programme(fromMillis, toMillis)?.let { programmes += it }
                    } else {
                        parser.skipChildren("programme")
                    }
                }
            }
            event = parser.next()
        }

        val schedule = programmes.groupBy { it.channelId }
        return channels.values.map { channel ->
            channel.copy(programs = schedule[channel.id].orEmpty().sortedBy { it.startMillis })
        }
    }

    fun read(text: String): List<EpgChannel> = read(text.byteInputStream())

    /** Detecta o gzip pelo cabeçalho sem perder os bytes já lidos. */
    private fun uncompressed(input: InputStream): InputStream {
        val buffered = if (input is BufferedInputStream) input else BufferedInputStream(input, 16384)
        buffered.mark(2)
        val header = ByteArray(2)
        val read = buffered.read(header)
        buffered.reset()
        val gzipped = read == 2 && header[0] == 0x1f.toByte() && header[1] == 0x8b.toByte()
        return if (gzipped) GZIPInputStream(buffered, 16384) else buffered
    }

    // ── Elementos ─────────────────────────────────────────────────────────

    private fun KXmlParser.channel(): EpgChannel? {
        val id = attribute("id") ?: run {
            skipChildren("channel")
            return null
        }
        var name = ""
        var icon: String? = null

        forEachChild("channel") { child ->
            when (child) {
                "display-name" -> {
                    val candidate = readText()
                    // Alguns guias repetem o ID numérico como segundo nome.
                    if (name.isEmpty() || (candidate.any(Char::isLetter) && !name.any(Char::isLetter))) {
                        name = candidate
                    }
                }
                "icon" -> icon = attribute("src")
                else -> skipChildren(child)
            }
        }

        val display = ChannelName.display(name.ifBlank { id })
        return EpgChannel(id = id, name = display.ifBlank { id }, iconUrl = icon)
    }

    private fun KXmlParser.programme(fromMillis: Long, toMillis: Long): EpgProgram? {
        val channelId = attribute("channel")
        val start = parseTime(attribute("start"))
        val stop = parseTime(attribute("stop"))
        if (channelId == null || start <= 0 || stop <= start) {
            skipChildren("programme")
            return null
        }
        // Fora da janela guardada: pula o corpo sem alocar título/descrição.
        // O app só mostra "agora", "em seguida" e alguns dias à frente.
        if (stop < fromMillis || start > toMillis) {
            skipChildren("programme")
            return null
        }

        var title: String? = null
        var description: String? = null
        var category: String? = null

        forEachChild("programme") { child ->
            when (child) {
                "title" -> if (title == null) title = readText()
                "desc" -> if (description == null) description = readText()
                "category" -> if (category == null) category = readText()
                else -> skipChildren(child)
            }
        }

        val finalTitle = title?.takeIf { it.isNotBlank() } ?: return null
        return EpgProgram(
            channelId = channelId,
            title = finalTitle,
            startMillis = start,
            stopMillis = stop,
            description = description?.takeIf { it.isNotBlank() },
            category = category?.takeIf { it.isNotBlank() }
        )
    }

    // ── Percorrimento ─────────────────────────────────────────────────────

    private fun XmlPullParser.attribute(name: String): String? =
        getAttributeValue(null, name)?.trim()?.ifBlank { null }

    /**
     * Visita os filhos diretos de [tag]. O callback recebe o parser parado no
     * `START_TAG` do filho e **precisa consumir até o `END_TAG`** desse filho
     * ([readText] e [skipChildren] fazem isso). Cada iteração volta ao nível
     * do pai, então o contador nunca precisa entender o que o filho continha.
     */
    private inline fun XmlPullParser.forEachChild(tag: String, onChild: (String) -> Unit) {
        if (isEmptyElementTag) return
        while (true) {
            when (next()) {
                XmlPullParser.END_DOCUMENT -> return
                XmlPullParser.END_TAG -> return // fim do elemento pai
                XmlPullParser.START_TAG -> {
                    val child = name
                    onChild(child)
                    // Rede de segurança: callback que não consumiu o filho.
                    if (eventType == XmlPullParser.START_TAG && name == child) skipChildren(child)
                }
            }
        }
    }

    /** Texto do elemento corrente, achatando filhos (`<audio><stereo/></audio>`). */
    private fun XmlPullParser.readText(): String {
        if (isEmptyElementTag) return ""
        val sb = StringBuilder()
        var depth = 1
        while (depth > 0) {
            when (next()) {
                XmlPullParser.END_DOCUMENT -> return sb.toString().trim()
                XmlPullParser.TEXT, XmlPullParser.CDSECT, XmlPullParser.ENTITY_REF -> sb.append(text)
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun XmlPullParser.skipChildren(tag: String) {
        if (isEmptyElementTag) return
        var depth = 1
        while (depth > 0) {
            when (next()) {
                XmlPullParser.END_DOCUMENT -> return
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
            }
        }
    }

    // ── Datas ─────────────────────────────────────────────────────────────

    private val COMPACT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss")

    /**
     * Entende `20261226000000 +0000` (padrão XMLTV), `20261226000000` e
     * ISO-8601 com `Z` ou offset. Devolve 0 quando não dá para interpretar.
     */
    fun parseTime(raw: String?): Long {
        val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return 0L
        return runCatching {
            if (value[0].isDigit() && value.length > 4 && value[4] == '-') iso(value) else compact(value)
        }.getOrDefault(0L)
    }

    /** Formato XMLTV: 14 dígitos e, opcionalmente, o fuso separado por espaço. */
    private fun compact(value: String): Long {
        val local = LocalDateTime.parse(value.take(14), COMPACT)
        return local.atOffset(offset(value.drop(14))).toInstant().toEpochMilli()
    }

    private fun iso(value: String): Long =
        OffsetDateTime.parse(value).toInstant().toEpochMilli()

    /** `+0000`, `-0300`, `+00:00` → [ZoneOffset]; vazio vira UTC. */
    private fun offset(raw: String): ZoneOffset {
        val cleaned = raw.replace(":", "").replace(" ", "")
        return if (cleaned.length == 5) ZoneOffset.of(cleaned) else ZoneOffset.UTC
    }
}
