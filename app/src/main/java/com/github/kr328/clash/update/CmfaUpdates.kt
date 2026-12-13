package com.github.kr328.clash.update

import com.github.kr328.clash.design.store.UiStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.URL
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection

internal object CmfaUpdates {
    // Update only after adopting a new CMFA baseline. ClashMod has its own build suffixes.
    const val BASELINE = "2.11.37"
    const val REVISION = "6e635124"
    private const val RELEASES = "https://github.com/MetaCubeX/ClashMetaForAndroid/releases"
    private val versionPattern = Regex("""[0-9]{1,9}\.[0-9]{1,9}\.[0-9]{1,9}""")
    private val checkLock = Mutex()

    fun releaseVersion(location: String?): String? {
        val prefix = "$RELEASES/tag/v"
        if (location == null || !location.startsWith(prefix)) return null
        return location.removePrefix(prefix).takeIf(versionPattern::matches)
    }

    private fun newerThan(candidate: String, previous: String): Boolean {
        if (!versionPattern.matches(previous)) return true
        val parts = previous.split('.')
        candidate.split('.').forEachIndexed { index, part ->
            val difference = part.toInt().compareTo(parts[index].toInt())
            if (difference != 0) return difference > 0
        }
        return false
    }

    fun shouldRemind(latest: String, acknowledged: String, baseline: String = BASELINE): Boolean =
        versionPattern.matches(latest) && newerThan(latest, baseline) && newerThan(latest, acknowledged)

    fun checkDue(now: Long, lastCheck: Long): Boolean =
        lastCheck <= 0L || now < lastCheck || now - lastCheck >= TimeUnit.DAYS.toMillis(1)

    suspend fun check(store: UiStore): String? = checkLock.withLock {
        if (!store.cmfaReminders) return null
        val now = System.currentTimeMillis()
        if (checkDue(now, store.cmfaLastCheck)) {
            store.cmfaLastCheck = now
            val version = withContext(Dispatchers.IO) { fetchLatest() } ?: return null
            // The user may have disabled or reset reminders while the request was running.
            if (!store.cmfaReminders || store.cmfaLastCheck != now) return null
            store.cmfaLatest = version
        }
        store.cmfaLatest.takeIf { shouldRemind(it, store.cmfaAcknowledged) }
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
                if (connection.responseCode != 302) return null
                releaseVersion(connection.getHeaderField("Location"))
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
