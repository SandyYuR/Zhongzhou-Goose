/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.data

import android.app.Application
import kotlinx.serialization.json.Json
import org.apache.commons.compress.archivers.zip.UnixStat
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream
import org.fcitx.directrime.ProfileArchive
import org.fcitx.fcitx5.android.core.DirectRimeDeploymentInputs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class RimeSchemeAdditionTest {
    @get:Rule val temp = TemporaryFolder()
    private val user by lazy { temp.newFolder("active").canonicalFile }
    private val schema = "demo.schema.yaml"
    private val dictionary = "dicts/demo.dict.yaml"

    private fun zip(vararg files: String): File = temp.newFile().canonicalFile.apply {
        ZipOutputStream(outputStream()).use { output ->
            for (path in files) {
                output.putNextEntry(ZipEntry(path))
                output.write("new".toByteArray())
                output.closeEntry()
            }
        }
    }

    private fun request(file: File) = RimeSchemeAddition(file, user, RimeSchemeAddition.preview(file, user).signature)

    @Test fun onlyMissingSchemeSourcesReachTheInstallerAndNewProfilesStillNeedDefaults() {
        val excluded = listOf("default.yaml", "default.custom.yaml", "demo.custom.yaml", "installation.yaml", "user.yaml",
            "weasel.yaml", "wanxiang_ime.yaml", "squirrel.yaml", "fcitx5.yaml", "rime.lua", "build/demo.schema.yaml",
            "sync/desktop/private.userdb.tsv", "demo.userdb/CURRENT", "cache.table.bin", "custom_phrase.txt",
            "custom/preferences.yaml", "sequence.txt", "resource_imports/manifest.json", ".hidden/file.yaml")
        val archive = zip(*(listOf(schema, dictionary, "lua/init.lua") + excluded).map { "wrapper/$it" }.toTypedArray())
        val existing = user.resolve(dictionary).apply { parentFile!!.mkdirs(); writeText("original") }
        val preview = RimeSchemeAddition.preview(archive, user)
        assertEquals(listOf(schema, "lua/init.lua"), preview.added)
        assertEquals(listOf(dictionary), preview.kept)
        assertEquals(excluded, preview.excluded)
        val addition = request(archive)
        try {
            val plan = addition.stage()
            RimeProfileUpdateInstaller.install(plan, stop = {}, restart = {}) {
                addition.verifyDeployment("0\tdemo\t示例", false) { it == "demo" }
            }
        } finally {
            addition.discard()
        }
        assertTrue(user.resolve(schema).isFile)
        assertTrue(user.resolve("lua/init.lua").isFile)
        assertEquals("original", existing.readText())
        assertTrue(excluded.none { user.resolve(it).exists() })
        assertTrue(RimeSchemeAddition.preview(archive, user).added.isEmpty())
        assertThrows(IllegalArgumentException::class.java) {
            zip(schema).inputStream().use { ProfileArchive.extract(it, temp.root.resolve("profile")) }
        }
    }

    @Test fun deploymentFailureOrUnrecognizedSchemaRollsBackOnlyNewFiles() {
        val original = user.resolve("stable.yaml").apply { writeText("original") }
        val archive = zip(schema, dictionary, original.name)
        for ((selection, degraded) in listOf("" to false, "3\tdemo\t示例" to false, "0\tdemo\t示例" to true)) {
            val addition = request(archive)
            try {
                val plan = addition.stage()
                var starts = 0
                assertThrows(IllegalStateException::class.java) {
                    RimeProfileUpdateInstaller.install(plan, stop = {}, restart = { starts++ }) {
                        assertTrue(user.resolve(schema).isFile)
                        addition.verifyDeployment(selection, degraded) { throw AssertionError("invalid schema must not compile") }
                    }
                }
                assertEquals(2, starts)
                assertFalse(user.resolve(schema).exists())
                assertFalse(user.resolve(dictionary).exists())
                assertFalse(WanxiangUpdateTransaction.hasPending(user))
                assertEquals("original", original.readText())
            } finally {
                addition.discard()
            }
        }
    }

    @Test fun compiledOnlySchemaSurvivesBothCommitAndRollbackWithRealInvalidation() {
        val shared = temp.newFolder("shared")
        val tracker = DirectRimeDeploymentInputs(temp.newFolder("records"))
        val only = user.resolve("build/$schema").apply { parentFile!!.mkdirs(); writeText("only copy") }
        val other = "other.schema.yaml"
        val archive = zip(schema, other, dictionary)
        val preview = RimeSchemeAddition.preview(archive, user, shared)
        assertEquals(listOf(schema), preview.kept)
        assertFalse(RimeSchemeAddition.preview(zip(schema, dictionary), user, shared).hasNewSchema)
        fun restart() {
            val inputs = tracker.inspect(user, shared)
            inputs.invalidateSourceBackedConfigs()
            if (user.resolve(other).isFile) user.resolve("build/$other").writeText("new output")
            inputs.completed()
        }
        for (success in listOf(false, true)) {
            val addition = RimeSchemeAddition(archive, user, preview.signature, shared)
            try {
                val plan = addition.stage()
                val compiled = mutableListOf<String>()
                val result = runCatching {
                    RimeProfileUpdateInstaller.install(plan, stop = {}, restart = ::restart) {
                        addition.verifyDeployment("0\tother\t另一方案", false) { id ->
                            compiled += id
                            success
                        }
                    }
                }
                assertEquals(listOf("other"), compiled)
                assertEquals(success, result.isSuccess)
                assertEquals("only copy", only.readText())
                assertFalse(user.resolve(schema).exists())
                assertEquals(success, user.resolve(other).exists())
                assertEquals(success, user.resolve("build/$other").exists())
                assertEquals(success, user.resolve(dictionary).exists())
                assertFalse(WanxiangUpdateTransaction.hasPending(user))
            } finally {
                addition.discard()
            }
        }
    }

    @Test fun aSchemaLosingItsSharedSourceAfterStagingIsProtectedAtCommit() {
        val shared = temp.newFolder("shared")
        val source = shared.resolve(schema).apply { writeText("shared source") }
        val only = user.resolve("build/$schema").apply { parentFile!!.mkdirs(); writeText("compiled") }
        val archive = zip(schema, dictionary)
        val preview = RimeSchemeAddition.preview(archive, user, shared)
        assertTrue(preview.hasNewSchema)
        val addition = RimeSchemeAddition(archive, user, preview.signature, shared)
        try {
            val plan = addition.stage()
            assertTrue(source.delete())
            assertThrows(IllegalArgumentException::class.java) {
                RimeProfileUpdateInstaller.install(plan, stop = {}, restart = {})
            }
            assertEquals("compiled", only.readText())
            assertFalse(user.resolve(schema).exists())
            assertFalse(user.resolve(dictionary).exists())
        } finally {
            addition.discard()
        }
    }

    @Test fun compiledCopyAppearingDuringPublicationIsPreservedOnRollback() {
        val addition = request(zip(schema, dictionary))
        val output = user.resolve("build/$schema")
        try {
            val plan = addition.stage()
            val changed = plan.copy(validateAfterRecovery = {
                plan.validateAfterRecovery()
                output.parentFile!!.mkdirs()
                output.writeText("only copy")
            })
            assertThrows(IllegalArgumentException::class.java) {
                RimeProfileUpdateInstaller.install(changed, stop = {}, restart = {
                    assertFalse(user.resolve(schema).exists())
                })
            }
            assertEquals("only copy", output.readText())
            assertFalse(user.resolve(schema).exists())
            assertFalse(user.resolve(dictionary).exists())
            assertFalse(WanxiangUpdateTransaction.hasPending(user))
        } finally {
            addition.discard()
        }
    }

    @Test fun aKnownSchemaCannotAuthorizeImportingUnrelatedResourcesOrScripts() {
        val original = user.resolve(schema).apply { writeText("installed") }
        val archive = zip(schema, dictionary, "lua/unrelated.lua", "other.txt")
        val plan = RimeSchemeAddition.preview(archive, user)
        assertEquals(listOf(schema), plan.kept)
        assertFalse(plan.hasNewSchema)
        assertThrows(IllegalArgumentException::class.java) {
            RimeSchemeAddition(archive, user, plan.signature).stage()
        }
        assertEquals("installed", original.readText())
        assertEquals(listOf(schema), user.list()!!.toList())
    }

    @Test fun addedPathsAreRecheckedAfterPreviewAndAfterStaging() {
        val archive = zip(schema, dictionary)
        val addition = request(archive)
        val existing = user.resolve(dictionary).apply { parentFile!!.mkdirs(); writeText("changed") }
        assertThrows(IllegalArgumentException::class.java) { addition.stage() }
        assertTrue(existing.delete())
        try {
            val plan = addition.stage()
            existing.writeText("written while staging")
            assertThrows(IllegalArgumentException::class.java) {
                RimeProfileUpdateInstaller.install(plan, stop = {}, restart = {})
            }
            assertEquals("written while staging", existing.readText())
            assertFalse(user.resolve(schema).exists())
        } finally {
            addition.discard()
        }
    }

    @Test fun linkTargetsAndArchiveLinksAreRejected() {
        val elsewhere = temp.newFolder("other").toPath()
        Files.createSymbolicLink(user.resolve("dicts").toPath(), elsewhere)
        assertThrows(IllegalArgumentException::class.java) { request(zip(schema, dictionary)) }
        Files.createSymbolicLink(user.resolve(schema).toPath(), elsewhere.resolve("missing"))
        assertThrows(IllegalArgumentException::class.java) { request(zip(schema)) }
        assertTrue(elsewhere.toFile().list()!!.isEmpty())
        val zip = temp.newFile()
        ZipArchiveOutputStream(zip).use { output ->
            output.putArchiveEntry(ZipArchiveEntry("linked.schema.yaml").apply { unixMode = UnixStat.LINK_FLAG or 511 })
            output.write("/tmp/other".toByteArray())
            output.closeArchiveEntry()
        }
        assertThrows(IllegalArgumentException::class.java) { request(zip) }
    }

    @Test fun aSingleProtectedDirectoryCannotBeMistakenForAnArchiveWrapper() {
        for (folder in listOf("build", "sync", "demo.userdb", "resource_imports", "custom", ".cache")) {
            assertThrows(IllegalArgumentException::class.java) { request(zip("$folder/$schema")) }
        }
        assertThrows(IllegalArgumentException::class.java) { request(zip(schema, "../hidden.yaml")) }
        assertThrows(IllegalArgumentException::class.java) { request(zip(schema, "DEMO.schema.yaml")) }
    }

    @Test fun stagingCannotPublishAnExtraUnconfirmedFile() {
        val addition = request(zip(schema))
        try {
            val plan = addition.stage()
            plan.payload.resolve("other.yaml").writeText("not confirmed")
            assertThrows(IllegalArgumentException::class.java) {
                RimeProfileUpdateInstaller.install(plan, stop = {}, restart = {})
            }
            assertFalse(user.resolve(schema).exists())
            assertFalse(user.resolve("other.yaml").exists())
        } finally {
            addition.discard()
        }
    }

    @Test fun recoveryPreservesUnpublishedOrExternallyEditedAdditions() {
        val tx = user.resolve(".wanxiang-update").apply { mkdir() }
        tx.resolve("owner").writeText(WanxiangUpdateTransaction.OWNER)
        val moved = user.resolve(schema).apply { writeText("new") }
        val hash = WanxiangAdvancedFiles.hash(moved)
        val untouched = user.resolve("same.txt").apply { writeText("new") }
        tx.resolve("new/same.txt").apply { parentFile!!.mkdirs(); writeText("new") }
        val modified = user.resolve("other.txt").apply { writeText("user") }
        val entries = listOf(moved, untouched, modified).map { WanxiangUpdateTransaction.Entry(it.name, false, hash) }
        tx.resolve("journal.json").writeText(Json.encodeToString(WanxiangUpdateTransaction.Journal(entries, generic = true)))
        WanxiangUpdateTransaction.recover(user)
        assertFalse(moved.exists())
        assertEquals("new", untouched.readText())
        assertEquals("user", modified.readText())
        assertFalse(tx.exists())
    }
}
