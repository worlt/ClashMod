package com.github.kr328.clash

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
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

        val widthDp = context.resources.configuration.screenWidthDp
        val tabletExpected = InstrumentationRegistry.getArguments().getString("deviceClass") == "tablet"
        if (tabletExpected) {
            assertTrue("Tablet emulator must expose at least 600dp width, got $widthDp", widthDp >= 600)
        } else {
            assertTrue("Phone emulator should stay below 600dp width, got $widthDp", widthDp < 600)
        }

        val navigationY = device.displayHeight - (44 * context.resources.displayMetrics.density).toInt()
        repeat(4) { index ->
            val x = device.displayWidth * (index * 2 + 1) / 8
            assertTrue("Navigation tab ${index + 1} should be tappable", device.click(x, navigationY))
            device.waitForIdle()
            assertEquals("App should remain in the foreground after opening tab ${index + 1}", context.packageName, device.currentPackageName)
        }

        assertTrue("Settings tab should be tappable", device.click(device.displayWidth * 7 / 8, navigationY))
        device.waitForIdle()
        repeat(6) {
            if (device.hasObject(By.res(context.packageName, "language"))) return@repeat
            device.swipe(
                device.displayWidth / 2,
                device.displayHeight * 4 / 5,
                device.displayWidth / 2,
                device.displayHeight / 3,
                20,
            )
            device.waitForIdle()
        }
        assertTrue(
            "Language setting should be reachable on the settings page",
            device.wait(Until.hasObject(By.res(context.packageName, "language")), 3_000),
        )
    }
}
