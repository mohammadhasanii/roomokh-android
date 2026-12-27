package roomokh.android.speedtest

import android.content.Context

/** Keeps only the last result. */
interface SpeedStore {
    fun load(): SpeedResult?
    fun save(result: SpeedResult)
}

class PreferencesSpeedStore(context: Context) : SpeedStore {

    private val preferences by lazy { context.getSharedPreferences("speed_test", Context.MODE_PRIVATE) }

    override fun load(): SpeedResult? {
        val parts = preferences.getString(KEY, null)?.split(';') ?: return null
        return runCatching {
            SpeedResult(
                parts[0].toDouble(), parts[1].toDouble(), parts[2].toDouble(),
                parts[3].toDouble(), parts[4].toLong(), parts[5].toLong(),
            )
        }.getOrNull()
    }

    override fun save(result: SpeedResult) {
        val value = with(result) {
            listOf(downloadMbps, uploadMbps, pingMs, jitterMs, bytesUsed, measuredAt).joinToString(";")
        }
        preferences.edit().putString(KEY, value).apply()
    }

    private companion object {
        const val KEY = "last"
    }
}
