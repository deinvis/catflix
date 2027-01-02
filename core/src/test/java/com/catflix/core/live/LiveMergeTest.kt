package com.catflix.core.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveMergeTest {

    private fun epgChannel(name: String, vararg programs: EpgProgram) = EpgChannel(
        id = ChannelName.identity(name),
        name = name,
        programs = programs.toList()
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
    fun `guia constroi canais a partir da grade`() {
        val guide = NameGuide(listOf(epgChannel("Globo SP", *grade("Jornal", "Novela").toTypedArray())))
        val merged = LiveMerge.build(listOf(guide))

        assertEquals(1, merged.channels.size)
        assertEquals("GLOBO SP", merged.channels[0].displayName)
        assertEquals(2, merged.programs.values.single().size)
    }

    @Test
    fun `canal com grade e streams`() {
        val guide = NameGuide(listOf(epgChannel("SBT RJ", *grade("SBT Brasil", offset = 5_000L).toTypedArray())))
        val merged = LiveMerge.build(listOf(guide))

        assertEquals(listOf("SBT RJ"), merged.channels.map { it.displayName })
        assertTrue(merged.programs.containsKey(merged.channels[0].identity))
    }

    @Test
    fun `mesma grade nao cria canal duplicado`() {
        val guide1 = NameGuide(listOf(epgChannel("BAND", *grade("Masterchef", offset = 10_000L).toTypedArray())))
        val guide2 = NameGuide(listOf(epgChannel("BAND SP", *grade("Masterchef", offset = 10_000L).toTypedArray())))
        val merged = LiveMerge.build(listOf(guide1, guide2))

        assertEquals(1, merged.channels.size)
        assertEquals(1, merged.programs.size)
    }

    @Test
    fun `guias somados e o primeiro que responde vence`() {
        val saimo = NameGuide(listOf(epgChannel("Globo SP", *grade("Saimo 1", "Saimo 2", offset = 15_000L).toTypedArray())))
        val xmltv = NameGuide(listOf(epgChannel("Globo SP", *grade("Xmltv 1", offset = 30_000L).toTypedArray())))

        val merged = LiveMerge.build(listOf(saimo, xmltv))

        assertEquals("Saimo 1", merged.programs.values.single().first().title)
    }

    @Test
    fun `canais ordenados alfabeticamente`() {
        val guide = NameGuide(
            listOf(
                epgChannel("Zona", *grade("Show", offset = 20_000L).toTypedArray()),
                epgChannel("Animal Planet", *grade("Vida Selvagem", offset = 25_000L).toTypedArray())
            )
        )
        val merged = LiveMerge.build(listOf(guide))

        assertEquals(
            listOf("ANIMAL PLANET", "ZONA"),
            merged.channels.map { it.displayName }
        )
    }

    private companion object {
        const val HOUR = 3_600_000L
    }
}
