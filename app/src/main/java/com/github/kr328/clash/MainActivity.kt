package com.github.kr328.clash

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.github.kr328.clash.common.constants.Intents
import com.github.kr328.clash.BaseActivity.Event
import com.github.kr328.clash.common.util.intent
import com.github.kr328.clash.common.util.ticker
import com.github.kr328.clash.design.MainDesign
import com.github.kr328.clash.design.HomeSiteTester
import com.github.kr328.clash.design.dialog.messageSheet
import com.github.kr328.clash.design.dialog.proxyChoice
import com.github.kr328.clash.design.store.ProxyBookmarks
import com.github.kr328.clash.design.ui.ToastDuration
import com.github.kr328.clash.update.CmfaUpdates
import com.github.kr328.clash.update.AppUpdates
import com.github.kr328.clash.util.stopClashService
import com.github.kr328.clash.util.withClash
import com.github.kr328.clash.util.withProfile
import com.github.kr328.clash.core.Clash
import com.github.kr328.clash.core.model.ConnectionList
import com.github.kr328.clash.core.model.TunnelState
import kotlinx.coroutines.isActive
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.selects.select
import java.util.concurrent.TimeUnit
import com.github.kr328.clash.design.R as DesignR

internal class HomeScreen(host: TabActivity) : TabScreen<MainDesign>(host, MainTab.Home) {
    private suspend fun addProfile(intent: Intent) {
        val result = startActivityForResult(ActivityResultContracts.StartActivityForResult(), intent)
        if (result.resultCode == android.app.Activity.RESULT_OK) navigate(MainTab.Profiles)
    }
    private var updateDialog: AlertDialog? = null
    private var appUpdatePromptedFor: String? = null
    private var updateCheckJob: Job? = null
    private var connectionActionPending = false
    private var connectionTimeout: Job? = null

    private fun finishConnectionAction(design: MainDesign) {
        connectionTimeout?.cancel()
        connectionTimeout = null
        connectionActionPending = false
        design.setConnectionPending(false)
    }

    private fun toggleConnection(design: MainDesign) {
        if (connectionActionPending) return
        connectionActionPending = true
        val wasRunning = clashRunning
        design.setConnectionPending(true)
        launch {
            try {
                val result = if (wasRunning) {
                    stopClashService()
                    StartResult.REQUESTED
                } else {
                    var notificationsAllowed = true
                    val startResult = startFromTab(
                        onAuthorization = { waitingForAuthorization ->
                            design.setConnectionPending(true, waitingForAuthorization)
                        },
                        beforeStart = { notificationsAllowed = requestNotificationPermission() },
                    )
                    if (!notificationsAllowed && startResult != StartResult.AUTHORIZATION_CANCELLED) {
                        design.showToast(DesignR.string.cmod_notification_permission_denied, ToastDuration.Long)
                    }
                    startResult
                }
                when (result) {
                    StartResult.AUTHORIZATION_CANCELLED -> {
                        finishConnectionAction(design)
                        design.showToast(DesignR.string.cmod_vpn_authorization_cancelled, ToastDuration.Short)
                    }
                    StartResult.PROFILE_REQUIRED, StartResult.FAILED -> finishConnectionAction(design)
                    StartResult.REQUESTED -> {
                        connectionTimeout?.cancel()
                        connectionTimeout = launch {
                            delay(15_000)
                            if (connectionActionPending && clashRunning == wasRunning) {
                                finishConnectionAction(design)
                                design.showToast(
                                    if (wasRunning) DesignR.string.cmod_stop_timeout else DesignR.string.cmod_start_timeout,
                                    ToastDuration.Long,
                                )
                            }
                        }
                    }
                }
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (_: Exception) {
                finishConnectionAction(design)
                design.showToast(DesignR.string.unable_to_start_vpn, ToastDuration.Long)
            }
        }
    }

    private suspend fun requestNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(host, android.Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) return true

        return startActivityForResult(
            ActivityResultContracts.RequestPermission(),
            android.Manifest.permission.POST_NOTIFICATIONS,
        )
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus || !activityStarted || updateDialog != null) return

        requestUpdateCheck()
    }

    private fun requestUpdateCheck() {
        if (!activityStarted || !hasWindowFocus() || updateDialog != null || updateCheckJob?.isActive == true) return

        updateCheckJob = launch {
            val (appVersion, cmfaVersion) = coroutineScope {
                val app = async { AppUpdates.check(uiStore) }
                val cmfa = async { CmfaUpdates.check(uiStore) }
                app.await() to cmfa.await()
            }
            if (!activityStarted || !hasWindowFocus() || isFinishing || updateDialog != null) return@launch
            if (appVersion != null && appUpdatePromptedFor != appVersion) {
                appUpdatePromptedFor = appVersion
                updateDialog = AlertDialog.Builder(host)
                    .setTitle(DesignR.string.app_update_title)
                    .setMessage(getString(DesignR.string.app_update_message, BuildConfig.VERSION_NAME, appVersion))
                    .setPositiveButton(DesignR.string.app_update_view) { _, _ ->
                        uiStore.appUpdateAcknowledged = appVersion
                        host.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AppUpdates.releaseUrl(appVersion))))
                    }
                    .setNeutralButton(DesignR.string.app_update_later, null)
                    .setNegativeButton(DesignR.string.app_update_disable) { _, _ ->
                        uiStore.appUpdateReminders = false
                    }
                    .setOnDismissListener { updateDialog = null }
                    .show()
                return@launch
            }
            val version = cmfaVersion ?: return@launch
            updateDialog = AlertDialog.Builder(host)
                .setTitle(DesignR.string.cmfa_update_title)
                .setMessage(getString(DesignR.string.cmfa_update_message, CmfaUpdates.BASELINE, version))
                .setPositiveButton(android.R.string.ok) { _, _ -> uiStore.cmfaAcknowledged = version }
                .setNegativeButton(DesignR.string.cmfa_disable) { _, _ -> uiStore.cmfaReminders = false }
                .setOnCancelListener { uiStore.cmfaAcknowledged = version }
                .setOnDismissListener { updateDialog = null }
                .show()
        }
    }

    override fun onStop() {
        design?.clearConnections()
        super.onStop()
    }

    override fun onDestroy() {
        connectionTimeout?.cancel()
        updateCheckJob?.cancel()
        updateDialog?.dismiss()
        super.onDestroy()
    }

    override suspend fun main() {
        val design = MainDesign(host) { clashRunning && uiStore.enableVpn }

        setContentDesign(design)
        // The page can finish attaching after the Activity's first focus event.
        // Check again here so startup does not depend on callback ordering.
        if (hasWindowFocus()) requestUpdateCheck()

        val ticker = ticker(TimeUnit.SECONDS.toMillis(1))

        while (isActive) {
            select<Unit> {
                events.onReceive {
                    when (it) {
                        Event.ActivityStop -> design.clearChart()
                        Event.ActivityStart,
                        Event.ServiceRecreated,
                        Event.ClashStop, Event.ClashStart -> {
                            finishConnectionAction(design)
                            design.fetch()
                        }
                        Event.ProfileLoaded, Event.ProfileChanged -> design.fetch()
                        else -> Unit
                    }
                }
                design.requests.onReceive {
                    when (it) {
                        MainDesign.Request.ToggleStatus -> {
                            toggleConnection(design)
                        }
                        MainDesign.Request.OpenProxy -> design.chooseProxy()
                        MainDesign.Request.OpenProfiles ->
                            navigate(MainTab.Profiles)
                        MainDesign.Request.OpenLogs -> {
                            if (LogcatService.running) {
                                startActivity(LogcatActivity::class.intent)
                            } else {
                                startActivity(LogsActivity::class.intent)
                            }
                        }
                        MainDesign.Request.AddProfile -> addProfile(NewProfileActivity::class.intent)
                        MainDesign.Request.OpenBackup -> addProfile(BackupRestoreActivity::class.intent)
                        MainDesign.Request.Retry -> design.fetch()
                        MainDesign.Request.RuleMode -> design.switchMode(TunnelState.Mode.Rule)
                        MainDesign.Request.GlobalMode -> design.switchMode(TunnelState.Mode.Global)
                        MainDesign.Request.DirectMode -> design.switchMode(TunnelState.Mode.Direct)
                    }
                }
                if (activityStarted && clashRunning && uiStore.showHomeTraffic) {
                    ticker.onReceive {
                        design.fetchTraffic()
                    }
                }
            }
        }
    }

    private suspend fun MainDesign.switchMode(mode: TunnelState.Mode) {
        if (!clashRunning) {
            showToast(DesignR.string.cmod_mode_switch_offline, ToastDuration.Short)
            return
        }
        withClash {
            val session = queryOverride(Clash.OverrideSlot.Session)
            session.mode = mode
            patchOverride(Clash.OverrideSlot.Session, session)
        }
        HomeSiteTester.clear()
        showToast(DesignR.string.mode_switch_tips, ToastDuration.Short)
        fetch()
    }

    private suspend fun MainDesign.fetch() {
        showLoading()
        try {
            setCapturing(LogcatService.running)
            val running = clashRunning
            val (state, profileState, startedAt) = coroutineScope {
                val tunnel = async(Dispatchers.IO) {
                    withClash { queryTunnelState() to if (running) queryStartedAt() else 0L }
                }
                val profile = async(Dispatchers.IO) {
                    withProfile {
                        val active = queryActive()
                        active to if (active == null) queryAll().size else 0
                    }
                }
                val tunnelResult = tunnel.await()
                Triple(tunnelResult.first, profile.await(), tunnelResult.second)
            }
            setClashRunning(running, startedAt, uiStore.showHomeTraffic)
            if (running && uiStore.showHomeTraffic) fetchTraffic()
            setMode(state.mode)
            val group = if (running) currentGroup(state.mode)?.second else null
            setProfile(profileState.first, profileState.second)
            setGroup(group, running && state.mode == TunnelState.Mode.Direct, running)
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (_: Exception) {
            showLoadError()
        }
    }

    private suspend fun currentGroup(mode: TunnelState.Mode) = withClash {
        val names = if (mode == TunnelState.Mode.Direct) emptyList() else queryProxyGroupNames(false)
        val name = if (mode == TunnelState.Mode.Global) names.firstOrNull { it == "GLOBAL" }
            else names.firstOrNull { it == uiStore.proxyLastGroup } ?: names.firstOrNull()
        name?.let { it to queryProxyGroup(it, uiStore.proxySort) }
    }

    private suspend fun MainDesign.chooseProxy() {
        if (!clashRunning) return showToast(DesignR.string.cmod_choose_offline, ToastDuration.Short)
        val title = getText(DesignR.string.cmod_choose_proxy)
        val mode = withClash { queryTunnelState().mode }
        if (mode == TunnelState.Mode.Direct) {
            messageSheet(title, getText(DesignR.string.cmod_direct_note)).apply {
                action(getText(DesignR.string.cmod_switch_rule)) { request(MainDesign.Request.RuleMode) }
                show()
            }
            return
        }
        val profile = withProfile { queryActive()?.uuid } ?: return
        val (name, group) = currentGroup(mode) ?: return navigate(MainTab.Proxy)
        if (group.type != "Selector" || group.proxies.isEmpty()) return navigate(MainTab.Proxy)
        if (!activityStarted) return
        proxyChoice(group) { picked ->
            this@HomeScreen.launch {
                if (!clashRunning || withProfile { queryActive()?.uuid } != profile) return@launch
                val (chosen, changed) = withClash {
                    val changed = queryProxyGroup(name, uiStore.proxySort).now != picked
                    (patchSelector(name, picked) && queryProxyGroup(name, uiStore.proxySort).now == picked) to changed
                }
                if (chosen) {
                    ProxyBookmarks(this@HomeScreen, profile.toString()).remember(picked)
                    maybeTestSitesAfterNodeChange(changed)
                }
                else showToast(DesignR.string.cmod_switch_failed, ToastDuration.Short)
                fetch()
            }
        }.show()
    }

    private suspend fun MainDesign.fetchTraffic() {
        if (!activityStarted || !clashRunning) return
        val details = showingConnections
        val (total, now, snapshot) = withClash {
            Triple(queryTrafficTotal(), queryTrafficNow(), ConnectionList.decode(queryConnections(details)))
        }
        if (activityStarted && clashRunning) setForwarded(total, now, snapshot, details)
    }

    override fun onCreate() {
        super.onCreate()
        setupShortcuts()
    }

    private fun setupShortcuts() {
        // Skip dynamic shortcut setup when the app icon is hidden.
        if (uiStore.hideAppIcon) return

        val flags = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or
            Intent.FLAG_ACTIVITY_NO_ANIMATION

        val toggle = ShortcutInfoCompat.Builder(this, "toggle_clash")
            .setShortLabel(getString(DesignR.string.shortcut_toggle_short))
            .setLongLabel(getString(DesignR.string.shortcut_toggle_long))
            .setIcon(IconCompat.createWithResource(this, R.drawable.ic_toggle_all))
            .setIntent(
                Intent(Intents.ACTION_TOGGLE_CLASH)
                    .setClassName(this, ExternalControlActivity::class.java.name)
                    .addFlags(flags)
            )
            .setRank(0)
            .build()

        val start = ShortcutInfoCompat.Builder(this, "start_clash")
            .setShortLabel(getString(DesignR.string.shortcut_start_short))
            .setLongLabel(getString(DesignR.string.shortcut_start_long))
            .setIcon(IconCompat.createWithResource(this, R.drawable.ic_toggle_on))
            .setIntent(
                Intent(Intents.ACTION_START_CLASH)
                    .setClassName(this, ExternalControlActivity::class.java.name)
                    .addFlags(flags)
            )
            .setRank(1)
            .build()

        val stop = ShortcutInfoCompat.Builder(this, "stop_clash")
            .setShortLabel(getString(DesignR.string.shortcut_stop_short))
            .setLongLabel(getString(DesignR.string.shortcut_stop_long))
            .setIcon(IconCompat.createWithResource(this, R.drawable.ic_toggle_off))
            .setIntent(
                Intent(Intents.ACTION_STOP_CLASH)
                    .setClassName(this, ExternalControlActivity::class.java.name)
                    .addFlags(flags)
            )
            .setRank(2)
            .build()

        ShortcutManagerCompat.setDynamicShortcuts(this, listOf(toggle, start, stop))
    }
}

class MainActivity : TabActivity()
