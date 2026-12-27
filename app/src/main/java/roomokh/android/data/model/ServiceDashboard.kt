package roomokh.android.data.model

import kotlin.math.roundToInt

enum class ServiceStatus { ONLINE, OFFLINE, UNKNOWN }

/** Remaining contract time as broken down by the server. */
data class ContractTime(
    val years: Int = 0,
    val months: Int = 0,
    val weeks: Int = 0,
    val days: Int = 0,
    val hours: Int = 0,
    val minutes: Int = 0,
) {
    val approximateDays: Int get() = years * 365 + months * 30 + weeks * 7 + days
}

/** Values read from the service page. A null value means the page did not provide it. */
data class ServiceDashboard(
    val username: String? = null,
    /** Line speed named in the service title. */
    val planMbps: Int? = null,
    val remainingQuotaGb: Double? = null,
    /** Timed traffic. */
    val timedTrafficGb: Double? = null,
    /** Extra (non-expiring) traffic. */
    val extraTrafficGb: Double? = null,
    val packageVolumeGb: Double? = null,
    val packageDurationDays: Int? = null,
    /** The page's day counter. Its server rendered value can be a placeholder. */
    val statedDaysLeft: Int? = null,
    val contractTime: ContractTime? = null,
    /** Share of the contract still remaining, 0..100. */
    val contractRemainingPercent: Int? = null,
    /** From the "service state" list item. */
    val listStatus: ServiceStatus = ServiceStatus.UNKNOWN,
    /** From the service card header, used only when the list item is absent. */
    val cardStatus: ServiceStatus = ServiceStatus.UNKNOWN,
    /** Some raw values were withheld as placeholders that scripts replace. */
    val hasPlaceholders: Boolean = false,
) {
    private val totalDays: Int? get() = packageDurationDays?.takeIf { it > 0 }

    /**
     * The one source for every contract figure: the server rendered time
     * breakdown, then percent of the duration, then the page's day counter
     * (ignored when it cannot fit in the duration).
     */
    val contractDaysLeft: Int?
        get() {
            val total = totalDays
            val percent = contractRemainingPercent
            return contractTime?.approximateDays
                ?: if (total != null && percent != null) {
                    (percent * total / 100.0).roundToInt()
                } else {
                    statedDaysLeft?.takeIf { total == null || it <= total }
                }
        }

    val contractDaysUsed: Int?
        get() {
            val total = totalDays ?: return null
            val left = contractDaysLeft ?: return null
            return (total - left).coerceIn(0, total)
        }

    /** Derived from [contractDaysLeft] when possible, so the figures always agree. */
    val contractPercentLeft: Int?
        get() {
            val total = totalDays
            val left = contractDaysLeft
            return if (total != null && left != null) {
                (left * 100.0 / total).roundToInt().coerceIn(0, 100)
            } else {
                contractRemainingPercent
            }
        }

    val status: ServiceStatus get() = if (listStatus != ServiceStatus.UNKNOWN) listStatus else cardStatus

    val isEmpty: Boolean get() = copy(hasPlaceholders = false) == ServiceDashboard()

    /** Keeps every value already known and takes the missing ones from [other]. */
    fun mergedWith(other: ServiceDashboard) = ServiceDashboard(
        username = username ?: other.username,
        planMbps = planMbps ?: other.planMbps,
        remainingQuotaGb = remainingQuotaGb ?: other.remainingQuotaGb,
        timedTrafficGb = timedTrafficGb ?: other.timedTrafficGb,
        extraTrafficGb = extraTrafficGb ?: other.extraTrafficGb,
        packageVolumeGb = packageVolumeGb ?: other.packageVolumeGb,
        packageDurationDays = packageDurationDays ?: other.packageDurationDays,
        // The rendered counter replaces the raw one, which may be a placeholder.
        statedDaysLeft = other.statedDaysLeft ?: statedDaysLeft,
        contractTime = contractTime ?: other.contractTime,
        contractRemainingPercent = contractRemainingPercent ?: other.contractRemainingPercent,
        listStatus = if (listStatus != ServiceStatus.UNKNOWN) listStatus else other.listStatus,
        cardStatus = if (cardStatus != ServiceStatus.UNKNOWN) cardStatus else other.cardStatus,
    )
}
