package com.catflix.data.live

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Baixa as fontes por HTTP.
 *
 * Valida o content-type porque o host das listas devolve a SPA (HTML) quando o
 * caminho não existe: sem isso o JSON falharia com uma mensagem sem sentido.
 */
class HttpLiveFetcher(
    private val userAgent: String = LiveSources.USER_AGENT
) : LiveFetcher {

    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    override suspend fun text(url: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body ?: throw IOException("resposta vazia")
            val contentType = body.contentType()?.toString().orEmpty()
            if (contentType.startsWith("text/html")) throw IOException("arquivo não encontrado")
            body.string()
        }
    }
}
