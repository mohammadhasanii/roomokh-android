package roomokh.android.data.model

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
    val remainingQuotaGb: Double? = null,
    /** Timed traffic. */
    val timedTrafficGb: Double? = null,
    /** Extra (non-expiring) traffic. */
    val extraTrafficGb: Double? = null,
    val packageVolumeGb: Double? = null,
    val packageDurationDays: Int? = null,
    /** The page's own day count, preferred over one derived from [contractTime]. */
    val statedDaysLeft: Int? = null,
    val contractTime: ContractTime? = null,
    /** Share of the contract still remaining, 0..100. */
    val contractRemainingPercent: Int? = null,
    /** From the "service state" list item. */
    val listStatus: ServiceStatus = ServiceStatus.UNKNOWN,
    /** From the service card header, used only when the list item is absent. */
    val cardStatus: ServiceStatus = ServiceStatus.UNKNOWN,
) {
    val contractDaysLeft: Int? get() = statedDaysLeft ?: contractTime?.approximateDays

    val status: ServiceStatus get() = if (listStatus != ServiceStatus.UNKNOWN) listStatus else cardStatus

    val isEmpty: Boolean get() = this == ServiceDashboard()

    /** Keeps every value already known and takes the missing ones from [other]. */
    fun mergedWith(other: ServiceDashboard) = ServiceDashboard(
        username = username ?: other.username,
        remainingQuotaGb = remainingQuotaGb ?: other.remainingQuotaGb,
        timedTrafficGb = timedTrafficGb ?: other.timedTrafficGb,
        extraTrafficGb = extraTrafficGb ?: other.extraTrafficGb,
        packageVolumeGb = packageVolumeGb ?: other.packageVolumeGb,
        packageDurationDays = packageDurationDays ?: other.packageDurationDays,
        statedDaysLeft = statedDaysLeft ?: other.statedDaysLeft,
        contractTime = contractTime ?: other.contractTime,
        contractRemainingPercent = contractRemainingPercent ?: other.contractRemainingPercent,
        listStatus = if (listStatus != ServiceStatus.UNKNOWN) listStatus else other.listStatus,
        cardStatus = if (cardStatus != ServiceStatus.UNKNOWN) cardStatus else other.cardStatus,
    )
}
