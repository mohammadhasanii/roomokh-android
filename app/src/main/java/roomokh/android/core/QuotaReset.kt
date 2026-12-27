package roomokh.android.core

import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * The monthly quota recharges on the 20th of every Jalali month.
 *
 * Pure date arithmetic (no Android classes) so it can be unit tested on the JVM.
 */
object QuotaReset {

    private const val RESET_DAY = 20

    val ZONE: ZoneId = ZoneId.of("Asia/Tehran")

    /**
     * Days from [today] to the next reset. On the 20th itself the quota has just
     * recharged, so the next month's 20th is used.
     */
    fun daysUntilReset(today: LocalDate = LocalDate.now(ZONE)): Int {
        var year = today.year - 621
        if (today.isBefore(firstDayOfYear(year))) year -= 1

        // Months 1-6 have 31 days, months 7-12 are counted as 30 (the leap or
        // short last month is covered by taking the next year's first day).
        val dayOfYear = ChronoUnit.DAYS.between(firstDayOfYear(year), today).toInt()
        var month: Int
        val day: Int
        if (dayOfYear < 186) {
            month = dayOfYear / 31 + 1
            day = dayOfYear % 31 + 1
        } else {
            month = (dayOfYear - 186) / 30 + 7
            day = (dayOfYear - 186) % 30 + 1
        }

        if (day >= RESET_DAY) {
            month += 1
            if (month > 12) {
                month = 1
                year += 1
            }
        }

        val daysBeforeMonth = if (month <= 6) (month - 1) * 31 else 186 + (month - 7) * 30
        val next = firstDayOfYear(year).plusDays((daysBeforeMonth + RESET_DAY - 1).toLong())
        return ChronoUnit.DAYS.between(today, next).toInt()
    }

    /** Length in days of the current cycle, from the last 20th to the next one. */
    fun cycleLength(today: LocalDate = LocalDate.now(ZONE)): Int {
        val next = today.plusDays(daysUntilReset(today).toLong())
        // 35 days earlier is always before the previous reset and after the one before it.
        val probe = next.minusDays(35)
        val previous = probe.plusDays(daysUntilReset(probe).toLong())
        return ChronoUnit.DAYS.between(previous, next).toInt()
    }

    /**
     * Gregorian date of the first day of a Jalali year, using the break-year
     * table of the Jalaali algorithm (accounts for leap years).
     */
    private fun firstDayOfYear(jalaliYear: Int): LocalDate {
        val breaks = intArrayOf(
            -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181,
            1210, 1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178,
        )
        val gregorianYear = jalaliYear + 621
        var leapJalali = -14
        var previous = breaks[0]
        var jump = 0
        for (i in 1 until breaks.size) {
            val current = breaks[i]
            jump = current - previous
            if (jalaliYear < current) break
            leapJalali += jump / 33 * 8 + jump % 33 / 4
            previous = current
        }
        val n = jalaliYear - previous
        leapJalali += n / 33 * 8 + (n % 33 + 3) / 4
        if (jump % 33 == 4 && jump - n == 4) leapJalali += 1
        val leapGregorian = gregorianYear / 4 - (gregorianYear / 100 + 1) * 3 / 4 - 150
        return LocalDate.of(gregorianYear, 3, 20 + leapJalali - leapGregorian)
    }
}
