package roomokh.android

import org.junit.Assert.assertEquals
import org.junit.Test
import roomokh.android.ui.common.UiText
import roomokh.android.ui.common.serverMessageToUiText

class ServerMessageTest {

    @Test
    fun persianMessagesAreMapped() {
        assertEquals(UiText.Res(R.string.error_wrong_captcha), serverMessageToUiText("کد امنیتی صحیح نیست"))
        assertEquals(UiText.Res(R.string.error_server_generic), serverMessageToUiText("خطایی رخ داد"))
        assertEquals(UiText.Res(R.string.error_server_generic), serverMessageToUiText(null))
        assertEquals(UiText.Raw("Bad request"), serverMessageToUiText("Bad request"))
    }
}
