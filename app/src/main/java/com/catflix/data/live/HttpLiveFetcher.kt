package com.catflix.data.live

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Baixa as fontes por HTTP e entrega o conteúdo de duas formas:
 *
 * - [text]: arquivos pequenos (catálogo, tabelas, grade JSON) vêm para a
 *   memória, com teto de tamanho;
 * - [open]: arquivos grandes (playlists e guias XMLTV) são gravados num
 *   arquivo temporário e parseados de lá, então o XML de 15 MB nunca ocupa o
 *   heap do aparelho.
 *
 * Valida o content-type porque o host das listas devolve a SPA (HTML) quando o
 * caminho não existe: sem isso o JSON falharia com uma mensagem sem sentido.
 */
class HttpLiveFetcher(
    private val userAgent: String = LiveSources.USER_AGENT,
    private val cacheDir: File? = null
) : LiveFetcher {

    private companion object {
        /** Teto para o que é lido para a memória ([text]). */
        const val MAX_TEXT_BYTES = 24L * 1024L * 1024L

        /** Teto para o que vai para disco ([open]) — guias e playlists. */
        const val MAX_FILE_BYTES = 96L * 1024L * 1024L
    }

    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    override suspend fun text(url: String): String = withContext(Dispatchers.IO) {
        val body = download(url, MAX_TEXT_BYTES)
        try {
            ByteArrayOutputStream(
                if (body.contentLength() in 1..(256L * 1024L)) body.contentLength().toInt() else 32 * 1024
            ).use { output ->
                body.byteStream().use { it.copyTo(output) }
                output.toString(Charsets.UTF_8.name())
            }
        } finally {
            body.close()
        }
    }

    override suspend fun open(url: String): Downloaded = withContext(Dispatchers.IO) {
        val body = download(url, MAX_FILE_BYTES)
        val dir = cacheDir ?: File(System.getProperty("java.io.tmpdir") ?: ".", "catflix-live")
        dir.mkdirs()
        val file = File.createTempFile("live-", ".src", dir)
        try {
            body.byteStream().use { input -> file.outputStream().use { input.copyTo(it) } }
            Downloaded(file)
        } catch (error: Throwable) {
            file.delete()
            throw if (error is Exception) error else IOException("falha ao gravar a fonte", error)
        } finally {
            body.close()
        }
    }

    /** Abre a resposta validando status, tipo e tamanho declarado. */
    private fun download(url: String, limit: Long): okhttp3.ResponseBody {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .build()
        val response = http.newCall(request).execute()
        try {
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body ?: throw IOException("resposta vazia")
            val contentType = body.contentType()?.toString().orEmpty()
            if (contentType.startsWith("text/html")) throw IOException("arquivo não encontrado")
            val declaredLength = body.contentLength()
            if (declaredLength > limit) {
                throw IOException("fonte muito grande (${declaredLength / (1024 * 1024)} MB; limite ${limit / (1024 * 1024)} MB)")
            }
            return body
        } catch (error: Throwable) {
            response.close()
            throw error
        }
    }
}

/** Arquivo temporário com a fonte baixada; quem abriu precisa chamar [close]. */
class Downloaded(private val file: File) : AutoCloseable {

    fun openStream(): InputStream = file.inputStream()

    val length: Long get() = file.length()

    inline fun <T> use(block: (InputStream) -> T): T = openStream().use(block)

    override fun close() {
        file.delete()
    }
}
