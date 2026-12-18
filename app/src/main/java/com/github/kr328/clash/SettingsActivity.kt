package com.github.kr328.clash

import com.github.kr328.clash.BaseActivity.Event
import com.github.kr328.clash.common.util.intent
import com.github.kr328.clash.design.SettingsDesign
import com.github.kr328.clash.core.bridge.Bridge
import com.github.kr328.clash.util.ApplicationObserver
import com.github.kr328.clash.update.CmfaUpdates
import kotlinx.coroutines.isActive
import kotlinx.coroutines.selects.select
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.github.kr328.clash.design.dialog.choiceSheet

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
                        SettingsDesign.Request.Language -> {
                            val tags = listOf("", "zh", "en", "ja-JP", "ko-KR", "ru", "vi", "zh-HK", "zh-TW")
                            val labels = listOf(
                                host.getText(com.github.kr328.clash.design.R.string.cmod_language_system),
                                host.getText(com.github.kr328.clash.design.R.string.cmod_language_chinese),
                                host.getText(com.github.kr328.clash.design.R.string.cmod_language_english),
                                host.getText(com.github.kr328.clash.design.R.string.cmod_language_japanese),
                                host.getText(com.github.kr328.clash.design.R.string.cmod_language_korean),
                                host.getText(com.github.kr328.clash.design.R.string.cmod_language_russian),
                                host.getText(com.github.kr328.clash.design.R.string.cmod_language_vietnamese),
                                host.getText(com.github.kr328.clash.design.R.string.cmod_language_traditional_hk),
                                host.getText(com.github.kr328.clash.design.R.string.cmod_language_traditional_tw),
                            )
                            val currentLocale = AppCompatDelegate.getApplicationLocales().get(0)?.toLanguageTag().orEmpty()
                            val selected = when {
                                currentLocale.isEmpty() -> 0
                                currentLocale.startsWith("zh-TW", ignoreCase = true) -> 8
                                currentLocale.startsWith("zh-HK", ignoreCase = true) -> 7
                                currentLocale.startsWith("zh", ignoreCase = true) -> 1
                                currentLocale.startsWith("en", ignoreCase = true) -> 2
                                currentLocale.startsWith("ja", ignoreCase = true) -> 3
                                currentLocale.startsWith("ko", ignoreCase = true) -> 4
                                currentLocale.startsWith("ru", ignoreCase = true) -> 5
                                currentLocale.startsWith("vi", ignoreCase = true) -> 6
                                else -> 0
                            }
                            host.choiceSheet(
                                host.getText(com.github.kr328.clash.design.R.string.cmod_select_language), labels, selected
                            ) { index -> AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tags[index])) }.show()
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
