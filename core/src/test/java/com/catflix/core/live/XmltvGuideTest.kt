package com.catflix.core.live

import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class XmltvGuideTest {

    /** Trecho fiel ao epg.pw (`epg_BR.xml`): ids numéricos e horário compacto. */
    private val sample = """
        <?xml version="1.0" encoding="UTF-8"?>
        <!DOCTYPE tv SYSTEM "xmltv.dtd">
        <tv generator-info-name="epg.pw">
          <programme start="20261226000000 +0000" stop="20261226010000 +0000" channel="417184">
            <title lang="pt">Record News Brasil</title>
            <desc lang="pt">Jornal da madrugada</desc>
            <date>2026</date>
            <audio><stereo/></audio>
          </programme>
          <programme start="20261226010000 +0000" stop="20261226020000 +0000" channel="417184">
            <title lang="pt">SBT News</title>
          </programme>
          <programme start="20261226000000 +0000" stop="20261226003000 +0000" channel="CULTURA">
            <title lang="pt">Cultura Retrô</title>
            <desc>Música <![CDATA[& clássicos]]></desc>
            <category>Music</category>
          </programme>
          <programme start="20261226003000 +0000" stop="20261226003000 +0000" channel="CULTURA">
            <title>Duração zero</title>
          </programme>
          <channel id="417184">
            <display-name>São Paulo/SP Record News</display-name>
            <icon src="https://epg.pw/logo/417184.png"/>
          </channel>
          <channel id="CULTURA">
            <display-name>TV Cultura</display-name>
            <display-name>147</display-name>
          </channel>
          <channel id="REDETVRJ">
            <display-name>RedeTV! RJ</display-name>
          </channel>
        </tv>
    """.trimIndent()

    @Test
    fun `le canais mesmo declarados depois dos programas`() {
        val channels = XmltvGuide.read(sample)
        assertEquals(3, channels.size)
        assertEquals(listOf("417184", "CULTURA", "REDETVRJ"), channels.map { it.id })
    }

    @Test
    fun `limpa o nome do canal`() {
        val channels = XmltvGuide.read(sample)
        assertEquals("RECORD NEWS", channels[0].name)
        assertEquals("https://epg.pw/logo/417184.png", channels[0].iconUrl)
        assertEquals("TV CULTURA", channels[1].name)
        assertEquals("REDETV RJ", channels[2].name)
    }

    @Test
    fun `nome numerico nao substitui o nome real`() {
        val cultura = XmltvGuide.read(sample).first { it.id == "CULTURA" }
        assertEquals("TV CULTURA", cultura.name)
    }

    @Test
    fun `programas ficam no canal certo e ordenados`() {
        val record = XmltvGuide.read(sample).first { it.id == "417184" }
        assertEquals(2, record.programs.size)
        assertEquals("Record News Brasil", record.programs[0].title)
        assertEquals(3_600_000L, record.programs[0].durationMillis)
        assertTrue(record.programs[0].startMillis < record.programs[1].startMillis)
    }

    @Test
    fun `programa invalido e descartado`() {
        val cultura = XmltvGuide.read(sample).first { it.id == "CULTURA" }
        assertEquals(1, cultura.programs.size)
        assertEquals("Cultura Retrô", cultura.programs[0].title)
    }

    @Test
    fun `cdata e entidades sao decodificados`() {
        val cultura = XmltvGuide.read(sample).first { it.id == "CULTURA" }
        assertEquals("Música & clássicos", cultura.programs[0].description)
        assertEquals("Music", cultura.programs[0].category)
    }

    @Test
    fun `canal sem programa continua no guia`() {
        val rede = XmltvGuide.read(sample).first { it.id == "REDETVRJ" }
        assertTrue(rede.programs.isEmpty())
        assertNull(rede.nowPlaying(System.currentTimeMillis()))
    }

    @Test
    fun `programa agora e o proximo`() {
        val record = XmltvGuide.read(sample).first { it.id == "417184" }
        val now = XmltvGuide.parseTime("20261226003000 +0000")
        assertEquals("Record News Brasil", record.nowPlaying(now)?.title)
        assertEquals("SBT News", record.next(now)?.title)
        assertEquals(0.5f, record.nowPlaying(now)!!.progress(now), 0.001f)
    }

    @Test
    fun `gzip e descomprimido`() {
        val bytes = ByteArrayOutputStream().also { raw ->
            GZIPOutputStream(raw).use { it.write(sample.toByteArray()) }
        }.toByteArray()
        assertEquals(3, XmltvGuide.read(bytes.inputStream()).size)
    }

    @Test
    fun `horario compacto respeita o fuso`() {
        val utc = XmltvGuide.parseTime("20261226000000 +0000")
        val brt = XmltvGuide.parseTime("20261226000000 -0300")
        assertEquals(3 * 3_600_000L, brt - utc)
    }

    @Test
    fun `horario iso equivale ao formato compacto`() {
        assertEquals(
            XmltvGuide.parseTime("20261226000000 +0000"),
            XmltvGuide.parseTime("2026-12-26T00:00:00Z")
        )
    }

    @Test
    fun `horario invalido vira zero`() {
        assertEquals(0L, XmltvGuide.parseTime(null))
        assertEquals(0L, XmltvGuide.parseTime(""))
        assertEquals(0L, XmltvGuide.parseTime("amanhã"))
    }
}
