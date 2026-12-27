package roomokh.android

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import roomokh.android.captcha.CaptchaReader
import roomokh.android.captcha.DigitRecognizer
import roomokh.android.captcha.Recognition
import roomokh.android.captcha.TemplateCaptchaReader
import roomokh.android.core.Insights
import roomokh.android.core.QuotaReset
import roomokh.android.data.model.ServiceStatus
import roomokh.android.network.ServiceDashboardParser
import java.time.LocalDate

class InsightsTest {

    private fun length(date: String) = QuotaReset.cycleLength(LocalDate.parse(date))

    @Test
    fun cycleLengthFollowsTheJalaliMonth() {
        assertEquals(31, length("2026-04-09")) // 20 Farvardin to 20 Ordibehesht 1405
        assertEquals(30, length("2026-10-12")) // 20 Mehr to 20 Aban
        assertEquals(29, length("2026-03-12")) // 20 Esfand 1404, short year
        assertEquals(30, length("2025-03-11")) // 20 Esfand 1403, leap year
    }

    @Test
    fun gbPerDay() {
        assertEquals(10.0, Insights.gbPerDay(140.0, 14)!!, 0.001)
        assertNull(Insights.gbPerDay(140.0, 0))
        assertNull(Insights.gbPerDay(null, 14))
    }

    @Test
    fun zonesAndUsedDays() {
        assertEquals(Insights.Zone.GOOD, Insights.zone(54))
        assertEquals(Insights.Zone.EXCELLENT, Insights.zone(75))
        assertEquals(Insights.Zone.ENDING_SOON, Insights.zone(25))
        assertEquals(Insights.Zone.CRITICAL, Insights.zone(24))
        assertEquals(165, Insights.daysUsed(360, 195))
        assertNull(Insights.daysUsed(null, 195))
    }

    @Test
    fun dashesAreMissingAndExtraTrafficIsRead() {
        val data = ServiceDashboardParser.parse(
            """<div id="credit">-</div><div id="temp"></div>
            <div class="remainedQuotaItem"><div id="permanent">512</div>
            <div class="remainedQuotaUnit">مگابایت</div></div>"""
        )
        assertNull(data.remainingQuotaGb)
        assertNull(data.timedTrafficGb)
        assertEquals(0.5, data.extraTrafficGb!!, 0.001)
    }

    @Test
    fun cardStatusIsOnlyAFallback() {
        val card = """<div class="mySerDash-serviceCard"><div class="mySerDash-serviceStatus">
            <span class="mySerDash-statusDot"></span> فعال </div></div>"""
        val item = """<li class="list-group-item"><span class="label">غیرفعال</span> وضعیت سرویس</li>"""
        assertEquals(ServiceStatus.ONLINE, ServiceDashboardParser.parse(card).status)
        assertEquals(ServiceStatus.OFFLINE, ServiceDashboardParser.parse(card + item).status)
    }

    @Test
    fun templateReaderFallsBackOnlyWhenUnsure() = runBlocking {
        val fallback = object : CaptchaReader {
            override suspend fun read(image: ByteArray) = "999"
        }
        suspend fun read(confidence: Float) =
            TemplateCaptchaReader(fallback) { Recognition("123", confidence) }.read(ByteArray(0))
        assertEquals("123", read(DigitRecognizer.MIN_CONFIDENCE))
        assertEquals("999", read(DigitRecognizer.MIN_CONFIDENCE - 1))
    }
}
