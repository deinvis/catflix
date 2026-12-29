package com.catflix.core.player.subtitle

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Extrai o envelope de energia (RMS/volume) da faixa de áudio de uma mídia.
 *
 * Decodifica janelas de áudio via MediaExtractor / MediaCodec para PCM mono
 * e produz amostras de RMS por intervalo configurável (padrão 20 ms).
 * Usado pelo [SubtitleSyncEngine] para sincronizar legendas por áudio.
 */
@OptIn(UnstableApi::class)
class AudioEnergyAnalyzer(private val context: Context) {

    data class Envelope(
        val startMs: Long,
        val bucketMs: Long,
        val values: FloatArray
    )

    suspend fun analyze(
        uri: Uri,
        headers: Map<String, String> = emptyMap(),
        startMs: Long,
        windowMs: Long,
        bucketMs: Long = DEFAULT_BUCKET_MS,
        isCancelled: () -> Boolean = { false }
    ): Envelope? = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        try {
            if (!openExtractor(extractor, uri, headers)) return@withContext null

            val trackIndex = (0 until extractor.trackCount).firstOrNull { index ->
                extractor.getTrackFormat(index)
                    .getString(MediaFormat.KEY_MIME)
                    ?.startsWith("audio/", ignoreCase = true) == true
            } ?: return@withContext null

            extractor.selectTrack(trackIndex)
            val inputFormat = extractor.getTrackFormat(trackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return@withContext null

            val originUs = startMs.coerceAtLeast(0L) * 1000L
            extractor.seekTo(originUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)

            decoder = MediaCodec.createDecoderByType(mime).also {
                it.configure(inputFormat, null, null, 0)
                it.start()
            }

            val totalBuckets = ((windowMs / bucketMs) + 1).toInt().coerceIn(1, MAX_BUCKETS)
            val bucketUs = bucketMs * 1000L
            val limitUs = originUs + windowMs * 1000L
            val sumSquares = DoubleArray(totalBuckets)
            val samplesPerBucket = IntArray(totalBuckets)

            decodeWindow(
                extractor = extractor,
                decoder = decoder,
                originUs = originUs,
                limitUs = limitUs,
                bucketUs = bucketUs,
                sumSquares = sumSquares,
                samplesPerBucket = samplesPerBucket,
                isCancelled = isCancelled
            )
            if (isCancelled()) return@withContext null

            var lastFilled = -1
            var filledBuckets = 0
            for (i in totalBuckets - 1 downTo 0) {
                if (samplesPerBucket[i] > 0) {
                    if (lastFilled < 0) lastFilled = i
                    filledBuckets++
                }
            }
            // Exige áudio suficiente para uma correlação confiável (ao menos 10 janelas e 25% de cobertura).
            if (lastFilled < 9 || filledBuckets < (totalBuckets / 4).coerceAtMost(10)) return@withContext null

            val values = FloatArray(lastFilled + 1) { i ->
                if (samplesPerBucket[i] == 0) {
                    0f
                } else {
                    sqrt(sumSquares[i] / samplesPerBucket[i]).toFloat()
                }
            }
            Envelope(startMs = originUs / 1000L, bucketMs = bucketMs, values = values)
        } catch (e: Exception) {
            Log.w(TAG, "Falha ao analisar envelope de áudio para sincronização de legenda", e)
            null
        } finally {
            runCatching {
                decoder?.stop()
                decoder?.release()
            }
            runCatching { extractor.release() }
        }
    }

    private fun decodeWindow(
        extractor: MediaExtractor,
        decoder: MediaCodec,
        originUs: Long,
        limitUs: Long,
        bucketUs: Long,
        sumSquares: DoubleArray,
        samplesPerBucket: IntArray,
        isCancelled: () -> Boolean = { false }
    ) {
        val info = MediaCodec.BufferInfo()
        val deadline = SystemClock.elapsedRealtime() + MAX_ANALYSIS_WALL_MS
        var inputDone = false
        var outputDone = false
        var outputFormat: MediaFormat? = null

        while (!outputDone && !isCancelled() && SystemClock.elapsedRealtime() < deadline) {
            if (!inputDone) {
                val inIndex = decoder.dequeueInputBuffer(INPUT_TIMEOUT_US)
                if (inIndex >= 0) {
                    val input = decoder.getInputBuffer(inIndex)
                    if (input == null) {
                        inputDone = true
                    } else {
                        val size = extractor.readSampleData(input, 0)
                        if (size < 0) {
                            decoder.queueInputBuffer(
                                inIndex, 0, 0, 0,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            val ptsUs = extractor.sampleTime
                            decoder.queueInputBuffer(inIndex, 0, size, ptsUs, 0)
                            extractor.advance()
                            if (ptsUs > limitUs) inputDone = true
                        }
                    }
                }
            }

            when (val outIndex = decoder.dequeueOutputBuffer(info, INPUT_TIMEOUT_US)) {
                MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    outputFormat = decoder.outputFormat
                }

                MediaCodec.INFO_TRY_AGAIN_LATER -> Unit

                else -> if (outIndex >= 0) {
                    if (info.size > 0 && outputFormat == null) {
                        outputFormat = decoder.outputFormat
                    }
                    val format = outputFormat
                    if (info.size > 0 && format != null) {
                        val buffer = decoder.getOutputBuffer(outIndex)
                        if (buffer != null) {
                            accumulate(
                                buffer = buffer,
                                info = info,
                                format = format,
                                originUs = originUs,
                                limitUs = limitUs,
                                bucketUs = bucketUs,
                                sumSquares = sumSquares,
                                samplesPerBucket = samplesPerBucket
                            )
                        }
                    }
                    decoder.releaseOutputBuffer(outIndex, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        outputDone = true
                    }
                    if (info.presentationTimeUs > limitUs) outputDone = true
                }
            }
        }
    }

    private fun accumulate(
        buffer: ByteBuffer,
        info: MediaCodec.BufferInfo,
        format: MediaFormat,
        originUs: Long,
        limitUs: Long,
        bucketUs: Long,
        sumSquares: DoubleArray,
        samplesPerBucket: IntArray
    ) {
        val channels = format.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, 1).coerceAtLeast(1)
        val sampleRate = format.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, 48_000).coerceAtLeast(8_000)
        val pcmEncoding = if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
            format.getInteger(MediaFormat.KEY_PCM_ENCODING)
        } else {
            AudioFormat.ENCODING_PCM_16BIT
        }
        val isFloat = pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT
        val bytesPerSample = if (isFloat) 4 else 2
        val frameBytes = bytesPerSample * channels
        if (frameBytes <= 0) return

        buffer.order(ByteOrder.LITTLE_ENDIAN)
        val start = info.offset.coerceAtLeast(0)
        buffer.position(start)
        buffer.limit((start + info.size).coerceAtMost(buffer.capacity()))

        val frames = info.size / frameBytes
        if (frames <= 0) return

        val shorts = if (isFloat) null else buffer.asShortBuffer()
        val floats = if (isFloat) buffer.asFloatBuffer() else null
        val bufferStartUs = info.presentationTimeUs

        for (frame in 0 until frames) {
            var mono = 0f
            for (channel in 0 until channels) {
                val sample = if (isFloat) {
                    floats?.get(frame * channels + channel) ?: 0f
                } else {
                    (shorts?.get(frame * channels + channel) ?: 0) / 32768f
                }
                mono += sample
            }
            mono /= channels

            val sampleUs = bufferStartUs + frame * 1_000_000L / sampleRate
            if (sampleUs < originUs) continue
            if (sampleUs > limitUs) break
            val bucket = ((sampleUs - originUs) / bucketUs).toInt()
            if (bucket !in sumSquares.indices) continue
            sumSquares[bucket] += (mono * mono).toDouble()
            samplesPerBucket[bucket]++
        }
    }

    private fun openExtractor(
        extractor: MediaExtractor,
        uri: Uri,
        headers: Map<String, String>
    ): Boolean {
        return try {
            when {
                uri.scheme.equals("file", ignoreCase = true) || uri.scheme.isNullOrBlank() -> {
                    val rawPath = uri.path ?: uri.toString()
                    val path = runCatching { Uri.decode(rawPath) }.getOrDefault(rawPath)
                    if (!File(path).exists()) return false
                    extractor.setDataSource(path)
                }

                uri.scheme.equals("content", ignoreCase = true) -> {
                    extractor.setDataSource(context, uri, null)
                }

                else -> {
                    if (headers.isEmpty()) {
                        extractor.setDataSource(uri.toString())
                    } else {
                        extractor.setDataSource(uri.toString(), HashMap(headers))
                    }
                }
            }
            true
        } catch (e: Exception) {
            Log.d(TAG, "MediaExtractor não suporta a fonte para análise de áudio: ${e.message}")
            false
        }
    }

    private fun MediaFormat.getIntegerOrDefault(key: String, fallback: Int): Int =
        if (containsKey(key)) getInteger(key) else fallback

    companion object {
        private const val TAG = "AudioEnergyAnalyzer"
        const val DEFAULT_BUCKET_MS = 20L
        private const val INPUT_TIMEOUT_US = 10_000L
        private const val MAX_ANALYSIS_WALL_MS = 25_000L
        private const val MAX_BUCKETS = 30_000
    }
}
