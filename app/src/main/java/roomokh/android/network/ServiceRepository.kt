package roomokh.android.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import roomokh.android.core.Constants
import roomokh.android.data.model.ApiResult
import roomokh.android.data.model.ErrorKind
import roomokh.android.data.model.ServiceDashboard

/**
 * Loads the dashboard using the authenticated session. SESSION_EXPIRED is only
 * reported for a redirect to login or the login page itself.
 */
class ServiceRepository(
    private val api: AuthApi,
    private val renderer: RenderedPageLoader,
) {
    private val host = Constants.HOST.toHttpUrl().host

    /** What the server sends without running scripts. */
    suspend fun loadDashboard(): ApiResult<ServiceDashboard> {
        val result = api.fetchServicePage()
        return withContext(Dispatchers.Default) {
            when (result) {
                is ApiResult.Failure ->
                    // A bare 403 can come from a firewall; it does not prove the session is gone.
                    if (result.httpCode == 403 || result.httpCode == 419) {
                        result.copy(kind = ErrorKind.HTTP)
                    } else {
                        result
                    }

                is ApiResult.Success -> {
                    val page = result.data
                    when {
                        // Something else answered, such as a network portal.
                        page.host != host -> ApiResult.Failure(ErrorKind.NETWORK)
                        ServiceDashboardParser.isLoginPage(page.html, page.path) ->
                            ApiResult.Failure(ErrorKind.SESSION_EXPIRED)

                        else -> {
                            val dashboard = ServiceDashboardParser.parseRaw(page.html)
                            if (dashboard.isEmpty) {
                                ApiResult.Failure(ErrorKind.PARSE)
                            } else {
                                ApiResult.Success(dashboard)
                            }
                        }
                    }
                }
            }
        }
    }

    /** Fills the gaps in [raw] from the page as rendered with scripts. */
    suspend fun completeWithScripts(raw: ServiceDashboard): ApiResult<ServiceDashboard> =
        when (val page = renderer.load()) {
            is RenderedPage.Loaded -> withContext(Dispatchers.Default) {
                if (ServiceDashboardParser.isLoginPage(page.html, "/" + Constants.PATH_SERVICE)) {
                    ApiResult.Failure(ErrorKind.SESSION_EXPIRED)
                } else {
                    ApiResult.Success(raw.mergedWith(ServiceDashboardParser.parse(page.html)))
                }
            }

            RenderedPage.LoginRequired -> ApiResult.Failure(ErrorKind.SESSION_EXPIRED)
            RenderedPage.Unavailable -> ApiResult.Failure(ErrorKind.NETWORK)
        }
}
