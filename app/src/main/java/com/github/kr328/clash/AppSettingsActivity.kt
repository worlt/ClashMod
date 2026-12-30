package com.github.kr328.clash

import android.content.ComponentName
import android.content.pm.PackageManager
import android.content.Intent
import android.net.Uri
import androidx.appcompat.app.AlertDialog
import com.github.kr328.clash.common.util.componentName
import com.github.kr328.clash.design.AppSettingsDesign
import com.github.kr328.clash.design.model.Behavior
import com.github.kr328.clash.design.store.UiStore.Companion.mainActivityAlias
import com.github.kr328.clash.service.store.ServiceStore
import com.github.kr328.clash.util.ApplicationObserver
import com.github.kr328.clash.update.AppUpdates
import com.github.kr328.clash.BuildConfig
import com.github.kr328.clash.design.R as DesignR
import com.github.kr328.clash.design.ui.ToastDuration
import kotlinx.coroutines.isActive
import kotlinx.coroutines.selects.select

class AppSettingsActivity : SheetActivity<AppSettingsDesign>(com.github.kr328.clash.design.R.string.cmod_app_settings), Behavior {
    override suspend fun main() {
        val running = clashRunning
        val design = AppSettingsDesign(
            this,
            uiStore,
            ServiceStore(this),
            this,
            running,
            ::onHideIconChange,
        )

        setContentDesign(design)

        while (isActive) {
            select<Unit> {
                events.onReceive {
                    when (it) {
                        // A stopped activity misses service broadcasts until it becomes visible again.
                        Event.ActivityStart -> if (running != clashRunning) recreate()
                        Event.ClashStart, Event.ClashStop, Event.ServiceRecreated ->
                            recreate()
                        else -> Unit
                    }
                }
                design.requests.onReceive {
                    when (it) {
                        AppSettingsDesign.Request.ReCreateAllActivities -> {
                            ApplicationObserver.createdActivities.forEach { activity ->
                                activity.recreate()
                            }
                        }
                        AppSettingsDesign.Request.CheckAppUpdate -> {
                            when (val result = AppUpdates.checkNow(uiStore)) {
                                is AppUpdates.CheckResult.Available -> {
                                    AlertDialog.Builder(this@AppSettingsActivity)
                                        .setTitle(DesignR.string.app_update_title)
                                        .setMessage(getString(DesignR.string.app_update_message, BuildConfig.VERSION_NAME, result.version))
                                        .setPositiveButton(DesignR.string.app_update_view) { _, _ ->
                                            uiStore.appUpdateAcknowledged = result.version
                                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AppUpdates.releaseUrl(result.version))))
                                        }
                                        .setNegativeButton(DesignR.string.app_update_later, null)
                                        .show()
                                }
                                AppUpdates.CheckResult.UpToDate ->
                                    design.showToast(DesignR.string.app_update_current, ToastDuration.Short)
                                AppUpdates.CheckResult.Failed ->
                                    design.showToast(DesignR.string.app_update_check_failed, ToastDuration.Long)
                            }
                        }
                    }
                }
            }
        }
    }

    override var autoRestart: Boolean
        get() {
            val status = packageManager.getComponentEnabledSetting(
                RestartReceiver::class.componentName
            )

            return status == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        }
        set(value) {
            val status = if (value)
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED

            packageManager.setComponentEnabledSetting(
                RestartReceiver::class.componentName,
                status,
                PackageManager.DONT_KILL_APP,
            )
        }

    private fun onHideIconChange(hide: Boolean) {
        val newState = if (hide) {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        }
        packageManager.setComponentEnabledSetting(
            mainActivityAlias,
            newState,
            PackageManager.DONT_KILL_APP
        )
    }
}
