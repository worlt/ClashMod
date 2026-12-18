package com.github.kr328.clash.design.store

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.github.kr328.clash.common.store.Store
import com.github.kr328.clash.common.store.asStoreProvider
import com.github.kr328.clash.core.model.ProxySort
import com.github.kr328.clash.design.model.AppInfoSort
import com.github.kr328.clash.design.model.DarkMode

class UiStore(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCE_NAME, Context.MODE_PRIVATE)
    private val store = Store(preferences.asStoreProvider())

    var cmfaReminders: Boolean
        get() = preferences.getBoolean("cmfa_reminders", false)
        set(enabled) {
            preferences.edit()
                .putBoolean("cmfa_reminders", enabled)
                .remove("cmfa_last_check")
                .remove("cmfa_latest")
                .remove("cmfa_acknowledged")
                .apply()
        }

    var appUpdateReminders: Boolean
        get() = preferences.getBoolean("app_update_reminders", true)
        set(enabled) {
            preferences.edit()
                .putBoolean("app_update_reminders", enabled)
                .remove("app_update_last_check")
                .remove("app_update_latest")
                .remove("app_update_acknowledged")
                .apply()
        }

    var cmfaLastCheck by store.long("cmfa_last_check", 0L)
    var cmfaLatest by store.string("cmfa_latest", "")
    var cmfaAcknowledged by store.string("cmfa_acknowledged", "")

    var appUpdateLastCheck by store.long("app_update_last_check", 0L)
    var appUpdateLatest by store.string("app_update_latest", "")
    var appUpdateAcknowledged by store.string("app_update_acknowledged", "")

    var enableVpn: Boolean by store.boolean(
        key = "enable_vpn",
        defaultValue = true
    )

    var darkMode: DarkMode by store.enum(
        key = "dark_mode",
        defaultValue = DarkMode.Auto,
        values = DarkMode.values()
    )

    var hideAppIcon: Boolean by store.boolean(
        key = "hide_app_icon",
        defaultValue = context.packageManager.getComponentEnabledSetting(context.mainActivityAlias)
            .let { state ->
                state != PackageManager.COMPONENT_ENABLED_STATE_ENABLED &&
                        state != PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
            },
    )

    var hideFromRecents: Boolean by store.boolean(
        key = "hide_from_recents",
        defaultValue = false,
    )

    var showHomeSites by store.boolean("show_home_sites", true)
    var homeSites by store.string("home_sites", "google,github,youtube,apple")
    var autoTestSitesAfterNodeChange by store.boolean("auto_test_sites_after_node_change", false)
    var homeOrder by store.string("home_order", "")
    fun cards(): List<String> {
        val defaults = if (trafficFirst) listOf("traffic", "summary", "web") else listOf("summary", "traffic", "web")
        return homeOrder.split(',').takeIf { it.size == 3 && it.containsAll(defaults) } ?: defaults
    }
    private var trafficFirst by store.boolean("traffic_first", false)
    var showHomeTraffic by store.boolean("show_home_traffic", true)

    var proxyExcludeNotSelectable by store.boolean(
        key = "proxy_exclude_not_selectable",
        defaultValue = false,
    )

    var proxyLine: Int by store.int(
        key = "proxy_line",
        defaultValue = 2
    )

    var proxySort: ProxySort by store.enum(
        key = "proxy_sort",
        defaultValue = ProxySort.Default,
        values = ProxySort.values()
    )

    var proxyLastGroup: String by store.string(
        key = "proxy_last_group",
        defaultValue = ""
    )

    var accessControlSort: AppInfoSort by store.enum(
        key = "access_control_sort",
        defaultValue = AppInfoSort.Label,
        values = AppInfoSort.values(),
    )

    var accessControlReverse: Boolean by store.boolean(
        key = "access_control_reverse",
        defaultValue = false
    )

    var accessControlSystemApp: Boolean by store.boolean(
        key = "access_control_system_app",
        defaultValue = false,
    )

    companion object {
        private const val PREFERENCE_NAME = "ui"

        val Context.mainActivityAlias: ComponentName
            get() = ComponentName(this, "com.github.kr328.clash.MainActivityAlias")
    }
}
