package com.example.commentarysync

import android.os.SystemClock
import android.util.Log
import java.io.DataInputStream
import java.net.ServerSocket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.concurrent.thread
const val SAMPLE_RATE = 44100
/* ───────────── 1) ذاكرة دائرية لتسجيل آخر 70 ثانية من التعليق ───────────── */
class CommentaryRingBuffer(seconds: Int = 70) {
    private val capacity = seconds * SAMPLE_RATE
    private val buffer = FloatArray(capacity)
    private var writePos = 0
    private var totalWritten = 0L
    private val lock = Any()

    fun pushPcm16(pcm: ShortArray) {
        synchronized(lock) {
            for (s in pcm) {
                buffer[writePos] = s / 32768f
                writePos = (writePos + 1) % capacity
                totalWritten++
            }
        }
    }

    fun snapshot(): Pair<FloatArray, Long> {
        synchronized(lock) {
            val count = minOf(totalWritten, capacity.toLong()).toInt()
            val out = FloatArray(count)
            val startIdx = (writePos - count + capacity) % capacity
            for (i in 0 until count) {
                out[i] = buffer[(startIdx + i) % capacity]
            }
            val nowMs = SystemClock.elapsedRealtime()
            val durationMs = (count * 1000L) / SAMPLE_RATE
            return out to (nowMs - durationMs)
        }
    }
}

/* ───────────── 2) خادم الاستقبال من الآيفون عبر Wi-Fi ───────────── */
class ReceiverSyncServer(
    private val port: Int = 8080,
    private val onTvAudioReceived: (tvAudio: FloatArray, tvStartMs: Long) -> Unit
) {
    @Volatile private var running = false
    private var serverSocket: ServerSocket? = null

    fun start() {
        if (running) return
        running = true
        thread(name = "SyncServerThread") {
            try {
                serverSocket = ServerSocket(port)
                Log.d("SyncServer", "Listening on port $port")
                while (running) {
                    val client = serverSocket?.accept() ?: break
                    thread { handleClient(client) }
                }
            } catch (e: Exception) {
                if (running) Log.e("SyncServer", "Server error", e)
            }
        }
    }

    private fun handleClient(socket: java.net.Socket) {
        socket.use { s ->
            val input = DataInputStream(s.getInputStream())
            val lenBytes = ByteArray(4)
            input.readFully(lenBytes)
            val numSamples = ByteBuffer.wrap(lenBytes).order(ByteOrder.LITTLE_ENDIAN).int
            if (numSamples <= 0 || numSamples > SAMPLE_RATE * 30) return

            val pcmBytes = ByteArray(numSamples * 4)
            input.readFully(pcmBytes)
            val floatBuf = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
            val tvAudio = FloatArray(numSamples)
            floatBuf.get(tvAudio)

            val receivedAtMs = SystemClock.elapsedRealtime()
            val durationMs = (numSamples * 1000L) / SAMPLE_RATE
            val tvStartMs = receivedAtMs - durationMs

            onTvAudioReceived(tvAudio, tvStartMs)

            s.getOutputStream().write("OK\n".toByteArray())
            s.getOutputStream().flush()
        }
    }

    fun stop() {
        running = false
        try { serverSocket?.close() } catch (_: Exception) {}
    }
}

/* ───────────── 3) المدير الموحد للمزامنة التلقائية ───────────── */
class AutoSyncManager(
    port: Int = 8080,
    private val onStatusUpdate: (String) -> Unit
) {
    private val commentaryBuffer = CommentaryRingBuffer(seconds = 70)
    private val delayLine = DelayLine(maxDelayMs = 10_000)
    private val syncController = SyncController()

    private val server = ReceiverSyncServer(port = port) { tvAudio, tvStartMs ->
        onStatusUpdate("تم استلام صوت التلفاز، جاري الحساب...")
        val (comAudio, comStartMs) = commentaryBuffer.snapshot()

        if (comAudio.size <= tvAudio.size) {
            onStatusUpdate("انتظر قليلاً حتى يتجمع صوت التعليق ثم أعد المحاولة.")
            return@ReceiverSyncServer
        }

        val result = DelayEstimator.estimate(tvAudio, comAudio, tvStartMs, comStartMs)
        when (val action = syncController.decide(result)) {
            is SyncController.Action.Locked -> {
                onStatusUpdate("متطابق تماماً! (الفرق: ${result?.lagMs?.toInt()} ms)")
            }
            is SyncController.Action.DelayCommentary -> {
                delayLine.setDelayMs(action.ms)
                onStatusUpdate("تم تأخير التعليق تلقائياً بمقدار ${action.ms.toInt()} ms")
            }
            is SyncController.Action.NeedMoreTimeshift -> {
                onStatusUpdate("التعليق متأخر عن الصورة بمقدار ${action.ms.toInt()} ms (زد Video Delay)")
            }
            is SyncController.Action.Unreliable -> {
                onStatusUpdate("المطابقة غير واضحة، قرّب الآيفون من سماعة التلفاز وأعد المحاولة.")
            }
        }
    }

    fun start() {
        server.start()
        onStatusUpdate("الخادم يعمل على المنفذ 8080 - بانتظار الآيفون...")
    }

    fun stop() {
        server.stop()
    }

    fun processCommentaryAudio(pcm: ShortArray) {
        commentaryBuffer.pushPcm16(pcm)
        delayLine.process(pcm)
    }
}
