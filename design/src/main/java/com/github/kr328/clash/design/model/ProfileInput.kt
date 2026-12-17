package com.github.kr328.clash.design.model

import java.net.URI
import java.util.Locale

private fun asciiPunctuation(value: Char): Char = when (value.code) {
    0xff1a, 0xfe55 -> ':'
    0xff0f -> '/'
    0x3002, 0xff0e, 0xff61 -> '.'
    else -> value
}

internal fun normalizeSubscription(value: String): String {
    val raw = value.trim()
    val colon = raw.indexOfFirst { asciiPunctuation(it) == ':' }
    if (colon <= 0) return raw
    val scheme = raw.substring(0, colon)
    if (!scheme.equals("http", true) && !scheme.equals("https", true)) return raw
    var start = colon + 1
    while (start < raw.length && asciiPunctuation(raw[start]) == '/') start++
    if (start - colon - 1 != 2) return raw
    val rest = raw.substring(start)
    val end = rest.indexOfFirst { asciiPunctuation(it) == '/' || it == '?' || it == '#' }
        .let { if (it < 0) rest.length else it }
    val authority = rest.substring(0, end)
    val userEnd = authority.lastIndexOf('@') + 1
    val host = authority.substring(userEnd).map(::asciiPunctuation).joinToString("")
    // Only the separator after the host is structural. Preserve the path and query verbatim.
    val suffix = rest.substring(end).replaceFirstChar(::asciiPunctuation)
    return "$scheme://${authority.take(userEnd)}$host$suffix"
}

internal fun validSubscription(value: String): Boolean = runCatching {
    val uri = URI(normalizeSubscription(value))
    uri.scheme?.lowercase(Locale.ROOT) in listOf("https", "http") &&
        uri.rawAuthority?.isNotBlank() == true && uri.host?.isNotBlank() == true &&
        uri.port in -1..65535 && value.none { it.isWhitespace() || it.isISOControl() }
}.getOrDefault(false)

internal fun updateDuration(minutes: String): Long? {
    if (minutes.isEmpty()) return 0L
    val value = minutes.toLongOrNull() ?: return null
    if (minutes.any { it !in '0'..'9' } || value !in 15..Long.MAX_VALUE / 60_000L) return null
    return value * 60_000L
}
