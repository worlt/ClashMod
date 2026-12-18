package com.github.kr328.clash.design

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.github.kr328.clash.design.dialog.CmodSheet
import com.github.kr328.clash.design.store.UiStore
import com.github.kr328.clash.design.databinding.DesignAboutBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import com.github.kr328.clash.design.databinding.DesignSettingsBinding
import com.github.kr328.clash.design.util.applyFrom
import com.github.kr328.clash.design.util.bindAppBarElevation
import com.github.kr328.clash.design.util.layoutInflater
import com.github.kr328.clash.design.util.root

class SettingsDesign(context: Context) : Design<SettingsDesign.Request>(context) {
    enum class Request {
        StartApp, StartNetwork, StartOverride, StartMetaFeature, StartBackupRestore,
        OpenAbout, OpenHelp, OpenLogs, OpenAccessControl, Appearance, Language,
    }

    private val binding = DesignSettingsBinding
        .inflate(context.layoutInflater, context.root, false)

    override val root: View
        get() = binding.root

    fun showDetails(version: String, store: UiStore) {
        val config = context.resources.configuration
        if (config.screenWidthDp < 360 || config.fontScale > 1.15f) {
            binding.brand.subtext = "${context.getText(R.string.cmod_about_detail)}\n$version"
        } else {
            binding.brand.tail = version
        }
        binding.backup.tail = context.getText(R.string.cmod_backup_tail)
        binding.appearance.tail = context.getText(themes[store.darkMode.ordinal])
        val currentLocale = context.resources.configuration.locales[0] ?: Locale.getDefault()
        binding.language.tail = currentLocale.getDisplayName(currentLocale)
    }

    fun appearance(store: UiStore, changed: () -> Unit) = context.appearanceSheet(store, changed)

    fun setCapturing(active: Boolean) {
        binding.logs.tail = if (active) context.getText(R.string.cmod_capture_active) else null
    }

    suspend fun showAbout(
        version: String,
        cmfa: String,
        cvr: String,
        store: UiStore,
        coreVersion: () -> String,
    ) = withContext(Dispatchers.Main) {
        val about = DesignAboutBinding.inflate(context.layoutInflater)
        about.versionName = version
        about.cmfa.text = cmfa
        about.cvr.text = cvr
        about.executePendingBindings()
        val dialog = CmodSheet(context, context.getText(R.string.cmod_about), about.root)
        about.legal.setOnClickListener { showLegalDocuments(dialog.panel) }
        about.help.setOnClickListener {
            dialog.dismiss()
            request(Request.OpenHelp)
        }
        val details = this@SettingsDesign.launch(Dispatchers.Main) {
            val (core, latest) = withContext(Dispatchers.IO) { coreVersion() to store.cmfaLatest }
            about.core.text = core
            if (latest.isNotEmpty()) {
                about.latest.text = context.getString(R.string.cmfa_last_seen, latest)
                about.latest.visibility = View.VISIBLE
            }
        }
        dialog.setOnDismissListener { details.cancel() }
        dialog.show()
    }

    init {
        binding.self = this
        binding.scrollRoot.post {
            val widthDp = context.resources.configuration.screenWidthDp
            val content = binding.scrollRoot.getChildAt(0)
            val params = content.layoutParams
            params.width = if (widthDp >= 600) (minOf(widthDp - 40, 760) * context.resources.displayMetrics.density).toInt() else ViewGroup.LayoutParams.MATCH_PARENT
            if (params is FrameLayout.LayoutParams) params.gravity = Gravity.CENTER_HORIZONTAL
            content.layoutParams = params
        }
        binding.sites.setOnClickListener { context.showSiteSettings(UiStore(context)) }
        binding.legal.setOnClickListener { showLegalDocuments() }

        binding.activityBarLayout.applyFrom(context)

        binding.scrollRoot.bindAppBarElevation(binding.activityBarLayout)
    }

    fun request(request: Request) {
        requests.trySend(request)
    }
}
