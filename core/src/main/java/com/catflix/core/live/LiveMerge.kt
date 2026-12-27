package com.catflix.core.live

/**
 * Uma fonte de guia consultável por nome de canal.
 *
 * Existe porque as duas famílias de guia que o app lê chegam em formatos
 * diferentes: o `epg.json` do Saimo vem indexado por chave curta (`globo-sp`,
 * `band`) e precisa das tabelas do `guia.txt` para chegar no nome, enquanto o
 * XMLTV já vem com nomes. Para quem monta o catálogo, as duas respondem à
 * mesma pergunta.
 */
interface GuideLookup {

    /** Programas do canal, ou vazio quando este guia não tem grade para ele. */
    fun programsFor(name: String): List<EpgProgram>

    /**
     * Canais que o guia declara, em ordem de confiança.
     *
     * É daqui que saem os canais que só existem no guia — as playlists M3U
     * podem não ter nenhuma fonte para eles.
     */
    fun declared(): List<Pair<String, List<EpgProgram>>>
}

/** Guia XMLTV já lido, indexado por identidade de canal. */
class NameGuide(entries: List<Pair<String, List<EpgProgram>>>) : GuideLookup {

    private val ordered: List<Pair<String, List<EpgProgram>>> = entries
        .filter { (name, programs) -> name.isNotBlank() && programs.isNotEmpty() }

    private val byIdentity: Map<String, List<EpgProgram>> = buildMap {
        for ((name, programs) in ordered) putIfAbsent(ChannelName.identity(name), programs)
    }

    /**
     * A marca também serve de ponte: o guia declara `BAND`, a playlist oferece
     * `Band SP` e a grade é a mesma. Região só é considerada quando o guia tem
     * uma entrada para aquela praça específica.
     */
    private val byBase: Map<String, List<EpgProgram>> = buildMap {
        for ((name, programs) in ordered) putIfAbsent(ChannelName.baseKey(name), programs)
    }

    override fun programsFor(name: String): List<EpgProgram> =
        byIdentity[ChannelName.identity(name)]
            ?: byBase[ChannelName.baseKey(name)]
            ?: emptyList()

    override fun declared(): List<Pair<String, List<EpgProgram>>> = ordered
}

/**
 * Monta o catálogo final juntando todas as playlists e todos os guias.
 *
 * A ordem importa: **o guia manda**. Primeiro a programação é atribuída aos
 * canais que as playlists oferecem; só depois os canais que existem apenas no
 * guia entram na lista, e mesmo assim apenas se a grade deles ainda não tiver
 * sido usada por outra grafia do mesmo canal. É isso que impede `BAND`, da
 * chave `band`, de aparecer do lado de `BAND SP`, que já recebeu a mesma grade.
 *
 * Canais sem stream continuam na lista: aparecem com "agora / em seguida" e
 * simplesmente não abrem.
 */
object LiveMerge {

    data class Result(
        val channels: List<LiveChannel>,
        /** Programas por identidade de canal. */
        val programs: Map<String, List<EpgProgram>>
    )

    fun build(playlists: List<LiveChannel>, guides: List<GuideLookup>): Result {
        val catalog = LiveCatalog.build(playlists)
        val programs = LinkedHashMap<String, MutableList<EpgProgram>>()
        val claimed = HashSet<Signature>()

        for (channel in catalog) {
            val schedule = lookup(guides, channel) ?: continue
            programs.getOrPut(channel.identity) { mutableListOf() } += schedule
            claimed += Signature.of(schedule)
        }

        val onlyInGuide = LinkedHashMap<String, LiveChannel>()
        for (guide in guides) {
            for ((name, schedule) in guide.declared()) {
                val identity = ChannelName.identity(name)
                if (identity.isBlank() || identity in programs) continue
                if (schedule.isEmpty()) continue
                val signature = Signature.of(schedule)
                // A mesma grade já foi entregue a outro canal: é a mesma
                // afiliada escrita de outro jeito, não um canal novo.
                if (signature in claimed) continue
                onlyInGuide[identity] = LiveChannel(name = name)
                programs[identity] = schedule.toMutableList()
                claimed += signature
            }
        }

        val channels = (catalog + onlyInGuide.values)
            .distinctBy { it.identity }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName })

        return Result(channels, programs)
    }

    private fun lookup(guides: List<GuideLookup>, channel: LiveChannel): List<EpgProgram>? {
        for (guide in guides) {
            guide.programsFor(channel.name).takeIf { it.isNotEmpty() }?.let { return it }
            for (alias in channel.guideNames) {
                guide.programsFor(alias).takeIf { it.isNotEmpty() }?.let { return it }
            }
        }
        return null
    }

    /**
     * Impressão digital de um bloco de programas.
     *
     * Dois canais diferentes quase nunca começam e terminam os programas nos
     * mesmos milissegundos; quando começam, é a mesma grade compartilhada.
     */
    private data class Signature(val start: Long, val stop: Long, val count: Int) {
        companion object {
            fun of(programs: List<EpgProgram>) = Signature(
                start = programs.first().startMillis,
                stop = programs.last().stopMillis,
                count = programs.size
            )
        }
    }
}
