package com.github.kr328.clash

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.github.kr328.clash.design.R as DesignR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeviceLayoutSmokeTest {
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private val device get() = UiDevice.getInstance(instrumentation)

    @Test
    fun launchesAndNavigatesMainTabsAtExpectedScreenWidth() {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        assertNotNull("Launcher activity must be installed", launchIntent)
        context.startActivity(launchIntent!!.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))

        val navigation = device.wait(
            Until.findObject(By.res(context.packageName, "cmod_bottom_navigation")),
            20_000,
        )
        assertNotNull("Main navigation should appear after launch", navigation)
        device.waitForIdle()
        Thread.sleep(500)

        val widthDp = context.resources.configuration.screenWidthDp
        val tabletExpected = InstrumentationRegistry.getArguments().getString("deviceClass") == "tablet"
        if (tabletExpected) {
            assertTrue("Tablet emulator must expose at least 600dp width, got $widthDp", widthDp >= 600)
        } else {
            assertTrue("Phone emulator should stay below 600dp width, got $widthDp", widthDp < 600)
        }

        val navigationBounds = device.wait(
            Until.findObject(By.res(context.packageName, "cmod_bottom_navigation")),
            5_000,
        ).visibleBounds
        repeat(4) { index ->
            val x = navigationBounds.left + navigationBounds.width() * (index * 2 + 1) / 8
            val y = navigationBounds.centerY()
            assertTrue("Navigation tab ${index + 1} should be tappable", device.click(x, y))
            assertEquals("App should remain in the foreground after opening tab ${index + 1}", context.packageName, device.currentPackageName)
        }

        assertTrue("Settings tab should be tappable", device.click(navigationBounds.left + navigationBounds.width() * 7 / 8, navigationBounds.centerY()))
        val languageLabel = context.getString(DesignR.string.cmod_language)
        assertTrue("Language setting should be visible on the settings page", device.wait(Until.hasObject(By.textContains(languageLabel)), 5_000))
    }
}
