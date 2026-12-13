package com.github.kr328.clash.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import com.github.kr328.clash.service.model.Profile
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class CvrBackupArchiveTest {
    @Test
    fun readsCvrProfilesAndCommonOverrides() {
        val archive = CvrBackupArchive.read(fixtureArchive())

        assertEquals("profile-1", archive.currentUid)
        assertEquals(1, archive.profiles.size)
        assertEquals("Sample", archive.profiles.single().name)
        assertEquals("https://example.invalid/subscription", archive.profiles.single().source)
        assertEquals(60L * 60_000, archive.profiles.single().intervalMillis)
        assertEquals(7890, archive.configurationOverride?.mixedPort)
        assertEquals(listOf("cvr-only"), archive.unsupportedOverrideKeys)
    }

    @Test
    fun readsCvrCompanionsAndReportsUnsupportedTypesWithFileNames() {
        val companions = listOf("script", "merge", "rules", "proxies", "groups", "future-extension")
        val index = buildString {
            append("current: main\nitems:\n")
            for (type in listOf("local") + companions) {
                val uid = if (type == "local") "main" else type
                append("  - uid: $uid\n    type: $type\n    name: null\n    file: $uid.yaml\n")
                if (type == "local") {
                    append("    option: {merge: merge, script: script, rules: rules, proxies: proxies, groups: groups}\n")
                }
            }
        }
        val files = (listOf("main") + companions).map { "$it.yaml" }
            .map { file ->
                val contents = when (file) {
                    "main.yaml" -> "proxies: [{name: Existing, type: !custom-proxy ss}, {name: RemoveMe, type: direct}]\nproxy-groups: [{name: First, type: select, proxies: [Existing, RemoveMe]}, {name: Second, type: select, proxies: [RemoveMe]}]\nrules: [BASE]\ntun: {mtu: 1400, stack: system}\ndns: {nameserver-policy: {old.example: 8.8.8.8}, fallback-filter: {geoip: true}}\nhosts: {old.example: 192.0.2.1}\n"
                    "merge.yaml" -> "Mode: rule\ntun: {mtu: 9000, added: true}\ndns: {nameserver-policy: {new.example: 1.1.1.1}}\nhosts: {new.example: 192.0.2.2}\nprepend-rules: [MERGE_FIELD]\n"
                    "rules.yaml" -> "append: [MATCH,DIRECT]\n"
                    "proxies.yaml" -> "delete: [RemoveMe]\nappend: [{name: TestProxy, type: direct}]\n"
                    "groups.yaml" -> "append: [{name: TestGroup, type: select, proxies: [DIRECT]}]\n"
                    "script.yaml" -> "function main(config) { config.mode = 'global'; return config; }"
                    else -> ""
                }
                "profiles/$file" to contents
            }
        val archive = CvrBackupArchive.read(ByteArrayInputStream(zipArchive(
            "profiles/" to "",
            "profiles.yaml" to index,
            *files.toTypedArray(),
        )))
        val plan = CvrBackupArchive.plan(archive, emptyList())

        assertEquals("main", archive.currentUid)
        assertEquals(listOf("main.yaml"), plan.additions.map { it.name })
        assertTrue(plan.duplicateNames.isEmpty())
        assertEquals(listOf("script.yaml（CVR 的 script 脚本暂不支持）"), plan.skipped)
        val restored = archive.profiles.single { it.archiveUid == "main" }.configuration.toString(Charsets.UTF_8)
        assertTrue(restored.contains("TestProxy"))
        assertTrue(restored.contains("TestGroup"))
        assertTrue(restored.contains("MATCH"))
        assertTrue(restored.contains("mode: rule"))
        assertTrue(restored.contains("fallback-filter"))
        assertTrue(restored.contains("new.example"))
        assertTrue(restored.contains("TestProxy"))
        assertTrue(restored.contains("RemoveMe") == false)
        assertTrue(restored.contains("stack: system"))
        assertTrue(restored.contains("mtu: 9000"))
        assertTrue(restored.contains("192.0.2.2"))
        assertTrue(restored.contains("192.0.2.1") == false)
        assertTrue(restored.contains("old.example") == false)
    }

    @Test
    fun mergesExtensionsAndComparesContentAcrossUnicodeBufferBoundaries() {
        // Split the UTF-16 pair at the old SnakeYAML reader's 1024-unit boundary.
        fun padded(prefix: String) = prefix.padEnd(1023, 'a') + "\uD83D\uDE80\n"
        val main = padded("name: ") + "rules: []\n"
        val archive = CvrBackupArchive.read(ByteArrayInputStream(zipArchive(
            "profiles.yaml" to """
                items:
                  - {uid: main, type: local, file: main.yaml, option: {merge: extra}}
                  - {uid: extra, type: merge, file: extra.yaml}
            """.trimIndent(),
            "profiles/main.yaml" to main,
            "profiles/extra.yaml" to padded("label: ") + "mode: rule\n",
        )))
        val restored = archive.profiles.single()
        assertEquals(emptyList<String>(), restored.extensionWarnings)
        val expected = "mode: rule\n" + padded("label: ") + main
        assertEquals(
            CvrBackupArchive.canonicalConfiguration(expected.toByteArray()),
            CvrBackupArchive.canonicalConfiguration(restored.configuration),
        )
        assertEquals(
            CvrBackupArchive.canonicalConfiguration(("# shifted\n" + main).toByteArray()),
            CvrBackupArchive.canonicalConfiguration(main.toByteArray()),
        )
    }

    @Test
    fun appliesCvrMergeAfterRulesAndRecognizesOnlyTheDefaultScript() {
        val template = "// Define main function (script entry)\r\n\r\n" +
            "function main(config, profileName) {\r\n  return config;\r\n}\r\n"
        fun restore(script: String) = CvrBackupArchive.read(ByteArrayInputStream(zipArchive(
            "profiles.yaml" to """
                items:
                  - uid: main
                    type: local
                    file: main.yaml
                    option: {rules: r, merge: m, script: s}
                  - {uid: r, type: rules, file: r.yaml}
                  - {uid: m, type: merge, file: m.yaml}
                  - {uid: s, type: script, file: s.js}
            """.trimIndent(),
            "profiles/main.yaml" to "Mode: rule\nhosts: {Test.Example: 192.0.2.1}\nrules: [BASE]\n",
            "profiles/r.yaml" to "append: [EXTRA]\n",
            "profiles/m.yaml" to "rules: [REPLACED]\n",
            "profiles/s.js" to script,
        ))).profiles.single()

        val restored = restore(template)
        assertTrue(restored.extensionWarnings.isEmpty())
        val expected = "mode: rule\nhosts: {Test.Example: 192.0.2.1}\nrules: [REPLACED]\n"
        assertEquals(
            CvrBackupArchive.canonicalConfiguration(expected.toByteArray()),
            CvrBackupArchive.canonicalConfiguration(restored.configuration),
        )
        val modified = restore(template.replace("return config;", "config.mode = 'global'; return config;"))
        assertTrue(modified.extensionWarnings.single().contains("s.js"))
        assertTrue(!modified.configuration.toString(Charsets.UTF_8).contains("global"))
    }

    @Test
    fun acceptsWindowsProfilePathsAndRejectsNormalizedDuplicates() {
        val index = "items:\n  - {uid: main, type: local, file: main.yaml}\n"
        val archive = CvrBackupArchive.read(ByteArrayInputStream(zipArchive(
            "profiles\\" to "",
            "profiles\\main.yaml" to "proxies: []\n",
            "profiles.yaml" to index,
        )))
        assertEquals("main.yaml", archive.profiles.single().name)

        assertRejected(
            "profiles/main.yaml" to "proxies: []\n",
            "profiles\\main.yaml" to "proxies: []\n",
            "profiles.yaml" to index,
        )
    }

    @Test
    fun rejectsUnsafeWindowsAndUnixPaths() {
        listOf(
            "profiles/../outside.yaml",
            "profiles\\..\\outside.yaml",
            "profiles/..\\outside.yaml",
            "/profiles/main.yaml",
            "\\\\server\\profiles\\main.yaml",
            "C:\\profiles\\main.yaml",
            "profiles/C:main.yaml",
            "profiles/main.yaml:stream",
            "profiles/../",
        ).forEach { path ->
            assertRejected(path to "", "profiles.yaml" to "items: []\n")
        }
    }

    private fun assertRejected(vararg files: Pair<String, String>) {
        try {
            CvrBackupArchive.read(ByteArrayInputStream(zipArchive(*files)))
            fail("Unsafe or duplicate archive entry must be rejected")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().isNotBlank())
        }
    }

    @Test
    fun canonicalYamlIgnoresMappingOrderAndRejectsArchiveTraversal() {
        val first = "mixed-port: 7890\nmode: rule\n".toByteArray()
        val second = "mode: rule\nmixed-port: 7890\n".toByteArray()
        assertEquals(
            CvrBackupArchive.canonicalConfiguration(first),
            CvrBackupArchive.canonicalConfiguration(second),
        )

        val taggedFirst = "proxies:\n  - name: sample\n    type: !custom-proxy ss\n".toByteArray()
        val taggedSecond = "proxies:\n  - type: !custom-proxy ss\n    name: sample\n".toByteArray()
        assertEquals(
            CvrBackupArchive.canonicalConfiguration(taggedFirst),
            CvrBackupArchive.canonicalConfiguration(taggedSecond),
        )
        val normalizedByMihomo = "proxies:\n  - name: sample\n    type: ss\n".toByteArray()
        assertEquals(
            CvrBackupArchive.canonicalConfiguration(normalizedByMihomo),
            CvrBackupArchive.canonicalConfiguration(taggedFirst),
        )
        val archive = CvrBackupArchive.read(ByteArrayInputStream(zipArchive(
            "profiles/profile.yaml" to taggedFirst.toString(Charsets.UTF_8),
            "profiles.yaml" to """
                current: backup-profile
                items:
                  - uid: backup-profile
                    type: remote
                    name: Backup name
                    file: profile.yaml
                    url: https://example.invalid/subscription
            """.trimIndent(),
        )))
        val backupProfile = archive.profiles.single()
        val existingProfile = Profile(
            uuid = UUID.randomUUID(),
            name = "Phone name",
            type = Profile.Type.File,
            source = "",
            active = false,
            interval = 0,
            upload = 0,
            download = 0,
            total = 0,
            expire = 0,
            updatedAt = 0,
            imported = true,
            pending = false,
        )
        val candidate = CvrBackupArchive.plan(
            archive,
            listOf(existingProfile to CvrBackupArchive.canonicalConfiguration(normalizedByMihomo)),
        )
        assertEquals(listOf(backupProfile to existingProfile), candidate.duplicateNames)
        assertTrue(candidate.additions.isEmpty())

        val malicious = zipArchive(
            "profiles/../outside.yaml" to "proxies: []\n",
            "profiles.yaml" to "current: null\nitems: []\n",
        )
        try {
            CvrBackupArchive.read(ByteArrayInputStream(malicious))
            fail("Archive path traversal must be rejected")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().isNotBlank())
        }
    }

    @Test
    fun keepsUnparseableConfigurationsAndMatchesTheirNormalizedText() {
        val bytes = "---\ninvalid: [unterminated\n".toByteArray()
        val sameWithWindowsLineEndings = "---\r\ninvalid: [unterminated\r\n".toByteArray()
        val profile = BackupProfile(
            archiveUid = "backup-profile",
            kind = "remote",
            name = "Backup name",
            remote = true,
            source = "https://example.invalid/subscription",
            intervalMillis = 0,
            ageSecretKey = null,
            fileName = "profile.yaml",
            configuration = bytes,
        )
        val archive = BackupArchive(listOf(profile), null, null, emptyList(), emptyList())
        val existing = Profile(
            uuid = UUID.randomUUID(), name = "Phone name", type = Profile.Type.File,
            source = "", active = false, interval = 0, upload = 0, download = 0,
            total = 0, expire = 0, updatedAt = 0, imported = true, pending = false,
        )

        val duplicate = CvrBackupArchive.plan(
            archive,
            listOf(existing to CvrBackupArchive.canonicalConfiguration(sameWithWindowsLineEndings)),
        )
        assertEquals(listOf(profile to existing), duplicate.duplicateNames)
        assertTrue(duplicate.additions.isEmpty())
        assertTrue(duplicate.skipped.isEmpty())

        val newProfile = CvrBackupArchive.plan(archive, emptyList())
        assertEquals(listOf(profile), newProfile.additions)
        assertTrue(newProfile.skipped.isEmpty())
    }

    private fun fixtureArchive() = ByteArrayInputStream(
        zipArchive(
            "profiles/profile-1.yaml" to "proxies: []\nproxy-groups: []\nrules: []\n",
            "profiles.yaml" to """
                current: profile-1
                items:
                  - uid: profile-1
                    type: remote
                    name: Sample
                    file: profile-1.yaml
                    url: https://example.invalid/subscription
                    option:
                      update_interval: 60
            """.trimIndent(),
            "config.yaml" to "mixed-port: 7890\nmode: rule\ncvr-only: true\n",
        )
    )

    private fun zipArchive(vararg files: Pair<String, String>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            for ((name, contents) in files) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(contents.toByteArray())
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }
}
