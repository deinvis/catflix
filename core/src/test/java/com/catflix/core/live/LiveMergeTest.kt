package com.catflix.core.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveMergeTest {

    private fun canal(name: String, url: String, group: String? = null) = LiveChannel(
        name = name,
        group = group,
        streams = listOf(LiveStream(url))
    )

    private fun program(title: String, start: Long, stop: Long) = EpgProgram(
        channelId = "",
        title = title,
        startMillis = start,
        stopMillis = stop
    )

    private val base = 1_000_000L

    private fun grade(vararg titles: String, offset: Long = 0L): List<EpgProgram> =
        titles.mapIndexed { index, title ->
            program(title, base + offset + index * HOUR, base + offset + (index + 1) * HOUR)
        }

    @Test
    fun `guia empresta a grade ao canal da playlist`() {
        val merged = LiveMerge.build(
            playlists = listOf(canal("Globo SP", "https://cdn/globo.m3u8")),
            guides = listOf(NameGuide(listOf("Globo São Paulo" to grade("Jornal", "Novela"))))
        )

        assertEquals(1, merged.channels.size)
        assertEquals("GLOBO SP", merged.channels[0].displayName)
        assertEquals(2, merged.programs.values.single().size)
    }

    @Test
    fun `canal que so existe no guia entra e nao abre`() {
        val merged = LiveMerge.build(
            playlists = listOf(canal("SBT RJ", "https://cdn/sbt.m3u8")),
            guides = listOf(NameGuide(listOf("Record News" to grade("Record News Brasil"))))
        )

        assertEquals(listOf("RECORD NEWS", "SBT RJ"), merged.channels.map { it.displayName })
        val record = merged.channels.first { it.displayName == "RECORD NEWS" }
        assertTrue(record.streams.isEmpty())
        assertTrue(merged.programs.containsKey(record.identity))
    }

    @Test
    fun `a mesma grade nao cria canal duplicado`() {
        // "BAND" e "BAND SP" são a mesma afiliada; a playlist traz as duas e o
        // guia só declara a versão curta.
        val merged = LiveMerge.build(
            playlists = listOf(
                canal("Band", "https://cdn/band.m3u8"),
                canal("Band SP", "https://cdn/band-sp.m3u8")
            ),
            guides = listOf(NameGuide(listOf("BAND" to grade("Masterchef"))))
        )

        assertEquals(listOf("BAND SP"), merged.channels.map { it.displayName })
        assertEquals(1, merged.programs.size)
    }

    @Test
    fun `guias somados e o primeiro que responde vence`() {
        val saimo = NameGuide(listOf("Globo SP" to grade("Saimo 1", "Saimo 2")))
        val xmltv = NameGuide(listOf("Globo SP" to grade("Xmltv 1", offset = 30_000L)))

        val merged = LiveMerge.build(
            playlists = listOf(canal("Globo SP", "https://cdn/globo.m3u8")),
            guides = listOf(saimo, xmltv)
        )

        assertEquals("Saimo 1", merged.programs.values.single().first().title)
    }

    @Test
    fun `sobras ficam na mesma ordem alfabetica`() {
        val merged = LiveMerge.build(
            playlists = listOf(
                canal("Zona", "https://cdn/zona.m3u8"),
                canal("Animal Planet", "https://cdn/ap.m3u8")
            ),
            guides = listOf(NameGuide(listOf("Animal Planet" to grade("Vida Selvagem"))))
        )

        assertEquals(
            listOf("ANIMAL PLANET", "ZONA"),
            merged.channels.map { it.displayName }
        )
    }

    @Test
    fun `canal sem guia continua na lista e o do guia tambem`() {
        val merged = LiveMerge.build(
            playlists = listOf(canal("24H Noticias", "https://cdn/24h.m3u8")),
            guides = listOf(NameGuide(listOf("Globo SP" to grade("Jornal"))))
        )

        assertEquals(
            listOf("24H NOTICIAS", "GLOBO SP"),
            merged.channels.map { it.displayName }
        )
        assertTrue(merged.programs.containsKey(ChannelName.identity("Globo SP")))
        assertTrue(merged.programs[ChannelName.identity("24H Noticias")].isNullOrEmpty())
    }

    private companion object {
        const val HOUR = 3_600_000L
    }
}
