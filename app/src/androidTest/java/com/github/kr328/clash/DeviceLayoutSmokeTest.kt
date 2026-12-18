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

        val settingsLabel = context.getString(DesignR.string.settings)
        assertTrue("Settings tab should appear after launch", device.wait(Until.hasObject(By.descContains(settingsLabel)), 20_000))

        val widthDp = context.resources.configuration.screenWidthDp
        val tabletExpected = InstrumentationRegistry.getArguments().getString("deviceClass") == "tablet"
        if (tabletExpected) {
            assertTrue("Tablet emulator must expose at least 600dp width, got $widthDp", widthDp >= 600)
        } else {
            assertTrue("Phone emulator should stay below 600dp width, got $widthDp", widthDp < 600)
        }

        val tabs = listOf(
            DesignR.string.cmod_home,
            DesignR.string.proxy,
            DesignR.string.profiles,
            DesignR.string.settings,
        )
        for (labelId in tabs) {
            val label = context.getString(labelId)
            val tab = device.findObject(By.descContains(label))
            assertNotNull("Main navigation tab '$label' should be visible", tab)
            tab.click()
            assertEquals("App should remain in the foreground after opening '$label'", context.packageName, device.currentPackageName)
        }

        device.findObject(By.descContains(settingsLabel)).click()
        val languageLabel = context.getString(DesignR.string.cmod_language)
        assertTrue("Language setting should be visible on the settings page", device.wait(Until.hasObject(By.text(languageLabel)), 5_000))
    }
}
