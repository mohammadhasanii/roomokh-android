package roomokh.android.speedtest

import java.io.IOException
import java.io.InterruptedIOException
import java.util.Random
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import okio.BufferedSink

enum class SpeedPhase { PING, DOWNLOAD, UPLOAD }

enum class SpeedError { OFFLINE, TIMEOUT, RATE_LIMITED, SERVER }

class SpeedTestException(val error: SpeedError) : Exception(error.name)

data class SpeedProgress(
    val phase: SpeedPhase,
    /** Live rate, zero during ping. */
    val mbps: Double = 0.0,
    /** Live rates of this phase, oldest first. */
    val history: List<Float> = emptyList(),
    val bytesUsed: Long = 0,
)

data class SpeedResult(
    val downloadMbps: Double,
    val uploadMbps: Double,
    val pingMs: Double,
    val jitterMs: Double,
    val bytesUsed: Long,
    val measuredAt: Long,
)

data class SpeedConfig(
    val baseUrl: String = "https://speed.cloudflare.com",
    val durationMs: Long = 12_000,
    val rampUpMs: Long = SpeedMath.RAMP_UP_MS,
    val windowMs: Long = SpeedMath.WINDOW_MS,
    val tickMs: Long = 150,
    val workers: Int = 6,
    val pings: Int = 18,
    val backoffMs: Long = 500,
    val minChunk: Long = 100_000,
    /** Cloudflare refuses very large single requests, so volume comes from looping. */
    val maxDownloadChunk: Long = 25_000_000,
    val maxUploadChunk: Long = 10_000_000,
)

/** Runs ping, download and upload against Cloudflare's speed test endpoints. No data cap. */
class SpeedTestEngine(
    private val config: SpeedConfig = SpeedConfig(),
    private val client: OkHttpClient = speedClient(),
    private val nanoTime: () -> Long = System::nanoTime,
) {
    suspend fun run(onProgress: (SpeedProgress) -> Unit): SpeedResult {
        onProgress(SpeedProgress(SpeedPhase.PING))
        val pings = ping()
        val used = AtomicLong()
        val download = transfer(SpeedPhase.DOWNLOAD, used, onProgress)
        val upload = transfer(SpeedPhase.UPLOAD, used, onProgress)
        return SpeedResult(
            downloadMbps = download,
            uploadMbps = upload,
            pingMs = SpeedMath.median(pings),
            jitterMs = SpeedMath.jitter(pings),
            bytesUsed = used.get(),
            measuredAt = System.currentTimeMillis(),
        )
    }

    private fun request(path: String) = Request.Builder()
        .url(config.baseUrl + path)
        .header("Accept-Encoding", "identity")
        .header("Cache-Control", "no-store")

    /** Small sequential requests on one warm connection, minus server processing time. */
    private suspend fun ping(): List<Double> = withContext(Dispatchers.IO) {
        val times = ArrayList<Double>(config.pings)
        // The first one only opens the connection.
        for (i in 0..config.pings) {
            coroutineContext.ensureActive()
            val call = client.newCall(request("/__down?bytes=0").build())
            try {
                val start = nanoTime()
                call.execute().use { response ->
                    val millis = (nanoTime() - start) / 1e6
                    if (!response.isSuccessful) throw SpeedTestException(errorFor(response.code))
                    response.body?.bytes()
                    if (i > 0) times.add((millis - serverMillis(response)).coerceAtLeast(0.1))
                }
            } catch (e: IOException) {
                coroutineContext.ensureActive()
                throw SpeedTestException(errorFor(e))
            }
        }
        times
    }

    private fun serverMillis(response: Response): Double = response.headers("Server-Timing")
        .flatMap { it.split(',') }
        .filter { it.trim().startsWith("cf", ignoreCase = true) && "dur=" in it }
        .mapNotNull { it.substringAfter("dur=").substringBefore(';').trim().toDoubleOrNull() }
        // The entries overlap, so only the longest is taken off.
        .maxOrNull() ?: 0.0

    private class Phase {
        val bytes = AtomicLong()
        val stop = AtomicBoolean()
        val alive = AtomicInteger()
        val calls: MutableSet<Call> = ConcurrentHashMap.newKeySet()

        @Volatile
        var error: SpeedError? = null
    }

    private suspend fun transfer(
        kind: SpeedPhase,
        used: AtomicLong,
        onProgress: (SpeedProgress) -> Unit,
    ): Double {
        val phase = Phase()
        val samples = ArrayList<Sample>()
        val history = ArrayList<Float>()
        val start = nanoTime()
        val usedBefore = used.get()

        onProgress(SpeedProgress(kind, bytesUsed = usedBefore))
        try {
            coroutineScope {
                phase.alive.set(config.workers)
                repeat(config.workers) {
                    launch(Dispatchers.IO) {
                        try {
                            work(kind, phase)
                        } finally {
                            phase.alive.decrementAndGet()
                        }
                    }
                }
                try {
                    var elapsed = 0L
                    while (elapsed < config.durationMs && phase.alive.get() > 0) {
                        delay(config.tickMs)
                        elapsed = (nanoTime() - start) / 1_000_000
                        samples.add(Sample(elapsed, phase.bytes.get()))
                        val live = SpeedMath.recent(samples)
                        history.add(live.toFloat())
                        onProgress(SpeedProgress(kind, live, history.toList(), usedBefore + phase.bytes.get()))
                    }
                } finally {
                    phase.stop.set(true)
                    phase.calls.forEach { it.cancel() }
                }
            }
        } finally {
            used.addAndGet(phase.bytes.get())
        }

        // No figure from a phase that died or stalled part way.
        val end = samples.lastOrNull()
        val stalled = end == null || end.timeMs < config.durationMs ||
            end.bytes == (samples.lastOrNull { it.timeMs <= end.timeMs - config.durationMs / 4 }?.bytes ?: 0)
        val result = if (stalled) null else SpeedMath.throughput(samples, config.rampUpMs, config.windowMs)
        return result ?: throw SpeedTestException(phase.error ?: SpeedError.TIMEOUT)
    }

    /** One connection: request after request until time is up. */
    private suspend fun work(kind: SpeedPhase, phase: Phase) {
        var maxChunk = if (kind == SpeedPhase.DOWNLOAD) config.maxDownloadChunk else config.maxUploadChunk
        var chunk = (config.minChunk * 10).coerceAtMost(maxChunk)
        var failures = 0
        val buffer = ByteArray(BUFFER_BYTES)

        while (coroutineContext.isActive && !phase.stop.get() && failures < MAX_FAILURES) {
            val builder = if (kind == SpeedPhase.DOWNLOAD) {
                request("/__down?bytes=$chunk")
            } else {
                request("/__up").post(CountingBody(chunk, phase))
            }
            val call = client.newCall(builder.build())
            phase.calls.add(call)
            if (phase.stop.get()) call.cancel()

            val started = nanoTime()
            var succeeded = false
            try {
                call.execute().use { response ->
                    if (response.isSuccessful) {
                        val source = response.body?.source()
                        while (source != null && !phase.stop.get()) {
                            val read = source.read(buffer)
                            if (read < 0) break
                            if (kind == SpeedPhase.DOWNLOAD) phase.bytes.addAndGet(read.toLong())
                        }
                        succeeded = true
                    } else {
                        phase.error = errorFor(response.code)
                        // Refused: ask for less.
                        maxChunk = (chunk / 2).coerceAtLeast(config.minChunk)
                        chunk = maxChunk
                    }
                }
            } catch (e: IOException) {
                if (!phase.stop.get()) phase.error = errorFor(e)
            } finally {
                phase.calls.remove(call)
            }

            if (succeeded) {
                failures = 0
                chunk = SpeedMath.nextChunk(chunk, (nanoTime() - started) / 1_000_000, config.minChunk, maxChunk)
            } else if (!phase.stop.get()) {
                failures++
                delay(config.backoffMs * failures)
            }
        }
    }

    /**
     * Writes a reused payload and counts it as it leaves, flushing every small
     * piece so little more than the socket buffer is ever counted early.
     */
    private class CountingBody(private val length: Long, private val phase: Phase) : RequestBody() {
        override fun contentType() = null
        override fun contentLength() = length
        override fun isOneShot() = true

        override fun writeTo(sink: BufferedSink) {
            var left = length
            while (left > 0) {
                if (phase.stop.get()) throw InterruptedIOException("stopped")
                val count = left.coerceAtMost(PIECE_BYTES.toLong()).toInt()
                sink.write(payload, 0, count)
                sink.flush()
                phase.bytes.addAndGet(count.toLong())
                left -= count
            }
        }
    }

    private fun errorFor(code: Int): SpeedError =
        if (code == 403 || code == 429) SpeedError.RATE_LIMITED else SpeedError.SERVER

    private fun errorFor(e: IOException): SpeedError =
        if (e is InterruptedIOException) SpeedError.TIMEOUT else SpeedError.OFFLINE

    companion object {
        private const val BUFFER_BYTES = 64 * 1024
        private const val PIECE_BYTES = 16 * 1024
        private const val MAX_FAILURES = 3

        /** Random so nothing on the way can compress it. */
        private val payload = ByteArray(PIECE_BYTES).also { Random(1).nextBytes(it) }

        /**
         * Deliberately unrelated to the portal's client: no cookies, no portal
         * headers, no cache, no logging. HTTP/1.1 so parallel transfers use
         * separate TCP connections.
         */
        fun speedClient(): OkHttpClient = OkHttpClient.Builder()
            .protocols(listOf(Protocol.HTTP_1_1))
            .cookieJar(CookieJar.NO_COOKIES)
            .followRedirects(false)
            .retryOnConnectionFailure(false)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .writeTimeout(8, TimeUnit.SECONDS)
            .build()
    }
}
