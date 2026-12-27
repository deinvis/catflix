package com.catflix.core.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelNameTest {

    @Test
    fun `removes quality and codec from the end`() {
        assertEquals("A&E", ChannelName.display("A&E FHD H265"))
        assertEquals("ESPN 1", ChannelName.display("ESPN 1 SD"))
        assertEquals("CANAL BRASIL", ChannelName.display("Canal Brasil HD"))
    }

    @Test
    fun `removes quality inside brackets and parentheses`() {
        assertEquals("AXN", ChannelName.display("AXN FHD [L]"))
        assertEquals("TELECINE", ChannelName.display("Telecine (HD)"))
    }

    @Test
    fun `keeps brackets that are part of the name`() {
        assertEquals("GLOBO [SP]", ChannelName.display("Globo [SP]"))
    }

    @Test
    fun `quality becomes a variant label`() {
        assertEquals("FHD", ChannelName.parts("Globo FHD").quality)
        assertEquals("4K", ChannelName.parts("Globo 4K").quality)
        assertNull(ChannelName.parts("Globo").quality)
    }

    @Test
    fun `state code stays in the name and is detected`() {
        val band = ChannelName.parts("BAND SP FHD")
        assertEquals("BAND SP", band.name)
        assertEquals("SP", band.region)
        assertEquals("FHD", band.quality)

        assertEquals("SBT RS", ChannelName.parts("SBT RS HD").name)
        assertEquals("RJ", ChannelName.parts("Globo RJ").region)
    }

    @Test
    fun `full state name stays in the name and is detected`() {
        val globo = ChannelName.parts("Globo São Paulo")
        assertEquals("Globo São Paulo", globo.name)
        assertEquals("SP", globo.region)

        assertEquals("MS", ChannelName.parts("Globo Mato Grosso do Sul").region)
        assertEquals("MT", ChannelName.parts("Globo Mato Grosso").region)
    }

    @Test
    fun `affiliate after colon is dropped and region kept`() {
        val parts = ChannelName.parts("Globo RJ: Rio de Janeiro FHD")
        assertEquals("Globo RJ", parts.name)
        assertEquals("RJ", parts.region)
        assertEquals("FHD", parts.quality)
    }

    @Test
    fun `city slash uf prefix from the guide is dropped`() {
        val parts = ChannelName.parts("São Paulo/SP Record News")
        assertEquals("Record News", parts.name)
        // A localização do prefixo é do guia, não do canal: guardá-la faria
        // este canal deixar de casar com o stream "Record News" da playlist.
        assertNull(parts.region)
        assertEquals(ChannelName.identity("Record News"), ChannelName.identity("São Paulo/SP Record News"))
    }

    @Test
    fun `country prefix is captured`() {
        val parts = ChannelName.parts("AR: ESPN 1")
        assertEquals("ESPN 1", parts.name)
        assertEquals("AR", parts.country)
    }

    @Test
    fun `decoration is stripped`() {
        assertEquals("REDETV", ChannelName.display("RedeTV!"))
        assertEquals("E", ChannelName.display("#E!"))
        assertEquals("SBT KIDS", ChannelName.display("+sbt kids"))
        assertEquals("TELECINE", ChannelName.display("Telecine²"))
    }

    @Test
    fun `display name is always uppercase`() {
        assertEquals("ESPN", ChannelName.display("ESPN FHD"))
        assertEquals("TV CULTURA", ChannelName.display("TV Cultura HD"))
        assertEquals("RECORD NEWS", ChannelName.display("record news"))
        // A chave interna continua normalizada e insensível à caixa.
        assertEquals(ChannelName.identity("record news"), ChannelName.identity("RECORD NEWS"))
    }

    @Test
    fun `state abbreviation and full name group together`() {
        assertEquals(ChannelName.identity("Globo SP"), ChannelName.identity("Globo São Paulo"))
        assertEquals(ChannelName.identity("Globo RJ"), ChannelName.identity("Globo Rio de Janeiro"))
        assertEquals(ChannelName.identity("Globo SP HD"), ChannelName.identity("GLOBO SÃO PAULO 4K"))
    }

    @Test
    fun `different states stay apart`() {
        assertTrue(ChannelName.identity("Globo SP") != ChannelName.identity("Globo RJ"))
    }

    @Test
    fun `quality does not split identity`() {
        assertEquals(ChannelName.identity("Globo SP HD"), ChannelName.identity("Globo SP 4K"))
        assertEquals(ChannelName.identity("Globo HD"), ChannelName.identity("Globo 4K"))
    }

    @Test
    fun `channel numbers are kept apart`() {
        assertTrue(ChannelName.identity("ESPN 1") != ChannelName.identity("ESPN 2"))
    }

    @Test
    fun `country splits identity`() {
        assertTrue(ChannelName.identity("ESPN") != ChannelName.identity("AR: ESPN"))
    }

    @Test
    fun `generic words do not split the same brand`() {
        assertEquals(ChannelName.identity("TV Globo"), ChannelName.identity("Globo"))
        assertEquals(ChannelName.identity("Sony Channel"), ChannelName.identity("Sony"))
        assertEquals(ChannelName.identity("Record TV"), ChannelName.identity("Record"))
        assertEquals(ChannelName.identity("HBO+"), ChannelName.identity("HBO Plus"))
        assertEquals(ChannelName.identity("A&E"), ChannelName.identity("A&E HD"))
    }

    @Test
    fun `accented brand matches plain spelling`() {
        assertEquals(ChannelName.identity("Cultura"), ChannelName.identity("CULTÚRA"))
    }

    @Test
    fun `blank names fall back to the raw input`() {
        assertEquals("HD", ChannelName.display("HD"))
    }
}
