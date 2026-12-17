package com.github.kr328.clash

import android.Manifest.permission.INTERNET
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.getSystemService
import com.github.kr328.clash.design.AccessControlDesign
import com.github.kr328.clash.design.model.AppInfo
import com.github.kr328.clash.design.model.MAX_PACKAGE_LIST_CHARS
import com.github.kr328.clash.design.model.parseAccessControlPackageNames
import com.github.kr328.clash.design.model.replaceLoadedPackageSelection
import com.github.kr328.clash.design.model.selectedLoadedPackages
import com.github.kr328.clash.design.ui.ToastDuration
import com.github.kr328.clash.design.util.toAppInfo
import com.github.kr328.clash.service.store.ServiceStore
import com.github.kr328.clash.util.startClashService
import com.github.kr328.clash.util.stopClashService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext

class AccessControlActivity : SheetActivity<AccessControlDesign>(com.github.kr328.clash.design.R.string.cmod_apps) {
    override suspend fun main() {
        val service = ServiceStore(this)
        val selected = withContext(Dispatchers.IO) { service.accessControlPackages.toMutableSet() }

        defer {
            try {
                val changed = withContext(Dispatchers.IO) {
                    val changed = selected != service.accessControlPackages
                    service.accessControlPackages = selected.toSet()
                    changed
                }
                if (!clashRunning || !changed) return@defer

                stopClashService()
                val stopped = withTimeoutOrNull(5_000L) {
                    while (clashRunning) delay(100)
                    true
                } == true
                if (!stopped) {
                    showRestartResult(false)
                    return@defer
                }

                var vpnRequest = startClashService()
                if (vpnRequest != null) {
                    val permission = startActivityForResult(
                        ActivityResultContracts.StartActivityForResult(),
                        vpnRequest,
                    )
                    if (permission.resultCode != RESULT_OK) {
                        showRestartResult(false)
                        return@defer
                    }
                    vpnRequest = startClashService()
                }
                if (vpnRequest != null) {
                    showRestartResult(false)
                    return@defer
                }
                val started = withTimeoutOrNull(5_000L) {
                    while (!clashRunning) delay(100)
                    true
                } == true
                showRestartResult(started)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                showRestartResult(false)
            }
        }

        val design = AccessControlDesign(this, uiStore, service, clashRunning, selected)
        setContentDesign(design)

        while (isActive) {
            select<Unit> {
                events.onReceive { event ->
                    when (event) {
                        Event.ActivityStart -> {
                            design.updateServiceState(clashRunning)
                            design.requests.trySend(AccessControlDesign.Request.ReloadApps)
                        }
                        Event.ClashStart, Event.ClashStop, Event.ServiceRecreated ->
                            design.updateServiceState(clashRunning)
                        else -> Unit
                    }
                }
                design.requests.onReceive { request ->
                    when (request) {
                        AccessControlDesign.Request.ReloadApps -> {
                            design.showAppsLoading()
                            try {
                                // The list remains interactive while loading, so don't read the
                                // mutable selection set from the background sorting operation.
                                design.patchApps(loadApps(selected.toSet()))
                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                design.showAppsError()
                            }
                        }

                        AccessControlDesign.Request.SelectAll -> design.selectAllVisible()
                        AccessControlDesign.Request.SelectNone -> design.clearVisible()
                        AccessControlDesign.Request.SelectInvert -> design.invertVisible()

                        AccessControlDesign.Request.Import -> importPackages(design, selected)
                        AccessControlDesign.Request.Export -> exportPackages(design, selected)
                    }
                }
            }
        }
    }

    private fun showRestartResult(success: Boolean) {
        Toast.makeText(
            this,
            if (success) com.github.kr328.clash.design.R.string.cmod_access_control_restart_started
            else com.github.kr328.clash.design.R.string.cmod_access_control_restart_failed,
            Toast.LENGTH_LONG,
        ).show()
    }

    private suspend fun importPackages(design: AccessControlDesign, selected: MutableSet<String>) {
        val text = try {
            getSystemService<ClipboardManager>()?.primaryClip
                ?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)?.text?.toString()
        } catch (_: Exception) {
            null
        }
        if (text.isNullOrBlank()) {
            design.showToast(com.github.kr328.clash.design.R.string.cmod_clipboard_no_text, ToastDuration.Short)
            return
        }
        if (text.length > MAX_PACKAGE_LIST_CHARS) {
            design.showToast(com.github.kr328.clash.design.R.string.cmod_clipboard_too_large, ToastDuration.Short)
            return
        }
        val requested = parseAccessControlPackageNames(text)
        if (requested == null) {
            design.showToast(com.github.kr328.clash.design.R.string.cmod_clipboard_too_large, ToastDuration.Short)
            return
        }

        val available = design.packagesInCurrentSystemFilter.map(AppInfo::packageName)
        val matches = replaceLoadedPackageSelection(selected, available, requested)
        if (matches.isEmpty()) {
            design.showToast(com.github.kr328.clash.design.R.string.cmod_import_no_matches, ToastDuration.Short)
            return
        }

        design.rebindAll()
        design.showToast(
            design.context.getString(com.github.kr328.clash.design.R.string.cmod_import_applied, matches.size),
            ToastDuration.Short,
        )
    }

    private suspend fun exportPackages(design: AccessControlDesign, selected: Set<String>) {
        val packages = selectedLoadedPackages(selected, design.packagesInCurrentSystemFilter.map(AppInfo::packageName))
        if (packages.isEmpty()) {
            design.showToast(com.github.kr328.clash.design.R.string.cmod_export_empty, ToastDuration.Short)
            return
        }
        try {
            val data = ClipData.newPlainText("ClashMod app package names", packages.joinToString("\n"))
            if (Build.VERSION.SDK_INT >= 33) {
                data.description.extras = android.os.PersistableBundle().apply {
                    putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }
            getSystemService<ClipboardManager>()?.setPrimaryClip(data)
                ?: throw IllegalStateException("Clipboard unavailable")
        } catch (_: Exception) {
            design.showToast(com.github.kr328.clash.design.R.string.cmod_clipboard_write_failed, ToastDuration.Short)
            return
        }
        design.showToast(
            design.context.getString(com.github.kr328.clash.design.R.string.cmod_export_applied, packages.size),
            ToastDuration.Short,
        )
    }

    private suspend fun loadApps(selected: Set<String>): List<AppInfo> = withContext(Dispatchers.IO) {
        val comparator = compareByDescending<AppInfo> { it.packageName in selected }
            .let { base -> if (uiStore.accessControlReverse) base.thenDescending(uiStore.accessControlSort) else base.then(uiStore.accessControlSort) }
        val pm = packageManager
        pm.getInstalledPackages(PackageManager.GET_PERMISSIONS).asSequence()
            .filter { it.packageName != packageName && it.applicationInfo != null }
            .filter { it.requestedPermissions?.contains(INTERNET) == true || it.applicationInfo!!.uid < android.os.Process.FIRST_APPLICATION_UID }
            .filter { uiStore.accessControlSystemApp || !it.isSystemApp }
            .map { it.toAppInfo(pm) }
            .sortedWith(comparator)
            .toList()
    }

    private val PackageInfo.isSystemApp: Boolean
        get() = applicationInfo?.flags?.and(ApplicationInfo.FLAG_SYSTEM) != 0

}
