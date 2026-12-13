package com.github.kr328.clash

import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import com.github.kr328.clash.backup.BackupProfile
import com.github.kr328.clash.backup.CvrBackupArchive
import com.github.kr328.clash.backup.configurationDigest
import com.github.kr328.clash.backup.profileConfigurationFile
import com.github.kr328.clash.common.util.intent
import com.github.kr328.clash.core.Clash
import com.github.kr328.clash.design.ui.ToastDuration
import com.github.kr328.clash.design.BackupRestoreDesign
import com.github.kr328.clash.design.util.showExceptionToast
import com.github.kr328.clash.service.backup.RestoreSnapshot
import com.github.kr328.clash.service.backup.RestorePlan
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.util.withClash
import com.github.kr328.clash.util.withProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.selects.select
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.util.UUID
import kotlin.coroutines.resume

class BackupRestoreActivity : BaseActivity<BackupRestoreDesign>() {
    override suspend fun main() {
        val screen = BackupRestoreDesign(this)
        setContentDesign(screen)

        while (isActive) {
            select<Unit> {
                events.onReceive { }
                screen.requests.onReceive { request ->
                    when (request) {
                        BackupRestoreDesign.Request.Export -> try {
                            exportBackup()
                        } catch (error: Exception) {
                            screen.showExceptionToast(error)
                        }
                        BackupRestoreDesign.Request.Import -> restoreBackup()
                    }
                }
            }
        }
    }

    private suspend fun exportBackup() {
        val uri = startActivityForResult(
            ActivityResultContracts.CreateDocument("application/zip"),
            "ClashMod-backup.zip",
        ) ?: return
        withContext(Dispatchers.IO) {
            val stream = contentResolver.openOutputStream(uri, "wt")
                ?: error("无法创建备份文件")
            stream.use { CvrBackupArchive.write(this@BackupRestoreActivity, it) }
        }
        design?.showToast("备份文件已保存", ToastDuration.Short)
    }

    private suspend fun restoreBackup() {
        val uri = startActivityForResult(
            ActivityResultContracts.OpenDocument(),
            arrayOf("application/zip", "application/octet-stream"),
        ) ?: return
        val workDirectory = cacheDir.resolve("backup-restore/${UUID.randomUUID()}")
        try {
            val archiveFile = workDirectory.resolve("selected.zip")
            withContext(Dispatchers.IO) {
                workDirectory.mkdirs()
                val input = contentResolver.openInputStream(uri) ?: error("无法读取备份文件")
                input.use { copyBounded(it, archiveFile, 128L * 1024 * 1024) }
            }
            val archive = withContext(Dispatchers.IO) {
                archiveFile.inputStream().use(CvrBackupArchive::read)
            }
            val profiles = withProfile { queryAll() }
            val existingWithDigests = withContext(Dispatchers.IO) {
                profiles.mapNotNull { profile ->
                    val file = profileConfigurationFile(filesDir, profile)
                    if (file.isFile) profile to CvrBackupArchive.canonicalConfiguration(file.readBytes()) else null
                }
            }
            val candidate = withContext(Dispatchers.Default) {
                CvrBackupArchive.plan(archive, existingWithDigests)
            }
            val duplicateNames = selectDuplicateNames(candidate.duplicateNames)
            val stagedFiles = withContext(Dispatchers.IO) {
                candidate.additions.mapIndexed { index, profile ->
                    workDirectory.resolve("profile-$index.yaml").also { file ->
                        file.writeBytes(profile.configuration)
                    }
                }
            }
            val existingSnapshots = withContext(Dispatchers.IO) {
                profiles.map { profile ->
                    val file = profileConfigurationFile(filesDir, profile)
                    require(file.isFile) { "现有配置文件缺失，无法安全恢复" }
                    RestoreSnapshot(profile, configurationDigest(file))
                }.sortedBy { it.profile.uuid.toString() }
            }
            val nameChoices = duplicateNames
            val persistedOverride = withClash { queryOverride(Clash.OverrideSlot.Persist) }
            val plan = CvrBackupArchive.createPlan(
                candidate,
                existingSnapshots,
                nameChoices,
                persistedOverride,
            )
            val summary = buildString {
                append("将新增 ${candidate.additions.size} 个配置")
                append("，发现 ${candidate.duplicateNames.size} 个内容相同的配置")
                if (candidate.duplicateNames.isNotEmpty()) {
                    append("\n名称不同时，可选择保留手机名称或采用备份名称")
                }
                if (candidate.skipped.isNotEmpty()) {
                    val grouped = candidate.skipped.groupBy { item ->
                        item.substringAfter("（").removeSuffix("）")
                    }
                    append("\n\n以下项目将跳过\n")
                    append(grouped.entries.joinToString("\n") { (type, items) ->
                        "$type：${items.size} 项（${items.joinToString("、") { it.substringBefore("（") }}）"
                    })
                }
                if (archive.configurationOverride != null) {
                    append("\n\n备份中的通用覆写项会合并进当前设置")
                }
                if (archive.unsupportedOverrideKeys.isNotEmpty()) {
                    append("\n\n以下覆写字段在 ClashMod 中不支持，将跳过\n")
                    append(archive.unsupportedOverrideKeys.joinToString("、"))
                }
                if (archive.unsupportedFiles.isNotEmpty()) {
                    append("\n\nCVR 桌面设置文件将跳过\n")
                    append(archive.unsupportedFiles.joinToString("、"))
                }
                append("\n\n现有配置会保留")
            }
            if (!confirm("恢复备份", summary, "恢复")) return
            val count = withProfile {
                restoreBackup(
                    Json.encodeToString(RestorePlan.serializer(), plan),
                    stagedFiles.map(File::getPath),
                )
            }
            design?.showToast("恢复完成，共导入 $count 个配置", ToastDuration.Long)
        } catch (_: RestoreCancelled) {
            return
        } catch (error: Exception) {
            design?.showExceptionToast(error)
        } finally {
            withContext(Dispatchers.IO) { workDirectory.deleteRecursively() }
        }
    }

    private suspend fun selectDuplicateNames(
        duplicates: List<Pair<BackupProfile, Profile>>,
    ): Map<String, String> {
        if (duplicates.isEmpty()) return emptyMap()
        val mode = choose(
            "发现 ${duplicates.size} 个与现有配置内容相同的项目",
            listOf("全部保留现有名称", "全部采用备份名称", "逐个选择"),
        ) ?: throw RestoreCancelled()
        val choices = linkedMapOf<String, String>()
        for ((backup, current) in duplicates) {
            val selectedName = when (mode) {
                0 -> current.name
                1 -> backup.name
                else -> choose(
                    "配置内容相同\n现有名称：${current.name}\n备份名称：${backup.name}",
                    listOf("保留现有名称", "采用备份名称"),
                )?.let { if (it == 0) current.name else backup.name } ?: throw RestoreCancelled()
            }
            choices[current.uuid.toString()] = selectedName
        }
        return choices
    }

    private suspend fun choose(title: String, items: List<String>): Int? =
        suspendCancellableCoroutine { continuation ->
            val dialog = AlertDialog.Builder(this)
                .setTitle(title)
                .setItems(items.toTypedArray()) { _, index ->
                    if (continuation.isActive) continuation.resume(index)
                }
                .setOnCancelListener {
                    if (continuation.isActive) continuation.resume(null)
                }
                .create()
            continuation.invokeOnCancellation { dialog.dismiss() }
            dialog.show()
        }

    private suspend fun confirm(title: String, message: String, positive: String): Boolean =
        suspendCancellableCoroutine { continuation ->
            val dialog = AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(positive) { _, _ ->
                    if (continuation.isActive) continuation.resume(true)
                }
                .setNegativeButton("取消") { _, _ ->
                    if (continuation.isActive) continuation.resume(false)
                }
                .setOnCancelListener {
                    if (continuation.isActive) continuation.resume(false)
                }
                .create()
            continuation.invokeOnCancellation { dialog.dismiss() }
            dialog.show()
        }

    private fun copyBounded(input: InputStream, target: File, maximum: Long) {
        target.outputStream().use { output ->
            val buffer = ByteArray(8192)
            var total = 0L
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                require(total <= maximum) { "备份文件超过 128 MiB 限制" }
                output.write(buffer, 0, count)
            }
        }
    }

    private class RestoreCancelled : Exception()
}
