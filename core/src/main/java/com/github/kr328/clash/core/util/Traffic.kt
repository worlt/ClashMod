package com.github.kr328.clash.core.util

import com.github.kr328.clash.core.model.Traffic

fun Traffic.trafficUpload(): String = trafficString(uploadBytes())
fun Traffic.trafficDownload(): String = trafficString(downloadBytes())
fun Traffic.trafficTotal(): String = trafficString(uploadBytes() + downloadBytes())

// The native bridge packs raw bytes below 1 KiB, then hundredths of each larger unit.
fun Traffic.uploadBytes() = unpackBytes(this ushr 32)
fun Traffic.downloadBytes() = unpackBytes(this and 0xFFFFFFFF)

private fun unpackBytes(value: Long): Long {
    val unit = (value ushr 30).toInt()
    val data = value and 0x3FFFFFFF
    return if (unit == 0) data else (data shl (10 * unit)) / 100
}

private fun trafficString(bytes: Long): String = when {
    bytes >= 1L shl 30 -> String.format("%.2f GiB", bytes.toDouble() / (1L shl 30))
    bytes >= 1L shl 20 -> String.format("%.2f MiB", bytes.toDouble() / (1L shl 20))
    bytes >= 1024 -> String.format("%.2f KiB", bytes.toDouble() / 1024)
    else -> "$bytes Bytes"
}
