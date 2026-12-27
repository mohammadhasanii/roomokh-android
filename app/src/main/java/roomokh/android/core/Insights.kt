package roomokh.android.core

/** Values derived for the dashboard. */
object Insights {

    enum class Zone { CRITICAL, ENDING_SOON, GOOD, EXCELLENT }

    /**
     * Zone of the contract by remaining share. The site's real thresholds are
     * unknown, so four equal quarters are assumed.
     */
    fun zone(remainingPercent: Int): Zone = when {
        remainingPercent >= 75 -> Zone.EXCELLENT
        remainingPercent >= 50 -> Zone.GOOD
        remainingPercent >= 25 -> Zone.ENDING_SOON
        else -> Zone.CRITICAL
    }

    /** Average daily allowance until the reset, or null when it cannot be told. */
    fun gbPerDay(remainingGb: Double?, daysLeft: Int): Double? =
        if (remainingGb == null || remainingGb < 0 || daysLeft <= 0) null else remainingGb / daysLeft

    /** Days of the contract already used, or null when inconsistent or unknown. */
    fun daysUsed(totalDays: Int?, daysLeft: Int?): Int? =
        if (totalDays == null || daysLeft == null || daysLeft > totalDays) null else totalDays - daysLeft
}
