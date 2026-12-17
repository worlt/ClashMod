package com.github.kr328.clash

import android.database.Cursor
import android.net.Uri
import android.system.Os
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import com.github.kr328.clash.core.Clash
import com.github.kr328.clash.core.model.ConfigurationOverride
import com.github.kr328.clash.design.MetaFeatureSettingsDesign
import com.github.kr328.clash.util.clashDir
import com.github.kr328.clash.util.withClash
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.isActive
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import com.github.kr328.clash.design.R


class MetaFeatureSettingsActivity : SheetActivity<MetaFeatureSettingsDesign>(com.github.kr328.clash.design.R.string.meta_features) {
    companion object {
        const val EXTRA_GEO_ONLY = "geo_only"
    }

    override suspend fun main() {
        val geoOnly = intent.getBooleanExtra(EXTRA_GEO_ONLY, false)
        val configuration = if (geoOnly) {
            // The import sheet has no override controls. Don't write a stale snapshot on exit.
            ConfigurationOverride()
        } else {
            val current = withClash { queryOverride(Clash.OverrideSlot.Persist) }
            defer {
                withClash { patchOverride(Clash.OverrideSlot.Persist, current) }
            }
            current
        }

        val design = MetaFeatureSettingsDesign(
            this,
            configuration, geoOnly
        )

        setContentDesign(design)
        if (geoOnly) panel?.views?.apply {
            heading.setText(R.string.cmod_geo)
            back.visibility = android.view.View.VISIBLE
            back.setOnClickListener { onBackPressed() }
        }

        while (isActive) {
            select<Unit> {
                events.onReceive {

                }
                design.requests.onReceive {
                    when (it) {
                        MetaFeatureSettingsDesign.Request.ResetOverride -> {
                            if (design.requestResetConfirm()) {
                                defer {
                                    withClash {
                                        clearOverride(Clash.OverrideSlot.Persist)
                                    }
                                }
                                finish()
                            }
                        }
                        MetaFeatureSettingsDesign.Request.ImportGeoIp -> {
                            val uri = startActivityForResult(
                                ActivityResultContracts.GetContent(),
                                "*/*")
                            importGeoFile(uri, MetaFeatureSettingsDesign.Request.ImportGeoIp)
                        }
                        MetaFeatureSettingsDesign.Request.ImportGeoSite -> {
                            val uri = startActivityForResult(
                                ActivityResultContracts.GetContent(),
                                "*/*")
                            importGeoFile(uri, MetaFeatureSettingsDesign.Request.ImportGeoSite)
                        }
                        MetaFeatureSettingsDesign.Request.ImportCountry -> {
                            val uri = startActivityForResult(
                                ActivityResultContracts.GetContent(),
                                "*/*")
                            importGeoFile(uri, MetaFeatureSettingsDesign.Request.ImportCountry)
                        }
                        MetaFeatureSettingsDesign.Request.ImportASN -> {
                            val uri = startActivityForResult(
                                ActivityResultContracts.GetContent(),
                                "*/*")
                            importGeoFile(uri, MetaFeatureSettingsDesign.Request.ImportASN)
                        }
                    }
                }
            }
        }
    }

    private val validDatabaseExtensions = listOf(
        ".metadb", ".db", ".dat", ".mmdb"
    )

    private suspend fun importGeoFile(uri: Uri?, importType: MetaFeatureSettingsDesign.Request) {
        if (uri == null) return
        try {
            val displayName = withContext(Dispatchers.IO) {
                val cursor: Cursor? = contentResolver.query(uri, null, null, null, null)
                cursor?.use {
                    if (it.moveToFirst()) {
                        val columnIndex = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (columnIndex >= 0) it.getString(columnIndex) else null
                    } else null
                }
            }?.takeIf(String::isNotBlank)
                ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf(String::isNotBlank)
                ?: getString(R.string.geofile_unknown_name)
            val extension = displayName.substringAfterLast('.', "").let {
                if (it.isEmpty()) "" else ".${it.lowercase(java.util.Locale.ROOT)}"
            }
            if (extension !in validDatabaseExtensions) {
                MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.geofile_unknown_db_format)
                    .setMessage(getString(R.string.geofile_unknown_db_format_message,
                        validDatabaseExtensions.joinToString("/")))
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
                return
            }
            val outputFileName = when (importType) {
                MetaFeatureSettingsDesign.Request.ImportGeoIp -> "geoip$extension"
                MetaFeatureSettingsDesign.Request.ImportGeoSite -> "geosite$extension"
                MetaFeatureSettingsDesign.Request.ImportCountry -> "country$extension"
                MetaFeatureSettingsDesign.Request.ImportASN -> "ASN$extension"
                else -> error("Unsupported Geo database import request")
            }

            withContext(Dispatchers.IO) {
                check(clashDir.isDirectory || clashDir.mkdirs()) { "无法创建 Geo 数据目录" }
                val destination = File(clashDir, outputFileName)
                val temporary = File(clashDir, ".$outputFileName.${UUID.randomUUID()}.tmp")
                try {
                    val input = contentResolver.openInputStream(uri) ?: error("无法读取所选文件")
                    input.use { source -> temporary.outputStream().use(source::copyTo) }
                    check(temporary.length() > 0L) { "所选文件为空" }
                    Os.rename(temporary.absolutePath, destination.absolutePath)
                } finally {
                    temporary.delete()
                }
            }
            Toast.makeText(this, getString(R.string.geofile_imported, displayName),
                Toast.LENGTH_LONG).show()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Toast.makeText(this, R.string.geofile_import_failed, Toast.LENGTH_LONG).show()
        }
    }
}
