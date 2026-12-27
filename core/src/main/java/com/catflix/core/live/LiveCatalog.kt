package com.catflix.core.live

/**
 * Junta as listas de canais num catálogo único, sem repetir canal.
 *
 * Regra de agrupamento (híbrida):
 *
 * - qualidade e decoração nunca separam (`Globo SP HD` ≡ `Globo São Paulo 4K`);
 * - **região explícita separa** (`Globo RJ` ≠ `Globo SP`);
 * - uma lista sem região dobra na única variante regional da mesma marca
 *   (`Band` + `Band SP` = `BAND SP`), porque é a mesma praça escrita de dois jeitos;
 * - havendo mais de uma região para a mesma marca (`Globo RJ` e `Globo SP`), a
 *   grafia sem região continua sendo um canal próprio — ela pode ser nacional.
 *
 * A programação não entra aqui: quem resolve o guia é [GuideIndex], e várias
 * afiliadas podem apontar para o mesmo bloco de programas sem virarem um
 * canal só.
 */
object LiveCatalog {

    fun build(playlists: List<LiveChannel>): List<LiveChannel> {
        val merged = playlists
            .groupBy { ChannelName.baseKey(it.name) }
            .values
            .flatMap { fold(it) }

        return merged
            .map { channel ->
                channel.copy(
                    streams = channel.streams.distinctBy { it.url },
                    // A lista de origem pode ter repetido o mesmo nome com grafias
                    // diferentes; todas viram pistas para o guia.
                    guideNames = (channel.guideNames + channel.name)
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .distinctBy { SaimoGuide.key(it) }
                )
            }
            .distinctBy { it.identity }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName })
    }

    /** Canais com pelo menos um stream — o que a lista pode realmente abrir. */
    fun playable(catalog: List<LiveChannel>): List<LiveChannel> = catalog.filter { it.streams.isNotEmpty() }

    /** Programas do canal no guia carregado, ou vazio quando não há grade. */
    fun schedule(guide: GuideIndex?, channel: LiveChannel): List<EpgProgram> {
        if (guide == null) return emptyList()
        guide.programsFor(channel.name).takeIf { it.isNotEmpty() }?.let { return it }
        for (name in channel.guideNames) {
            guide.programsFor(name).takeIf { it.isNotEmpty() }?.let { return it }
        }
        return emptyList()
    }

    /**
     * Dobra as grafias regionais dentro de uma marca.
     *
     * Devolve os canais já fundidos: a variante com região vira o canal e
     * absorve a grafia sem região (quando ela é única), somando streams, logo
     * e categorias.
     */
    private fun fold(group: List<LiveChannel>): List<LiveChannel> {
        val withRegion = group.filter { ChannelName.parts(it.name).region != null }
        val withoutRegion = group - withRegion.toSet()

        if (withRegion.isEmpty()) {
            return listOf(merge(withoutRegion, name = withoutRegion.first().name))
        }

        val byRegion = withRegion.groupBy { ChannelName.parts(it.name).region }

        // Uma praça só na lista: a grafia sem região é o mesmo canal escrito
        // de outro jeito e é absorvida.
        if (byRegion.size == 1) {
            val channels = withRegion + withoutRegion
            return listOf(merge(channels, name = withRegion.first().name))
        }

        // Várias praças: cada uma é um canal; a grafia sem região pode ser a
        // versão nacional, então continua separada.
        return byRegion.map { (_, channels) -> merge(channels, name = channels.first().name) } +
            withoutRegion.firstOrNull()?.let { merge(withoutRegion, it.name) }.let(::listOfNotNull)
    }

    private fun merge(channels: List<LiveChannel>, name: String): LiveChannel = LiveChannel(
        name = name,
        logoUrl = channels.firstNotNullOfOrNull { it.logoUrl },
        group = channels.firstNotNullOfOrNull { it.group },
        streams = channels.flatMap { it.streams },
        guideNames = channels.flatMap { it.guideNames }
    )
}
