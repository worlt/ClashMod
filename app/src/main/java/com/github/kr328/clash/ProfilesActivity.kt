package com.github.kr328.clash

import com.github.kr328.clash.util.withClash
import com.github.kr328.clash.util.savedRules
import com.github.kr328.clash.BaseActivity.Event
import com.github.kr328.clash.common.util.intent
import com.github.kr328.clash.common.util.setUUID
import com.github.kr328.clash.common.util.ticker
import com.github.kr328.clash.design.ProfilesDesign
import com.github.kr328.clash.design.store.ProxyBookmarks
import com.github.kr328.clash.design.ui.ToastDuration
import com.github.kr328.clash.design.util.showExceptionToast
import kotlinx.coroutines.CancellationException
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.util.withProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import java.util.*
import java.util.concurrent.TimeUnit
import com.github.kr328.clash.design.R

internal class ProfilesScreen(host: TabActivity) : TabScreen<ProfilesDesign>(host, MainTab.Profiles) {
    private val pendingBulkUpdates = mutableSetOf<UUID>()

    override fun onBackPressed() {
        val page = design
        if (page != null && page.section != ProfilesDesign.Section.Subscriptions) {
            page.select(ProfilesDesign.Section.Subscriptions)
        } else super.onBackPressed()
    }

    override suspend fun main() {
        val design = ProfilesDesign(host)

        setContentDesign(design)

        val ticker = ticker(TimeUnit.MINUTES.toMillis(1))

        while (isActive) {
            select<Unit> {
                events.onReceive {
                    when (it) {
                        Event.ActivityStart, Event.ProfileChanged -> {
                            design.fetch()
                            design.refreshSection()
                        }
                        Event.ClashStart, Event.ClashStop, Event.ProfileLoaded -> design.refreshSection()
                        else -> Unit
                    }
                }
                design.requests.onReceive {
                    when (it) {
                        ProfilesDesign.Request.Create ->
                            startActivity(NewProfileActivity::class.intent)
                        ProfilesDesign.Request.RestoreBackup ->
                            startActivity(BackupRestoreActivity::class.intent)
                        ProfilesDesign.Request.Override -> startActivity(OverrideSettingsActivity::class.intent)
                        ProfilesDesign.Request.Geo -> startActivity(MetaFeatureSettingsActivity::class.intent
                            .putExtra(MetaFeatureSettingsActivity.EXTRA_GEO_ONLY, true))
                        ProfilesDesign.Request.Resources -> design.showResources(when {
                            !clashRunning -> R.string.cmod_need_service
                            withClash { queryProviders().isEmpty() } -> R.string.cmod_no_resources
                            else -> null
                        })
                        ProfilesDesign.Request.Providers -> {
                            if (clashRunning) startActivity(ProvidersActivity::class.intent)
                            else design.showResources(R.string.cmod_need_service)
                        }
                        ProfilesDesign.Request.Rules -> {
                            val profile = withProfile { queryActive() }
                            if (profile == null) {
                                design.showRules(null, R.string.cmod_choose_saved)
                                return@onReceive
                            }
                            val rules = withContext(Dispatchers.IO) {
                                val file = filesDir.resolve("imported/${profile.uuid}/config.yaml")
                                try {
                                    require(file.length() in 1..8_388_608L)
                                    file.bufferedReader().use { savedRules(it) }
                                } catch (_: Exception) {
                                    null // Parser diagnostics can contain private configuration lines.
                                }
                            }
                            if (!activityStarted) return@onReceive
                            design.showRules(rules, if (rules == null) R.string.cmod_rule_error else R.string.cmod_no_rules)
                        }
                        ProfilesDesign.Request.UpdateAll -> {
                            try {
                                val profiles = withProfile {
                                    queryAll().filter { it.imported && it.type != Profile.Type.File }
                                }
                                pendingBulkUpdates.clear()
                                pendingBulkUpdates.addAll(profiles.map { it.uuid })
                                if (pendingBulkUpdates.isEmpty()) {
                                    design.finishUpdateAll()
                                } else {
                                    withProfile {
                                        profiles.forEach { update(it.uuid) }
                                    }
                                }
                            } catch (error: CancellationException) {
                                pendingBulkUpdates.clear()
                                design.finishUpdateAll()
                                throw error
                            } catch (error: Exception) {
                                pendingBulkUpdates.clear()
                                design.finishUpdateAll()
                                design.showExceptionToast(error)
                            }
                        }
                        is ProfilesDesign.Request.Update ->
                            withProfile { update(it.profile.uuid) }
                        is ProfilesDesign.Request.Delete -> {
                            withProfile { delete(it.profile.uuid) }
                            ProxyBookmarks.clearProfile(this@ProfilesScreen, it.profile.uuid.toString())
                        }
                        is ProfilesDesign.Request.Edit -> editProfile(it.profile)
                        is ProfilesDesign.Request.Active -> {
                            withProfile {
                                if (it.profile.imported)
                                    setActive(it.profile)
                                else
                                    design.requestSave(it.profile)
                            }
                        }
                        is ProfilesDesign.Request.Duplicate -> {
                            val uuid = withProfile { clone(it.profile.uuid) }

                            editProfile(it.profile, uuid)
                        }
                        is ProfilesDesign.Request.ShareQrCode ->
                            design.showProfileQrCode(it.profile)
                    }
                }
                if (activityStarted) {
                    ticker.onReceive {
                        design.updateElapsed()
                    }
                }
            }
        }
    }

    private suspend fun editProfile(source: Profile, copy: UUID? = null) {
        val editor = PropertiesActivity::class.intent.setUUID(copy ?: source.uuid)
        if (copy != null) editor.putExtra(PropertiesActivity.EXTRA_EDITOR_TITLE, R.string.cmod_new_copy)
        val result = startActivityForResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(), editor)
        if (result.resultCode == RESULT_CANCELED && source.imported && !isFinishing) {
            withProfile { queryByUUID(source.uuid) }?.let { design?.showMenu(it) }
        }
    }

    private suspend fun ProfilesDesign.fetch() {
        withProfile {
            patchProfiles(queryAll())
        }
    }

    override fun onProfileUpdateCompleted(uuid: UUID?) {
        if(uuid == null)
            return;
        completeBulkUpdate(uuid)
        launch {
            var name: String? = null;
            withProfile {
                name = queryByUUID(uuid)?.name
            }
            design?.showToast(
                getString(R.string.toast_profile_updated_complete, name),
                ToastDuration.Long
            )
        }
    }
    override fun onProfileUpdateFailed(uuid: UUID?, reason: String?) {
        if(uuid == null)
            return;
        completeBulkUpdate(uuid)
        launch {
            var name: String? = null;
            withProfile {
                name = queryByUUID(uuid)?.name
            }
            design?.showToast(
                getString(
                    R.string.toast_profile_updated_failed,
                    name,
                    if (reason == "profile does not contain `proxies` or `proxy-providers`")
                        getString(R.string.cmod_profile_missing_proxies)
                    else reason,
                ),
                ToastDuration.Long
            ){
                setAction(R.string.edit) {
                    startActivity(PropertiesActivity::class.intent.setUUID(uuid))
                }
            }
        }
    }

    private fun completeBulkUpdate(uuid: UUID) {
        if (pendingBulkUpdates.remove(uuid) && pendingBulkUpdates.isEmpty()) {
            design?.finishUpdateAll()
        }
    }
}

class ProfilesActivity : TabEntryActivity(MainTab.Profiles)
