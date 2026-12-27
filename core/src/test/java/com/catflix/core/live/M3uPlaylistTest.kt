package com.catflix.core.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uPlaylistTest {

    private val sample = """
        #EXTM3U url-tvg="https://epg/xmltv.xml"
        #EXTINF:-1 tvg-id="globo.br" tvg-name="Globo" tvg-logo="https://logo/globo.png" group-title="Abertos",Globo RJ HD
        #EXTVLCOPT:http-referrer=https://globo.com/
        #EXTVLCOPT:http-user-agent=Mozilla/5.0
        https://cdn/globo.m3u8
        #EXTINF:-1 group-title="Esportes",ESPN
        #EXTGRP:Esportes 2
        https://cdn/espn.m3u8
        #EXTINF:-1 tvg-logo="https://logo/x.png",Sem Grupo
        #EXTHTTP:{"Referer":"https://ref/","Origin":"https://origin/"}
        https://cdn/x.m3u8
    """.trimIndent()

    @Test
    fun `le nome logo grupo e url`() {
        val channels = M3uPlaylist.channels(sample)
        assertEquals(3, channels.size)

        val globo = channels[0]
        assertEquals("Globo RJ HD", globo.name)
        assertEquals("GLOBO RJ", globo.displayName)
        assertEquals("https://logo/globo.png", globo.logoUrl)
        assertEquals("Abertos", globo.group)
        assertEquals("https://cdn/globo.m3u8", globo.streams[0].url)
    }

    @Test
    fun `EXTVLCOPT vira header do stream`() {
        val globo = M3uPlaylist.channels(sample)[0]
        assertEquals("https://globo.com/", globo.streams[0].headers["Referer"])
        assertEquals("Mozilla/5.0", globo.streams[0].headers["User-Agent"])
    }

    @Test
    fun `EXTHTTP vira header do stream`() {
        val canal = M3uPlaylist.channels(sample)[2]
        assertEquals("https://ref/", canal.streams[0].headers["Referer"])
    }

    @Test
    fun `EXTGRP nao sobrescreve group-title`() {
        val espn = M3uPlaylist.channels(sample)[1]
        assertEquals("Esportes", espn.group)
    }

    @Test
    fun `EXTGRP preenche grupo ausente`() {
        val text = "#EXTM3U\n#EXTINF:-1,Canal\n#EXTGRP:Filmes\nhttps://cdn/a.m3u8"
        assertEquals("Filmes", M3uPlaylist.channels(text)[0].group)
    }

    @Test
    fun `nome vazio usa o fim da url`() {
        val text = "#EXTM3U\n#EXTINF:-1,\nhttps://cdn/sem-nome/canal.m3u8"
        assertEquals("canal.m3u8", M3uPlaylist.channels(text)[0].name)
    }

    @Test
    fun `playlist sem extinf vira lista de canais`() {
        val text = "#EXTM3U\nhttps://cdn/a.m3u8\nhttps://cdn/b.m3u8"
        val channels = M3uPlaylist.channels(text)
        assertEquals(2, channels.size)
        assertEquals("a.m3u8", channels[0].name)
    }

    @Test
    fun `EXTINF sem url e descartado`() {
        val text = "#EXTM3U\n#EXTINF:-1,Perdido\n#EXTINF:-1,Ok\nhttps://cdn/ok.m3u8"
        val channels = M3uPlaylist.channels(text)
        assertEquals(1, channels.size)
        assertEquals("Ok", channels[0].name)
    }

    @Test
    fun `virgula dentro de atributo nao quebra o nome`() {
        val text = "#EXTM3U\n#EXTINF:-1 tvg-name=\"Filmes, Séries\",Canal C\nhttps://cdn/c.m3u8"
        assertEquals("Canal C", M3uPlaylist.channels(text)[0].name)
    }

    @Test
    fun `atributos aceitam aspas simples`() {
        val attrs = M3uPlaylist.attributes("""tvg-id="a,b" group-title='Filmes e Séries'""")
        assertEquals("a,b", attrs["tvg-id"])
        assertEquals("Filmes e Séries", attrs["group-title"])
    }

    @Test
    fun `diretivas desconhecidas sao ignoradas`() {
        val text = "#EXTM3U\n#PLAYLIST:Lista\n#EXTINF:-1,Canal\n#EXTVLCOPT:network-caching=1000\nhttps://cdn/x.m3u8"
        val channels = M3uPlaylist.channels(text)
        assertEquals(1, channels.size)
        assertTrue(channels[0].streams[0].headers.isEmpty())
    }
}
