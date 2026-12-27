package roomokh.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import roomokh.android.core.QuotaReset
import java.time.LocalDate

class QuotaResetTest {

    private fun days(date: String) = QuotaReset.daysUntilReset(LocalDate.parse(date))

    // 1 Farvardin 1405 is 2026-03-21, so 20 Farvardin is 2026-04-09.
    @Test
    fun dayBeforeTheTwentieth() = assertEquals(1, days("2026-04-08"))

    @Test
    fun onTheTwentiethCountsToNextMonth() = assertEquals(31, days("2026-04-09"))

    @Test
    fun afterTheTwentieth() = assertEquals(30, days("2026-04-10"))

    @Test
    fun thirtyDayMonth() = assertEquals(30, days("2026-10-12")) // 20 Mehr 1405

    @Test
    fun acrossYearEndLeapEsfand() = assertEquals(29, days("2025-03-11")) // 21 Esfand 1403

    @Test
    fun acrossYearEndShortEsfand() = assertEquals(28, days("2026-03-12")) // 21 Esfand 1404

    @Test
    fun alwaysCountsDownOverSeveralYears() {
        var previous = days("2024-01-01")
        var date = LocalDate.parse("2024-01-02")
        while (date.year < 2032) {
            val current = QuotaReset.daysUntilReset(date)
            assertTrue("$date: $current", current in 1..31)
            if (previous > 1) assertEquals(date.toString(), previous - 1, current)
            previous = current
            date = date.plusDays(1)
        }
    }
}
