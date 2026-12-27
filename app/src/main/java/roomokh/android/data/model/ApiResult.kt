package roomokh.android.data.model

/** Classification of everything that can go wrong during a request. */
enum class ErrorKind {
    NETWORK,
    TIMEOUT,
    SESSION_EXPIRED,
    HTTP,
    PARSE,
    UNKNOWN,
}

/** Result wrapper used by the whole networking layer. */
sealed interface ApiResult<out T> {

    data class Success<T>(val data: T) : ApiResult<T>

    data class Failure(
        val kind: ErrorKind,
        val serverMessage: String? = null,
        val httpCode: Int? = null,
    ) : ApiResult<Nothing>
}

inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(data))
    is ApiResult.Failure -> this
}

inline fun <T, R> ApiResult<T>.flatMap(transform: (T) -> ApiResult<R>): ApiResult<R> = when (this) {
    is ApiResult.Success -> transform(data)
    is ApiResult.Failure -> this
}
