package com.github.kr328.clash.design

import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import androidx.core.view.doOnDetach
import androidx.core.view.doOnNextLayout
import androidx.core.widget.doAfterTextChanged
import com.github.kr328.clash.design.databinding.CmodSiteEditorBinding
import com.github.kr328.clash.design.databinding.CmodSiteItemBinding
import com.github.kr328.clash.design.databinding.CmodSitesBinding
import com.github.kr328.clash.design.dialog.CmodSheet
import com.github.kr328.clash.design.dialog.messageSheet
import com.github.kr328.clash.design.dialog.option
import com.github.kr328.clash.design.dialog.prompt
import com.github.kr328.clash.design.dialog.scrollable
import com.github.kr328.clash.design.dialog.sheetList
import com.github.kr328.clash.design.model.HomeSite
import com.github.kr328.clash.design.store.UiStore
import com.github.kr328.clash.service.TunService
import com.github.kr328.clash.service.store.ServiceStore
import com.github.kr328.clash.design.util.layoutInflater
import com.github.kr328.clash.design.util.resolveThemedColor
import com.github.kr328.clash.design.util.resolveThemedResourceId
import com.google.android.material.snackbar.Snackbar

private fun HomeSite.mark(context: Context) = requireNotNull(context.getDrawable(when (host) {
    "www.google.com" -> R.drawable.cmod_site_google
    "github.com" -> R.drawable.cmod_site_github
    "www.youtube.com" -> R.drawable.cmod_site_youtube
    "www.apple.com" -> R.drawable.cmod_site_apple
    else -> R.drawable.cmod_globe
})).mutate().also {
    val paper = context.resolveThemedColor(com.google.android.material.R.attr.colorSurface)
    if (ColorUtils.calculateLuminance(paper) < 0.5 && host in listOf("github.com", "www.apple.com")) it.setTint(Color.WHITE)
}

private fun LinearLayout.addSiteButton(onClick: () -> Unit) {
    val button = context.layoutInflater.inflate(R.layout.cmod_site_add, this, false)
    button.setOnClickListener { onClick() }
    addView(button)
}

internal fun Context.showSiteSettings(store: UiStore, edit: HomeSite? = null, changed: () -> Unit = {}) {
    val sites = HomeSite.decode(store.homeSites).toMutableList()
    val list = sheetList()
    val sheet = CmodSheet(this, getText(R.string.cmod_sites), list.scrollable())
    val dp = resources.displayMetrics.density
    val size = (48 * dp).toInt()
    lateinit var render: () -> Unit

    fun editor(index: Int) {
        val old = sites.getOrNull(index)
        val form = CmodSiteEditorBinding.inflate(layoutInflater)
        val name = form.siteLabel
        val domain = form.siteHost
        name.setText(old?.label)
        domain.setText(old?.host)
        name.doAfterTextChanged { form.nameError.visibility = View.GONE }
        domain.doAfterTextChanged { form.hostError.visibility = View.GONE }

        fun showError(input: EditText, message: Int) {
            val error = if (input === name) form.nameError else form.hostError
            input.requestFocus()
            error.setText(message)
            error.visibility = View.VISIBLE
            error.doOnNextLayout {
                it.requestRectangleOnScreen(Rect(0, -input.height, it.width, it.height))
            }
        }

        fun save() {
            val label = name.text.toString().trim()
            if (!HomeSite.validName(label)) return showError(name, R.string.cmod_site_bad_name)
            // Chinese keyboards can enter a full-width stop for the domain separator.
            val host = domain.text.toString().replace('。', '.').replace('．', '.')
            val next = HomeSite.create(label, host) ?: return showError(domain, R.string.cmod_site_invalid)
            if (sites.withIndex().any { it.index != index && it.value.host == next.host }) {
                return showError(domain, R.string.cmod_site_duplicate)
            }
            if (old == null) sites.add(next) else sites[index] = next
            sheet.panel.back.handleOnBackPressed()
            render()
        }
        domain.setOnEditorActionListener { _, action, _ ->
            if (action != EditorInfo.IME_ACTION_DONE) false else {
                save()
                true
            }
        }
        form.root.doOnAttach {
            sheet.primary.apply {
                setText(R.string.save)
                visibility = View.VISIBLE
                setOnClickListener { save() }
            }
            form.root.doOnDetach {
                // Every return path removes the editor, including system Back.
                sheet.primary.visibility = View.GONE
                sheet.primary.setOnClickListener(null)
                sheet.window?.let { window ->
                    WindowCompat.getInsetsController(window, sheet.panel.root).hide(WindowInsetsCompat.Type.ime())
                }
            }
        }
        sheet.panel.openSection(getText(if (old == null) R.string.cmod_site_add else R.string.cmod_site_edit), form.root.scrollable())
    }

    fun LinearLayout.actionIcon(icon: Int, description: String, action: () -> Unit) {
        addView(ImageButton(context).apply {
            setImageResource(icon)
            contentDescription = description
            setBackgroundResource(context.resolveThemedResourceId(android.R.attr.selectableItemBackgroundBorderless))
            setOnClickListener { action() }
        }, size, size)
    }

    fun confirmChange(title: String, action: () -> Unit) {
        prompt(title).setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.ok) { _, _ -> action() }.show()
    }

    render = {
        list.removeAllViews()
        list.addView(TextView(this).apply {
            setText(R.string.cmod_site_note)
            textSize = 13f
            setTextColor(context.resolveThemedColor(R.attr.cmodMuted))
            setPadding(0, (4 * dp).toInt(), 0, (12 * dp).toInt())
            setLineSpacing(0f, 1.4f)
        })
        sites.forEachIndexed { index, site ->
            val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
            val editSite = LinearLayout(this).apply {
                minimumHeight = (54 * dp).toInt()
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(context.resolveThemedResourceId(android.R.attr.selectableItemBackground))
                isFocusable = true
                contentDescription = getString(R.string.cmod_site_edit_accessibility, site.label, site.host)
                setOnClickListener { editor(index) }
            }
            editSite.addView(ImageView(this).apply {
                setImageDrawable(site.mark(context))
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, (29 * dp).toInt(), (29 * dp).toInt())
            editSite.addView(sheetList().apply {
                setPaddingRelative((12 * dp).toInt(), 0, 0, 0)
                addView(TextView(context).apply {
                    text = site.label
                    textSize = 15f
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                addView(TextView(context).apply {
                    text = site.host
                    textSize = 12f
                    setTextColor(context.resolveThemedColor(R.attr.cmodMuted))
                    setSingleLine()
                    ellipsize = TextUtils.TruncateAt.MIDDLE
                })
            }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(editSite, LinearLayout.LayoutParams(0, -2, 1f))
            if (index > 0) row.actionIcon(R.drawable.cmod_up, "${getString(R.string.cmod_raise)} ${site.label}") {
                java.util.Collections.swap(sites, index, index - 1)
                render()
            }
            if (index < sites.lastIndex) row.actionIcon(R.drawable.cmod_down, "${getString(R.string.cmod_lower)} ${site.label}") {
                java.util.Collections.swap(sites, index, index + 1)
                render()
            }
            row.actionIcon(R.drawable.cmod_trash, "${getString(R.string.delete)} ${site.label}") {
                confirmChange(getString(R.string.cmod_site_delete, site.label)) {
                    sites.removeAt(index)
                    render()
                }
            }
            list.addView(row, -1, -2)
        }
        if (sites.size < HomeSite.LIMIT) list.addSiteButton { editor(sites.size) }
        else list.addView(TextView(this).apply { setText(R.string.cmod_site_limit) })
        if (sites != HomeSite.defaults) list.option(getText(R.string.cmod_site_defaults)) {
            confirmChange(getString(R.string.cmod_site_reset)) {
                sites.clear()
                sites.addAll(HomeSite.defaults)
                render()
            }
        }
        list.addView(SwitchCompat(this).apply {
            setText(R.string.cmod_site_auto)
            minHeight = size
            switchPadding = (12 * dp).toInt()
            isChecked = store.autoTestSitesAfterNodeChange
            setPadding(0, (8 * dp).toInt(), 0, (8 * dp).toInt())
            setOnCheckedChangeListener { _, checked -> store.autoTestSitesAfterNodeChange = checked }
        }, -1, -2)
        if (HomeSite.decode(store.homeSites) != sites) {
            store.homeSites = HomeSite.encode(sites)
            HomeSiteTester.retain(sites)
            changed()
        }
    }
    render()
    val index = edit?.let { sites.indexOf(it) } ?: -1
    if (index >= 0) editor(index) else if (sites.isEmpty()) editor(0)
    sheet.show()
}

internal class SiteCard(
    private val views: CmodSitesBinding,
    private val store: UiStore,
    private val isVpnRouteActive: () -> Boolean,
) {
    private val context = views.root.context
    private var current: List<HomeSite>? = null
    private val resultViews = mutableMapOf<String, CmodSiteItemBinding>()

    init {
        val compactHeader = context.resources.configuration.screenWidthDp <= 370 ||
            context.resources.configuration.fontScale > 1.15f
        views.testInfo.orientation = if (compactHeader) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        (views.testInfo.getChildAt(1).layoutParams as LinearLayout.LayoutParams).apply {
            marginStart = if (compactHeader) 0 else (8 * context.resources.displayMetrics.density).toInt()
            topMargin = if (compactHeader) (2 * context.resources.displayMetrics.density).toInt() else 0
        }.also { views.testInfo.getChildAt(1).layoutParams = it }
        views.testInfo.setOnClickListener {
            context.messageSheet(context.getText(R.string.cmod_sites), context.getText(R.string.cmod_site_hint)).show()
        }
        views.testInfo.contentDescription = context.getString(R.string.cmod_site_info_accessibility)
        views.manage.setOnClickListener { manage() }
        views.testAll.setOnClickListener { test(current.orEmpty()) }
    }

    private fun manage(site: HomeSite? = null) = context.showSiteSettings(store, site, ::refresh)

    private fun test(sites: List<HomeSite>) {
        val vpnRouteActive = isVpnRouteActive()
        val vpn = if (vpnRouteActive) TunService.activeNetwork(context) ?: run {
            Snackbar.make(views.root, R.string.cmod_site_vpn_not_ready, Snackbar.LENGTH_LONG).show()
            return
        } else null
        val allowIpv6 = shouldUseIpv6ForSiteTest(
            vpnRouteActive = vpnRouteActive,
            vpnIpv6Enabled = ServiceStore(context).allowIpv6,
        )
        HomeSiteTester.test(sites, allowIpv6, vpn)
    }

    fun refresh() {
        views.root.visibility = if (store.showHomeSites) View.VISIBLE else View.GONE
        val sites = HomeSite.decode(store.homeSites)
        if (sites == current) return
        HomeSiteTester.retain(sites)
        views.testAll.visibility = if (sites.isEmpty()) View.GONE else View.VISIBLE
        views.row.removeAllViews()
        resultViews.clear()
        current = sites
        if (sites.isEmpty()) views.row.addSiteButton { manage() }
        val configuration = context.resources.configuration
        val scale = configuration.fontScale
        val widthColumns = when {
            configuration.screenWidthDp <= 320 -> 2
            configuration.screenWidthDp <= 403 -> 3
            else -> 4
        }
        val fontColumns = when {
            scale > 1.5f -> 2
            scale > 1.15f -> 3
            else -> 4
        }
        val columns = minOf(widthColumns, fontColumns)
        sites.chunked(columns).forEach { group ->
            val row = LinearLayout(context).apply {
                if (views.row.childCount > 0) setPadding(0, (12 * resources.displayMetrics.density).toInt(), 0, 0)
            }
            group.forEach { site ->
                val cell = CmodSiteItemBinding.inflate(context.layoutInflater, row, false)
                cell.mark.setImageDrawable(site.mark(context))
                cell.siteName.text = site.label
                cell.root.contentDescription = context.getString(
                    R.string.cmod_site_item_accessibility,
                    site.label,
                    site.host,
                    cell.siteResult.text,
                )
                resultViews[site.host] = cell
                cell.root.setOnClickListener { test(listOf(site)) }
                cell.root.setOnLongClickListener { manage(site); true }
                row.addView(cell.root)
            }
            // Keep a partial last row aligned with the preceding icons.
            row.weightSum = columns.toFloat()
            views.row.addView(row, -1, -2)
        }
        showResults(HomeSiteTester.results.value)
    }

    fun showResults(results: Map<String, SiteTestResult>) {
        val sitesByHost = current.orEmpty().associateBy { it.host }
        for ((host, cell) in resultViews) {
            val view = cell.siteResult
            val result = results[host]
            view.text = when (result) {
                SiteTestResult.Testing -> context.getString(R.string.cmod_site_testing)
                is SiteTestResult.Success -> context.getString(R.string.cmod_site_latency, result.milliseconds)
                is SiteTestResult.HttpError -> context.getString(R.string.cmod_site_http_error, result.statusCode)
                SiteTestResult.TimedOut -> context.getString(R.string.cmod_site_timeout)
                SiteTestResult.Failed -> context.getString(R.string.cmod_site_failed)
                null -> "—"
            }
            val site = sitesByHost[host]
            if (site != null) {
                cell.root.contentDescription = context.getString(
                    R.string.cmod_site_item_accessibility,
                    site.label,
                    site.host,
                    view.text,
                )
            }
            view.setTextColor(context.resolveThemedColor(when (result) {
                is SiteTestResult.Success -> if (result.milliseconds > 180) R.attr.cmodWarn else R.attr.cmodGood
                is SiteTestResult.HttpError, SiteTestResult.TimedOut, SiteTestResult.Failed ->
                    com.google.android.material.R.attr.colorError
                SiteTestResult.Testing, null -> R.attr.cmodMuted
            }))
        }
    }
}
