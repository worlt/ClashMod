package com.github.kr328.clash.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class CmfaUpdatesTest {
    @Test
    fun acceptsOnlyOfficialNumericReleaseTags() {
        val tags = "https://github.com/MetaCubeX/ClashMetaForAndroid/releases/tag/"
        assertEquals("2.11.38", CmfaUpdates.releaseVersion(tags + "v2.11.38"))
        assertNull(CmfaUpdates.releaseVersion(null))
        assertNull(CmfaUpdates.releaseVersion(tags + "v2.11.38-beta"))
        assertNull(CmfaUpdates.releaseVersion(tags + "Prerelease-alpha"))
        assertNull(CmfaUpdates.releaseVersion(tags + "v2.11.38000000000"))
        assertNull(CmfaUpdates.releaseVersion(tags.replace("MetaCubeX", "other") + "v9.0.0"))
    }

    @Test
    fun comparesNumericSegmentsAcrossReleaseBoundaries() {
        assertTrue(CmfaUpdates.shouldRemind("2.11.10", "", "2.11.9"))
        assertTrue(CmfaUpdates.shouldRemind("2.12.0", "", "2.11.99"))
        assertTrue(CmfaUpdates.shouldRemind("3.0.0", "", "2.11.99"))
        assertFalse(CmfaUpdates.shouldRemind("2.11.9", "", "2.11.10"))
        assertFalse(CmfaUpdates.shouldRemind(CmfaUpdates.BASELINE, ""))
        assertFalse(CmfaUpdates.shouldRemind("", ""))
    }

    @Test
    fun confirmationSuppressesOnlyReleasesAlreadySeen() {
        assertFalse(CmfaUpdates.shouldRemind("2.11.38", "2.11.38", "2.11.37"))
        assertFalse(CmfaUpdates.shouldRemind("2.11.38", "2.11.39", "2.11.37"))
        assertTrue(CmfaUpdates.shouldRemind("2.11.39", "2.11.38", "2.11.37"))
        assertTrue(CmfaUpdates.shouldRemind("2.11.38", "", "2.11.37"))
    }

    @Test
    fun respectsDailyIntervalAndRecoversAfterClockReset() {
        val day = TimeUnit.DAYS.toMillis(1)
        assertTrue(CmfaUpdates.checkDue(1, 0))
        assertFalse(CmfaUpdates.checkDue(day * 2 - 1, day))
        assertTrue(CmfaUpdates.checkDue(day * 2, day))
        assertTrue(CmfaUpdates.checkDue(day - 1, day))
    }
}
