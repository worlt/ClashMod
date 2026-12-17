package com.github.kr328.clash.design

import android.net.Network
import android.os.Build
import android.os.SystemClock
import com.github.kr328.clash.design.model.HomeSite
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLException
import javax.net.ssl.SSLPeerUnverifiedException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

sealed interface SiteTestResult {
    data object Testing : SiteTestResult
    data class Success(val milliseconds: Int) : SiteTestResult
    data class HttpError(val statusCode: Int) : SiteTestResult
    data object TimedOut : SiteTestResult
    data object Failed : SiteTestResult
}

/** Bounded, in-memory HTTPS probes. Requests never read or persist response bodies. */
object HomeSiteTester {
    private const val MAX_PARALLEL = 3
    private const val CONNECT_TIMEOUT_MS = 4_000
    private const val TOTAL_TIMEOUT_MS = 8_000L
    private const val MAX_HEADER_BYTES = 16 * 1024
    private const val MIN_RETRY_INTERVAL_MS = 1_500L

    private val lock = Any()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val slots = Semaphore(MAX_PARALLEL)
    private val active = mutableMapOf<String, Job>()
    private val lastStarted = mutableMapOf<String, Long>()
    private val mutableResults = MutableStateFlow<Map<String, SiteTestResult>>(emptyMap())
    val results: StateFlow<Map<String, SiteTestResult>> = mutableResults

    fun retain(sites: List<HomeSite>) {
        val hosts = sites.mapTo(mutableSetOf()) { it.host }
        synchronized(lock) {
            (active.keys - hosts).forEach { host -> active.remove(host)?.cancel() }
            lastStarted.keys.retainAll(hosts)
            mutableResults.value = mutableResults.value.filterKeys { it in hosts }
        }
    }

    fun clear() = retain(emptyList())

    fun test(sites: List<HomeSite>, allowIpv6: Boolean, vpn: Network? = null) {
        synchronized(lock) {
            for (site in sites.take(HomeSite.LIMIT).distinctBy { it.host }) {
                val host = site.host
                if (active[host]?.isActive == true) continue
                val now = SystemClock.elapsedRealtime()
                if (lastStarted[host]?.let { now - it < MIN_RETRY_INTERVAL_MS } == true) continue
                lastStarted[host] = now
                mutableResults.value = mutableResults.value + (host to SiteTestResult.Testing)
                val job = scope.launch(start = CoroutineStart.LAZY) {
                    val self = currentCoroutineContext()[Job]
                    val result = try {
                        slots.withPermit { measure(host, allowIpv6, vpn) }.also { currentCoroutineContext().ensureActive() }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: SocketTimeoutException) {
                        SiteTestResult.TimedOut
                    } catch (_: Exception) {
                        SiteTestResult.Failed
                    }
                    synchronized(lock) {
                        if (active[host] === self) {
                            mutableResults.value = mutableResults.value + (host to result)
                            active.remove(host)
                        }
                    }
                }
                active[host] = job
                job.start()
            }
        }
    }

    private suspend fun measure(host: String, allowIpv6: Boolean, vpn: Network?): SiteTestResult = withContext(Dispatchers.IO) {
        val started = SystemClock.elapsedRealtime()
        val deadline = started + TOTAL_TIMEOUT_MS
        currentCoroutineContext().ensureActive()
        val answers = if (vpn != null) vpn.getAllByName(host) else InetAddress.getAllByName(host)
        val addresses = probeAddresses(answers, allowIpv6)
        currentCoroutineContext().ensureActive()
        if (addresses.isEmpty()) return@withContext SiteTestResult.Failed

        var lastFailure: Exception? = null
        var timedOut = false
        for (address in addresses.take(4)) {
            val remaining = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0).toInt()
            if (remaining == 0) break
            try {
                currentCoroutineContext().ensureActive()
                val status = request(host, address, deadline, vpn)
                val elapsed = (SystemClock.elapsedRealtime() - started).coerceAtLeast(1).toInt()
                return@withContext if (status >= 500) SiteTestResult.HttpError(status) else SiteTestResult.Success(elapsed)
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                if (e is SocketTimeoutException) timedOut = true
                lastFailure = e
            }
        }
        if (timedOut || SystemClock.elapsedRealtime() >= deadline) {
            throw SocketTimeoutException("HTTPS probe timed out")
        }
        throw lastFailure ?: SocketTimeoutException("HTTPS probe timed out")
    }

    private suspend fun request(host: String, address: InetAddress, deadline: Long, vpn: Network?): Int {
        val remaining = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(1).toInt()
        val socket = if (vpn != null) vpn.socketFactory.createSocket() else Socket()
        socket.use { raw ->
            raw.connect(InetSocketAddress(address, 443), minOf(CONNECT_TIMEOUT_MS, remaining))
            raw.soTimeout = remaining
            val tls = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                .createSocket(raw, host, 443, true) as SSLSocket
            tls.use { secure ->
                secure.soTimeout = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(1).toInt()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    secure.sslParameters = secure.sslParameters.apply {
                        serverNames = listOf(SNIHostName(host))
                    }
                }
                secure.startHandshake()
                if (!HttpsURLConnection.getDefaultHostnameVerifier().verify(host, secure.session)) {
                    throw SSLPeerUnverifiedException("TLS hostname verification failed")
                }
                currentCoroutineContext().ensureActive()
                if (SystemClock.elapsedRealtime() >= deadline) throw SocketTimeoutException()
                secure.outputStream.write(
                    "GET / HTTP/1.1\r\nHost: $host\r\nUser-Agent: ClashMod-Website-Test\r\nAccept: */*\r\nConnection: close\r\n\r\n"
                        .toByteArray(Charsets.US_ASCII)
                )
                secure.outputStream.flush()
                val input = secure.inputStream
                var bytes = 0
                val statusLine = readHeaderLine(input, secure, deadline).also { bytes += it.length + 2 }
                val match = Regex("HTTP/1\\.[01] ([1-5][0-9]{2})(?: .*)?").matchEntire(statusLine)
                    ?: throw SSLException("Invalid HTTP response")
                while (true) {
                    val line = readHeaderLine(input, secure, deadline)
                    bytes += line.length + 2
                    if (bytes > MAX_HEADER_BYTES) throw SSLException("HTTP headers too large")
                    if (line.isEmpty()) break
                }
                return match.groupValues[1].toInt()
            }
        }
    }

    private fun readHeaderLine(input: InputStream, socket: Socket, deadline: Long): String {
        val bytes = ByteArrayOutputStream()
        while (true) {
            val remaining = deadline - SystemClock.elapsedRealtime()
            if (remaining <= 0) throw SocketTimeoutException("HTTPS probe timed out")
            socket.soTimeout = remaining.toInt()
            val value = input.read()
            if (value < 0) throw SSLException("Incomplete HTTP response")
            if (value == '\n'.code) break
            if (value != '\r'.code) {
                if (bytes.size() >= 4 * 1024) throw SSLException("HTTP header line too large")
                bytes.write(value)
            }
        }
        return bytes.toString(Charsets.ISO_8859_1.name())
    }
}

/** Exclude IPv6 when the configured VPN has no IPv6 route; fail closed on private DNS answers. */
internal fun probeAddresses(addresses: Array<InetAddress>, allowIpv6: Boolean): List<InetAddress> {
    val eligible = addresses.filter { allowIpv6 || it is Inet4Address }
    return eligible.takeIf { it.isNotEmpty() && it.all(::isPublicAddress) }.orEmpty()
}

/** Use the device's normal address family until the Clash VPN route is active. */
internal fun shouldUseIpv6ForSiteTest(vpnRouteActive: Boolean, vpnIpv6Enabled: Boolean): Boolean =
    !vpnRouteActive || vpnIpv6Enabled

/** Only globally routable unicast answers are eligible for a website probe. */
internal fun isPublicAddress(address: InetAddress): Boolean {
    val bytes = address.address.map { it.toInt() and 0xff }
    if (address is Inet4Address) {
        val a = bytes[0]
        val b = bytes[1]
        val c = bytes[2]
        if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress || address.isSiteLocalAddress || address.isMulticastAddress) return false
        if (a == 0 || a >= 224) return false
        if (a == 100 && b in 64..127) return false
        if (a == 192 && b == 0 && c == 0) return false
        if (a == 192 && b == 0 && c == 2) return false
        if (a == 192 && b == 88 && c == 99) return false
        if (a == 198 && b in 18..19) return false
        if (a == 198 && b == 51 && c == 100) return false
        if (a == 203 && b == 0 && c == 113) return false
        return true
    }
    if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress || address.isSiteLocalAddress || address.isMulticastAddress) return false
    // DNS64 may synthesize 64:ff9b::/96; apply the IPv4 public-address filter to its embedded address.
    if (bytes[0] == 0x00 && bytes[1] == 0x64 && bytes[2] == 0xff && bytes[3] == 0x9b && bytes.subList(4, 12).all { it == 0 }) {
        return isPublicAddress(InetAddress.getByAddress(address.address.copyOfRange(12, 16)))
    }
    // Permit global-unicast 2000::/3 only; exclude special-purpose blocks.
    if ((bytes[0] and 0xe0) != 0x20) return false
    if (bytes[0] == 0x20 && bytes[1] == 0x01 && bytes[2] <= 0x01) return false // special-purpose 2001::/23
    if (bytes[0] == 0x20 && bytes[1] == 0x01 && bytes[2] == 0x0d && bytes[3] == 0xb8) return false // documentation
    if (bytes[0] == 0x20 && bytes[1] == 0x01 && bytes[2] == 0x00 && (bytes[3] and 0xf0) == 0x20) return false // ORCHIDv2
    if (bytes[0] == 0x20 && bytes[1] == 0x02) return false // 6to4
    if (bytes[0] == 0x3f && bytes[1] == 0xfe) return false // former 6bone 3ffe::/16
    if (bytes[0] == 0x3f && bytes[1] >= 0xf0) return false // documentation 3fff::/20
    if (bytes[0] == 0x5f) return false // reserved/SRv6 5f00::/8 space
    return true
}
