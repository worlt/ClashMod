package com.github.kr328.clash

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.res.Configuration
import androidx.core.app.NotificationCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.github.kr328.clash.service.R as ServiceR
import com.github.kr328.clash.service.clash.module.setTraffic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class TrafficNotificationTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun localizedTotalsKeepBothDirectionsAndSpeedUnits() {
        val labels = mapOf(
            "zh-CN" to "累计", "zh-HK" to "累計", "zh-TW" to "累計", "en" to "Total",
            "ja-JP" to "累計", "ko-KR" to "누적", "ru" to "Всего", "vi" to "Tổng"
        )
        for ((tag, label) in labels) {
            val config = Configuration(context.resources.configuration).apply {
                setLocale(Locale.forLanguageTag(tag))
            }
            val localized = context.createConfigurationContext(config)
            val profile = "Test profile ".repeat(10).trim()
            val extras = NotificationCompat.Builder(localized, "test")
                .setTraffic(localized, profile, (7L shl 32) or 19L, (42L shl 32) or 99L)
                .build().extras

            assertEquals(tag, "↑ 7 B/s   ↓ 19 B/s", extras.getCharSequence(Notification.EXTRA_TITLE))
            assertEquals(tag, "$label ↑ 42 B   ↓ 99 B", extras.getCharSequence(Notification.EXTRA_TEXT))
            assertEquals(tag, profile, extras.getCharSequence(Notification.EXTRA_SUB_TEXT))
        }
    }

    @Test
    fun reusedNotificationReplacesSpeedsAndProfileWhenIdle() {
        val builder = NotificationCompat.Builder(context, "test")
        val traffic = ((0x40000000L + 150) shl 32) or (0x80000000L + 200)
        val active = builder.setTraffic(context, "First", traffic, traffic).build()
        val expected = String.format("↑ %.2f KiB/s   ↓ %.2f MiB/s", 1.5, 2.0)
        assertEquals(expected, active.extras.getCharSequence(Notification.EXTRA_TITLE))

        val idle = builder.setTraffic(context, "Second", 0L, traffic).build()
        assertEquals("↑ 0 B/s   ↓ 0 B/s", idle.extras.getCharSequence(Notification.EXTRA_TITLE))
        assertEquals("Second", idle.extras.getCharSequence(Notification.EXTRA_SUB_TEXT))
    }

    @Test
    @SdkSuppress(minSdkVersion = 26)
    fun systemShadeShowsSpeedWithLongProfileName() {
        val manager = context.getSystemService(NotificationManager::class.java)
        assumeTrue(manager.areNotificationsEnabled())
        val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        val channel = NotificationChannel("traffic-test", "Traffic test", NotificationManager.IMPORTANCE_LOW)
        manager.createNotificationChannel(channel)
        try {
            val notification = NotificationCompat.Builder(context, channel.id)
                .setSmallIcon(ServiceR.drawable.ic_logo_service)
                .setOngoing(true)
                .setShowWhen(false)
                .setTraffic(context, "Long test profile ".repeat(8), (57L shl 32) or 813L, 0L)
                .build()
            manager.notify(123, notification)
            assertTrue(device.openNotification())
            assertTrue(device.wait(Until.hasObject(By.text("↑ 57 B/s   ↓ 813 B/s")), 5000))
        } finally {
            device.pressBack()
            manager.cancel(123)
            manager.deleteNotificationChannel(channel.id)
        }
    }
}
