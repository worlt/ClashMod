package com.github.kr328.clash.design

import android.content.Context
import android.view.View
import android.text.SpannableString
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.text.style.ForegroundColorSpan
import com.github.kr328.clash.design.util.expiryLabel
import com.github.kr328.clash.design.util.elapsedIntervalString
import com.github.kr328.clash.design.util.resolveThemedColor
import com.github.kr328.clash.design.store.UiStore
import com.github.kr328.clash.core.model.ConnectionList
import com.github.kr328.clash.core.model.ProxyGroup
import com.github.kr328.clash.design.util.showQuota
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.core.model.TunnelState
import com.github.kr328.clash.core.util.trafficTotal
import com.github.kr328.clash.core.util.uploadBytes
import com.github.kr328.clash.core.util.downloadBytes
import com.github.kr328.clash.core.util.trafficDownload
import com.github.kr328.clash.core.util.trafficUpload
import com.github.kr328.clash.design.databinding.DesignMainBinding
import com.github.kr328.clash.design.util.layoutInflater
import com.github.kr328.clash.design.util.root
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainDesign(
    context: Context,
    isVpnRouteActive: () -> Boolean,
) : Design<MainDesign.Request>(context) {
    enum class Request {
        ToggleStatus,
        OpenProxy,
        OpenProfiles,
        OpenLogs,
        AddProfile,
        OpenBackup,
        Retry,
        RuleMode,
        GlobalMode,
        DirectMode,
    }

    private val binding = DesignMainBinding
        .inflate(context.layoutInflater, context.root, false)

    override val root: View
        get() = binding.root

    private val store = UiStore(context)
    private val sites = SiteCard(binding.sites, store, isVpnRouteActive)
    private val connections = ConnectionPanel(binding.connections) { request(Request.OpenLogs) }
    val showingConnections get() = connections.showing
    fun clearConnections() = connections.clear()

    private val scene = HomeScene(binding)
    private var previousProfile: java.util.UUID? = null
    private var lastChoice: String? = null
    private var homeLoaded = false

    fun setProfile(profile: Profile?, count: Int) {
        homeLoaded = true
        binding.homeLoading.visibility = View.GONE
        if (previousProfile != profile?.uuid) {
            previousProfile = profile?.uuid
            lastChoice = null
        }
        binding.welcome.visibility = if (profile == null) View.VISIBLE else View.GONE
        binding.dashboard.visibility = if (profile == null) View.GONE else View.VISIBLE
        if (profile == null) {
            val empty = count == 0
            binding.welcomeLogo.visibility = if (empty) View.VISIBLE else View.GONE
            binding.restore.visibility = binding.welcomeLogo.visibility
            binding.welcomeTitle.setText(if (empty) R.string.cmod_welcome else R.string.cmod_no_active)
            binding.welcomeHint.text = if (empty) context.getString(R.string.cmod_welcome_hint)
                else context.getString(R.string.cmod_saved_count, count)
            binding.welcomeAction.setText(if (empty) R.string.cmod_add_button else R.string.cmod_choose)
            binding.welcomeAction.setOnClickListener { request(if (empty) Request.AddProfile else Request.OpenProfiles) }
            return
        }
        binding.profileName = profile.name
        binding.quota.showQuota(profile)
        binding.profileSummary.tail = profile.expiryLabel(context) ?: profile.updatedAt.takeIf { it > 0 }?.let {
            (System.currentTimeMillis() - it).elapsedIntervalString(context)
        }
        sites.refresh()
        val cards = mapOf("traffic" to binding.trafficCard, "summary" to binding.summaryCard, "web" to binding.sites.root)
        store.cards().forEachIndexed { index, key ->
            val card = cards.getValue(key)
            if (binding.dashboard.indexOfChild(card) != index + 1) {
                binding.dashboard.removeView(card)
                binding.dashboard.addView(card, index + 1)
            }
        }
    }

    fun showLoading() {
        if (homeLoaded) return
        binding.homeLoading.visibility = View.VISIBLE
        binding.homeLoadingProgress.visibility = View.VISIBLE
        binding.homeLoadingMessage.setText(R.string.cmod_home_loading)
        binding.homeLoadingRetry.visibility = View.GONE
        binding.welcome.visibility = View.GONE
        binding.dashboard.visibility = View.GONE
    }

    fun showLoadError() {
        if (homeLoaded) return
        binding.homeLoading.visibility = View.VISIBLE
        binding.homeLoadingProgress.visibility = View.GONE
        binding.homeLoadingMessage.setText(R.string.cmod_home_load_failed)
        binding.homeLoadingRetry.visibility = View.VISIBLE
        binding.welcome.visibility = View.GONE
        binding.dashboard.visibility = View.GONE
    }

    fun setGroup(group: ProxyGroup?, direct: Boolean, running: Boolean) {
        lastChoice = if (running && !direct) group?.now?.takeIf { it.isNotBlank() } else null
        val delay = if (running) group?.proxies?.firstOrNull { it.name == group.now }?.delay else null
        binding.proxySummary.apply {
            icon = context.getDrawable(if (direct) R.drawable.cmod_globe else R.drawable.cmod_proxy)
            text = context.getString(when {
                direct -> R.string.cmod_direct_hint
                running -> R.string.cmod_current
                else -> R.string.cmod_stopped
            })
            subtext = if (running && !direct) lastChoice ?: "—" else null
            tail = delay?.takeIf { it in 1..Short.MAX_VALUE }?.let { context.getString(R.string.cmod_delay, it) }
            setTailColor(context.resolveThemedColor(if ((delay ?: 0) > 180) R.attr.cmodWarn else R.attr.cmodGood))
        }
    }

    private val logTint = binding.logShortcut.imageTintList

    fun setCapturing(active: Boolean) {
        binding.logShortcut.apply {
            contentDescription = context.getString(if (active) R.string.cmod_live else R.string.cmod_logs)
            imageTintList = if (active) android.content.res.ColorStateList.valueOf(0xffdf505a.toInt()) else logTint
        }
    }

    fun clearChart() = binding.trafficChart.clear()

    suspend fun setClashRunning(running: Boolean, startedAt: Long, showTraffic: Boolean) {
        withContext(Dispatchers.Main) {
            binding.clashRunning = running
            scene.setConnected(running)
            binding.trafficCard.visibility = if (running && showTraffic) View.VISIBLE else View.GONE
            binding.uptime.apply {
                if (running && startedAt > 0) {
                    if (base != startedAt) {
                        base = startedAt
                        clearChart()
                    }
                    visibility = View.VISIBLE
                    start()
                } else {
                    stop()
                    visibility = View.GONE
                }
            }
            if (!running || !showTraffic) {
                clearChart()
                binding.speedUp.text = ""
                binding.speedDown.text = ""
                clearConnections()
                binding.trafficDetail.text = ""
            }
        }
    }

    fun setConnectionPending(pending: Boolean, waitingForAuthorization: Boolean = false) {
        binding.connectionPending = pending
        binding.authorizationPending = pending && waitingForAuthorization
        binding.connectionStopping = pending && binding.clashRunning
        binding.power.isEnabled = !pending
        binding.power.alpha = if (pending) 0.68f else 1f
    }

    private fun speed(label: Int, amount: String): CharSequence {
        val text = SpannableString(context.getString(label, amount.replace("Bytes", "B")))
        val unit = text.lastIndexOf(' ') + 1
        text.setSpan(RelativeSizeSpan(0.62f), unit, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        text.setSpan(ForegroundColorSpan(context.resolveThemedColor(R.attr.cmodMuted)), unit, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return text
    }

    suspend fun setForwarded(value: Long, now: Long, snapshot: ConnectionList?, details: Boolean) {
        withContext(Dispatchers.Main) {
            binding.speedUp.text = speed(R.string.cmod_up, now.trafficUpload())
            binding.speedDown.text = speed(R.string.cmod_down, now.trafficDownload())
            binding.trafficChart.add(now.uploadBytes(), now.downloadBytes())
            connections.render(snapshot, details)
            binding.trafficDetail.text = context.getString(
                R.string.cmod_traffic_detail, value.trafficUpload().replace("Bytes", "B"), value.trafficDownload().replace("Bytes", "B")
            ) + "  " + context.getString(R.string.cmod_total, value.trafficTotal().replace("Bytes", "B"))
        }
    }

    suspend fun setMode(mode: TunnelState.Mode) {
        withContext(Dispatchers.Main) {
            for ((button, target) in listOf(
                binding.rule to TunnelState.Mode.Rule,
                binding.global to TunnelState.Mode.Global,
                binding.direct to TunnelState.Mode.Direct,
            )) {
                button.isSelected = mode == target
                button.paint.isFakeBoldText = button.isSelected
                button.setTextColor(if (button.isSelected) context.resolveThemedColor(R.attr.cmodModeInk) else android.graphics.Color.WHITE)
            }
        }
    }

    init {
        binding.self = this
        binding.hero.clipToOutline = true
        binding.speedDown.setTextColor(binding.trafficChart.downloadColor)
        launch {
            HomeSiteTester.results.collect { snapshot ->
                withContext(Dispatchers.Main) { sites.showResults(snapshot) }
            }
        }
    }

    fun request(request: Request) {
        requests.trySend(request)
    }
}
