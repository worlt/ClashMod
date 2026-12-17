package com.github.kr328.clash

import com.github.kr328.clash.design.model.HomeSite
import com.github.kr328.clash.core.model.ConnectionList
import com.github.kr328.clash.core.util.downloadBytes
import com.github.kr328.clash.core.util.uploadBytes
import com.github.kr328.clash.core.util.trafficTotal
import com.github.kr328.clash.util.savedRules
import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardTest {
    @Test fun sitePreferencesPreserveOrderAndReadOldSettings() {
        val site = requireNotNull(HomeSite.create(" 示例,一 ", "EXAMPLE.invalid"))
        assertEquals("example.invalid", site.host)
        val selected = HomeSite.decode("github,apple")
        assertEquals(listOf("GitHub", "Apple"), selected.map { it.label })
        val ordered = selected.reversed() + site
        assertEquals(ordered, HomeSite.decode(HomeSite.encode(ordered)))
        assertEquals(emptyList<HomeSite>(), HomeSite.decode(HomeSite.encode(emptyList())))
        assertEquals(listOf(site), HomeSite.decode(HomeSite.encode(listOf(site, site))))
    }

    @Test fun siteEditorRejectsUrlsAndNonDomains() {
        for (input in listOf("https://example.invalid", "example.invalid/path", "example.invalid?a=b",
            "user@example.invalid", "127.0.0.1", "example.invalid:443", "-x.invalid", "a..invalid")) {
            assertEquals(null, HomeSite.create("Test", input))
        }
        assertEquals(null, HomeSite.create("A\nB", "example.invalid"))
        assertEquals(null, HomeSite.create(" ", "example.invalid"))
    }

    @Test fun connectionSnapshots() {
        assertEquals(ConnectionList(0), ConnectionList.decode("""{"count":0}"""))
        val row = """{"app":"Reader","host":"book.invalid","route":"DIRECT"}"""
        val sample = ConnectionList.decode("""{"count":30,"rows":[$row]}""")
        assertEquals(ConnectionList.Row("Reader", "book.invalid", "DIRECT"), sample?.rows?.single())
        assertEquals(null, ConnectionList.decode("""{"count":0,"rows":[$row]}"""))
        assertEquals(null, ConnectionList.decode("invalid"))
    }

    @Test fun trafficUnpacksTwoIndependentDirections() {
        val sample = ((0x40000000L + 150) shl 32) or (0x80000000L + 200)
        assertEquals("512 Bytes", ((256L shl 32) or 256L).trafficTotal())
        assertEquals(String.format("%.2f KiB", 2.0), ((1024L shl 32) or 1024L).trafficTotal())
        assertEquals(1536L, sample.uploadBytes())
        assertEquals(2097152L, sample.downloadBytes())
        assertEquals(1024L, 1024L.downloadBytes())
        assertEquals(1073741824L, (0xc0000000L + 100).downloadBytes())
    }

    @Test fun readOnlySavedRules() {
        val example = """
            proxies: [{name: example}]
            rules:
              - DOMAIN-SUFFIX,example.invalid,Test
              - IN-USER,example,DIRECT
              - MATCH,DIRECT
        """.trimIndent()
        assertEquals(listOf("DOMAIN-SUFFIX,example.invalid,Test", "…", "MATCH,DIRECT"), savedRules(example.reader()))
        assertEquals(emptyList<String>(), savedRules("proxies: []".reader()))
    }
}
