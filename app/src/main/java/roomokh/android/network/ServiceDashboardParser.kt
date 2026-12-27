package roomokh.android.network

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import roomokh.android.core.toAsciiDigits
import roomokh.android.data.model.ContractTime
import roomokh.android.data.model.ServiceDashboard
import roomokh.android.data.model.ServiceStatus
import roomokh.android.speedtest.SpeedMath

/**
 * Reads the server rendered service page. Every field is optional.
 * The Persian literals here only match the server's markup; none are displayed.
 */
object ServiceDashboardParser {

    private const val LABEL_USERNAME = "شماره مجازی سرویس"
    private const val LABEL_QUOTA = "اعتبار بسته"
    private const val LABEL_DURATION = "زمان بسته"
    private const val LABEL_VOLUME = "حجم بسته"
    private const val LABEL_STATUS = "وضعیت سرویس"
    private const val VALUE_ACTIVE = "فعال"
    private const val UNIT_MEGABYTE = "مگابایت"
    private const val UNIT_TERABYTE = "ترابایت"

    private val integer = Regex("""\d+""")
    private val decimal = Regex("""\d+(\.\d+)?""")
    private val percent = Regex("""(\d+)\s*[%٪]""")
    private val whitespace = Regex("""\s+""")
    private val styleWidth = Regex("""width\s*:\s*(\d+)""", RegexOption.IGNORE_CASE)
    private val timePart = Regex("""(\d+)\s*(سال|ماه|هفته|روز|ساعت|دقیقه|ثانیه)""")
    private val scriptRedirect = Regex(
        """(location(\.href)?\s*=\s*|location\.(replace|assign)\(\s*|http-equiv=["']refresh["'][^>]*url=)["']?[^"'>\s]*login""",
        RegexOption.IGNORE_CASE,
    )

    /**
     * Parses the page as sent by the server, before any script has run. Values
     * that an inline script overwrites, or a zero that may only be a starting
     * value, are withheld so the rendered page can supply them.
     */
    fun parseRaw(html: String): ServiceDashboard {
        val data = parse(html)
        val document = Jsoup.parse(html)
        val scripts = document.select("script").joinToString("\n") { it.data() }
        fun placeholder(id: String, value: Number?) =
            value != null && (value.toDouble() == 0.0 || assigns(scripts, id))

        val credit = placeholder("credit", data.remainingQuotaGb)
        val timed = placeholder("temp", data.timedTrafficGb)
        val extra = placeholder("permanent", data.extraTrafficGb)
        val days = placeholder("myRmDrSr-days", data.statedDaysLeft)
        return data.copy(
            remainingQuotaGb = data.remainingQuotaGb.takeUnless { credit },
            timedTrafficGb = data.timedTrafficGb.takeUnless { timed },
            extraTrafficGb = data.extraTrafficGb.takeUnless { extra },
            statedDaysLeft = data.statedDaysLeft.takeUnless { days },
            hasPlaceholders = credit || timed || extra || days,
        )
    }

    /** True when a script writes into the element with [id]. */
    private fun assigns(scripts: String, id: String): Boolean = Regex(
        """(getElementById\(\s*["']$id["']\s*\)|querySelector\(\s*["']#$id["']\s*\))\s*\.\s*(innerHTML|innerText|textContent)\s*=[^=]""" +
            """|\(\s*["']#$id["']\s*\)\s*\.\s*(html|text)\(\s*[^)\s]"""
    ).containsMatchIn(scripts)

    fun parse(html: String): ServiceDashboard {
        val document = Jsoup.parse(html)
        val usernameLabel = document.select(".mySerDash-timeLabel")
            .firstOrNull { LABEL_USERNAME in it.clean() }
        val card: Element = usernameLabel?.closest(".mySerDash-serviceCard")
            ?: document.selectFirst(".mySerDash-serviceCard")
            ?: document

        val spans = card.selectFirst(".mySerDash-progressInfo")
            ?.select("span")?.map { it.clean() }.orEmpty()
        val time = spans.firstNotNullOfOrNull { parseTime(it) }

        val sharePercent = spans.firstNotNullOfOrNull { percent.find(it)?.groupValues?.get(1)?.toIntOrNull() }
            ?: card.selectFirst(".progress-bar")?.attr("style")?.toAsciiDigits()
                ?.let { styleWidth.find(it)?.groupValues?.get(1)?.toIntOrNull() }

        return ServiceDashboard(
            username = usernameLabel?.let { valueAfter(it) }?.takeIf { it.isNotEmpty() },
            planMbps = card.selectFirst(".mySerDash-serviceSubtitle")?.clean()?.let(SpeedMath::planMbps),
            remainingQuotaGb = parseQuota(document),
            packageVolumeGb = infoValue(card, LABEL_VOLUME)?.let { toGigabytes(it, it) },
            packageDurationDays = infoValue(card, LABEL_DURATION)?.let { firstInt(it) },
            timedTrafficGb = parseTraffic(document, "temp"),
            extraTrafficGb = parseTraffic(document, "permanent"),
            statedDaysLeft = document.getElementById("myRmDrSr-days")?.let { firstInt(it.clean()) },
            contractTime = time,
            contractRemainingPercent = sharePercent?.coerceIn(0, 100),
            listStatus = parseListStatus(document),
            cardStatus = toStatus(card.selectFirst(".mySerDash-serviceStatus")?.clean()),
        )
    }

    /** True when the response is the login page (or a redirect to it) instead of the service page. */
    fun isLoginPage(html: String, finalPath: String): Boolean {
        if (finalPath.split('/').contains("login")) return true
        if (!parse(html).isEmpty) return false
        return scriptRedirect.containsMatchIn(html) ||
            Jsoup.parse(html).selectFirst(
                "[name=captchaCode], #captchaCode, [name=otpCode], img[src*=securimage]"
            ) != null
    }

    private fun parseListStatus(document: Document): ServiceStatus = toStatus(
        document.select("li.list-group-item")
            .firstOrNull { LABEL_STATUS in it.clean() }
            ?.selectFirst(".label")
            ?.clean()
    )

    private fun toStatus(label: String?): ServiceStatus = when {
            label.isNullOrEmpty() -> ServiceStatus.UNKNOWN
            // Exact match on purpose: the word for "inactive" contains the word for "active".
            label == VALUE_ACTIVE -> ServiceStatus.ONLINE
            else -> ServiceStatus.OFFLINE
    }

    private fun parseQuota(document: Document): Double? {
        val value = document.getElementById("credit")
            ?: document.select(".remainedQuotaItem")
                .firstOrNull { LABEL_QUOTA in it.clean() }
                ?.selectFirst(".remainedQuotaValue")
            ?: return null
        return quotaValue(value)
    }

    /** "-" or an empty value means none. */
    private fun parseTraffic(document: Document, id: String): Double? =
        document.getElementById(id)?.let(::quotaValue)

    private fun quotaValue(value: Element): Double? {
        val unit = value.closest(".remainedQuotaItem")?.selectFirst(".remainedQuotaUnit")?.clean().orEmpty()
        return toGigabytes(value.clean(), unit)
    }

    private fun toGigabytes(value: String, unit: String): Double? {
        val normalized = value.replace("٬", "").replace(",", "").replace('٫', '.')
        val number = decimal.find(normalized)?.value?.toDoubleOrNull() ?: return null
        return when {
            UNIT_MEGABYTE in unit -> number / 1024
            UNIT_TERABYTE in unit -> number * 1024
            else -> number
        }
    }

    private fun infoValue(card: Element, label: String): String? =
        card.select(".mySerDash-infoBox")
            .firstOrNull { label in it.selectFirst(".mySerDash-infoLabel")?.clean().orEmpty() }
            ?.selectFirst(".mySerDash-infoValue")
            ?.clean()

    private fun valueAfter(label: Element): String? =
        label.nextElementSibling()?.takeIf { it.hasClass("mySerDash-timeValue") }?.clean()

    private fun parseTime(text: String): ContractTime? {
        val parts = timePart.findAll(text).associate { match ->
            match.groupValues[2] to (match.groupValues[1].toIntOrNull() ?: 0)
        }
        if (parts.isEmpty()) return null
        return ContractTime(
            years = parts["سال"] ?: 0,
            months = parts["ماه"] ?: 0,
            weeks = parts["هفته"] ?: 0,
            days = parts["روز"] ?: 0,
            hours = parts["ساعت"] ?: 0,
            minutes = parts["دقیقه"] ?: 0,
        )
    }

    private fun firstInt(text: String): Int? = integer.find(text)?.value?.toIntOrNull()

    /** Element text with ASCII digits, unified Arabic/Persian letters and single spaces. */
    private fun Element.clean(): String = text()
        .toAsciiDigits()
        .replace('ي', 'ی')
        .replace('ك', 'ک')
        .replace('\u00A0', ' ')
        .replace(whitespace, " ")
        .trim()
}
