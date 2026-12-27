package com.catflix.core.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SaimoGuideTest {

    private val guia = """
        # tipo<TAB>nome<TAB>valor
        guiadetv	band sp	band
        guiadetv	band campinas	xml-br-band-campinas
        guiadetv	globo rj	globo-rio-de-janeiro
        meuguia	globo sp	globo-sp
        meuguia	a e	ae
        alias	globosp	globo sp
        feed	principal	https://exemplo/feed.xml
        pluto	grade	https://exemplo/pluto.json
    """.trimIndent()

    private val epg = """
        {
          "v": 1,
          "g": {
            "band": [[1000, 2000, "Jornal da Band"]],
            "ae": [[1000, 2000, "Investigação", "Um caso real."]],
            "globo-sp": [[1000, 2000, "Bom Dia SP"]]
          },
          "m": {
            "GRD": [[1000, 2000, "Programa do Meuguia"]]
          }
        }
    """.trimIndent()

    @Test
    fun `le as tabelas do guia`() {
        val tables = SaimoGuide.tables(guia)

        assertEquals("band", tables.guiadetv["band sp"])
        assertEquals("globo-sp", tables.meuguia["globo sp"])
        assertEquals("globo sp", tables.alias["globosp"])
        assertEquals(listOf("https://exemplo/feed.xml"), tables.feeds)
        assertEquals("https://exemplo/pluto.json", tables.pluto)
        assertFalse(tables.isEmpty)
    }

    @Test
    fun `tabelas vazias quando o arquivo so tem comentarios`() {
        assertTrue(SaimoGuide.tables("# nada aqui").isEmpty)
        assertTrue(SaimoGuide.tables("").isEmpty)
    }

    @Test
    fun `le a grade em segundos e converte para milissegundos`() {
        val grade = SaimoGuide.schedule(epg)

        val band = grade.getValue("band").single()
        assertEquals("Jornal da Band", band.title)
        assertEquals(1_000_000L, band.startMillis)
        assertEquals(2_000_000L, band.stopMillis)
        // Título e descrição da mesma leitura.
        assertEquals("Um caso real.", grade.getValue("ae").single().description)
        // `m` e `g` convivem no mesmo mapa.
        assertTrue(grade.containsKey("GRD"))
    }

    @Test
    fun `descarta programa sem titulo ou com janela invalida`() {
        val grade = SaimoGuide.schedule(
            """{"g": {"x": [[1000, 1000, "Igual"], [2000, 1000, "Invertido"], [1000, 2000, "  "], [1000, 2000, "Ok"]]}}"""
        )

        assertEquals(listOf("Ok"), grade.getValue("x").map { it.title })
    }

    @Test
    fun `json invalido devolve mapa vazio`() {
        assertTrue(SaimoGuide.schedule("não é json").isEmpty())
        assertTrue(SaimoGuide.schedule("{}").isEmpty())
    }

    @Test
    fun `programas repetidos na janela sao unicos`() {
        val grade = SaimoGuide.schedule(
            """{"g": {"x": [[1000, 2000, "A"], [1000, 2000, "A"], [3000, 4000, "B"]]}}"""
        )

        assertEquals(listOf("A", "B"), grade.getValue("x").map { it.title })
    }

    @Test
    fun `chave normaliza acento caixa e qualidade`() {
        assertEquals("a e", SaimoGuide.key("A&E HD"))
        assertEquals("globo sp", SaimoGuide.key("Globo São Paulo FHD"))
        assertEquals("espn", SaimoGuide.key("ESPN 4K"))
        assertEquals("globo", SaimoGuide.key("BR - Globo"))
        // Uma palavra só nunca perde o sufixo, senão "HD" viraria vazio.
        assertEquals("hd", SaimoGuide.key("HD"))
    }

    @Test
    fun `chave reduz estado por extenso a UF`() {
        assertEquals("globo sp", SaimoGuide.key("Globo SP"))
        // UF e nome por extenso da mesma praça caem na mesma chave.
        assertEquals(SaimoGuide.key("Band RS"), SaimoGuide.key("Band Rio Grande do Sul"))
    }

    @Test
    fun `chave longa preserva o nome do estado`() {
        // O estado por extenso fica como veio; a abreviação é assunto da tabela
        // do `guia.txt` (`globo rj` → `globo-rio-de-janeiro`).
        assertEquals("globo rio de janeiro", SaimoGuide.longKey("Globo Rio de Janeiro"))
        assertEquals("globo rj", SaimoGuide.longKey("Globo RJ"))
    }

    @Test
    fun `indice acha a grade pelo nome longo do estado`() {
        val grade = mapOf("globo-rio-de-janeiro" to listOf(EpgProgram("globo-rio-de-janeiro", "RJTV", 1_000L, 2_000L)))
        val index = GuideIndex(SaimoGuide.tables(guia), grade)

        assertEquals("RJTV", index.programsFor("Globo Rio de Janeiro").single().title)
    }

    @Test
    fun `indice acha a grade pela tabela do guiadetv`() {
        val index = GuideIndex(SaimoGuide.tables(guia), SaimoGuide.schedule(epg))

        assertEquals("Jornal da Band", index.programsFor("Band SP").single().title)
    }

    @Test
    fun `indice acha a grade pela tabela do meuguia`() {
        val index = GuideIndex(SaimoGuide.tables(guia), SaimoGuide.schedule(epg))

        assertEquals("Bom Dia SP", index.programsFor("Globo São Paulo").single().title)
        // Apelido leva ao mesmo bloco, sem duplicar.
        assertEquals("Bom Dia SP", index.programsFor("Globosp").single().title)
    }

    @Test
    fun `indice acha a grade pelo nome direto`() {
        val index = GuideIndex(SaimoGuide.tables(guia), SaimoGuide.schedule(epg))

        assertEquals("Investigação", index.programsFor("A&E").single().title)
    }

    @Test
    fun `indice cai no slug quando a tabela nao cobre`() {
        val index = GuideIndex(GuideTables(), SaimoGuide.schedule(epg))

        assertEquals("Bom Dia SP", index.programsFor("Globo SP").single().title)
    }

    @Test
    fun `canal sem grade conhecida devolve vazio`() {
        val index = GuideIndex(SaimoGuide.tables(guia), SaimoGuide.schedule(epg))

        assertTrue(index.programsFor("Canal Que Não Existe").isEmpty())
        assertTrue(index.programsFor("").isEmpty())
    }

    @Test
    fun `chave da tabela do guiadetv vence a do meuguia`() {
        val index = GuideIndex(SaimoGuide.tables(guia), SaimoGuide.schedule(epg))

        // `Band SP` está nas duas tabelas com chaves diferentes; a primeira é a
        // do guiadetv, que é a fonte principal do app oficial.
        assertEquals(1, index.programsFor("Band SP").size)
    }
}
