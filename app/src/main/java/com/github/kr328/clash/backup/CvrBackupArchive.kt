package com.github.kr328.clash.backup

import android.content.Context
import com.github.kr328.clash.core.Clash
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.service.backup.RestoreAddition
import com.github.kr328.clash.service.backup.RestorePlan
import com.github.kr328.clash.service.backup.RestoreSnapshot
import com.github.kr328.clash.util.withClash
import com.github.kr328.clash.util.withProfile
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import com.github.kr328.clash.core.model.ConfigurationOverride
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor
import org.yaml.snakeyaml.nodes.MappingNode
import org.yaml.snakeyaml.nodes.Node
import org.yaml.snakeyaml.nodes.NodeId
import org.yaml.snakeyaml.nodes.ScalarNode
import org.yaml.snakeyaml.nodes.SequenceNode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.io.StringWriter
import java.security.MessageDigest
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.min

internal data class BackupProfile(
    val archiveUid: String,
    val kind: String,
    val name: String,
    val remote: Boolean,
    val source: String,
    val intervalMillis: Long,
    val ageSecretKey: String?,
    val fileName: String,
    val configuration: ByteArray,
    val extensionWarnings: List<String> = emptyList(),
)

internal data class BackupArchive(
    val profiles: List<BackupProfile>,
    val currentUid: String?,
    val configurationOverride: ConfigurationOverride?,
    val unsupportedFiles: List<String>,
    val unsupportedOverrideKeys: List<String>,
)

internal data class RestoreCandidate(
    val source: BackupArchive,
    val additions: List<BackupProfile>,
    val duplicateNames: List<Pair<BackupProfile, Profile>>,
    val skipped: List<String>,
    val duplicateUids: Map<String, String>,
)

internal object CvrBackupArchive {
    private const val PROFILE_PREFIX = "profiles/"
    private const val PROFILE_INDEX = "profiles.yaml"
    private const val CONFIG_OVERRIDE = "config.yaml"
    private const val MAX_ENTRIES = 2048
    private const val MAX_ENTRY_BYTES = 32L * 1024 * 1024
    private const val MAX_ARCHIVE_BYTES = 128L * 1024 * 1024
    private const val MAX_INDEX_BYTES = 4L * 1024 * 1024
    private const val MAX_EXPORT_PROFILE_BYTES = 120L * 1024 * 1024

    suspend fun write(context: Context, output: OutputStream) {
        val profiles = withProfile { queryAll() }
        val current = profiles.firstOrNull { it.active }
        val exportableProfiles = profiles.filter { it.imported }
        require(exportableProfiles.size + 3 <= MAX_ENTRIES) { "配置数量超过备份格式限制" }
        var totalProfileBytes = 0L
        val entries = exportableProfiles.map { profile ->
            val directory = context.filesDir.resolve(
                if (profile.pending) "pending/${profile.uuid}" else "imported/${profile.uuid}"
            )
            val configuration = directory.resolve("config.yaml")
            require(configuration.isFile) { "配置文件缺失：${profile.name}" }
            require(configuration.length() in 1..MAX_ENTRY_BYTES) { "配置文件超过备份大小限制：${profile.name}" }
            totalProfileBytes += configuration.length()
            require(totalProfileBytes <= MAX_EXPORT_PROFILE_BYTES) { "全部配置超过备份大小限制" }
            BackupProfile(
                archiveUid = profile.uuid.toString(),
                kind = if (profile.type == Profile.Type.Url) "remote" else "local",
                name = profile.name,
                remote = profile.type == Profile.Type.Url,
                source = profile.source,
                intervalMillis = profile.interval,
                ageSecretKey = profile.ageSecretKey,
                fileName = "${profile.uuid}.yaml",
                configuration = configuration.readBytes(),
            )
        }
        val override = withClash {
            queryOverride(Clash.OverrideSlot.Persist)
        }
        val overrideText = Json.encodeToString(ConfigurationOverride.serializer(), override)
        val indexText = writeProfileIndex(entries, current?.uuid?.toString())
        require(indexText.toByteArray(StandardCharsets.UTF_8).size <= MAX_INDEX_BYTES) {
            "配置索引超过备份大小限制"
        }

        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry(PROFILE_PREFIX))
            zip.closeEntry()
            for (profile in entries) {
                zip.putNextEntry(ZipEntry(PROFILE_PREFIX + profile.fileName))
                zip.write(profile.configuration)
                zip.closeEntry()
            }
            zip.putNextEntry(ZipEntry(CONFIG_OVERRIDE))
            zip.write(overrideText.toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry(PROFILE_INDEX))
            zip.write(indexText.toByteArray(StandardCharsets.UTF_8))
            zip.closeEntry()
        }
    }

    fun read(input: InputStream): BackupArchive {
        val files = LinkedHashMap<String, ByteArray>()
        var totalBytes = 0L
        var entryCount = 0
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entryCount += 1
                require(entryCount <= MAX_ENTRIES) { "备份文件包含过多条目" }
                val normalizedName = validateEntryName(entry.name, entry.isDirectory)
                if (entry.isDirectory || normalizedName.endsWith('/')) {
                    require(normalizedName == PROFILE_PREFIX) { "备份目录结构无效" }
                    zip.closeEntry()
                    continue
                }

                val limit = if (normalizedName == PROFILE_INDEX) MAX_INDEX_BYTES else MAX_ENTRY_BYTES
                val bytes = readBounded(zip, limit)
                totalBytes += bytes.size
                require(totalBytes <= MAX_ARCHIVE_BYTES) { "备份文件解压后超过大小限制" }
                require(files.put(normalizedName, bytes) == null) { "备份文件含有重复条目" }
                zip.closeEntry()
            }
        }

        val indexBytes = requireNotNull(files[PROFILE_INDEX]) { "缺少 CVR 配置索引 profiles.yaml" }
        val index = parseProfileIndex(indexBytes)
        val indexedProfiles = index.items.map { item ->
            val fileName = requireNotNull(item.file) { "配置索引中有条目未指定文件" }
            validateProfileFileName(fileName)
            val configuration = requireNotNull(files[PROFILE_PREFIX + fileName]) {
                "备份中缺少配置文件：$fileName"
            }
            val type = item.type ?: "local"
            val remote = type == "remote"
            val source = if (remote) requireNotNull(item.url) {
                "订阅配置缺少 URL：${item.name.orEmpty()}"
            } else ""
            val updateMinutes = item.updateInterval ?: 0L
            require(updateMinutes >= 0) { "配置索引中的更新间隔无效" }
            val intervalMillis = if (updateMinutes >= 15) {
                updateMinutes.coerceAtMost(MAX_UPDATE_INTERVAL_MILLIS / 60_000L) * 60_000L
            } else 0L
            val profileName = item.name?.takeIf { it.isNotBlank() } ?: fileName
            (item.uid ?: fileName) to BackupProfile(
                archiveUid = item.uid ?: fileName,
                kind = type,
                name = profileName,
                remote = remote,
                source = source,
                intervalMillis = intervalMillis,
                ageSecretKey = item.ageSecretKey,
                fileName = fileName,
                configuration = configuration,
            )
        }
        val profilesByUid = indexedProfiles.toMap()
        val profiles = index.items.mapNotNull { item ->
            val uid = item.uid ?: item.file ?: return@mapNotNull null
            val original = profilesByUid[uid] ?: return@mapNotNull null
            if (original.kind !in setOf("local", "remote")) return@mapNotNull null
            // CVR applies sequence edits before the profile merge and script.
            val linkedExtensions = listOf(
                "rules" to item.rulesUid,
                "proxies" to item.proxiesUid,
                "groups" to item.groupsUid,
                "merge" to item.mergeUid,
                "script" to item.scriptUid,
            ).mapNotNull { (type, extensionUid) ->
                extensionUid?.let { type to profilesByUid[it] }
            }
            if (linkedExtensions.isEmpty()) return@mapNotNull original
            val warnings = mutableListOf<String>()
            val mergedConfiguration = try {
                applyProfileExtensions(original.configuration, linkedExtensions, warnings)
            } catch (error: Exception) {
                val reason = (error as? ExtensionProcessingException)?.diagnostic
                    ?: error.javaClass.simpleName
                linkedExtensions.mapNotNull { it.second }.forEach { extension ->
                    warnings += "${extension.name}（扩展处理失败：$reason）"
                }
                original.configuration
            }
            original.copy(configuration = mergedConfiguration, extensionWarnings = warnings)
        }
        require(profiles.map { it.archiveUid }.distinct().size == profiles.size) {
            "配置索引中包含重复 UID"
        }
        val supportedUids = profiles.mapTo(mutableSetOf()) { it.archiveUid }
        val currentUid = index.currentUid?.takeIf(supportedUids::contains)
        val parsedOverride = files[CONFIG_OVERRIDE]?.let(::parseConfigurationOverride)
        return BackupArchive(
            profiles = profiles,
            currentUid = currentUid,
            configurationOverride = parsedOverride?.first,
            unsupportedFiles = listOfNotNull(
                "verge.yaml".takeIf(files::containsKey),
                "dns_config.yaml".takeIf(files::containsKey),
            ),
            unsupportedOverrideKeys = parsedOverride?.second.orEmpty(),
        )
    }

    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    private fun parseConfigurationOverride(bytes: ByteArray): Pair<ConfigurationOverride, List<String>> {
        val options = LoaderOptions().apply {
            maxAliasesForCollections = 20
            codePointLimit = MAX_ENTRY_BYTES.toInt()
            nestingDepthLimit = 64
            isAllowDuplicateKeys = false
        }
        val yamlValue = Yaml(SafeConstructor(options))
            .load<Any?>(bytes.toString(StandardCharsets.UTF_8))
        require(yamlValue is Map<*, *>) { "config.yaml 格式无效" }
        val jsonValue = yamlValue.toJsonElement()
        val descriptor = ConfigurationOverride.serializer().descriptor
        val knownKeys = (0 until descriptor.elementsCount).map(descriptor::getElementName).toSet()
        val unknownKeys = yamlValue.keys.mapNotNull { key ->
            (key as? String)?.takeIf { it !in knownKeys }
        }.sorted()
        val override = Json { ignoreUnknownKeys = true }
            .decodeFromJsonElement(ConfigurationOverride.serializer(), jsonValue)
        return override to unknownKeys
    }

    private fun applyProfileExtensions(
        configuration: ByteArray,
        extensions: List<Pair<String, BackupProfile?>>,
        warnings: MutableList<String>,
    ): ByteArray {
        var config = try {
            parseExtensionYaml(configuration)
                ?: throw IllegalArgumentException("配置根节点不是 YAML 对象")
        } catch (error: Exception) {
            throw ExtensionProcessingException("主配置 YAML 解析", error)
        }

        for ((type, profile) in extensions) {
            if (profile == null || profile.kind != type) {
                warnings += "CVR 的 $type 附件引用缺失"
                continue
            }
            if (type == "script") {
                if (isDefaultCvrScript(profile.configuration)) {
                    config = config.mapKeysTo(linkedMapOf()) { (key, _) ->
                        if (key is String) lowercaseAscii(key) else key
                    }
                } else {
                    warnings += "${profile.name}（CVR 的 script 脚本暂不支持）"
                }
                continue
            }
            try {
                val extension = parseExtensionYaml(profile.configuration, allowEmpty = true)
                    ?: throw IllegalArgumentException("附件不是 YAML 对象")
                when (type) {
                    "merge" -> applyMerge(config, extension)
                    "rules" -> applySequence(config, extension, "rules")
                    "proxies" -> applySequence(config, extension, "proxies")
                    "groups" -> applySequence(config, extension, "proxy-groups")
                }
            } catch (error: Exception) {
                warnings += "${profile.name}（CVR 的 $type 附件处理失败：${error.javaClass.simpleName}）"
            }
        }
        return try {
            Yaml().dump(config).toByteArray(StandardCharsets.UTF_8)
        } catch (error: Exception) {
            throw ExtensionProcessingException("合并结果 YAML 输出", error)
        }
    }

    // CVR's ITEM_SCRIPT only normalizes top-level keys. Never evaluate archived JavaScript.
    private fun isDefaultCvrScript(bytes: ByteArray): Boolean {
        if (bytes.size > 256) return false
        val text = bytes.toString(StandardCharsets.UTF_8).removePrefix("\uFEFF").replace("\r\n", "\n").trim()
        return text == "// Define main function (script entry)\n\n" +
            "function main(config, profileName) {\n  return config;\n}"
    }

    private class ExtensionProcessingException(stage: String, cause: Exception) :
        IllegalArgumentException("$stage：${cause.javaClass.simpleName}", cause) {
        val diagnostic = buildString {
            append(stage)
            val parseFailure = generateSequence(cause as Throwable?) { it.cause }
                .filterIsInstance<ExtensionParseException>()
                .firstOrNull()
            if (parseFailure != null) {
                append("：")
                append(parseFailure.step)
                append("：")
                append(parseFailure.failureType)
                parseFailure.failureOrigin?.let {
                    append("（")
                    append(it)
                    append("）")
                }
            } else {
                append("：")
                append(cause.javaClass.simpleName)
            }
        }
    }

    private class ExtensionParseException(val step: String, cause: Exception) :
        IllegalArgumentException(step, cause) {
        val failureType = cause.javaClass.simpleName
        val failureOrigin = cause.stackTrace
            .firstOrNull { it.className.startsWith("org.yaml.snakeyaml.") }
            ?.let { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
    }

    private fun parseExtensionYaml(bytes: ByteArray, allowEmpty: Boolean = false): MutableMap<Any?, Any?>? {
        val options = LoaderOptions().apply {
            maxAliasesForCollections = 20
            codePointLimit = MAX_ENTRY_BYTES.toInt()
            nestingDepthLimit = 64
            isAllowDuplicateKeys = false
        }
        val yamlText = bytes.toString(StandardCharsets.UTF_8)
        val node = parseExtensionStep("YAML 语法解析") {
            Yaml(options).compose(yamlText.reader())
        } ?: return if (allowEmpty) mutableMapOf() else null
        parseExtensionStep("扩展标签规范化") {
            normalizeExtensionTags(node, java.util.IdentityHashMap())
        }
        val normalizedYaml = parseExtensionStep("YAML 节点序列化") {
            StringWriter().also { Yaml(options).serialize(node, it) }.toString()
        }
        val value = parseExtensionStep("规范化 YAML 加载") {
            Yaml(SafeConstructor(options)).load<Any?>(normalizedYaml)
        }
        @Suppress("UNCHECKED_CAST")
        return value as? MutableMap<Any?, Any?>
    }

    private inline fun <T> parseExtensionStep(step: String, operation: () -> T): T = try {
        operation()
    } catch (error: Exception) {
        throw ExtensionParseException(step, error)
    }

    private fun normalizeExtensionTags(node: Node, seen: java.util.IdentityHashMap<Node, Boolean>) {
        if (seen.put(node, true) != null) return
        if (node.tag.value.startsWith("!") && !node.tag.value.startsWith("tag:yaml.org,2002:")) {
            node.tag = when (node.nodeId) {
                NodeId.scalar -> org.yaml.snakeyaml.nodes.Tag.STR
                NodeId.sequence -> org.yaml.snakeyaml.nodes.Tag.SEQ
                NodeId.mapping -> org.yaml.snakeyaml.nodes.Tag.MAP
                else -> node.tag
            }
        }
        when (node) {
            is MappingNode -> node.value.forEach {
                normalizeExtensionTags(it.keyNode, seen)
                normalizeExtensionTags(it.valueNode, seen)
            }
            is SequenceNode -> node.value.forEach { normalizeExtensionTags(it, seen) }
        }
    }

    private fun applyMerge(config: MutableMap<Any?, Any?>, extension: Map<Any?, Any?>) {
        for ((key, value) in extension) {
            val stringKey = key as? String ?: continue
            val normalizedKey = lowercaseAscii(stringKey)
            val existingMap = config[normalizedKey] as? MutableMap<*, *>
            val overlayMap = value as? Map<*, *>
            config[normalizedKey] = when {
                normalizedKey == "hosts" -> value
                normalizedKey == "dns" && existingMap != null && overlayMap != null ->
                    shallowMerge(existingMap, overlayMap)
                existingMap != null && overlayMap != null -> deepMerge(existingMap, overlayMap)
                else -> value
            }
        }
    }

    private fun lowercaseAscii(value: String): String = buildString(value.length) {
        for (character in value) {
            append(if (character in 'A'..'Z') character + ('a' - 'A') else character)
        }
    }

    private fun shallowMerge(current: MutableMap<*, *>, overlay: Map<*, *>): Map<Any?, Any?> =
        current.entries.associateTo(LinkedHashMap()) { it.key to it.value }.apply {
            putAll(overlay)
        }

    private fun deepMerge(current: MutableMap<*, *>, overlay: Map<*, *>): Map<Any?, Any?> {
        val result = current.entries.associateTo(LinkedHashMap()) { it.key to it.value }
        for ((key, value) in overlay) {
            val existingMap = result[key] as? MutableMap<*, *>
            val overlayMap = value as? Map<*, *>
            result[key] = if (existingMap != null && overlayMap != null) {
                deepMerge(existingMap, overlayMap)
            } else value
        }
        return result
    }

    private fun applySequence(
        config: MutableMap<Any?, Any?>,
        extension: Map<Any?, Any?>,
        field: String,
    ) {
        val prepend = extension.sequenceField("prepend")
        val append = extension.sequenceField("append")
        val delete = extension.sequenceField("delete").map { value ->
            value as? String ?: throw IllegalArgumentException("delete 项必须是字符串")
        }
        val current = config[field] as? List<*> ?: emptyList<Any?>()
        val retained = current.filterNot { item ->
            val name = when (item) {
                is String -> item
                is Map<*, *> -> item["name"] as? String
                else -> null
            }
            name != null && name in delete
        }
        config[field] = prepend + retained + append

        if (field == "proxies") {
            val addedNames = (prepend + append).mapNotNull { it.asProxyName() }
            val groups = config["proxy-groups"] as? List<*> ?: return
            var attached = false
            config["proxy-groups"] = groups.map { group ->
                if (group !is MutableMap<*, *>) return@map group
                @Suppress("UNCHECKED_CAST")
                val mutableGroup = group as MutableMap<Any?, Any?>
                val groupProxyValue = mutableGroup["proxies"]
                val members = groupProxyValue as? List<*>
                val retainedMembers = members?.filterNot { it is String && it in delete }
                val groupType = mutableGroup["type"] as? String
                val isSelector = groupType.equals("select", ignoreCase = true) ||
                    groupType.equals("selector", ignoreCase = true)
                if (!attached && addedNames.isNotEmpty() && isSelector) {
                    val seenNames = linkedSetOf<String>()
                    val updatedMembers = buildList {
                        for (name in addedNames) {
                            if (seenNames.add(name)) add(name)
                        }
                        for (member in retainedMembers.orEmpty()) {
                            if (member is String && !seenNames.add(member)) continue
                            add(member)
                        }
                    }
                    mutableGroup["proxies"] = updatedMembers
                    attached = true
                } else if (members != null && retainedMembers?.size != members.size) {
                    mutableGroup["proxies"] = retainedMembers
                }
                mutableGroup
            }
        }
    }

    private fun Map<Any?, Any?>.sequenceField(field: String): List<*> {
        if (!containsKey(field)) return emptyList<Any?>()
        val value = this[field]
        return value as? List<*> ?: throw IllegalArgumentException("$field 必须是列表")
    }

    private fun Any?.asProxyName(): String? = when (this) {
        is String -> this
        is Map<*, *> -> this["name"] as? String
        else -> null
    }

    fun canonicalConfiguration(bytes: ByteArray): String {
        return try {
            val options = LoaderOptions().apply {
                maxAliasesForCollections = 20
                codePointLimit = MAX_ENTRY_BYTES.toInt()
                nestingDepthLimit = 64
            }
            val parsed = Yaml(options).compose(bytes.toString(StandardCharsets.UTF_8).reader())
            require(parsed is MappingNode) { "配置文件根节点必须是对象" }
            canonicalNode(parsed, java.util.IdentityHashMap())
        } catch (_: Exception) {
            "raw:${bytes.toString(StandardCharsets.UTF_8).replace("\r\n", "\n").trimEnd()}"
        }
    }

    private fun canonicalNode(
        node: Node,
        visiting: java.util.IdentityHashMap<Node, Boolean>,
    ): String {
        require(!visiting.containsKey(node)) { "配置中包含循环 YAML 别名" }
        visiting[node] = true
        try {
            val taggedValue = when (node.nodeId) {
                NodeId.scalar -> {
                    val scalar = node as ScalarNode
                    val tag = node.tag.value
                    val normalizedTag = when {
                        tag.startsWith("!") -> "str"
                        tag.startsWith("tag:yaml.org,2002:") -> tag.removePrefix("tag:yaml.org,2002:")
                        else -> tag
                    }
                    "$normalizedTag:${scalar.value}"
                }
                NodeId.sequence -> (node as SequenceNode).value
                    .joinToString(prefix = "[", postfix = "]") { canonicalNode(it, visiting) }
                NodeId.mapping -> (node as MappingNode).value
                    .map { canonicalNode(it.keyNode, visiting) to canonicalNode(it.valueNode, visiting) }
                    .sortedWith(compareBy({ it.first }, { it.second }))
                    .joinToString(prefix = "{", postfix = "}") { "${it.first}:${it.second}" }
                NodeId.anchor -> error("配置包含不支持的 YAML 节点")
            }
            return "${node.nodeId}:$taggedValue"
        } finally {
            visiting.remove(node)
        }
    }

    fun plan(
        archive: BackupArchive,
        existing: List<Pair<Profile, String>>,
    ): RestoreCandidate {
        val existingByConfiguration = existing.groupBy { it.second }
        val seenBackupConfigurations = mutableMapOf<String, BackupProfile>()
        val additions = mutableListOf<BackupProfile>()
        val duplicates = mutableListOf<Pair<BackupProfile, Profile>>()
        val skipped = mutableListOf<String>()
        val duplicateUids = mutableMapOf<String, String>()
        for (profile in archive.profiles) {
            skipped += profile.extensionWarnings
            if (profile.kind !in setOf("local", "remote")) {
                skipped += "${profile.name}（CVR 的 ${profile.kind} 类型暂不兼容）"
                continue
            }
            val content = canonicalConfiguration(profile.configuration)
            val duplicate = seenBackupConfigurations[content]
            if (duplicate != null) {
                duplicateUids[profile.archiveUid] = duplicate.archiveUid
                skipped += "${profile.name}（备份内重复）"
                continue
            }
            seenBackupConfigurations[content] = profile
            val match = existingByConfiguration[content]?.map { it.first }
                ?.firstOrNull { it.imported } ?: existingByConfiguration[content]?.firstOrNull()?.first
            if (match != null) duplicates += profile to match else additions += profile
        }
        return RestoreCandidate(archive, additions, duplicates, skipped, duplicateUids)
    }

    fun createPlan(
        candidate: RestoreCandidate,
        existing: List<RestoreSnapshot>,
        names: Map<String, String>,
        existingOverride: ConfigurationOverride,
    ): RestorePlan {
        val additions = candidate.additions.map { profile ->
            val uuid = UUID.randomUUID().toString()
            profile to RestoreAddition(
                uuid = uuid,
                name = profile.name,
                remote = profile.remote,
                source = profile.source,
                interval = profile.intervalMillis,
                ageSecretKey = profile.ageSecretKey,
            )
        }
        return RestorePlan(
            existing = existing,
            additions = additions.map { it.second },
            names = names + additions.associate { (profile, addition) ->
                addition.uuid to (names[profile.archiveUid] ?: profile.name)
            },
            activeUuid = candidate.source.currentUid?.let { backupUid ->
                val current = candidate.duplicateUids[backupUid] ?: backupUid
                additions.firstOrNull { it.first.archiveUid == current }?.second?.uuid
                    ?: candidate.duplicateNames.firstOrNull { it.first.archiveUid == current }?.second?.uuid?.toString()
            },
            configurationOverride = candidate.source.configurationOverride?.let {
                mergeOverride(existingOverride, it)
            },
            originalOverride = existingOverride,
        )
    }

    private fun mergeOverride(
        current: ConfigurationOverride,
        backup: ConfigurationOverride,
    ): ConfigurationOverride {
        val currentValue = Json.encodeToJsonElement(ConfigurationOverride.serializer(), current) as JsonObject
        val backupValue = Json.encodeToJsonElement(ConfigurationOverride.serializer(), backup) as JsonObject
        return Json { ignoreUnknownKeys = true }.decodeFromJsonElement(
            ConfigurationOverride.serializer(),
            mergeJsonObjects(currentValue, backupValue),
        )
    }

    private fun mergeJsonObjects(current: JsonObject, backup: JsonObject): JsonObject = JsonObject(
        current + backup.mapValues { (key, value) ->
            val old = current[key]
            if (old is JsonObject && value is JsonObject) mergeJsonObjects(old, value) else value
        }
    )

    private fun validateEntryName(name: String, directory: Boolean): String {
        require(name.isNotBlank() && '\u0000' !in name) {
            "备份文件包含不安全的路径"
        }
        val normalizedName = name.replace('\\', '/')
        require(
            !normalizedName.startsWith('/') && !normalizedName.startsWith("//") &&
                !Regex("^[A-Za-z]:").containsMatchIn(normalizedName) &&
                normalizedName.split('/').none { it == "." || it == ".." || ':' in it }
        ) { "备份文件包含不安全的路径" }
        if (directory || normalizedName.endsWith('/')) {
            require(normalizedName == PROFILE_PREFIX) { "备份目录结构无效" }
            return normalizedName
        }
        require(normalizedName.isNotEmpty() && !normalizedName.endsWith('/')) {
            "备份文件包含不安全的路径"
        }
        if (normalizedName.startsWith(PROFILE_PREFIX)) {
            validateProfileFileName(normalizedName.removePrefix(PROFILE_PREFIX))
        } else {
            require(normalizedName in setOf(PROFILE_INDEX, CONFIG_OVERRIDE, "verge.yaml", "dns_config.yaml")) {
                "备份文件包含不支持的路径：$normalizedName"
            }
        }
        return normalizedName
    }

    private fun validateProfileFileName(name: String) {
        require(
            name.isNotBlank() && name != "." && name != ".." &&
                '/' !in name && '\\' !in name && '\u0000' !in name
        ) { "配置文件名无效" }
    }

    private fun readBounded(input: InputStream, limit: Long): ByteArray {
        val output = ByteArrayOutputStream(min(limit, 64 * 1024L).toInt())
        val buffer = ByteArray(8192)
        var count = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            count += read
            require(count <= limit) { "备份条目超过大小限制" }
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun parseProfileIndex(bytes: ByteArray): ProfileIndex {
        val options = LoaderOptions().apply {
            maxAliasesForCollections = 20
            codePointLimit = MAX_INDEX_BYTES.toInt()
            nestingDepthLimit = 32
            isAllowDuplicateKeys = false
        }
        val root = Yaml(SafeConstructor(options))
            .load<Any?>(bytes.toString(StandardCharsets.UTF_8)) as? Map<*, *>
            ?: throw IllegalArgumentException("profiles.yaml 格式无效")
        val items = root["items"] as? List<*>
            ?: throw IllegalArgumentException("profiles.yaml 缺少 items 列表")
        val parsedItems = items.map { value ->
            val item = value as? Map<*, *> ?: throw IllegalArgumentException("配置索引条目格式无效")
            val option = item["option"] as? Map<*, *>
            ProfileIndexItem(
                uid = item["uid"]?.toString(),
                type = item["type"]?.toString(),
                name = item["name"]?.toString(),
                file = item["file"]?.toString(),
                url = item["url"]?.toString(),
                updateInterval = (option?.get("update_interval") as? Number)?.toLong(),
                mergeUid = option?.get("merge")?.toString(),
                scriptUid = option?.get("script")?.toString(),
                rulesUid = option?.get("rules")?.toString(),
                proxiesUid = option?.get("proxies")?.toString(),
                groupsUid = option?.get("groups")?.toString(),
                ageSecretKey = item["clashmod_age_secret_key"]?.toString(),
            )
        }
        return ProfileIndex(root["current"]?.toString(), parsedItems)
    }

    private fun writeProfileIndex(profiles: List<BackupProfile>, currentUid: String?): String = buildString {
        append("current: ")
        append(currentUid?.let(::yamlString) ?: "null")
        append("\nitems:")
        if (profiles.isEmpty()) {
            append(" []\n")
            return@buildString
        }
        append('\n')
        for (profile in profiles) {
            append("  - uid: ").append(yamlString(profile.archiveUid)).append('\n')
            append("    type: ").append(profile.kind).append('\n')
            append("    name: ").append(yamlString(profile.name)).append('\n')
            append("    file: ").append(yamlString(profile.fileName)).append('\n')
            if (profile.remote) {
                append("    url: ").append(yamlString(profile.source)).append('\n')
                if (profile.intervalMillis >= 15 * 60 * 1000L) {
                    append("    option:\n      update_interval: ")
                    append(profile.intervalMillis / 60_000L).append('\n')
                }
            }
            profile.ageSecretKey?.let {
                append("    clashmod_age_secret_key: ").append(yamlString(it)).append('\n')
            }
        }
    }

    private fun yamlString(value: String): String = Json.encodeToString(value)

    private fun Any?.toJsonElement(): JsonElement = when (this) {
        null -> JsonNull
        is Boolean -> JsonPrimitive(this)
        is Number -> JsonPrimitive(this)
        is String -> JsonPrimitive(this)
        is Map<*, *> -> JsonObject(entries.associate { (key, value) ->
            require(key is String) { "config.yaml 包含非文本键" }
            key to value.toJsonElement()
        })
        is Iterable<*> -> JsonArray(map { it.toJsonElement() })
        else -> throw IllegalArgumentException("config.yaml 包含不支持的数据类型")
    }

    private data class ProfileIndex(
        val currentUid: String?,
        val items: List<ProfileIndexItem>,
    )

    private data class ProfileIndexItem(
        val uid: String?,
        val type: String?,
        val name: String?,
        val file: String?,
        val url: String?,
        val updateInterval: Long?,
        val mergeUid: String?,
        val scriptUid: String?,
        val rulesUid: String?,
        val proxiesUid: String?,
        val groupsUid: String?,
        val ageSecretKey: String?,
    )

    private const val MAX_UPDATE_INTERVAL_MILLIS = 10L * 365 * 24 * 60 * 60 * 1000
}

internal fun profileConfigurationFile(filesDir: File, profile: Profile): File = filesDir.resolve(
    "${if (profile.pending) "pending" else "imported"}/${profile.uuid}/config.yaml"
)

internal fun configurationDigest(file: File): String = file.inputStream().use { input ->
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(8192)
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        digest.update(buffer, 0, count)
    }
    digest.digest().joinToString("") { "%02x".format(it) }
}
