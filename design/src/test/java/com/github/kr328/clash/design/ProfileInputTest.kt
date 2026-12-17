package com.github.kr328.clash.design

import com.github.kr328.clash.design.adapter.ruleColumns
import com.github.kr328.clash.design.model.normalizeSubscription
import com.github.kr328.clash.design.model.updateDuration
import com.github.kr328.clash.design.model.validSubscription
import org.junit.Assert.*
import org.junit.Test

class ProfileInputTest {
    @Test fun chineseKeyboardPathSeparator() {
        assertEquals("https://demo.invalid/test", normalizeSubscription("https://demo.invalid／test"))
        assertTrue(validSubscription("https：／／demo。invalid／test"))
        val suffix = "/a／b?value=。／%2F#："
        val url = "https://user：demo@demo.invalid$suffix"
        assertEquals(url, normalizeSubscription(url))
    }

    @Test fun subscriptionRequiresWebHost() {
        assertTrue(validSubscription("https://demo.invalid/example?key=example"))
        assertTrue(validSubscription("http://demo.invalid:8080/test"))
        assertEquals("https://demo.invalid/sample?token=a%2Fb", normalizeSubscription("https" + charArrayOf(0xFF1A.toChar(), 0xFF0F.toChar(), 0xFF0F.toChar()).concatToString() + "demo" + 0x3002.toChar() + "invalid/sample?token=a%2Fb"))
        for (bad in listOf("https://", "http:///path", "file:///test", "https://demo.invalid bad")) {
            assertFalse("accepted: $bad", validSubscription(bad))
        }
    }

    @Test fun minutesAreOptionalAndBounded() {
        assertEquals(0L, updateDuration(""))
        assertEquals(900000L, updateDuration("15"))
        for (bad in listOf("14", "0", "-20", "1.5", "9223372036854775807")) assertNull(updateDuration(bad))
    }

    @Test fun ruleColumnsKeepOptionsAndComplexRules() {
        assertEquals("MATCH" to "DIRECT", ruleColumns("MATCH,DIRECT"))
        assertEquals("DOMAIN, demo.invalid" to "Example", ruleColumns("DOMAIN,demo.invalid,Example"))
        assertEquals("GEOIP, CN, no-resolve" to "DIRECT", ruleColumns("GEOIP,CN,DIRECT,no-resolve"))
        for (rule in listOf("\u2026", "AND,((NETWORK,TCP),(DST-PORT,80)),DIRECT")) {
            assertEquals(rule to "", ruleColumns(rule))
        }
    }
}
