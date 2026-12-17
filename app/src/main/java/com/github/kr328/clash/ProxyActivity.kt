package com.github.kr328.clash

import com.github.kr328.clash.BaseActivity.Event

import com.github.kr328.clash.core.Clash
import com.github.kr328.clash.core.model.TunnelState
import com.github.kr328.clash.design.R
import com.github.kr328.clash.design.ui.ToastDuration
import com.github.kr328.clash.util.withProfile
import com.github.kr328.clash.design.ProxyDesign
import com.github.kr328.clash.design.HomeSiteTester
import com.github.kr328.clash.design.model.ProxyState
import com.github.kr328.clash.util.withClash
import kotlinx.coroutines.isActive
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

internal class ProxyScreen(host: TabActivity) : TabScreen<ProxyDesign>(host, MainTab.Proxy) {
    override suspend fun main() {
        val running = clashRunning
        val mode = if (running) withClash { queryOverride(Clash.OverrideSlot.Session).mode } else null
        val direct = running && withClash { queryTunnelState().mode } == TunnelState.Mode.Direct
        val names = if (running && !direct) withClash { queryProxyGroupNames(uiStore.proxyExcludeNotSelectable) } else emptyList()
        val activeProfile = withProfile { queryActive() }
        val profileId = activeProfile?.uuid?.toString().orEmpty()
        val states = List(names.size) { ProxyState("?") }
        val unorderedStates = names.indices.map { names[it] to states[it] }.toMap()
        val reloadLock = Semaphore(10)

        val design = ProxyDesign(
            host,
            mode,
            names,
            uiStore,
            profileId,
            activeProfile?.imported == true
        )

        if (!running) {
            design.showOffline(activeProfile?.imported == true) {
                design.requests.trySend(ProxyDesign.Request.StartService)
            }
        }
        if (direct) {
            design.showDirect()
        }
        setContentDesign(design)

        design.requests.send(ProxyDesign.Request.ReloadAll)

        var refreshing = false
        var startAttempt = 0
        val generation = IntArray(names.size)
        while (isActive && !refreshing) {
            select<Unit> {
                events.onReceive {
                    when (it) {
                        Event.ActivityStart, Event.ClashStart, Event.ClashStop -> {
                            if (running != clashRunning) {
                                refreshing = true
                            } else if (it == Event.ActivityStart && running) {
                                launch {
                                    try {
                                        val current = withClash {
                                            val currentMode = queryOverride(Clash.OverrideSlot.Session).mode
                                            val currentDirect = queryTunnelState().mode == TunnelState.Mode.Direct
                                            val currentNames = if (currentDirect) emptyList() else
                                                queryProxyGroupNames(uiStore.proxyExcludeNotSelectable)
                                            Triple(currentMode, currentDirect, currentNames)
                                        }
                                        val currentProfile = withProfile { queryActive()?.uuid?.toString().orEmpty() }
                                        if (current.first != mode || current.second != direct ||
                                            current.third != names || currentProfile != profileId
                                        ) {
                                            refreshing = true
                                        } else if (!refreshing && activityStarted) {
                                            design.requests.trySend(ProxyDesign.Request.ReloadAll)
                                        }
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (_: Exception) {
                                        if (activityStarted && clashRunning) {
                                            design.showToast(R.string.cmod_proxy_refresh_failed, ToastDuration.Short)
                                        }
                                    }
                                }
                            }
                        }
                        Event.ServiceRecreated -> refreshing = clashRunning
                        Event.ProfileLoaded, Event.ProfileChanged -> refreshing = true
                        else -> Unit
                    }
                }
                design.requests.onReceive {
                    when (it) {
                        ProxyDesign.Request.ReLaunch -> refreshing = true
                        ProxyDesign.Request.StartService -> {
                            if (!clashRunning && !design.isStartPending) {
                                val attempt = ++startAttempt
                                design.showStarting()
                                launch {
                                    when (startFromTab()) {
                                        StartResult.REQUESTED -> {
                                            if (!clashRunning) {
                                                delay(15_000)
                                                if (attempt == startAttempt && !clashRunning && !refreshing) {
                                                    design.showStartTimeout {
                                                        design.requests.trySend(ProxyDesign.Request.StartService)
                                                    }
                                                }
                                            }
                                        }
                                        StartResult.AUTHORIZATION_CANCELLED -> {
                                            if (attempt == startAttempt) design.showStartCancelled()
                                        }
                                        StartResult.FAILED -> {
                                            if (attempt == startAttempt) design.showStartFailed()
                                        }
                                        StartResult.PROFILE_REQUIRED -> {
                                            if (attempt == startAttempt) {
                                                design.showOffline(false) { navigate(MainTab.Profiles) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        ProxyDesign.Request.ReloadAll -> {
                            names.indices.forEach { idx ->
                                design.requests.trySend(ProxyDesign.Request.Reload(idx))
                            }
                        }
                        is ProxyDesign.Request.Reload -> {
                            if (it.index !in names.indices) return@onReceive
                            design.beginGroupLoad(it.index)
                            val version = ++generation[it.index]
                            launch {
                                val group = try {
                                    reloadLock.withPermit {
                                        withClash {
                                            queryProxyGroup(names[it.index], uiStore.proxySort)
                                        }
                                    }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    if (version == generation[it.index] && !refreshing && clashRunning) {
                                        design.failGroupLoad(it.index)
                                    }
                                    return@launch
                                }
                                if (version != generation[it.index] || refreshing || !clashRunning) return@launch
                                val state = states[it.index]

                                state.now = group.now

                                design.updateGroup(
                                    it.index,
                                    group.proxies,
                                    group.type == "Selector",
                                    state,
                                    unorderedStates
                                )
                            }
                        }
                        is ProxyDesign.Request.Select -> {
                            if (!clashRunning || it.index !in names.indices) return@onReceive
                            val result = try {
                                withClash {
                                    val group = names[it.index]
                                    val changed = queryProxyGroup(group, uiStore.proxySort).now != it.name
                                    (patchSelector(group, it.name) && queryProxyGroup(group, uiStore.proxySort).now == it.name) to changed
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                null
                            }
                            if (result?.first == true) {
                                states[it.index].now = it.name
                                design.rememberSelection(it.name)
                                maybeTestSitesAfterNodeChange(result.second)
                            } else {
                                design.showToast(R.string.cmod_switch_failed, ToastDuration.Short)
                            }
                            design.requests.trySend(ProxyDesign.Request.Reload(it.index))
                        }
                        is ProxyDesign.Request.UrlTest -> {
                            if (it.index !in names.indices || !clashRunning) return@onReceive
                            launch {
                                try {
                                    withClash {
                                        healthCheck(names[it.index])
                                    }
                                    design.requests.send(ProxyDesign.Request.Reload(it.index))
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    design.failUrlTesting(it.index)
                                }
                            }
                        }
                        is ProxyDesign.Request.Retry -> design.requests.trySend(ProxyDesign.Request.Reload(it.index))
                        is ProxyDesign.Request.PatchMode -> {
                            if (it.mode == null || !clashRunning) return@onReceive
                            design.showModeSwitchTips()
                            try {
                                withClash {
                                    val o = queryOverride(Clash.OverrideSlot.Session)
                                    o.mode = it.mode
                                    patchOverride(Clash.OverrideSlot.Session, o)
                                }
                                HomeSiteTester.clear()
                                refreshing = true
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                design.showToast(R.string.cmod_mode_switch_failed, ToastDuration.Short)
                            }
                        }
                    }
                }
            }
        }
        if (refreshing && !isFinishing) recreate()
    }
}

class ProxyActivity : TabEntryActivity(MainTab.Proxy)
