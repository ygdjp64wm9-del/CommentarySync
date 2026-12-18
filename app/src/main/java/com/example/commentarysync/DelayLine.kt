package com.example.commentarysync

class DelayLine(
    private val maxDelayMs: Int = 10_000,
    private val sampleRate: Int = 44100
) {
    private val capacity = (maxDelayMs * sampleRate) / 1000
    private val buffer = ShortArray(capacity.coerceAtLeast(1))
    private var writePos = 0
    @Volatile private var delaySamples = 0

    fun setDelayMs(ms: Double) {
        val target = ((ms * sampleRate) / 1000.0).toInt()
        delaySamples = target.coerceIn(0, buffer.size - 1)
    }

    fun process(pcm: ShortArray): ShortArray {
        val out = ShortArray(pcm.size)
        val d = delaySamples
        for (i in pcm.indices) {
            buffer[writePos] = pcm[i]
            val readPos = (writePos - d + buffer.size) % buffer.size
            out[i] = buffer[readPos]
            writePos = (writePos + 1) % buffer.size
        }
        return out
    }
}
