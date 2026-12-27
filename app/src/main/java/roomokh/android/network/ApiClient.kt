package roomokh.android.network

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import roomokh.android.BuildConfig
import roomokh.android.core.Constants
import java.util.concurrent.TimeUnit

/**
 * Builds the single [OkHttpClient] shared by every request.
 *
 * Logging only ever runs at [HttpLoggingInterceptor.Level.BASIC], which prints
 * the method, URL and status code. Request/response bodies and cookies are
 * therefore never written to the log, so OTP codes, captcha values, CSRF
 * tokens and session cookies cannot leak. The sensitive headers are also
 * explicitly redacted as a second line of defence.
 */
class ApiClient(private val cookieJar: SessionCookieJar) {

    val client: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("User-Agent", Constants.USER_AGENT)
                    .header("Accept-Language", "fa-IR,fa;q=0.9,en;q=0.8")
                    .build()
            )
        }
        .addInterceptor(loggingInterceptor())
        .build()

    private fun loggingInterceptor(): HttpLoggingInterceptor =
        HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
            redactHeader("Cookie")
            redactHeader("Set-Cookie")
            redactHeader("Authorization")
        }
}
