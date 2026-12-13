package com.github.kr328.clash.service

import android.content.Context
import android.net.Uri
import com.github.kr328.clash.common.log.Log
import com.github.kr328.clash.core.Clash
import com.github.kr328.clash.core.model.FetchStatus
import com.github.kr328.clash.service.data.Imported
import com.github.kr328.clash.service.data.ImportedDao
import com.github.kr328.clash.service.data.Pending
import com.github.kr328.clash.service.data.PendingDao
import com.github.kr328.clash.service.backup.RestorePlan
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.service.remote.IFetchObserver
import com.github.kr328.clash.service.store.ServiceStore
import com.github.kr328.clash.service.util.importedDir
import com.github.kr328.clash.service.util.directoryLastModified
import com.github.kr328.clash.service.util.pendingDir
import com.github.kr328.clash.service.util.processingDir
import com.github.kr328.clash.service.util.sendProfileChanged
import com.github.kr328.clash.service.util.sendOverrideChanged
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.*
import java.util.concurrent.TimeUnit
import java.io.File

object ProfileProcessor {
    private val profileLock = Mutex()
    private val processLock = Mutex()

    private fun File.sha256(): String = inputStream().use { input ->
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            digest.update(buffer, 0, count)
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }

    suspend fun restoreBackup(context: Context, plan: RestorePlan, configurations: List<String>): Int =
        withContext(NonCancellable) {
            profileLock.withLock {
                val store = ServiceStore(context)
                require(plan.version == 1) { "Unsupported restore plan" }
                require(configurations.size == plan.additions.size) { "Backup profile list changed" }
                require(plan.additions.map { it.uuid }.distinct().size == plan.additions.size) {
                    "Backup profile list contains duplicate identifiers"
                }

                val existing = (ImportedDao().queryAllUUIDs() + PendingDao().queryAllUUIDs()).distinct()
                    .mapNotNull { uuid ->
                        val imported = ImportedDao().queryByUUID(uuid)
                        val pending = PendingDao().queryByUUID(uuid)
                        if (pending == null && imported == null) return@mapNotNull null
                        val profile = com.github.kr328.clash.service.model.Profile(
                            uuid, pending?.name ?: imported!!.name, pending?.type ?: imported!!.type,
                            pending?.source ?: imported!!.source,
                            imported != null && store.activeProfile == uuid,
                            pending?.interval ?: imported!!.interval,
                            pending?.upload ?: imported!!.upload,
                            pending?.download ?: imported!!.download,
                            pending?.total ?: imported!!.total,
                            pending?.expire ?: imported!!.expire,
                            context.pendingDir.resolve(uuid.toString()).directoryLastModified
                                ?: context.importedDir.resolve(uuid.toString()).directoryLastModified
                                ?: -1,
                            imported != null, pending != null,
                            pending?.ageSecretKey ?: imported?.ageSecretKey,
                        )
                        profile to context.filesDir.resolve(
                            "${if (profile.pending) "pending" else "imported"}/${profile.uuid}/config.yaml"
                        )
                    }
                val snapshotsMatch = existing.map { (profile, file) ->
                    require(file.isFile) { "Existing profile configuration is missing" }
                    com.github.kr328.clash.service.backup.RestoreSnapshot(profile, file.sha256())
                }.sortedBy { it.profile.uuid.toString() } == plan.existing.sortedBy { it.profile.uuid.toString() }
                require(snapshotsMatch) { "Profiles changed while reviewing backup" }

                val currentUuids = existing.mapTo(mutableSetOf()) { it.first.uuid }
                val stagingRoot = context.cacheDir.resolve("backup-restore").canonicalFile
                val staged = configurations.map { path ->
                    val file = File(path).canonicalFile
                    require(file.path.startsWith(stagingRoot.path + File.separator) && file.isFile) {
                        "Invalid backup staging path"
                    }
                    require(file.length() in 1..(32L * 1024 * 1024)) { "Backup configuration size is invalid" }
                    file
                }
                val targetUuids = plan.additions.map { addition ->
                    UUID.fromString(addition.uuid).also { require(it !in currentUuids) { "Backup identifier already exists" } }
                }
                plan.additions.forEach { addition ->
                    require(addition.name.isNotBlank()) { "Profile name is empty" }
                    require(addition.interval == 0L || addition.interval >= TimeUnit.MINUTES.toMillis(15)) {
                        "Invalid update interval"
                    }
                    if (addition.remote) {
                        val uri = Uri.parse(addition.source)
                        require(uri.scheme in setOf("http", "https") && !uri.host.isNullOrBlank()) {
                            "Invalid subscription URL"
                        }
                    }
                }
                val newNames = plan.additions.map { addition ->
                    require(addition.name.isNotBlank()) { "Profile name is empty" }
                    plan.names[addition.uuid]?.takeIf(String::isNotBlank) ?: addition.name
                }
                val installed = mutableListOf<Pair<UUID, File>>()
                val inserted = mutableListOf<UUID>()
                val originalActive = store.activeProfile
                var configurationChanged = false
                try {
                    plan.existing.forEach { snapshot ->
                        val renameTo = plan.names[snapshot.profile.uuid.toString()]
                        if (renameTo != null && renameTo != snapshot.profile.name) {
                            if (snapshot.profile.pending) {
                                val row = PendingDao().queryByUUID(snapshot.profile.uuid)
                                    ?: error("Profile changed while restoring")
                                PendingDao().update(row.copy(name = renameTo))
                            } else {
                                val row = ImportedDao().queryByUUID(snapshot.profile.uuid)
                                    ?: error("Profile changed while restoring")
                                ImportedDao().update(row.copy(name = renameTo))
                            }
                        }
                    }
                    for ((index, addition) in plan.additions.withIndex()) {
                        val uuid = targetUuids[index]
                        val target = context.importedDir.resolve(uuid.toString())
                        val temporary = context.importedDir.resolve(".restore-$uuid")
                        temporary.deleteRecursively()
                        temporary.mkdirs()
                        staged[index].copyTo(temporary.resolve("config.yaml"), overwrite = true)
                        temporary.resolve("providers").mkdirs()
                        check(temporary.renameTo(target)) { "Failed to install restored profile" }
                        installed += uuid to target

                        val remote = addition.remote
                        val row = Imported(
                            uuid, newNames[index],
                            if (remote) Profile.Type.Url else Profile.Type.File,
                            if (remote) addition.source else "",
                            addition.interval, 0, 0, 0, 0,
                            System.currentTimeMillis(), addition.ageSecretKey,
                        )
                        ImportedDao().insert(row)
                        inserted += uuid
                    }
                    plan.additions.forEachIndexed { index, addition ->
                        if (addition.remote) ProfileReceiver.scheduleNext(
                            context,
                            ImportedDao().queryByUUID(targetUuids[index])
                                ?: error("Restored profile was not saved"),
                        )
                    }
                    if (plan.configurationOverride != null) {
                        configurationChanged = true
                        Clash.patchOverride(Clash.OverrideSlot.Persist, plan.configurationOverride)
                        context.sendOverrideChanged()
                    }
                    val activeBackupUuid = plan.activeUuid?.let(UUID::fromString)
                        ?.takeIf { it in targetUuids || ImportedDao().exists(it) }
                    if (activeBackupUuid != null) {
                        store.activeProfile = activeBackupUuid
                    }
                    installed.forEach { (uuid, _) -> context.sendProfileChanged(uuid) }
                    plan.existing.forEach { context.sendProfileChanged(it.profile.uuid) }
                    inserted.size
                } catch (error: Exception) {
                    inserted.forEach { uuid ->
                        ImportedDao().queryByUUID(uuid)?.let { ProfileReceiver.cancelNext(context, it) }
                    }
                    inserted.forEach { uuid -> ImportedDao().remove(uuid) }
                    installed.forEach { (_, directory) -> directory.deleteRecursively() }
                    targetUuids.forEach { context.importedDir.resolve(".restore-$it").deleteRecursively() }
                    plan.existing.forEach { snapshot ->
                        val renameTo = plan.names[snapshot.profile.uuid.toString()]
                        if (renameTo != null && renameTo != snapshot.profile.name) {
                            if (snapshot.profile.pending) {
                                PendingDao().queryByUUID(snapshot.profile.uuid)?.let {
                                    PendingDao().update(it.copy(name = snapshot.profile.name))
                                }
                            } else {
                                ImportedDao().queryByUUID(snapshot.profile.uuid)?.let {
                                    ImportedDao().update(it.copy(name = snapshot.profile.name))
                                }
                            }
                        }
                    }
                    store.activeProfile = originalActive
                    if (configurationChanged) {
                        Clash.patchOverride(Clash.OverrideSlot.Persist, plan.originalOverride)
                        context.sendOverrideChanged()
                    }
                    throw error
                }
            }
        }

    suspend fun apply(context: Context, uuid: UUID, callback: IFetchObserver? = null) {
        withContext(NonCancellable) {
            processLock.withLock {
                val snapshot = profileLock.withLock {
                    val pending =
                        PendingDao().queryByUUID(uuid) ?: throw IllegalArgumentException("profile $uuid not found")

                    pending.enforceFieldValid()

                    context.processingDir.deleteRecursively()
                    context.processingDir.mkdirs()

                    context.pendingDir.resolve(pending.uuid.toString())
                        .copyRecursively(context.processingDir, overwrite = true)

                    pending
                }

                Clash.setAgeSecretKey(snapshot.ageSecretKey?.takeIf { it.isNotBlank() })

                val force = snapshot.type != Profile.Type.File
                val subscriptionInfo = fetchProfile(context, snapshot.source, force, callback)

                profileLock.withLock {
                    if (PendingDao().queryByUUID(snapshot.uuid) == snapshot) {
                        context.importedDir.resolve(snapshot.uuid.toString()).deleteRecursively()
                        context.processingDir.copyRecursively(context.importedDir.resolve(snapshot.uuid.toString()))

                        val old = ImportedDao().queryByUUID(snapshot.uuid)
                        val updateInterval = subscriptionInfo?.subUpdateInterval
                            ?.takeIf { old == null && snapshot.interval == 0L }
                            ?: snapshot.interval
                        val new = Imported(
                            snapshot.uuid,
                            snapshot.name,
                            snapshot.type,
                            snapshot.source,
                            updateInterval,
                            subscriptionInfo?.subUpload ?: 0,
                            subscriptionInfo?.subDownload ?: 0,
                            subscriptionInfo?.subTotal ?: 0,
                            subscriptionInfo?.subExpire ?: 0,
                            old?.createdAt ?: System.currentTimeMillis(),
                            ageSecretKey = snapshot.ageSecretKey
                        )
                        if (old != null) {
                            ImportedDao().update(new)
                        } else {
                            ImportedDao().insert(new)
                        }

                        PendingDao().remove(snapshot.uuid)

                        context.pendingDir.resolve(snapshot.uuid.toString()).deleteRecursively()

                        context.sendProfileChanged(snapshot.uuid)
                    }
                }
            }
        }
    }

    suspend fun update(context: Context, uuid: UUID, callback: IFetchObserver?) {
        withContext(NonCancellable) {
            processLock.withLock {
                val snapshot = profileLock.withLock {
                    val imported =
                        ImportedDao().queryByUUID(uuid) ?: throw IllegalArgumentException("profile $uuid not found")

                    context.processingDir.deleteRecursively()
                    context.processingDir.mkdirs()

                    context.importedDir.resolve(imported.uuid.toString())
                        .copyRecursively(context.processingDir, overwrite = true)

                    imported
                }

                Clash.setAgeSecretKey(snapshot.ageSecretKey?.takeIf { it.isNotBlank() })

                val subscriptionInfo = fetchProfile(context, snapshot.source, true, callback)

                profileLock.withLock {
                    val imported = ImportedDao().queryByUUID(snapshot.uuid)
                    if (imported != null) {
                        context.importedDir.resolve(snapshot.uuid.toString()).deleteRecursively()
                        context.processingDir.copyRecursively(context.importedDir.resolve(snapshot.uuid.toString()))

                        val upload = subscriptionInfo?.subUpload
                        if (upload != null) {
                            ImportedDao().update(
                                imported.copy(
                                    upload = upload,
                                    download = subscriptionInfo.subDownload ?: 0,
                                    total = subscriptionInfo.subTotal ?: 0,
                                    expire = subscriptionInfo.subExpire ?: 0,
                                )
                            )
                        }

                        context.sendProfileChanged(snapshot.uuid)
                    }
                }
            }
        }
    }

    private suspend fun fetchProfile(
        context: Context,
        source: String,
        force: Boolean,
        callback: IFetchObserver?,
    ): FetchStatus? {
        var subscriptionInfo: FetchStatus? = null
        var cb = callback

        Clash.fetchAndValid(context.processingDir, source, force) {
            if (it.action == FetchStatus.Action.SubscriptionInfo) {
                subscriptionInfo = it
                return@fetchAndValid
            }

            try {
                cb?.updateStatus(it)
            } catch (e: Exception) {
                cb = null

                Log.w("Report fetch status: $e", e)
            }
        }.await()

        return subscriptionInfo
    }

    suspend fun delete(context: Context, uuid: UUID) {
        withContext(NonCancellable) {
            profileLock.withLock {
                ImportedDao().remove(uuid)
                PendingDao().remove(uuid)

                val pending = context.pendingDir.resolve(uuid.toString())
                val imported = context.importedDir.resolve(uuid.toString())

                pending.deleteRecursively()
                imported.deleteRecursively()

                context.sendProfileChanged(uuid)
            }
        }
    }

    suspend fun release(context: Context, uuid: UUID): Boolean {
        return withContext(NonCancellable) {
            profileLock.withLock {
                PendingDao().remove(uuid)

                context.pendingDir.resolve(uuid.toString()).deleteRecursively()
            }
        }
    }

    suspend fun active(context: Context, uuid: UUID) {
        withContext(NonCancellable) {
            profileLock.withLock {
                if (ImportedDao().exists(uuid)) {
                    val store = ServiceStore(context)

                    store.activeProfile = uuid

                    context.sendProfileChanged(uuid)
                }
            }
        }
    }

    private fun Pending.enforceFieldValid() {
        val scheme = Uri.parse(source)?.scheme?.lowercase(Locale.getDefault())

        when {
            name.isBlank() -> throw IllegalArgumentException("Empty name")

            source.isEmpty() && type != Profile.Type.File -> throw IllegalArgumentException("Invalid url")

            source.isNotEmpty() && scheme != "https" && scheme != "http" && scheme != "content" -> throw IllegalArgumentException(
                "Unsupported url $source"
            )

            interval != 0L && TimeUnit.MILLISECONDS.toMinutes(interval) < 15 -> throw IllegalArgumentException("Invalid interval")
        }
    }

}
