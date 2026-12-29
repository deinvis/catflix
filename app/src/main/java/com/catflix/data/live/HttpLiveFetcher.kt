package com.catflix.data.live

import java.io.ByteArrayOutputStream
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

    private companion object {
        const val MAX_SOURCE_BYTES = 24L * 1024L * 1024L
    }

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
            val declaredLength = body.contentLength()
            if (declaredLength > MAX_SOURCE_BYTES) {
                throw IOException("fonte muito grande (${declaredLength / (1024 * 1024)} MB; limite ${MAX_SOURCE_BYTES / (1024 * 1024)} MB)")
            }
            // Algumas listas/EPGs respondem sem Content-Length. Limite também o
            // streaming para impedir que uma URL errada ou um XML enorme esgote a RAM.
            val output = ByteArrayOutputStream(if (declaredLength in 1L..(256L * 1024L)) declaredLength.toInt() else 32 * 1024)
            body.byteStream().use { input ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_SOURCE_BYTES) {
                        throw IOException("fonte excede o limite de ${MAX_SOURCE_BYTES / (1024 * 1024)} MB")
                    }
                    output.write(buffer, 0, read)
                }
            }
            output.toString(Charsets.UTF_8.name())
        }
    }
}
