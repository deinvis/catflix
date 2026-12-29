package com.catflix.core.player.subtitle

import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.text.CuesWithTiming
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import androidx.media3.extractor.text.SubtitleParser
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Sincronização automática de legendas cruzando intervalos de cues do texto
 * com o envelope de atividade sonora do áudio.
 *
 * Melhorias em relação à versão original:
 *  - pontuação F1 (precisão + recall) em vez de apenas cobertura de cues,
 *    evitando que legendas longas/deslocadas para fora da janela "roubem" o score;
 *  - janelas de áudio recortadas ao intervalo analisado;
 *  - busca em duas passadas (grosseira 100 ms + refinamento 20 ms) com desempate
 *    estável em favor do menor deslocamento absoluto;
 *  - [estimateOffsetMultiWindow] para consolidar vários trechos de áudio e
 *    reduzir falsos positivos em fontes HLS segmentadas.
 */
@OptIn(UnstableApi::class)
object SubtitleSyncEngine {

    private const val TAG = "SubtitleSyncEngine"

    data class TimedCue(
        val startMs: Long,
        val endMs: Long
    )

    data class AudioWindow(
        val startMs: Long,
        val bucketMs: Long,
        val values: FloatArray
    )

    data class Result(
        /** Deslocamento calculado em milissegundos (positivo atrasa, negativo adianta). */
        val offsetMs: Long,
        /** Pontuação de sobreposição inicial antes da sincronização (0..1). */
        val baselineScore: Float,
        /** Pontuação de sobreposição otimizada após a sincronização (0..1). */
        val bestScore: Float
    ) {
        val improvement: Float get() = bestScore - baselineScore
    }

    const val SHIFT_STEP_MS = 100L
    const val FINE_SHIFT_STEP_MS = 20L
    const val DEFAULT_MAX_OFFSET_MS = 30_000L

    private const val MIN_AUDIO_LEVEL = 60f / 32_768f
    private const val MIN_LEVEL_ABOVE_FLOOR = 20f / 32_768f
    private const val LOW_PERCENTILE = 20
    private const val HIGH_PERCENTILE = 90
    private const val MAX_SILENCE_GAP_MS = 250L
    private const val MIN_ACTIVITY_MS = 100L
    private const val SCORE_EPSILON = 1e-12

    fun parseCues(bytes: ByteArray, mimeType: String): List<TimedCue> {
        if (bytes.isEmpty()) return emptyList()
        val format = Format.Builder().setSampleMimeType(mimeType).build()
        return try {
            val parser = DefaultSubtitleParserFactory().create(format)
            val cues = mutableListOf<TimedCue>()
            parser.parse(bytes, SubtitleParser.OutputOptions.allCues()) { cuesWithTiming ->
                cuesWithTiming.toTimedCue()?.let(cues::add)
            }
            cues
        } catch (e: Exception) {
            Log.w(TAG, "Falha ao interpretar legendas para sincronização", e)
            emptyList()
        }
    }

    private fun CuesWithTiming.toTimedCue(): TimedCue? {
        if (startTimeUs == C.TIME_UNSET) return null
        val chars = cues.sumOf { cue -> cue.text?.length ?: 0 }
        if (chars <= 0) return null
        val startMs = startTimeUs / 1000L
        val endMs = when {
            durationUs == C.TIME_UNSET -> startMs + 2_000L
            else -> startMs + durationUs / 1000L
        }
        if (endMs <= startMs) return null
        return TimedCue(startMs = startMs, endMs = endMs)
    }

    fun estimateOffset(
        cues: List<TimedCue>,
        energyStartMs: Long,
        bucketMs: Long,
        energyValues: FloatArray,
        maxOffsetMs: Long = DEFAULT_MAX_OFFSET_MS,
        stepMs: Long = SHIFT_STEP_MS
    ): Result? = estimateOffsetMultiWindow(
        cues = cues,
        windows = listOf(AudioWindow(energyStartMs, bucketMs, energyValues)),
        maxOffsetMs = maxOffsetMs,
        stepMs = stepMs
    )

    /**
     * Estima um único deslocamento global consolidando múltiplas janelas de áudio
     * (por exemplo, trechos consecutivos de um stream HLS).
     */
    fun estimateOffsetMultiWindow(
        cues: List<TimedCue>,
        windows: List<AudioWindow>,
        maxOffsetMs: Long = DEFAULT_MAX_OFFSET_MS,
        stepMs: Long = SHIFT_STEP_MS
    ): Result? {
        val prepared = windows.mapNotNull { window ->
            if (window.values.size < 10 || window.bucketMs <= 0L) return@mapNotNull null
            val activity = detectActivity(window.values, window.bucketMs)
            if (activity.none { it }) return@mapNotNull null
            val prefix = IntArray(window.values.size + 1)
            for (i in activity.indices) {
                prefix[i + 1] = prefix[i] + if (activity[i]) 1 else 0
            }
            val activeTotal = prefix[activity.size].toLong()
            val relevant = cues.filter {
                it.endMs > window.startMs && it.startMs < window.startMs + activity.size * window.bucketMs
            }
            if (relevant.isEmpty() || activeTotal <= 0L) return@mapNotNull null
            ScoredWindow(
                startMs = window.startMs,
                bucketMs = window.bucketMs,
                frames = activity.size,
                prefix = prefix,
                activeTotal = activeTotal,
                relevant = relevant
            )
        }
        if (prepared.isEmpty() || stepMs <= 0L) return null

        fun score(offsetMs: Long): Double {
            var weighted = 0.0
            var totalWeight = 0L
            for (w in prepared) {
                var activeInCue = 0L
                var cueFrames = 0L
                for (cue in w.relevant) {
                    val start = ((cue.startMs + offsetMs - w.startMs).toDouble() / w.bucketMs).roundToInt()
                    val end = ((cue.endMs + offsetMs - w.startMs).toDouble() / w.bucketMs).roundToInt()
                    val effectiveEnd = maxOf(start + 1, end)
                    val clippedStart = start.coerceIn(0, w.frames)
                    val clippedEnd = effectiveEnd.coerceIn(clippedStart, w.frames)
                    activeInCue += (w.prefix[clippedEnd] - w.prefix[clippedStart]).toLong()
                    cueFrames += (effectiveEnd - start).toLong()
                }
                if (cueFrames <= 0L) continue
                val recall = activeInCue.toDouble() / cueFrames
                val precision = activeInCue.toDouble() / w.activeTotal
                val f1 = if (recall + precision <= 0.0) 0.0 else 2.0 * precision * recall / (precision + recall)
                val weight = w.frames.toLong()
                weighted += f1 * weight
                totalWeight += weight
            }
            return if (totalWeight <= 0L) 0.0 else weighted / totalWeight
        }

        val bucketMs = prepared.first().bucketMs
        val maxFrames = (maxOffsetMs / bucketMs).toInt().coerceAtLeast(1)
        val stepFrames = (stepMs / bucketMs).toInt().coerceAtLeast(1)

        val baselineScore = score(0L)
        var bestOffsetMs = 0L
        var bestScore = baselineScore

        // Pass 1: coarse search
        var offsetFrames = -maxFrames
        while (offsetFrames <= maxFrames) {
            val candidateOffset = offsetFrames * bucketMs
            val candidate = score(candidateOffset)
            val isBetter = candidate > bestScore + SCORE_EPSILON
            val isTie = abs(candidate - bestScore) <= SCORE_EPSILON
            if (isBetter || (isTie && abs(candidateOffset) < abs(bestOffsetMs))) {
                bestOffsetMs = candidateOffset
                bestScore = candidate
            }
            offsetFrames += stepFrames
        }

        // Pass 2: fine refinement around the coarse peak (20 ms steps)
        val fineStepFrames = (FINE_SHIFT_STEP_MS / bucketMs).toInt().coerceAtLeast(1)
        val fineRadiusMs = stepFrames * bucketMs
        var fineOffset = bestOffsetMs - fineRadiusMs
        val fineEnd = bestOffsetMs + fineRadiusMs
        while (fineOffset <= fineEnd) {
            val clamped = fineOffset.coerceIn(-maxOffsetMs, maxOffsetMs)
            val candidate = score(clamped)
            val isBetter = candidate > bestScore + SCORE_EPSILON
            val isTie = abs(candidate - bestScore) <= SCORE_EPSILON
            if (isBetter || (isTie && abs(clamped) < abs(bestOffsetMs))) {
                bestOffsetMs = clamped
                bestScore = candidate
            }
            fineOffset += fineStepFrames * bucketMs
        }

        return Result(
            offsetMs = bestOffsetMs.coerceIn(-maxOffsetMs, maxOffsetMs),
            baselineScore = baselineScore.toFloat(),
            bestScore = bestScore.toFloat()
        )
    }

    fun detectActivity(values: FloatArray, bucketMs: Long): BooleanArray {
        if (values.isEmpty() || bucketMs <= 0L) return BooleanArray(0)

        val ordered = values.sortedArray()
        val lastIndex = ordered.size - 1
        val low = ordered[lastIndex * LOW_PERCENTILE / 100]
        val high = ordered[lastIndex * HIGH_PERCENTILE / 100]
        val threshold = maxOf(
            MIN_AUDIO_LEVEL,
            low + maxOf(MIN_LEVEL_ABOVE_FLOOR, (high - low) * 0.20f)
        )
        val activity = BooleanArray(values.size) { values[it] >= threshold }

        val maxGapFrames = (MAX_SILENCE_GAP_MS / bucketMs).toInt()
        if (maxGapFrames > 0) {
            var index = 0
            while (index < activity.size) {
                if (activity[index]) {
                    index++
                    continue
                }
                val gapStart = index
                while (index < activity.size && !activity[index]) index++
                if (gapStart > 0 && index < activity.size && index - gapStart <= maxGapFrames) {
                    for (i in gapStart until index) activity[i] = true
                }
            }
        }

        val minRunFrames = (MIN_ACTIVITY_MS / bucketMs).toInt().coerceAtLeast(1)
        var index = 0
        while (index < activity.size) {
            if (!activity[index]) {
                index++
                continue
            }
            val runStart = index
            while (index < activity.size && activity[index]) index++
            if (index - runStart < minRunFrames) {
                for (i in runStart until index) activity[i] = false
            }
        }

        return activity
    }

    private data class ScoredWindow(
        val startMs: Long,
        val bucketMs: Long,
        val frames: Int,
        val prefix: IntArray,
        val activeTotal: Long,
        val relevant: List<TimedCue>
    )
}
