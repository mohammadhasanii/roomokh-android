package roomokh.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import roomokh.android.captcha.CaptchaText

class CaptchaTextTest {

    @Test
    fun acceptsThreeDigits() {
        assertEquals("482", CaptchaText.normalize(" 4 8\n2 "))
        assertEquals("123", CaptchaText.normalize("۱۲٣"))
        assertEquals("015", CaptchaText.normalize("OlS"))
        assertEquals("128", CaptchaText.normalize("|ZB"))
    }

    @Test
    fun rejectsOtherLengths() {
        assertNull(CaptchaText.normalize(""))
        assertNull(CaptchaText.normalize("12"))
        assertNull(CaptchaText.normalize("1234"))
        assertNull(CaptchaText.normalize("abc"))
    }
}
