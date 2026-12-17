package com.github.kr328.clash

import com.github.kr328.clash.BaseActivity.Event
import com.github.kr328.clash.common.util.intent
import com.github.kr328.clash.design.SettingsDesign
import com.github.kr328.clash.core.bridge.Bridge
import com.github.kr328.clash.util.ApplicationObserver
import com.github.kr328.clash.update.CmfaUpdates
import kotlinx.coroutines.isActive
import kotlinx.coroutines.selects.select

// Keep the backup format reference in sync with UPSTREAM.md.
private const val CVR_BACKUP_REFERENCE = "0ab23e89"

internal class SettingsScreen(host: TabActivity) : TabScreen<SettingsDesign>(host, MainTab.Settings) {
    override suspend fun main() {
        val design = SettingsDesign(host)

        design.showDetails(BuildConfig.VERSION_NAME, uiStore)
        setContentDesign(design)

        while (isActive) {
            select<Unit> {
                events.onReceive {
                    if (it == Event.ActivityStart) design.setCapturing(LogcatService.running)
                }
                design.requests.onReceive {
                    when (it) {
                        SettingsDesign.Request.Appearance -> design.appearance(uiStore) {
                            host.refreshAppearance()
                        }
                        SettingsDesign.Request.OpenAbout -> design.showAbout(
                            version = BuildConfig.VERSION_NAME,
                            cmfa = "v${CmfaUpdates.BASELINE} · ${CmfaUpdates.REVISION}",
                            cvr = CVR_BACKUP_REFERENCE,
                            store = uiStore,
                        ) { Bridge.nativeCoreVersion().replace("_", "-") }
                        SettingsDesign.Request.OpenLogs -> startActivity(
                            if (LogcatService.running) LogcatActivity::class.intent else LogsActivity::class.intent
                        )
                        SettingsDesign.Request.OpenHelp -> startActivity(HelpActivity::class.intent)
                        SettingsDesign.Request.OpenAccessControl -> startActivity(AccessControlActivity::class.intent)
                        SettingsDesign.Request.StartApp ->
                            startActivity(AppSettingsActivity::class.intent)
                        SettingsDesign.Request.StartNetwork ->
                            startActivity(NetworkSettingsActivity::class.intent)
                        SettingsDesign.Request.StartOverride ->
                            startActivity(OverrideSettingsActivity::class.intent)
                        SettingsDesign.Request.StartMetaFeature ->
                            startActivity(MetaFeatureSettingsActivity::class.intent)
                        SettingsDesign.Request.StartBackupRestore ->
                            startActivity(BackupRestoreActivity::class.intent)
                    }
                }
            }
        }
    }
}

class SettingsActivity : TabEntryActivity(MainTab.Settings)
