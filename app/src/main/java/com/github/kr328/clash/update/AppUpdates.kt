package com.github.kr328.clash.update

import com.github.kr328.clash.BuildConfig
import com.github.kr328.clash.design.store.UiStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.URL
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection

internal object AppUpdates {
    private const val RELEASES = "https://github.com/worlt/ClashMod/releases"
    private val versionPattern = Regex("""[0-9]{1,9}\.[0-9]{1,9}\.[0-9]{1,9}""")
    private val checkLock = Mutex()

    fun releaseUrl(version: String): String = "$RELEASES/tag/v$version"

    fun releaseVersion(location: String?): String? {
        val prefix = "$RELEASES/tag/v"
        if (location == null || !location.startsWith(prefix)) return null
        return location.removePrefix(prefix).takeIf(versionPattern::matches)
    }

    private fun newerThan(candidate: String, previous: String): Boolean {
        if (!versionPattern.matches(candidate)) return false
        if (!versionPattern.matches(previous)) return true
        val previousParts = previous.split('.').map(String::toInt)
        return candidate.split('.').map(String::toInt).zip(previousParts).firstNotNullOfOrNull { (next, old) ->
            (next.compareTo(old)).takeIf { it != 0 }
        }?.let { it > 0 } ?: false
    }

    fun shouldRemind(latest: String, current: String, acknowledged: String = ""): Boolean =
        versionPattern.matches(latest) &&
            versionPattern.matches(current) &&
            newerThan(latest, current) &&
            (acknowledged.isBlank() || newerThan(latest, acknowledged))

    fun checkDue(now: Long, lastCheck: Long): Boolean =
        lastCheck <= 0L || now < lastCheck || now - lastCheck >= TimeUnit.DAYS.toMillis(1)

    suspend fun check(store: UiStore, current: String = BuildConfig.VERSION_NAME): String? = checkLock.withLock {
        // Alpha/debug builds have suffixes and must not query or compare stable releases.
        if (!store.appUpdateReminders || !versionPattern.matches(current)) return null
        val now = System.currentTimeMillis()
        if (checkDue(now, store.appUpdateLastCheck)) {
            store.appUpdateLastCheck = now
            val version = withContext(Dispatchers.IO) { fetchLatest() } ?: return null
            if (!store.appUpdateReminders || store.appUpdateLastCheck != now) return null
            store.appUpdateLatest = version
        }
        store.appUpdateLatest.takeIf { shouldRemind(it, current, store.appUpdateAcknowledged) }
    }

    private fun fetchLatest(): String? {
        return try {
            val connection = URL("$RELEASES/latest").openConnection() as HttpsURLConnection
            try {
                connection.requestMethod = "HEAD"
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 8000
                connection.readTimeout = 8000
                connection.useCaches = false
                connection.setRequestProperty("User-Agent", "ClashMod")
                if (connection.responseCode !in setOf(301, 302, 303, 307, 308)) null
                else releaseVersion(connection.getHeaderField("Location"))
            } finally {
                connection.disconnect()
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }
}
