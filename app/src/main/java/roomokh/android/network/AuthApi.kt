package roomokh.android.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import roomokh.android.core.Constants
import roomokh.android.data.model.ApiResult
import roomokh.android.data.model.ErrorKind
import roomokh.android.data.model.LoginRequest
import roomokh.android.data.model.LoginResponse
import roomokh.android.data.model.flatMap
import roomokh.android.data.model.map
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException

/** An HTML document and the URL path it came from, after redirects. */
data class HtmlPage(val html: String, val path: String, val host: String)

/**
 * Thin, stateless wrapper over the TCI FTTH HTTP endpoints.
 *
 * The client (and therefore the cookie jar) is injected once, so every call
 * below shares the same PHP session.
 */
class AuthApi(
    private val client: OkHttpClient,
    private val json: Json,
) {

    /** Step 1: initialize the session and return the HTML holding the CSRF token. */
    suspend fun fetchLoginPage(): ApiResult<String> =
        executeBytes(loginPageRequest()).map { it.toString(Charsets.UTF_8) }

    /** Step 2: download the captcha image as binary data. */
    suspend fun fetchCaptcha(): ApiResult<ByteArray> =
        executeBytes(captchaRequest())

    /** Steps 3 and 4: request the OTP, then verify it. Same endpoint, same session. */
    suspend fun submitMfa(request: LoginRequest): ApiResult<LoginResponse> =
        executeBytes(mfaRequest(request)).flatMap { bytes -> parseLoginResponse(bytes) }

    /** Step 5: confirm the session is authenticated by fetching `/login/`. */
    suspend fun fetchAuthenticatedPage(): ApiResult<String> =
        executeBytes(authenticatedPageRequest()).map { it.toString(Charsets.UTF_8) }

    /** The service overview page, with the path it was finally served from. */
    suspend fun fetchServicePage(): ApiResult<HtmlPage> =
        execute(servicePageRequest()) { response, bytes ->
            val url = response.request.url
            HtmlPage(bytes.toString(Charsets.UTF_8), url.encodedPath, url.host)
        }

    private suspend fun executeBytes(request: Request): ApiResult<ByteArray> =
        execute(request) { _, bytes -> bytes }

    private suspend fun <T> execute(request: Request, read: (Response, ByteArray) -> T): ApiResult<T> =
        withContext(Dispatchers.IO) {
            try {
                client.newCall(request).execute().use { response ->
                    val bytes = response.body?.bytes()
                    when {
                        !response.isSuccessful -> httpFailure(response.code)
                        bytes == null -> ApiResult.Failure(ErrorKind.PARSE)
                        else -> ApiResult.Success(read(response, bytes))
                    }
                }
            } catch (e: SocketTimeoutException) {
                ApiResult.Failure(ErrorKind.TIMEOUT)
            } catch (e: InterruptedIOException) {
                ApiResult.Failure(ErrorKind.TIMEOUT)
            } catch (e: IOException) {
                ApiResult.Failure(ErrorKind.NETWORK)
            } catch (e: Exception) {
                ApiResult.Failure(ErrorKind.UNKNOWN)
            }
        }

    private fun parseLoginResponse(bytes: ByteArray): ApiResult<LoginResponse> {
        val body = bytes.toString(Charsets.UTF_8)
        return try {
            ApiResult.Success(json.decodeFromString(LoginResponse.serializer(), body))
        } catch (e: SerializationException) {
            // A non JSON body almost always means the PHP session was dropped
            // and an HTML page came back instead of the API response.
            if (body.trimStart().startsWith("<")) {
                ApiResult.Failure(ErrorKind.SESSION_EXPIRED)
            } else {
                ApiResult.Failure(ErrorKind.PARSE)
            }
        } catch (e: Exception) {
            ApiResult.Failure(ErrorKind.PARSE)
        }
    }

    private fun httpFailure(code: Int): ApiResult.Failure = when (code) {
        401, 403, 419 -> ApiResult.Failure(ErrorKind.SESSION_EXPIRED, httpCode = code)
        else -> ApiResult.Failure(ErrorKind.HTTP, httpCode = code)
    }

    private fun loginPageRequest(): Request = Request.Builder()
        .url(Constants.BASE_URL + Constants.PATH_LOGIN_MFA)
        .get()
        .header("Accept", HTML_ACCEPT)
        .build()

    private fun captchaRequest(): Request = Request.Builder()
        .url(Constants.BASE_URL + Constants.PATH_CAPTCHA + "?_=" + System.currentTimeMillis())
        .get()
        .header("Accept", "image/*,*/*;q=0.8")
        .header("Cache-Control", "no-cache, no-store")
        .header("Referer", Constants.BASE_URL + Constants.PATH_LOGIN_MFA)
        .build()

    private fun mfaRequest(request: LoginRequest): Request = Request.Builder()
        .url(Constants.BASE_URL + Constants.PATH_API_MFA)
        .header("Accept", "*/*")
        .header("X-Requested-With", "XMLHttpRequest")
        .header("Origin", Constants.HOST)
        .header("Referer", Constants.BASE_URL + Constants.PATH_LOGIN_MFA)
        .post(
            json.encodeToString(LoginRequest.serializer(), request)
                .toRequestBody(FORM_URLENCODED_MEDIA_TYPE)
        )
        .build()

    private fun authenticatedPageRequest(): Request = Request.Builder()
        .url(Constants.BASE_URL + Constants.PATH_LOGIN)
        .get()
        .header("Accept", HTML_ACCEPT)
        .header("Referer", Constants.BASE_URL + Constants.PATH_LOGIN_MFA)
        .build()

    private fun servicePageRequest(): Request = Request.Builder()
        .url(Constants.BASE_URL + Constants.PATH_SERVICE)
        .get()
        .header("Accept", HTML_ACCEPT)
        .header("Referer", Constants.BASE_URL + Constants.PATH_LOGIN)
        .build()

    private companion object {
        const val HTML_ACCEPT = "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"

        /**
         * The server declares form-urlencoded even though the body is JSON.
         * This mirrors the web client exactly.
         */
        val FORM_URLENCODED_MEDIA_TYPE = "application/x-www-form-urlencoded; charset=UTF-8".toMediaType()
    }
}
