package com.github.kr328.clash.core

import android.content.Context
import com.github.kr328.clash.common.log.Log
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.security.DigestInputStream
import java.security.MessageDigest

object GeoAssets {
    private fun store(context: Context): GeoAssetStore {
        val update = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        return GeoAssetStore(context.filesDir.resolve("clash"), update) { context.assets.open(it) }
    }

    fun migrate(context: Context) {
        try {
            store(context).migrate()
        } catch (_: IOException) {
            Log.w("Could not reclaim bundled rule storage")
        }
    }

    internal fun ensure(context: Context, name: String): Boolean = try {
        store(context).ensure(name)
    } catch (_: IOException) {
        false
    }
}

/** Only manages the four bundled files. No profile, override or provider directory is scanned. */
class GeoAssetStore(
    private val home: File,
    private val update: Long,
    private val openAsset: (String) -> InputStream,
) {
    private val state = home.resolve(".bundled-geo")
    private val marker = state.resolve("migrated")

    // Android runs the application and service in separate processes. File locks alone
    // throw OverlappingFileLockException for competing callers in the same process.
    private fun <T> locked(action: () -> T): T = synchronized(lock) {
        if (!state.isDirectory && !state.mkdirs() && !state.isDirectory) throw IOException()
        RandomAccessFile(state.resolve("lock"), "rw").use { file ->
            file.channel.lock().use { action() }
        }
    }

    fun migrate() = locked {
        if (marker.isFile && marker.readText() == update.toString()) return@locked
        for (name in names) {
            val target = home.resolve(name)
            val receipt = state.resolve(name)
            state.resolve("$name.tmp").delete()
            if (!target.isFile || target.canonicalFile != home.canonicalFile.resolve(name)) continue
            val installed = target.inputStream().use { it.digest() }
            val previous = receipt.takeIf { it.isFile }?.readBytes()
            if (previous != null && !installed.contentEquals(previous)) continue
            // Legacy versions have no receipt. Only reclaim a byte-identical APK copy.
            // Later upgrades may also retire our own unchanged copies of older assets.
            val packaged = openAsset(name).use { it.digest() }
            val unchanged = installed.contentEquals(packaged)
            if (previous == null && !unchanged) continue
            if (previous != null && unchanged) continue
            if (target.delete()) receipt.delete()
        }
        marker.writeText(update.toString())
    }

    fun ensure(name: String): Boolean {
        if (name !in names) return false
        return locked {
            val target = home.resolve(name)
            if (target.exists()) return@locked target.isFile
            val temp = state.resolve("$name.tmp")
            try {
                val hash = MessageDigest.getInstance("SHA-256")
                openAsset(name).use { input ->
                    temp.outputStream().use { output ->
                        DigestInputStream(input, hash).copyTo(output)
                        output.fd.sync()
                    }
                }
                if (temp.length() == 0L) return@locked false
                if (target.exists()) return@locked target.isFile
                state.resolve(name).writeBytes(hash.digest())
                temp.renameTo(target)
            } finally {
                temp.delete()
            }
        }
    }

    private fun InputStream.digest(): ByteArray {
        val hash = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val count = read(buffer)
            if (count < 0) return hash.digest()
            hash.update(buffer, 0, count)
        }
    }

    private companion object {
        val lock = Any()
        val names = listOf("geoip.metadb", "geosite.dat", "ASN.mmdb", "BundleMRS.7z")
    }
}
