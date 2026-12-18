package com.github.kr328.clash.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class AppUpdatesTest {
    @Test
    fun acceptsOnlyOfficialStableReleaseTags() {
        val tags = "https://github.com/worlt/ClashMod/releases/tag/"
        assertEquals("1.0.3", AppUpdates.releaseVersion(tags + "v1.0.3"))
        assertNull(AppUpdates.releaseVersion(null))
        assertNull(AppUpdates.releaseVersion(tags + "v1.0.3-rc1"))
        assertNull(AppUpdates.releaseVersion(tags + "Prerelease-alpha"))
        assertNull(AppUpdates.releaseVersion(tags.replace("worlt", "someone-else") + "v9.0.0"))
    }

    @Test
    fun comparesVersionsNumericallyAndOnlySuggestsNewerStableBuilds() {
        assertTrue(AppUpdates.shouldRemind("1.0.10", "1.0.2"))
        assertTrue(AppUpdates.shouldRemind("1.1.0", "1.0.99"))
        assertFalse(AppUpdates.shouldRemind("1.0.2", "1.0.10"))
        assertFalse(AppUpdates.shouldRemind("1.0.3", "1.0.3"))
        assertFalse(AppUpdates.shouldRemind("1.0.4", "1.0.3.Alpha"))
        assertFalse(AppUpdates.shouldRemind("1.0.4-rc1", "1.0.3"))
    }

    @Test
    fun acknowledgedReleaseIsSuppressedUntilANewerOneAppears() {
        assertFalse(AppUpdates.shouldRemind("1.0.4", "1.0.3", "1.0.4"))
        assertTrue(AppUpdates.shouldRemind("1.0.5", "1.0.3", "1.0.4"))
    }

    @Test
    fun checksAtMostOncePerDayAndRecoversAfterClockReset() {
        val day = TimeUnit.DAYS.toMillis(1)
        assertTrue(AppUpdates.checkDue(1, 0))
        assertFalse(AppUpdates.checkDue(day * 2 - 1, day))
        assertTrue(AppUpdates.checkDue(day * 2, day))
        assertTrue(AppUpdates.checkDue(day - 1, day))
    }
}
