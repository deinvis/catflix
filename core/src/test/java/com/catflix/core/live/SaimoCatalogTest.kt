package com.catflix.core.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SaimoCatalogTest {

    private val sample = """
        # comentário
        canal: Globo RJ HD
        logo: https://exemplo/globo.png
        categoria: TV Aberta
        fonte: https://cdn/globo.m3u8
        qualidade: 1080p
        referer: https://globo.com/
        agente: Mozilla/5.0
        fonte: https://cdn/globo.mpd
        chave: 1111:2222
        nome: Backup
        canal: SBT SP
        categoria: TV Aberta
        fonte: https://cdn/sbt.m3u8
    """.trimIndent()

    @Test
    fun `grupos canais com fontes e metadados`() {
        val channels = SaimoCatalog.channels(sample)
        assertEquals(2, channels.size)

        val globo = channels[0]
        assertEquals("Globo RJ HD", globo.name)
        assertEquals("GLOBO RJ", globo.displayName)
        assertEquals("https://exemplo/globo.png", globo.logoUrl)
        assertEquals("TV Aberta", globo.group)
        assertEquals(2, globo.streams.size)

        val hls = globo.streams[0]
        assertEquals("1080p", hls.quality)
        assertEquals("https://globo.com/", hls.headers["Referer"])
        assertEquals("Mozilla/5.0", hls.headers["User-Agent"])

        val dash = globo.streams[1]
        assertTrue(dash.isDash)
        assertEquals("1111:2222", dash.clearKey)
        assertEquals("Backup", dash.label)
    }

    @Test
    fun `fonte sem referer nao inventa headers`() {
        val sbt = SaimoCatalog.channels(sample)[1]
        assertTrue(sbt.streams[0].headers.isEmpty())
        assertNull(sbt.streams[0].clearKey)
    }

    @Test
    fun `canal sem fonte e descartado`() {
        val text = "canal: Vazio\ncategoria: Teste\ncanal: Cheio\nfonte: https://x/y.m3u8"
        val channels = SaimoCatalog.channels(text)
        assertEquals(1, channels.size)
        assertEquals("Cheio", channels[0].name)
    }

    @Test
    fun `comentarios e linhas invalidas sao ignorados`() {
        val text = "# canal: Falso\nlinha sem dois pontos\ncanal: Real\nfonte: https://x/y.m3u8"
        assertEquals(1, SaimoCatalog.channels(text).size)
    }

    @Test
    fun `chave incompleta nao gera clearkey`() {
        val text = "canal: X\nfonte: https://x/y.mpd\nchave: 1111"
        assertNull(SaimoCatalog.channels(text)[0].streams[0].clearKey)
    }
}
