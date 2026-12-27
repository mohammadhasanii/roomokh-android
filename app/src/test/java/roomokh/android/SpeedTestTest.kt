package roomokh.android

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import roomokh.android.speedtest.Sample
import roomokh.android.speedtest.SpeedConfig
import roomokh.android.speedtest.SpeedError
import roomokh.android.speedtest.SpeedMath
import roomokh.android.speedtest.SpeedTestEngine
import roomokh.android.speedtest.SpeedTestException
import roomokh.android.ui.speed.gaugeFraction

class SpeedTestTest {

    private val server = MockWebServer()
    private val requests = java.util.concurrent.CopyOnWriteArrayList<RecordedRequest>()

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
    }

    private fun engine(respond: (RecordedRequest) -> MockResponse): SpeedTestEngine {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requests.add(request)
                return respond(request)
            }
        }
        server.start()
        return SpeedTestEngine(
            SpeedConfig(
                baseUrl = server.url("/").toString().trimEnd('/'),
                durationMs = 800, rampUpMs = 200, windowMs = 60, tickMs = 30,
                workers = 2, pings = 4, backoffMs = 10,
                minChunk = 20_000, maxDownloadChunk = 200_000, maxUploadChunk = 100_000,
            )
        )
    }

    private val ok = { request: RecordedRequest ->
        val bytes = request.requestUrl?.queryParameter("bytes")?.toInt() ?: 0
        MockResponse().setBody(Buffer().write(ByteArray(bytes)))
            .addHeader("Server-Timing", "cfSpeedEdge;dur=1, cfSpeedWorker;dur=2")
    }

    /** 1 MB every 100 ms is 80 Mbps. */
    private fun steady(to: Long, perTick: Long = 1_000_000) =
        (1..to / 100).map { Sample(it * 100, it * perTick) }

    @Test
    fun throughputIgnoresRampUpAndOutliers() {
        assertEquals(80.0, SpeedMath.throughput(steady(10_000))!!, 0.001)
        // A slow start and one stalled window change nothing.
        val samples = steady(10_000).map {
            when {
                it.timeMs <= 2_000 -> Sample(it.timeMs, it.bytes / 10)
                else -> Sample(it.timeMs, it.bytes - 18_000_000 - if (it.timeMs in 5_000..5_400) 2_000_000 else 0)
            }
        }
        assertEquals(80.0, SpeedMath.throughput(samples)!!, 0.001)
        assertNull(SpeedMath.throughput(steady(3_000)))
    }

    @Test
    fun pingStatisticsAndChunkScaling() {
        assertEquals(25.0, SpeedMath.median(listOf(40.0, 20.0, 10.0, 30.0)), 0.001)
        assertEquals(15.0, SpeedMath.jitter(listOf(10.0, 30.0, 20.0)), 0.001)
        assertEquals(2_000_000, SpeedMath.nextChunk(1_000_000, 500, 100_000, 25_000_000))
        assertEquals(25_000_000, SpeedMath.nextChunk(25_000_000, 100, 100_000, 25_000_000))
        assertEquals(100_000, SpeedMath.nextChunk(100_000, 10_000, 100_000, 25_000_000))
    }

    @Test
    fun planSpeedAndGaugeScale() {
        assertEquals(1000, SpeedMath.planMbps("تانوما 450 گیگ - قرارداد 12 ماهه- 1000Mb پس پرداخت"))
        assertNull(SpeedMath.planMbps("450 گیگ"))
        assertEquals(0f, gaugeFraction(0f))
        assertEquals(0.9f, gaugeFraction(1000f), 0.001f)
        assertEquals(1f, gaugeFraction(9000f))
    }

    @Test
    fun fullRunSendsNothingFromThePortal() = runBlocking {
        val result = withTimeout(20_000) { engine(ok).run {} }
        assertTrue(result.downloadMbps > 0 && result.uploadMbps > 0 && result.bytesUsed > 0)
        for (request in requests) {
            for (header in listOf("Cookie", "Referer", "Origin", "X-Requested-With", "Authorization")) {
                assertNull(header, request.getHeader(header))
            }
            assertTrue(request.getHeader("User-Agent")!!.startsWith("okhttp"))
            assertEquals("identity", request.getHeader("Accept-Encoding"))
        }
    }

    @Test
    fun rateLimitingEndsInAnError() = runBlocking {
        val engine = engine { request ->
            if (request.path!!.endsWith("bytes=0")) MockResponse() else MockResponse().setResponseCode(429)
        }
        val error = runCatching { withTimeout(20_000) { engine.run {} } }.exceptionOrNull()
        assertEquals(SpeedError.RATE_LIMITED, (error as SpeedTestException).error)
    }

    @Test
    fun cancelStopsPromptly() = runBlocking {
        val engine = engine { request ->
            ok(request).throttleBody(1_000, 100, java.util.concurrent.TimeUnit.MILLISECONDS)
        }
        val job = launch(Dispatchers.Default) { engine.run {} }
        delay(500)
        withTimeout(3_000) { job.cancelAndJoin() }
    }
}
