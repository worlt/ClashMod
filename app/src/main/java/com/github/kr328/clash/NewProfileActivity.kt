package com.github.kr328.clash

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.github.kr328.clash.common.constants.Intents
import com.github.kr328.clash.common.util.intent
import com.github.kr328.clash.common.util.setUUID
import com.github.kr328.clash.design.NewProfileDesign
import com.github.kr328.clash.design.R
import com.github.kr328.clash.design.model.ProfileProvider
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.util.withProfile
import io.github.g00fy2.quickie.QRResult
import io.github.g00fy2.quickie.QRResult.QRError
import io.github.g00fy2.quickie.QRResult.QRMissingPermission
import io.github.g00fy2.quickie.QRResult.QRSuccess
import io.github.g00fy2.quickie.QRResult.QRUserCanceled
import io.github.g00fy2.quickie.ScanQRCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import java.util.*

class NewProfileActivity : SheetActivity<NewProfileDesign>(com.github.kr328.clash.design.R.string.cmod_add) {
    private val self: NewProfileActivity
        get() = this

    private val scanLauncher = registerForActivityResult(ScanQRCode(), ::scanResultHandler)

    override suspend fun main() {
        val design = NewProfileDesign(this)

        design.patchProviders(queryProfileProviders())

        setContentDesign(design)

        while (isActive) {
            select<Unit> {
                events.onReceive {

                }
                design.requests.onReceive {
                    when (it) {
                        is NewProfileDesign.Request.Create -> {
                            if (it.provider is ProfileProvider.Backup) {
                                val result = startActivityForResult(ActivityResultContracts.StartActivityForResult(),
                                    BackupRestoreActivity::class.intent)
                                if (result.resultCode == RESULT_OK) {
                                    setResult(RESULT_OK)
                                    finish()
                                }
                                return@onReceive
                            }
                            val uuid = withProfile {
                                val name = getString(R.string.new_profile)

                                when (val p = it.provider) {
                                    is ProfileProvider.File ->
                                        create(Profile.Type.File, name)

                                    is ProfileProvider.Url ->
                                        create(Profile.Type.Url, name)

                                    is ProfileProvider.Backup, is ProfileProvider.QR -> {
                                        null
                                    }

                                    is ProfileProvider.External -> {
                                        val data = p.get()

                                        if (data != null) {
                                            val (uri, initialName) = data

                                            create(
                                                Profile.Type.External,
                                                initialName ?: name,
                                                uri.toString()
                                            )
                                        } else {
                                            null
                                        }
                                    }
                                }
                            }
                            if (uuid != null) launchProperties(uuid, when (it.provider) {
                                is ProfileProvider.File -> R.string.cmod_import_file
                                else -> R.string.cmod_import_link
                            })
                        }

                        is NewProfileDesign.Request.OpenDetail -> {
                            launchAppDetailed(it.provider)
                        }

                        is NewProfileDesign.Request.LaunchScanner -> {
                            scanLauncher.launch(null)
                        }
                    }
                }
            }
        }
    }

    private fun launchAppDetailed(provider: ProfileProvider.External) {
        val data = Uri.fromParts(
            "package",
            provider.intent.component?.packageName ?: return,
            null
        )

        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(data))
    }

    private suspend fun launchProperties(uuid: UUID, title: Int) {
        val r = startActivityForResult(
            ActivityResultContracts.StartActivityForResult(),
            PropertiesActivity::class.intent.setUUID(uuid).putExtra(PropertiesActivity.EXTRA_EDITOR_TITLE, title)
        )

        if (r.resultCode == Activity.RESULT_OK) {
            setResult(RESULT_OK)
            finish()
        }
    }

    private suspend fun ProfileProvider.External.get(): Pair<Uri, String?>? {
        val result = startActivityForResult(
            ActivityResultContracts.StartActivityForResult(),
            intent
        )

        if (result.resultCode != RESULT_OK)
            return null

        val uri = result.data?.data
        val name = result.data?.getStringExtra(Intents.EXTRA_NAME)

        if (uri != null) {
            return uri to name
        }

        return null
    }

    private suspend fun queryProfileProviders(): List<ProfileProvider> {
        return withContext(Dispatchers.IO) {
            val providers = packageManager.queryIntentActivities(
                Intent(Intents.ACTION_PROVIDE_URL),
                0
            ).map {
                val activity = it.activityInfo

                val name = activity.applicationInfo.loadLabel(packageManager)
                val summary = activity.loadLabel(packageManager)
                val icon = activity.loadIcon(packageManager)
                val intent = Intent(Intents.ACTION_PROVIDE_URL)
                    .setComponent(
                        ComponentName(
                            activity.packageName,
                            activity.name
                        )
                    )

                ProfileProvider.External(name.toString(), summary.toString(), icon, intent)
            }

            listOf(
                ProfileProvider.Url(self),
                ProfileProvider.QR(self),
                ProfileProvider.File(self),
                ProfileProvider.Backup(self)
            ) + providers
        }
    }

    private fun scanResultHandler(result: QRResult) {
        lifecycleScope.launch {
            when (result) {
                is QRSuccess -> {
                    val url = result.content.rawValue
                        ?: result.content.rawBytes?.let { String(it) }.orEmpty()
                    if (url.isBlank()) {
                        showScanFailure(R.string.cmod_qr_empty, retry = true)
                    } else {
                        createProfileByQrCode(url.trim())
                    }
                }

                QRUserCanceled -> {}
                QRMissingPermission -> showPermissionRecovery()
                is QRError -> showScanFailure(R.string.import_from_qr_exception, retry = true)
            }
        }
    }

    private fun showScanFailure(message: Int, retry: Boolean) {
        if (isFinishing || isDestroyed) return
        MaterialAlertDialogBuilder(this)
            .setMessage(message)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(if (retry) R.string.cmod_retry_scan else android.R.string.ok) { _, _ ->
                if (retry && !isFinishing && !isDestroyed) scanLauncher.launch(null)
            }
            .show()
    }

    private fun showPermissionRecovery() {
        if (isFinishing || isDestroyed) return
        MaterialAlertDialogBuilder(this)
            .setMessage(R.string.import_from_qr_no_permission)
            .setNegativeButton(android.R.string.cancel, null)
            .setNeutralButton(R.string.cmod_retry_scan) { _, _ -> scanLauncher.launch(null) }
            .setPositiveButton(R.string.cmod_open_app_settings) { _, _ ->
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.fromParts("package", packageName, null)))
            }
            .show()
    }

    private suspend fun createProfileByQrCode(url: String) {
        val uuid = withProfile {
            create(Profile.Type.Url, getString(R.string.new_profile), url)
        }
        launchProperties(uuid, R.string.cmod_qr)
    }

}
