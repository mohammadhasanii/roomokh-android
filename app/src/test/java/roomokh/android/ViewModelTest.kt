package roomokh.android

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import roomokh.android.network.AuthApi
import roomokh.android.network.AuthRepository
import roomokh.android.network.RenderedPage
import roomokh.android.network.RenderedPageLoader
import roomokh.android.network.ServiceRepository
import roomokh.android.network.SessionCookieJar
import roomokh.android.ui.dashboard.DashboardUiState
import roomokh.android.ui.dashboard.DashboardViewModel
import roomokh.android.ui.dashboard.QuotaState
import roomokh.android.ui.otp.OtpViewModel
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelTest {

    @Before
    fun setUp() = Dispatchers.setMain(Dispatchers.Unconfined)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun otpSubmitsOncePerCompletedCode() = runBlocking {
        val posts = AtomicInteger()
        val jar = SessionCookieJar()
        val client = cannedClient(jar, { if (it.method == "POST") posts.incrementAndGet() }) { request ->
            when {
                request.method != "POST" -> "<input id=\"csrfToken\" value=\"token\">"
                posts.get() == 1 -> """{"errcode":0}"""
                else -> throw IOException("offline")
            }
        }
        val repository = AuthRepository(AuthApi(client, Json), testSession(jar))
        repository.initializeSession()
        repository.requestOtpCode("09000000000", "123")
        val viewModel = OtpViewModel(repository)

        viewModel.onOtpChange("123")
        assertEquals(1, posts.get())
        viewModel.onOtpChange("1234")
        withTimeout(5_000) { viewModel.uiState.first { !it.isVerifying && it.errorMessage != null } }
        assertEquals(2, posts.get())

        // The unchanged code is not resent automatically.
        viewModel.onOtpChange("1234")
        delay(200)
        assertEquals(2, posts.get())
    }

    private fun dashboard(
        page: () -> String,
        rendered: RenderedPage = RenderedPage.Unavailable,
    ): Pair<DashboardViewModel, roomokh.android.session.SessionManager> {
        val jar = SessionCookieJar()
        val session = testSession(jar)
        session.markAuthenticated()
        val api = AuthApi(cannedClient(jar) { page() }, Json)
        val loader = object : RenderedPageLoader {
            override suspend fun load() = rendered
        }
        return DashboardViewModel(ServiceRepository(api, loader), AuthRepository(api, session), session) to session
    }

    private suspend fun DashboardViewModel.awaitState(predicate: (DashboardUiState) -> Boolean) =
        withTimeout(5_000) { uiState.first(predicate) }

    private val raw = "<div class=\"remainedQuotaValue\" id=\"credit\">-</div><b id=\"myRmDrSr-days\">10</b>"

    @Test
    fun quotaIsFilledFromTheRenderedPage() = runBlocking {
        val (viewModel, _) = dashboard(
            { raw },
            RenderedPage.Loaded("<div id=\"credit\">149.23</div><b id=\"myRmDrSr-days\">99</b>"),
        )
        val state = viewModel.awaitState { it.data?.remainingQuotaGb != null }
        assertEquals(149.23, state.data!!.remainingQuotaGb!!, 0.001)
        assertEquals(99, state.data!!.contractDaysLeft)
        assertEquals(QuotaState.READY, state.quota)
    }

    @Test
    fun quotaTimeoutKeepsTheSession() = runBlocking {
        val (viewModel, session) = dashboard({ raw })
        viewModel.awaitState { it.quota == QuotaState.FAILED }
        assertTrue(session.isAuthenticated)
    }

    @Test
    fun offlineKeepsTheSession() = runBlocking {
        val (viewModel, session) = dashboard({ throw IOException("offline") })
        val state = viewModel.awaitState { it.error != null }
        assertFalse(state.signedOut)
        assertTrue(session.isAuthenticated)
    }

    @Test
    fun loginPageSignsOut() = runBlocking {
        val (viewModel, session) = dashboard({ "<input name=\"captchaCode\">" })
        viewModel.awaitState { it.signedOut }
        assertFalse(session.isAuthenticated)
    }
}
