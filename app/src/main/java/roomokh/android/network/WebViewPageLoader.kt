package roomokh.android.network

import android.annotation.SuppressLint
import android.content.Context
import android.net.http.SslError
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import roomokh.android.core.Constants
import roomokh.android.core.toAsciiDigits
import kotlin.coroutines.resume

/**
 * Loads the service page in an off-screen WebView, with the current session,
 * until scripts have filled in the quota. It only reads the DOM: nothing is
 * clicked or submitted and no JavaScript interface is exposed. Its cookies are
 * removed afterwards so none stay on disk in the clear.
 */
class WebViewPageLoader(
    private val context: Context,
    private val cookieJar: SessionCookieJar,
) : RenderedPageLoader {

    private val serviceUrl: HttpUrl = (Constants.BASE_URL + Constants.PATH_SERVICE).toHttpUrl()

    private class PageState {
        var loginRequired = false
        var failed = false
        var finished = false
    }

    override suspend fun load(): RenderedPage = withContext(Dispatchers.Main) {
        var webView: WebView? = null
        try {
            val state = PageState()
            val view = createWebView(state).also { webView = it }
            copyCookiesToWebView()
            view.loadUrl(serviceUrl.toString())

            withTimeoutOrNull(TIMEOUT_MS) {
                // A number that was filled in while we watched is final. A zero, or one
                // there from the start, may be a placeholder: give scripts time first.
                var sawEmpty = false
                var settled = 0L
                while (!state.loginRequired && !state.failed) {
                    if (state.finished) {
                        val credit = view.numericCredit()
                        if (credit == null) {
                            sawEmpty = true
                        } else if (sawEmpty && credit != 0.0 || settled >= SETTLE_MS) {
                            break
                        }
                        settled += POLL_MS
                    }
                    delay(POLL_MS)
                }
            }

            when {
                state.loginRequired -> RenderedPage.LoginRequired
                state.failed -> RenderedPage.Unavailable
                else -> {
                    // On timeout the page may still hold other fields worth keeping.
                    val html = view.evaluate("document.documentElement.outerHTML")
                    CookieManager.getInstance().getCookie(serviceUrl.toString())?.let { cookieJar.adopt(serviceUrl, it) }
                    if (html.isNullOrEmpty()) RenderedPage.Unavailable else RenderedPage.Loaded(html)
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // For example, no WebView provider on the device.
            RenderedPage.Unavailable
        } finally {
            webView?.let {
                it.stopLoading()
                it.destroy()
                clearCookies()
            }
        }
    }

    /** Safe to call from any thread. */
    fun clearCookies() {
        Handler(Looper.getMainLooper()).post {
            runCatching {
                CookieManager.getInstance().run {
                    removeAllCookies(null)
                    flush()
                }
            }
        }
    }

    private suspend fun copyCookiesToWebView() {
        val manager = CookieManager.getInstance()
        manager.setAcceptCookie(true)
        suspendCancellableCoroutine { continuation -> manager.removeAllCookies { continuation.resume(Unit) } }
        cookieJar.loadForRequest(serviceUrl).forEach { manager.setCookie(serviceUrl.toString(), it.toString()) }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(state: PageState): WebView = WebView(context).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.userAgentString = Constants.USER_AGENT
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        settings.cacheMode = WebSettings.LOAD_NO_CACHE
        // Give scripts a plausible phone sized viewport although nothing is shown.
        layout(0, 0, 1080, 1920)

        webViewClient = object : WebViewClient() {
            /** Returns false for anything outside the site; notes a redirect to login. */
            private fun allow(target: String): Boolean {
                val parsed = target.toHttpUrlOrNull() ?: return false
                if (!parsed.isHttps || parsed.host != serviceUrl.host) return false
                if ("login" in parsed.pathSegments) {
                    state.loginRequired = true
                    return false
                }
                return true
            }

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                request.isForMainFrame && !allow(request.url.toString())

            override fun onPageStarted(view: WebView, pageUrl: String, favicon: android.graphics.Bitmap?) {
                if (!allow(pageUrl)) view.stopLoading()
            }

            override fun onPageFinished(view: WebView, pageUrl: String) {
                state.finished = true
            }

            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
                handler.cancel()
                state.failed = true
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) state.failed = true
            }
        }
    }

    private suspend fun WebView.numericCredit(): Double? =
        evaluate("(function(){var e=document.getElementById('credit');return e?e.textContent:''})()")
            ?.toAsciiDigits()?.replace('\u066B', '.')?.replace(",", "")?.trim()?.toDoubleOrNull()

    /** The string value of [script]; the WebView hands results back JSON encoded. */
    private suspend fun WebView.evaluate(script: String): String? {
        val encoded = suspendCancellableCoroutine { continuation ->
            evaluateJavascript(script) { if (continuation.isActive) continuation.resume(it) }
        }
        return runCatching { Json.decodeFromString<String>(encoded) }.getOrNull()
    }

    private companion object {
        const val TIMEOUT_MS = 20_000L
        const val POLL_MS = 500L
        const val SETTLE_MS = 6_000L
    }
}
