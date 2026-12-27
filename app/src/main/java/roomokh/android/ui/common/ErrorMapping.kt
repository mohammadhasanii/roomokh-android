package roomokh.android.ui.common

import roomokh.android.R
import roomokh.android.data.model.ApiResult
import roomokh.android.data.model.ErrorKind

/** Maps a failed [ApiResult] to something the UI can display. */
fun ApiResult.Failure.toUiText(): UiText {
    // A server provided message (errmsg) is always preferred, it is the most
    // accurate description of what happened.
    serverMessage
        ?.takeIf { it.isNotBlank() }
        ?.let { return serverMessageToUiText(it) }

    return when (kind) {
        ErrorKind.NETWORK -> UiText.Res(R.string.error_network)
        ErrorKind.TIMEOUT -> UiText.Res(R.string.error_timeout)
        ErrorKind.SESSION_EXPIRED -> UiText.Res(R.string.error_session_expired)
        ErrorKind.HTTP -> UiText.Res(R.string.error_http, listOf((httpCode ?: 0).toString()))
        ErrorKind.PARSE -> UiText.Res(R.string.error_parse)
        ErrorKind.UNKNOWN -> UiText.Res(R.string.error_unexpected)
    }
}
