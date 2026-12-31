package com.catflix.core.live

/**
 * Uma fonte de guia consultável por nome de canal.
 */
interface GuideLookup {

    /** Programas do canal, ou vazio quando este guia não tem grade para ele. */
    fun programsFor(name: String): List<EpgProgram>

    /**
     * Canais que o guia declara, em ordem de confiança.
     */
    fun declared(): List<Pair<String, List<EpgProgram>>>
}

/** Guia XMLTV já lido, indexado por identidade de canal. */
class NameGuide(private val epgChannels: List<EpgChannel>) : GuideLookup {

    private val ordered: List<EpgChannel> = epgChannels
        .filter { it.name.isNotBlank() && it.programs.isNotEmpty() }

    private val byIdentity: Map<String, EpgChannel> = buildMap {
        for (ch in ordered) putIfAbsent(ch.identity, ch)
    }

    private val byBase: Map<String, EpgChannel> = buildMap {
        for (ch in ordered) putIfAbsent(ChannelName.baseKey(ch.name), ch)
    }

    override fun programsFor(name: String): List<EpgProgram> =
        channelFor(name)?.programs.orEmpty()

    fun channelFor(name: String): EpgChannel? =
        byIdentity[ChannelName.identity(name)]
            ?: byBase[ChannelName.baseKey(name)]

    override fun declared(): List<Pair<String, List<EpgProgram>>> =
        ordered.map { it.name to it.programs }

    val allChannels: List<EpgChannel> get() = ordered
}

/**
 * Monta o catálogo de canais diretamente do EPG (guia), com busca de streams sob demanda nas playlists.
 */
object LiveMerge {

    data class Result(
        val channels: List<LiveChannel>,
        /** Programas por identidade de canal. */
        val programs: Map<String, List<EpgProgram>>
    )

    fun build(guides: List<GuideLookup>): Result {
        val programs = LinkedHashMap<String, MutableList<EpgProgram>>()
        val channelsMap = LinkedHashMap<String, LiveChannel>()
        val claimed = HashSet<Signature>()

        for (guide in guides) {
            val epgChannels = when (guide) {
                is NameGuide -> guide.allChannels
                else -> guide.declared().map { (name, prog) -> EpgChannel(id = ChannelName.identity(name), name = name, programs = prog) }
            }
            for (ch in epgChannels) {
                val identity = ch.identity
                if (identity.isBlank() || ch.programs.isEmpty()) continue
                val signature = Signature.of(ch.programs)
                if (signature in claimed) continue

                channelsMap.putIfAbsent(identity, LiveChannel(name = ch.name, logoUrl = ch.iconUrl))
                programs.getOrPut(identity) { mutableListOf() } += ch.programs
                claimed += signature
            }
        }

        val channels = channelsMap.values
            .distinctBy { it.identity }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName })

        return Result(channels, programs)
    }

    /**
     * Impressão digital de um bloco de programas.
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
