package roomokh.android

import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import roomokh.android.captcha.CaptchaReader
import roomokh.android.network.AuthApi
import roomokh.android.network.AuthRepository
import roomokh.android.network.SessionCookieJar
import roomokh.android.session.PhoneStore
import roomokh.android.ui.login.LoginDestination
import roomokh.android.ui.login.LoginViewModel

/** All numbers here are made up. */
@OptIn(ExperimentalCoroutinesApi::class)
class SavedPhoneTest {

    private val file: File = tempSessionFile()
    private val store = PhoneStore(file, FakeCipher)

    @Before
    fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(accepted: Boolean = true, io: CoroutineDispatcher = Dispatchers.Unconfined): LoginViewModel {
        val jar = SessionCookieJar()
        val session = testSession(jar)
        val client = cannedClient(jar) { request ->
            if (request.method == "POST") {
                """{"errcode":${if (accepted) 0 else 1}}"""
            } else {
                "<input id=\"csrfToken\" value=\"token\">"
            }
        }
        val reader = object : CaptchaReader {
            override suspend fun read(image: ByteArray): String? = null
        }
        return LoginViewModel(AuthRepository(AuthApi(client, Json), session), session, reader, store, io)
    }

    private suspend fun LoginViewModel.send(mobile: String) {
        // The session token arrives on a background thread.
        withTimeout(5_000) { uiState.first { !it.isCaptchaLoading } }
        onMobileChange(mobile)
        onCaptchaChange("123")
        submit()
    }

    @Test
    fun savedOnlyAfterSuccessThenPrefilledAndReplaced() = runBlocking {
        assertEquals("", viewModel().uiState.value.mobile)

        viewModel(accepted = false).apply {
            send("09000000001")
            withTimeout(5_000) { uiState.first { !it.isSubmitting && it.errorMessage != null } }
        }
        assertNull(store.load())

        viewModel().apply {
            send("09000000001")
            withTimeout(5_000) { uiState.first { it.destination == LoginDestination.OTP } }
        }
        val next = viewModel()
        assertEquals("09000000001", next.uiState.value.mobile)

        next.send("09000000002")
        withTimeout(5_000) { next.uiState.first { it.destination == LoginDestination.OTP } }
        assertEquals("09000000002", store.load())
    }

    @Test
    fun lateLoadDoesNotOverwriteTyping() = runBlocking {
        store.save("09000000001")
        val io = StandardTestDispatcher()
        val viewModel = viewModel(io = io)
        viewModel.onMobileChange("0912")
        io.scheduler.advanceUntilIdle()
        delay(100)
        assertEquals("0912", viewModel.uiState.value.mobile)
    }

    @Test
    fun survivesLogoutAndCorruptDataIsEmpty() = runBlocking {
        store.save("09000000001")
        testSession().apply {
            markAuthenticated()
            logout()
            expire(generation)
            flush()
        }
        assertEquals("09000000001", store.load())
        file.writeText("garbage")
        assertNull(store.load())
    }
}
