package com.catflix.data.live

/**
 * Endereços das fontes do guia e do catálogo de canais.
 *
 * Fica tudo num lugar só para trocar o host sem precisar de versão nova do
 * app: se o Saimo mudar de domínio, basta apontar [BASE] para o novo.
 */
object LiveSources {

    const val BASE = "https://canais-saimo.pages.dev"

    /** Catálogo com `canal:`/`fonte:`/`logo:`/`categoria:`. */
    const val CATALOG = "$BASE/catalogo.txt"

    /** Tabelas de nome de canal → chave da grade. */
    const val GUIDE_TABLES = "$BASE/guia.txt"

    /**
     * Grade completa, com descrições e cerca de 4 dias à frente.
     *
     * O `epg-leve.json` tem exatamente as mesmas chaves, só que sem descrição e
     * com ~1 dia de horizonte. Como o app mostra "agora" e "em seguida", a
     * versão completa é a única fonte necessária — e evita uma segunda
     * requisição para completar o que o leve não traz.
     */
    const val GUIDE = "$BASE/epg.json"

    const val USER_AGENT = "Catflix/1.0 (Android)"
}
