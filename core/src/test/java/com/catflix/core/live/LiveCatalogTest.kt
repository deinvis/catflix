package com.catflix.core.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveCatalogTest {

    private fun canal(vararg urls: String, name: String, group: String? = null, logo: String? = null) =
        LiveChannel(
            name = name,
            logoUrl = logo,
            group = group,
            streams = urls.map { LiveStream(it) }
        )

    @Test
    fun `grafias do mesmo canal viram um canal so`() {
        val catalogo = LiveCatalog.build(
            listOf(
                canal("https://cdn/sp-hd.m3u8", name = "Globo SP HD", group = "Abertos"),
                canal("https://cdn/sp-4k.m3u8", name = "Globo São Paulo 4K", logo = "https://cdn/sp.png")
            )
        )

        assertEquals(1, catalogo.size)
        assertEquals("GLOBO SP", catalogo[0].displayName)
        assertEquals(2, catalogo[0].streams.size)
        // Logo e categoria vêm da variante que os tiver.
        assertEquals("https://cdn/sp.png", catalogo[0].logoUrl)
        assertEquals("Abertos", catalogo[0].group)
    }

    @Test
    fun `afiliadas de estados diferentes ficam separadas`() {
        val catalogo = LiveCatalog.build(
            listOf(
                canal("https://cdn/rj.m3u8", name = "Globo RJ HD"),
                canal("https://cdn/sp.m3u8", name = "Globo SP HD")
            )
        )

        assertEquals(listOf("GLOBO RJ", "GLOBO SP"), catalogo.map { it.displayName })
        assertEquals(1, catalogo[0].streams.size)
        assertEquals(1, catalogo[1].streams.size)
    }

    @Test
    fun `grafia sem regiao dobra na praca unica`() {
        val catalogo = LiveCatalog.build(
            listOf(
                canal("https://cdn/band.m3u8", name = "Band"),
                canal("https://cdn/band-sp.m3u8", name = "Band SP")
            )
        )

        assertEquals(1, catalogo.size)
        assertEquals("BAND SP", catalogo[0].displayName)
        assertEquals(2, catalogo[0].streams.size)
    }

    @Test
    fun `grafia sem regiao continua propria quando ha varias pracas`() {
        val catalogo = LiveCatalog.build(
            listOf(
                canal("https://cdn/rj.m3u8", name = "Globo RJ"),
                canal("https://cdn/sp.m3u8", name = "Globo SP"),
                canal("https://cdn/nacional.m3u8", name = "Globo")
            )
        )

        assertEquals(listOf("GLOBO", "GLOBO RJ", "GLOBO SP"), catalogo.map { it.displayName })
    }

    @Test
    fun `marcas diferentes nao se misturam`() {
        val catalogo = LiveCatalog.build(
            listOf(
                canal("https://cdn/record.m3u8", name = "Record TV"),
                canal("https://cdn/news.m3u8", name = "Record News")
            )
        )

        assertEquals(2, catalogo.size)
    }

    @Test
    fun `streams repetidos sao removidos`() {
        val catalogo = LiveCatalog.build(
            listOf(
                canal("https://cdn/espn.m3u8", "https://cdn/espn.m3u8", name = "ESPN"),
                canal("https://cdn/espn.m3u8", name = "ESPN HD")
            )
        )

        assertEquals(1, catalogo.size)
        assertEquals(1, catalogo[0].streams.size)
    }

    @Test
    fun `guia resolve a grade pelo nome do canal`() {
        val grade = mapOf("globo-sp" to listOf(EpgProgram("globo-sp", "Jornal", 1_000L, 2_000L)))
        val guia = GuideIndex(GuideTables(), grade)

        val canal = LiveCatalog.build(listOf(canal("https://cdn/sp.m3u8", name = "Globo SP")))
        assertEquals("Jornal", LiveCatalog.schedule(guia, canal[0]).single().title)
    }

    @Test
    fun `guia resolve a grade por uma grafia alternativa`() {
        val grade = mapOf("record-news" to listOf(EpgProgram("record-news", "Jornal", 1_000L, 2_000L)))
        val guia = GuideIndex(GuideTables(), grade)

        val canal = LiveCatalog.build(
            listOf(
                LiveChannel(
                    name = "Record News",
                    streams = listOf(LiveStream("https://cdn/rn.m3u8")),
                    guideNames = listOf("RECORD NEWS BR")
                )
            )
        )

        assertEquals("Jornal", LiveCatalog.schedule(guia, canal[0]).single().title)
    }

    @Test
    fun `canal sem guia nao recebe grade`() {
        val canal = LiveCatalog.build(listOf(canal("https://cdn/x.m3u8", name = "Canal Sem Guia")))
        assertTrue(LiveCatalog.schedule(null, canal[0]).isEmpty())
        assertTrue(LiveCatalog.schedule(GuideIndex(GuideTables(), emptyMap()), canal[0]).isEmpty())
    }

    @Test
    fun `playable filtra canais sem stream`() {
        val catalogo = LiveCatalog.build(
            listOf(
                canal("https://cdn/a.m3u8", name = "A"),
                LiveChannel(name = "B")
            )
        )

        assertEquals(1, LiveCatalog.playable(catalogo).size)
    }
}
