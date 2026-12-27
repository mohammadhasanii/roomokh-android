package roomokh.android.network

/** The service page after its scripts have run. */
sealed interface RenderedPage {
    data class Loaded(val html: String) : RenderedPage
    data object LoginRequired : RenderedPage
    data object Unavailable : RenderedPage
}

/** Faked in tests. Cancelling [load] must release everything. */
interface RenderedPageLoader {
    suspend fun load(): RenderedPage
}
