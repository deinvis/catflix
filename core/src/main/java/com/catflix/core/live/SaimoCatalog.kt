package com.catflix.core.live

/**
 * Lê o `catalogo.txt` do Saimo.
 *
 * Uma linha por campo (`chave: valor`): `canal` abre um canal, `fonte` abre um
 * stream, e `logo`/`categoria`/`qualidade`/`referer`/`agente`/`chave`/`nome`
 * decoram o canal ou o stream aberto. Linhas com `#` são ignoradas.
 *
 * Só isso. Baixar o arquivo (HTTP, progresso, cache) é responsabilidade de
 * quem chama — o parser recebe texto e devolve objetos.
 */
object SaimoCatalog {

    fun channels(text: String): List<LiveChannel> {
        val out = mutableListOf<LiveChannel>()
        var name: String? = null
        var logo: String? = null
        var group: String? = null
        var streams = mutableListOf<LiveStream>()

        fun close() {
            name?.takeIf { it.isNotBlank() && streams.isNotEmpty() }?.let {
                out += LiveChannel(it, logo?.ifBlank { null }, group?.ifBlank { null }, streams.toList())
            }
            streams = mutableListOf()
        }

        for (line in text.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            val colon = trimmed.indexOf(':')
            if (colon <= 0) continue
            val value = trimmed.substring(colon + 1).trim()

            when (trimmed.substring(0, colon).trim().lowercase()) {
                "canal" -> {
                    close()
                    name = value
                    logo = null
                    group = null
                }
                "logo" -> logo = value
                "categoria" -> group = value
                "fonte" -> if (value.isNotBlank()) streams += LiveStream(url = value)
                "qualidade" -> streams.editLast { copy(quality = value.ifBlank { null }) }
                "referer" -> streams.editLast { copy(referer = value.ifBlank { null }) }
                "agente" -> streams.editLast { copy(userAgent = value.ifBlank { null }) }
                "nome" -> streams.editLast { copy(label = value.ifBlank { null }) }
                "chave" -> streams.editLast {
                    copy(
                        keyId = value.substringBefore(':', "").trim().ifBlank { null },
                        key = value.substringAfter(':', "").trim().ifBlank { null }
                    )
                }
            }
        }
        close()
        return out
    }

    private inline fun MutableList<LiveStream>.editLast(block: LiveStream.() -> LiveStream) {
        if (isEmpty()) return
        this[lastIndex] = this[lastIndex].block()
    }
}
