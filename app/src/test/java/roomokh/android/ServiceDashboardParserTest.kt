package roomokh.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import roomokh.android.data.model.ContractTime
import roomokh.android.data.model.ServiceStatus
import roomokh.android.network.ServiceDashboardParser

class ServiceDashboardParserTest {

    private fun page(
        status: String = "فعال",
        credit: String = "123.45",
        contractDays: String? = "۱۰۰ روز",
        username: String = "01100000000",
    ) = """
        <html><body>
        <div class="mySerDash-serviceCard">
          <div class="mySerDash-serviceStatus"><span class="mySerDash-statusDot"></span> فعال </div>
          <div class="mySerDash-timeLabel">شماره مجازی سرویس</div>
          <div class="mySerDash-timeValue">
              $username
          </div>
          <div class="progress"><div class="progress-bar" style="width:40%"></div></div>
          <div class="mySerDash-progressInfo">
            <span>3 ماه 10 روز 5 ساعت 20 دقیقه 8 ثانیه </span>
            <span>40%</span>
          </div>
          <div class="mySerDash-infoBox"><div class="mySerDash-infoLabel">زمان بسته</div><div class="mySerDash-infoValue">250 روز</div></div>
          <div class="mySerDash-infoBox"><div class="mySerDash-infoLabel">حجم بسته</div><div class="mySerDash-infoValue">300 گیگابایت</div></div>
        </div>
        <div class="remainedQuotaItem">
          <div class="remainedQuotaLabel">اعتبار بسته</div>
          <div class="remainedQuotaValue" id="credit">$credit</div>
          <div class="remainedQuotaUnit">گیگابایت</div>
        </div>
        ${contractDays?.let { "<b id=\"myRmDrSr-days\">$it</b>" }.orEmpty()}
        <ul><li class="list-group-item">
          <span class="pull-left">
            <span class="label label-default" style="font-weight:400; direction:ltr">  $status  </span>
          </span>
          وضعیت سرویس
        </li></ul>
        </body></html>
    """

    @Test
    fun fullPage() {
        val data = ServiceDashboardParser.parse(page())
        assertEquals("01100000000", data.username)
        assertEquals(123.45, data.remainingQuotaGb!!, 0.001)
        assertEquals(300.0, data.packageVolumeGb!!, 0.001)
        assertEquals(250, data.packageDurationDays)
        assertEquals(100, data.contractDaysLeft)
        assertEquals(ContractTime(months = 3, days = 10, hours = 5, minutes = 20), data.contractTime)
        assertEquals(40, data.contractRemainingPercent)
        assertEquals(ServiceStatus.ONLINE, data.status)
    }

    @Test
    fun missingFieldsStayNull() {
        val data = ServiceDashboardParser.parse("<div class=\"remainedQuotaValue\" id=\"credit\">  </div>")
        assertNull(data.username)
        assertNull(data.remainingQuotaGb)
        assertNull(data.packageVolumeGb)
        assertNull(data.packageDurationDays)
        assertNull(data.contractDaysLeft)
        assertNull(data.contractTime)
        assertNull(data.contractRemainingPercent)
        assertEquals(ServiceStatus.UNKNOWN, data.status)
        assertTrue(data.isEmpty)
    }

    @Test
    fun contractDaysFallBackToProgressInfo() {
        assertEquals(100, ServiceDashboardParser.parse(page(contractDays = null)).contractDaysLeft)
        assertEquals(100, ServiceDashboardParser.parse(page(contractDays = "-")).contractDaysLeft)
    }

    @Test
    fun inactiveIsOffline() {
        assertEquals(ServiceStatus.OFFLINE, ServiceDashboardParser.parse(page(status = "غیرفعال")).status)
        assertEquals(ServiceStatus.OFFLINE, ServiceDashboardParser.parse(page(status = "مسدود")).status)
    }

    @Test
    fun persianAndArabicDigits() {
        val data = ServiceDashboardParser.parse(
            page(credit = "۹۸٫۵", contractDays = "١٢٣ روز", username = "۰۱۱۰۰۰۰۰۰۰۰")
        )
        assertEquals("01100000000", data.username)
        assertEquals(98.5, data.remainingQuotaGb!!, 0.001)
        assertEquals(123, data.contractDaysLeft)
    }

    @Test
    fun loginPageIsDetected() {
        val login = """<form><input type="hidden" id="csrfToken" name="csrfToken" value="x">
            <img src="securimage/securimage_show.php"><input name="captchaCode"></form>"""
        assertTrue(ServiceDashboardParser.isLoginPage(login, "/service/"))
        assertTrue(ServiceDashboardParser.isLoginPage("<html></html>", "/login/mfa/"))
        assertTrue(ServiceDashboardParser.isLoginPage("<script>window.location.href='../login/';</script>", "/service/"))
        assertFalse(ServiceDashboardParser.isLoginPage(page(), "/service/"))
        assertFalse(ServiceDashboardParser.isLoginPage("<p>Maintenance</p>", "/service/"))
    }
}
