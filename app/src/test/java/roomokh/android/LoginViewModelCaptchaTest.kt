package roomokh.android

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import roomokh.android.captcha.CaptchaReader
import roomokh.android.network.AuthApi
import roomokh.android.network.AuthRepository
import roomokh.android.session.PhoneStore
import roomokh.android.ui.login.LoginUiState
import roomokh.android.ui.login.LoginViewModel
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelCaptchaTest {

    /** Each recognition waits until the test supplies its result, even if cancelled. */
    private class FakeReader : CaptchaReader {
        val calls = CopyOnWriteArrayList<CompletableDeferred<String?>>()
        override suspend fun read(image: ByteArray): String? {
            val result = CompletableDeferred<String?>()
            calls += result
            return withContext(NonCancellable) { result.await() }
        }
    }

    private val submissions = AtomicInteger()
    private val reader = FakeReader()

    // Canned responses: nothing leaves the machine.
    private val client = OkHttpClient.Builder().addInterceptor { chain ->
        val request = chain.request()
        if (request.method == "POST") submissions.incrementAndGet()
        val body = if (request.url.encodedPath.endsWith("login/mfa/")) {
            "<input id=\"csrfToken\" value=\"token\">"
        } else {
            "image"
        }
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(body.toResponseBody())
            .build()
    }.build()

    @Before
    fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val session = testSession()

    private fun viewModel() =
        LoginViewModel(
        AuthRepository(AuthApi(client, Json), session),
        session,
        reader,
        PhoneStore(tempSessionFile(), FakeCipher),
    )

    private suspend fun awaitCalls(count: Int) = withTimeout(5_000) {
        while (reader.calls.size < count) delay(10)
    }

    private suspend fun LoginViewModel.awaitState(predicate: (LoginUiState) -> Boolean) =
        withTimeout(5_000) { uiState.first(predicate) }

    @Test
    fun prefillsWithoutSubmitting() = runBlocking {
        val viewModel = viewModel()
        awaitCalls(1)
        reader.calls[0].complete("123")
        val state = viewModel.awaitState { it.captcha == "123" }
        assertEquals(true, state.isCaptchaAutoFilled)
        delay(100)
        assertEquals(0, submissions.get())
    }

    @Test
    fun neverOverwritesTypedInput() = runBlocking {
        val viewModel = viewModel()
        awaitCalls(1)
        viewModel.onCaptchaChange("۹۸a")
        reader.calls[0].complete("123")
        delay(100)
        assertEquals("98", viewModel.uiState.value.captcha)
        assertFalse(viewModel.uiState.value.isCaptchaAutoFilled)

        // Erasing what was typed does not let a late result back in either.
        viewModel.onCaptchaChange("")
        assertEquals("", viewModel.uiState.value.captcha)
    }

    @Test
    fun staleResultIsIgnored() = runBlocking {
        val viewModel = viewModel()
        awaitCalls(1)
        viewModel.refreshCaptcha()
        awaitCalls(2)
        reader.calls[0].complete("111")
        delay(100)
        assertEquals("", viewModel.uiState.value.captcha)
        reader.calls[1].complete("222")
        viewModel.awaitState { it.captcha == "222" }
        assertEquals(0, submissions.get())
    }
}
