package com.example.commentarysync

import kotlin.math.sqrt

data class DelayResult(
    val lagMs: Double,
    val confidence: Double
)

object DelayEstimator {
    private const val SAMPLE_RATE = 44100

    fun estimate(
        tvAudio: FloatArray,
        comAudio: FloatArray,
        tvStartMs: Long,
        comStartMs: Long
    ): DelayResult? {
        if (tvAudio.isEmpty() || comAudio.size <= tvAudio.size) return null

        val maxShift = comAudio.size - tvAudio.size
        val step = (SAMPLE_RATE / 200).coerceAtLeast(1)
        var bestLagSamples = 0
        var bestScore = Double.NEGATIVE_INFINITY

        var tvEnergy = 0.0
        var i = 0
        while (i < tvAudio.size) {
            val v = tvAudio[i].toDouble()
            tvEnergy += v * v
            i += step
        }
        if (tvEnergy <= 1e-6) return null

        var shift = 0
        while (shift <= maxShift) {
            var dot = 0.0
            var comEnergy = 0.0
            var j = 0
            while (j < tvAudio.size) {
                val a = tvAudio[j].toDouble()
                val b = comAudio[shift + j].toDouble()
                dot += a * b
                comEnergy += b * b
                j += step
            }
            val denom = sqrt(tvEnergy * comEnergy)
            val score = if (denom > 1e-6) dot / denom else 0.0
            if (score > bestScore) {
                bestScore = score
                bestLagSamples = shift
            }
            shift += step
        }

        if (bestScore < 0.2) return null

        val matchedComTimeMs = comStartMs + (bestLagSamples * 1000.0) / SAMPLE_RATE
        val lagMs = tvStartMs - matchedComTimeMs
        return DelayResult(lagMs = lagMs, confidence = bestScore)
    }
}
