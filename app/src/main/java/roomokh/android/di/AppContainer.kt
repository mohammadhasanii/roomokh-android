package roomokh.android.di

import android.content.Context
import kotlinx.serialization.json.Json
import roomokh.android.captcha.CaptchaReader
import roomokh.android.captcha.MlKitCaptchaReader
import roomokh.android.captcha.TemplateCaptchaReader
import roomokh.android.network.ApiClient
import roomokh.android.network.AuthApi
import roomokh.android.network.AuthRepository
import roomokh.android.network.ServiceRepository
import roomokh.android.network.SessionCookieJar
import roomokh.android.network.WebViewPageLoader
import roomokh.android.session.KeystoreCipher
import roomokh.android.session.PhoneStore
import roomokh.android.session.SessionManager
import roomokh.android.session.SessionStore
import roomokh.android.speedtest.PreferencesSpeedStore
import roomokh.android.speedtest.SpeedStore
import roomokh.android.speedtest.SpeedTestEngine
import java.io.File

/**
 * Manual dependency container.
 *
 * Everything here is a singleton for the process lifetime, which is exactly
 * what the authentication flow needs: one OkHttpClient, one cookie jar and
 * one repository shared by all screens.
 */
class AppContainer(context: Context) {

    /** Set once the startup screen has been shown in this process. */
    var startupShown = false


    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    val sessionCookieJar: SessionCookieJar = SessionCookieJar()

    private val apiClient = ApiClient(sessionCookieJar)

    private val cipher = KeystoreCipher()

    /** Separate from the session so it survives expiry and log out. */
    val phoneStore = PhoneStore(File(context.filesDir, "phone.bin"), cipher)

    private val pageLoader = WebViewPageLoader(context.applicationContext, sessionCookieJar)

    val sessionManager = SessionManager(
        cookieJar = sessionCookieJar,
        // Excluded from backup and device transfer in res/xml.
        store = SessionStore(File(context.filesDir, "session.bin"), cipher),
        clearExternalCookies = pageLoader::clearCookies,
    )

    private val authApi = AuthApi(apiClient.client, json)

    val authRepository = AuthRepository(authApi, sessionManager)

    val speedStore: SpeedStore = PreferencesSpeedStore(context.applicationContext)

    /** Has its own client: nothing from the portal session goes with it. */
    val speedEngine = SpeedTestEngine()

    val serviceRepository = ServiceRepository(authApi, pageLoader)

    val captchaReader: CaptchaReader = TemplateCaptchaReader(fallback = MlKitCaptchaReader())
}
