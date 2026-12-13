package com.github.kr328.clash

import com.github.kr328.clash.core.GeoAssetStore
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

class GeoAssetStoreTest {
    @get:Rule val files = TemporaryFolder()
    private val names = listOf("geoip.metadb", "geosite.dat", "ASN.mmdb", "BundleMRS.7z")
    private val home get() = files.root.resolve("clash")
    private fun store(version: Long = 1, contents: String = "factory") =
        GeoAssetStore(home, version) { contents.byteInputStream() }

    @Test fun emptyStartupAndIndependentDemand() {
        GeoAssetStore(home, 1) { error("unexpected asset read") }.migrate()
        assertFalse(store().ensure("../override.json"))
        names.forEachIndexed { index, name ->
            assertTrue(store().ensure(name))
            assertEquals(names.take(index + 1), names.filter { home.resolve(it).exists() })
        }
        GeoAssetStore(home, 1) { error("unexpected second read") }.migrate()
        assertTrue(names.all { home.resolve(it).readText() == "factory" })
    }

    @Test fun migrateLegacyCopiesOnlyAndKeepExistingProfiles() {
        home.mkdirs()
        val profile = files.newFolder("imported", "demo").resolve("config.yaml")
        val other = listOf(profile, home.resolve("override.json"), home.resolve("Country.mmdb"))
        other.forEach { it.writeText("factory") }
        names.forEach { home.resolve(it).writeText("factory") }
        home.resolve("ASN.mmdb").writeText("manual")
        store().migrate()
        assertTrue(other.all { it.readText() == "factory" })
        assertEquals(listOf("ASN.mmdb"), names.filter { home.resolve(it).exists() })
        assertTrue(store().ensure("ASN.mmdb"))
        assertEquals("manual", home.resolve("ASN.mmdb").readText())
        assertTrue(store().ensure("geosite.dat"))
        store().migrate()
        assertEquals("factory", home.resolve("geosite.dat").readText())
    }

    @Test fun retireOnlyUnmodifiedAssetsWhenBuiltInDataChanges() {
        store().migrate()
        names.forEach { assertTrue(store().ensure(it)) }
        home.resolve("geoip.metadb").writeText("updated")
        val newer = store(2, "new factory")
        newer.migrate()
        assertEquals("updated", home.resolve("geoip.metadb").readText())
        assertFalse(home.resolve("geosite.dat").exists())
        assertTrue(newer.ensure("geosite.dat"))
        assertEquals("new factory", home.resolve("geosite.dat").readText())
    }

    @Test fun failedCopyLeavesNoPartialDatabaseAndRetries() {
        val broken = GeoAssetStore(home, 1) {
            object : InputStream() {
                var remaining = 9000
                override fun read(): Int = if (remaining-- > 0) 42 else throw IOException()
            }
        }
        assertThrows(IOException::class.java) { broken.ensure("ASN.mmdb") }
        assertFalse(home.resolve("ASN.mmdb").exists())
        assertFalse(home.resolve(".bundled-geo/ASN.mmdb.tmp").exists())
        assertTrue(store().ensure("ASN.mmdb"))
    }

    @Test fun concurrentRequestsCopyOnlyOnce() {
        val calls = AtomicInteger()
        val pool = Executors.newFixedThreadPool(4)
        try {
            val tasks = List(8) {
                pool.submit<Boolean> {
                    GeoAssetStore(home, 1) {
                        calls.incrementAndGet()
                        "factory".byteInputStream()
                    }.ensure("BundleMRS.7z")
                }
            }
            assertTrue(tasks.all { it.get() })
            assertEquals(1, calls.get())
        } finally {
            pool.shutdownNow()
        }
    }
}
