package com.lvbao.opennetcon.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

/**
 * Đo tốc độ bằng endpoint công khai của Cloudflare (speed.cloudflare.com).
 * Muốn dùng máy chủ khác thì đổi DOWN / UP bên dưới.
 */
object SpeedTest {
    private const val DOWN = "https://speed.cloudflare.com/__down?bytes=25000000"
    private const val UP = "https://speed.cloudflare.com/__up"
    private const val STREAMS = 4

    /** Trả về (độ trễ trung bình ms, jitter ms). -1 nếu lỗi. */
    suspend fun latency(): Pair<Double, Double> = withContext(Dispatchers.IO) {
        val samples = mutableListOf<Double>()
        repeat(6) {
            val t0 = System.nanoTime()
            try {
                Socket().use { s -> s.connect(InetSocketAddress("1.1.1.1", 443), 2000) }
                samples.add((System.nanoTime() - t0) / 1e6)
            } catch (e: Exception) {
                // bỏ qua mẫu lỗi
            }
        }
        if (samples.isEmpty()) {
            Pair(-1.0, -1.0)
        } else {
            val jitter = if (samples.size < 2) 0.0 else samples.zipWithNext { a, b -> abs(a - b) }.average()
            Pair(samples.average(), jitter)
        }
    }

    suspend fun download(durationMs: Long, onMbps: (Double) -> Unit): Double =
        runParallel(durationMs, onMbps) { total, deadline ->
            val buf = ByteArray(64 * 1024)
            while (System.nanoTime() < deadline) {
                val c = URL(DOWN).openConnection() as HttpURLConnection
                c.connectTimeout = 5000
                c.readTimeout = 5000
                try {
                    c.inputStream.use { ins ->
                        while (System.nanoTime() < deadline) {
                            val n = ins.read(buf)
                            if (n < 0) break
                            total.addAndGet(n.toLong())
                        }
                    }
                } catch (e: Exception) {
                    Thread.sleep(200)
                } finally {
                    c.disconnect()
                }
            }
        }

    suspend fun upload(durationMs: Long, onMbps: (Double) -> Unit): Double =
        runParallel(durationMs, onMbps) { total, deadline ->
            val chunk = ByteArray(64 * 1024)
            val size = 4_000_000
            while (System.nanoTime() < deadline) {
                val c = URL(UP).openConnection() as HttpURLConnection
                try {
                    c.requestMethod = "POST"
                    c.doOutput = true
                    c.connectTimeout = 5000
                    c.readTimeout = 10000
                    c.setFixedLengthStreamingMode(size)
                    c.outputStream.use { os ->
                        var sent = 0
                        while (sent < size && System.nanoTime() < deadline) {
                            val n = minOf(chunk.size, size - sent)
                            os.write(chunk, 0, n)
                            sent += n
                            total.addAndGet(n.toLong())
                        }
                    }
                    c.responseCode
                } catch (e: Exception) {
                    Thread.sleep(200)
                } finally {
                    c.disconnect()
                }
            }
        }

    private suspend fun runParallel(
        durationMs: Long,
        onMbps: (Double) -> Unit,
        worker: (AtomicLong, Long) -> Unit
    ): Double = coroutineScope {
        val total = AtomicLong(0)
        val start = System.nanoTime()
        val deadline = start + durationMs * 1_000_000
        val ticker = launch {
            while (isActive) {
                delay(300)
                val secs = (System.nanoTime() - start) / 1e9
                if (secs > 0.3) onMbps(total.get() * 8 / secs / 1e6)
            }
        }
        (1..STREAMS).map {
            async(Dispatchers.IO) { runCatching { worker(total, deadline) } }
        }.awaitAll()
        ticker.cancel()
        val secs = (System.nanoTime() - start) / 1e9
        total.get() * 8 / secs / 1e6
    }
}
