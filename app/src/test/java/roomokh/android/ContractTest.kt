package roomokh.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import roomokh.android.core.Insights
import roomokh.android.data.model.ServiceDashboard
import roomokh.android.network.ServiceDashboardParser

/** Contract figures must agree, and raw placeholders must not win. */
class ContractTest {

    private fun page(counter: String? = "7 روز", progress: Boolean = true, extra: String = ""): String {
        val info = """<div class="mySerDash-progressInfo">
            <span>6 ماه 15 روز 11 ساعت 48 دقیقه </span><span>54%</span></div>"""
        return """<div class="mySerDash-serviceCard">${if (progress) info else ""}
            <div class="mySerDash-infoBox"><div class="mySerDash-infoLabel">زمان بسته</div>
            <div class="mySerDash-infoValue">360 روز</div></div></div>
            ${counter?.let { "<b id=\"myRmDrSr-days\">$it</b>" }.orEmpty()}$extra"""
    }

    private fun check(data: ServiceDashboard, left: Int = 195) {
        assertEquals(left, data.contractDaysLeft)
        assertEquals(360 - left, data.contractDaysUsed)
        assertEquals(54, data.contractPercentLeft)
        assertEquals(Insights.Zone.GOOD, Insights.zone(data.contractPercentLeft!!))
    }

    @Test
    fun progressInfoBeatsThePlaceholderCounter() = check(ServiceDashboardParser.parseRaw(page()))

    @Test
    fun counterMissing() = check(ServiceDashboardParser.parseRaw(page(counter = null)))

    @Test
    fun progressInfoMissing() {
        val bar = """<div class="progress-bar" style="width:54%"></div>"""
        val data = ServiceDashboardParser.parseRaw(
            page(progress = false).replace("<div class=\"mySerDash-infoBox\">", "$bar<div class=\"mySerDash-infoBox\">")
        )
        // 54% of 360; the placeholder 7 is not used.
        check(data, left = 194)
    }

    @Test
    fun nothingKnown() {
        val data = ServiceDashboard()
        assertNull(data.contractDaysLeft)
        assertNull(data.contractDaysUsed)
        assertNull(data.contractPercentLeft)
    }

    @Test
    fun mergeKeepsTheServerBreakdown() {
        val raw = ServiceDashboardParser.parseRaw(page())
        check(raw.mergedWith(ServiceDashboardParser.parse(page(counter = "۱۹۵ روز"))))
        check(raw.mergedWith(ServiceDashboardParser.parse(page(counter = "7 روز"))))
    }

    @Test
    fun suspiciousRawValuesAreWithheldButRenderedZeroStays() {
        val zero = """<div id="credit">0</div><div id="temp">5</div>
            <script>document.getElementById('temp').innerHTML = data.temp;</script>"""
        val raw = ServiceDashboardParser.parseRaw(page(extra = zero))
        assertNull(raw.remainingQuotaGb)
        assertNull(raw.timedTrafficGb)
        assertTrue(raw.hasPlaceholders)
        val merged = raw.mergedWith(ServiceDashboardParser.parse(page(extra = zero)))
        assertEquals(0.0, merged.remainingQuotaGb!!, 0.0)
    }
}
