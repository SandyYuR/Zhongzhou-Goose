/* SPDX-License-Identifier: LGPL-2.1-or-later */
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class RimeSdkArchiveTest {
    @get:Rule val temporary = TemporaryFolder()
    private val dependencyAbis = listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
    private val selectedAbis = Versions.supportedABIs.toList()
    private val commit = "1".repeat(40)
    private val upstream = "2".repeat(40)

    private fun fixtureRunner(project: File, environment: Map<String, String> = emptyMap()) =
        GradleRunner.create().withProjectDir(project).withPluginClasspath()
        .withEnvironment(System.getenv() - setOf("ORG_GRADLE_PROJECT_releaseEvoSdkDir", "ORG_GRADLE_PROJECT_localRimeSdkDir",
            "ORG_GRADLE_PROJECT_evoSourceLock", "EVO_SOURCE_SNAPSHOT") + environment)

    private fun developmentFixture(): File {
        val (archive, lock) = fixture()
        val directory = temporary.newFolder()
        RimeSdkArchive.extract(archive, directory, lock)
        val file = File(directory, "sdk-manifest.json")
        val manifest = Json.decodeFromString<RimeSdkManifest>(file.readText())
        val files = manifest.files.filterKeys { path ->
            dependencyAbis.none { it !in Versions.supportedABIs && path.contains("/$it/") }
        }
        file.writeText(Json.encodeToString(manifest.copy(
            development = true,
            source_tree = "4".repeat(40),
            abis = selectedAbis,
            files = files,
        )))
        return directory
    }

    private fun digest(bytes: ByteArray) = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it) }

    private fun fixture(change: (MutableMap<String, ByteArray>, MutableMap<String, String>) -> Unit = { _, _ -> }): Pair<File, RimeSdkLock> {
        val files = mutableMapOf<String, ByteArray>()
        for (abi in dependencyAbis) {
            for ((name, archive) in mapOf("librime" to "librime.a", "spdlog" to "libspdlog.a", "leveldb" to "libleveldb.a", "lua" to "liblua_static.a", "marisa" to "libmarisa.a", "opencc" to "libopencc.a", "yaml-cpp" to "libyaml-cpp.a")) {
                files["$name/$abi/lib/$archive"] = "$abi/$archive".toByteArray()
            }
            files["librime/$abi/include/rime_api.h"] = "api".toByteArray()
            files["librime/$abi/share/rime/source-manifest.json"] = "{}".toByteArray()
        }
        files["opencc/data/s2t.json"] = "{}".toByteArray()
        files["licenses/librime-LICENSE"] = "license".toByteArray()
        val hashes = files.mapValues { digest(it.value) }.toMutableMap()
        change(files, hashes)
        val manifest = RimeSdkManifest(1, commit, upstream, dependencyAbis, "3".repeat(64), hashes)
        files["sdk-manifest.json"] = Json.encodeToString(manifest).toByteArray()
        val zip = temporary.newFile()
        ZipOutputStream(zip.outputStream()).use { output ->
            for ((name, bytes) in files) {
                output.putNextEntry(ZipEntry(name))
                output.write(bytes)
                output.closeEntry()
            }
        }
        return zip to RimeSdkLock(1, "SandyYuR/librime", "android-sdk-test", "rime-android-sdk.zip",
            RimeSdkArchive.sha256(zip), commit, upstream, selectedAbis)
    }

    @Test fun verifiedDependencyArchiveExtractsOnlySelectedAbisAndSharedData() {
        val (zip, lock) = fixture()
        val output = temporary.newFolder()
        RimeSdkArchive.extract(zip, output, lock)
        for (abi in selectedAbis) assertTrue(File(output, "librime/$abi/lib/librime.a").isFile)
        for (abi in dependencyAbis.filterNot { it in selectedAbis }) {
            assertFalse(File(output, "librime/$abi/lib/librime.a").exists())
        }
        assertTrue(File(output, "opencc/data/s2t.json").isFile)
    }

    @Test fun corruptedArchiveIsRejectedBeforeExtraction() {
        val (zip, lock) = fixture()
        val output = temporary.newFolder()
        zip.appendText("corrupt")
        assertThrows(IllegalArgumentException::class.java) { RimeSdkArchive.extract(zip, output, lock) }
        assertTrue(output.listFiles()!!.isEmpty())
    }

    @Test fun validZipFromAnotherSourceCommitIsRejected() {
        val (zip, lock) = fixture()
        assertThrows(IllegalArgumentException::class.java) {
            RimeSdkArchive.extract(zip, temporary.newFolder(), lock.copy(librime_commit = "4".repeat(40)))
        }
    }

    @Test fun zipTraversalAndWindowsPathsAreRejected() {
        for (name in listOf("../escaped", "/absolute", "C:/absolute", "licenses/../escaped", "licenses\\escaped")) {
            val (zip, lock) = fixture { files, hashes -> files[name] = byteArrayOf(1); hashes[name] = digest(byteArrayOf(1)) }
            val output = temporary.newFolder()
            assertThrows(name, IllegalArgumentException::class.java) { RimeSdkArchive.extract(zip, output, lock) }
            assertTrue(output.listFiles()!!.isEmpty())
        }
    }

    @Test fun unlistedFilesAndUnexpectedComponentsAreRejected() {
        for (listed in listOf(false, true)) {
            val (zip, lock) = fixture { files, hashes ->
                files["fcitx/libfcitx.a"] = byteArrayOf(1)
                if (listed) hashes["fcitx/libfcitx.a"] = digest(byteArrayOf(1))
            }
            assertThrows(IllegalArgumentException::class.java) { RimeSdkArchive.extract(zip, temporary.newFolder(), lock) }
        }
    }

    @Test fun incompleteAbiAndTamperedInnerLibraryAreRejected() {
        val missing = "leveldb/x86_64/lib/libleveldb.a"
        val cases: List<(MutableMap<String, ByteArray>, MutableMap<String, String>) -> Unit> = listOf(
            { files, hashes -> files.remove(missing); hashes.remove(missing) },
            { files, _ -> files[missing] = "changed".toByteArray() }
        )
        for (change in cases) {
            val (zip, lock) = fixture(change)
            assertThrows(IllegalArgumentException::class.java) { RimeSdkArchive.extract(zip, temporary.newFolder(), lock) }
        }
    }

    private val evoLock = EvoReleaseLock("amzxyz/librime-evo", commit, "amzxyz/librime-evo-lua", "5".repeat(40),
        "amzxyz/librime-evo-octagram", "6".repeat(40))

    private fun evoProject(dependencies: RimeSdkLock): File {
        val project = temporary.newFolder()
        File(project, "settings.gradle").writeText("rootProject.name = 'sdk-fixture'")
        File(project, "build.gradle").writeText("plugins { id 'org.fcitx.fcitx5.android.rime-sdk' }")
        File(project, "native/rime-sdk.lock.json").apply {
            parentFile.mkdirs()
            writeText(Json.encodeToString(dependencies))
        }
        File(project, "native/evo-release.lock.json").writeText(Json.encodeToString(evoLock))
        File(project, "tools").mkdirs()
        File(project, "tools/resolve_evo_sources.py").writeText("raise AssertionError('unexpected online resolution')")
        File(project, "tools/prepare-evo-sdk.py").writeText("raise AssertionError()")
        File(project, "tools/build-evo-sdk.py").writeText("raise AssertionError()")
        return project
    }

    private fun lockedEvoFixture(): File {
        val locked = developmentFixture()
        val manifestFile = File(locked, "sdk-manifest.json")
        val manifest = Json.decodeFromString<RimeSdkManifest>(manifestFile.readText())
        val sources = manifest.abis.associate { abi ->
            val relative = "librime/$abi/share/rime/source-manifest.json"
            File(locked, relative).writeText(Json.encodeToString(mapOf(
                "librime_repository" to evoLock.repository, "librime_commit" to evoLock.commit,
                "source_tree" to manifest.source_tree, "lua_commit" to evoLock.lua_commit,
                "octagram_commit" to evoLock.octagram_commit, "abi" to abi, "link_smoke_test" to "passed"
            )))
            relative to RimeSdkArchive.sha256(File(locked, relative))
        }
        manifestFile.writeText(Json.encodeToString(manifest.copy(
            engine_family = "evo", upstream_commit = commit, files = manifest.files + sources)))
        return locked
    }

    @Test fun offlineGradleTaskRechecksLockedEvoAndRepairsChangedOutputs() {
        val (_, dependencies) = fixture()
        val project = evoProject(dependencies)
        val locked = lockedEvoFixture()
        fun runner() = fixtureRunner(project)
            .withArguments("prepareRimeSdk", "--offline", "--max-workers=1",
                "-PreleaseEvoSdkDir=${locked.absolutePath}")
        assertEquals(TaskOutcome.SUCCESS, runner().build().task(":prepareRimeSdk")!!.outcome)
        assertEquals(TaskOutcome.UP_TO_DATE, runner().build().task(":prepareRimeSdk")!!.outcome)
        val output = File(project, "native/rime-sdk/librime/x86_64/lib/librime.a")
        val original = output.readText()
        output.writeText("damaged")
        assertEquals(TaskOutcome.SUCCESS, runner().build().task(":prepareRimeSdk")!!.outcome)
        assertEquals(original, output.readText())
        val packaged = Json.decodeFromString<RimeSdkManifest>(File(project, "native/rime-sdk/sdk-manifest.json").readText())
        assertFalse(packaged.development)
        assertEquals("evo", packaged.engine_family)
        File(project, "native/evo-release.lock.json").writeText(Json.encodeToString(
            evoLock.copy(octagram_commit = "7".repeat(40))))
        assertTrue(runner().buildAndFail().output.contains("Invalid release EVO provenance"))
        assertEquals(original, output.readText())
    }

    @Test fun ciSnapshotOverridesReferenceWithoutResolvingAgain() {
        val (_, dependencies) = fixture()
        val project = evoProject(dependencies)
        val locked = lockedEvoFixture()
        val reference = File(project, "native/evo-release.lock.json")
        reference.writeText(Json.encodeToString(evoLock.copy(commit = upstream)))
        fun runner(snapshot: String, vararg extra: String) =
            fixtureRunner(project, mapOf("EVO_SOURCE_SNAPSHOT" to snapshot))
                .withArguments("prepareRimeSdk", "--max-workers=1", "-PreleaseEvoSdkDir=${locked.absolutePath}", *extra)
        val compact = Json.encodeToString(evoLock)
        assertEquals(TaskOutcome.SUCCESS, runner(compact).build().task(":prepareRimeSdk")!!.outcome)
        val pretty = compact.replace(",", ",\n  ")
        assertEquals(TaskOutcome.UP_TO_DATE, runner(pretty).build().task(":prepareRimeSdk")!!.outcome)
        assertTrue(runner("").buildAndFail().output.contains("Empty EVO source snapshot"))
        assertTrue(runner(compact, "-PevoSourceLock=${reference.absolutePath}").buildAndFail()
            .output.contains("Choose one EVO source snapshot"))
        assertTrue(runner(compact.replace("amzxyz/", "other/")).buildAndFail().output.contains("Unexpected EVO repository"))
        assertEquals(compact, File(project, "native/rime-sdk/evo-release.lock.json").readText())
    }

    @Test fun offlineSdkBuiltBeforeSnapshotsRetainsItsVerifiedSources() {
        val (_, dependencies) = fixture()
        val project = evoProject(dependencies)
        val reference = File(project, "native/evo-release.lock.json")
        reference.appendText("\n")
        val runner = fixtureRunner(project).withArguments("prepareRimeSdk", "--offline", "--max-workers=1",
            "-PreleaseEvoSdkDir=${lockedEvoFixture().absolutePath}")
        runner.build()
        val generated = File(project, "native/rime-sdk")
        val record = File(generated, ".locked-evo-build-inputs")
        val snapshot = File(generated, "evo-release.lock.json")
        record.writeText(record.readText().replace(RimeSdkArchive.sha256(snapshot), RimeSdkArchive.sha256(reference)))
        assertTrue(snapshot.delete())
        fixtureRunner(project).withArguments("prepareRimeSdk", "--offline", "--max-workers=1").build()
        assertEquals(evoLock, Json.decodeFromString<EvoReleaseLock>(snapshot.readText()))
    }

    @Test fun offlineGradleTaskReusesVerifiedDefaultSourceBuild() {
        val (archive, dependencies) = fixture()
        val project = evoProject(dependencies)
        val resolver = File(project, "tools/resolve_evo_sources.py")
        resolver.writeText("print('${Json.encodeToString(evoLock)}')")
        File(project, "native/evo-release.lock.json").writeText(Json.encodeToString(evoLock.copy(commit = upstream)))
        val cache = File(project, "dependency-cache").apply { mkdir() }
        val cached = archive.copyTo(File(cache, "${dependencies.sha256}.zip"))
        lockedEvoFixture().copyRecursively(File(project, "fixture-sdk"))
        File(project, "build.gradle").appendText("\ntasks.named('prepareRimeSdk') { cacheDirectory.set(layout.projectDirectory.dir('dependency-cache')) }")
        File(project, "tools/prepare-evo-sdk.py").writeText("""
            from pathlib import Path
            import shutil
            import sys
            root = Path(__file__).resolve().parent.parent
            with (root / "builder-invocations").open("a") as invocations:
                invocations.write("build\n")
            shutil.copytree(root / "fixture-sdk", sys.argv[sys.argv.index("--output") + 1])
        """.trimIndent())
        fun runner(vararg extra: String) = fixtureRunner(project)
            .withArguments(listOf("prepareRimeSdk", "--max-workers=1") + extra)
        assertEquals(TaskOutcome.SUCCESS, runner().build().task(":prepareRimeSdk")!!.outcome)
        val snapshot = File(project, "native/rime-sdk/evo-release.lock.json")
        assertEquals(evoLock, Json.decodeFromString<EvoReleaseLock>(snapshot.readText()))
        assertEquals(TaskOutcome.UP_TO_DATE, runner().build().task(":prepareRimeSdk")!!.outcome)
        resolver.writeText("print('${Json.encodeToString(evoLock.copy(lua_commit = "7".repeat(40)))}')")
        assertTrue(runner().buildAndFail().output.contains("Invalid release EVO provenance"))
        assertEquals(evoLock, Json.decodeFromString<EvoReleaseLock>(snapshot.readText()))
        resolver.writeText("raise AssertionError('unexpected online resolution')")
        assertTrue(cached.delete())
        val offline = runner("--offline").build()
        assertEquals(TaskOutcome.SUCCESS, offline.task(":prepareRimeSdk")!!.outcome)
        assertTrue(offline.output.contains("Reusing the verified EVO SDK"))
        val shared = File(project, "same-run-sdk")
        File(project, "native/rime-sdk").copyRecursively(shared)
        val reuse = "-PreleaseEvoSdkDir=${shared.absolutePath}"
        val explicit = "-PevoSourceLock=${File(shared, snapshot.name).absolutePath}"
        assertTrue(runner(reuse).buildAndFail().output.contains("The source build inputs have changed"))
        assertEquals(TaskOutcome.SUCCESS, runner(reuse, explicit).build().task(":prepareRimeSdk")!!.outcome)
        val inputs = File(shared, ".locked-evo-build-inputs")
        val originalInputs = inputs.readText()
        inputs.writeText("another recipe")
        assertTrue(runner(reuse, explicit).buildAndFail().output.contains("The source build inputs have changed"))
        inputs.writeText(originalInputs)
        assertEquals(TaskOutcome.SUCCESS, runner(reuse, explicit, "--rerun-tasks").build().task(":prepareRimeSdk")!!.outcome)
        val output = File(project, "native/rime-sdk/librime/x86_64/lib/librime.a")
        val original = output.readText()
        output.writeText("damaged")
        assertTrue(runner("--offline").buildAndFail().output.contains("SDK file checksum mismatch"))
        output.writeText(original)
        val recipe = File(project, "tools/build-evo-sdk.py")
        recipe.appendText("\n# Changed recipe")
        assertTrue(runner("--offline").buildAndFail().output.contains("The source build inputs have changed"))
        assertEquals(listOf("build", "build"), File(project, "builder-invocations").readLines())
    }

    @Test fun developmentSdkRequiresAnExplicitMarkerAndChecksItsFiles() {
        val (archive, lock) = fixture()
        val source = temporary.newFolder()
        RimeSdkArchive.extract(archive, source, lock)
        assertThrows(IllegalArgumentException::class.java) {
            RimeSdkArchive.copyDevelopment(source, temporary.newFolder(), listOf("arm64-v8a"))
        }
        val development = developmentFixture()
        File(development, "lua/arm64-v8a/lib/liblua_static.a").writeText("corrupted")
        assertThrows(IllegalArgumentException::class.java) {
            RimeSdkArchive.copyDevelopment(development, temporary.newFolder(), listOf("arm64-v8a"))
        }
    }

    @Test fun developmentSdkRetainsSourceTreeForApkMetadata() {
        val source = developmentFixture()
        val file = File(source, "sdk-manifest.json")
        val manifest = Json.decodeFromString<RimeSdkManifest>(file.readText())
        val output = temporary.newFolder()
        RimeSdkArchive.copyDevelopment(source, output, listOf("arm64-v8a"))
        val copied = Json.decodeFromString<RimeSdkManifest>(File(output, "sdk-manifest.json").readText())
        assertEquals("4".repeat(40), copied.source_tree)
        assertEquals(commit, copied.librime_commit)
        assertTrue(copied.development)
        assertEquals(manifest.files, copied.files)
    }

    @Test fun aSingleAbiDevelopmentSdkDoesNotPretendToContainOtherAbis() {
        val source = developmentFixture()
        val file = File(source, "sdk-manifest.json")
        val manifest = Json.decodeFromString<RimeSdkManifest>(file.readText())
        val files = manifest.files.filterKeys { it.contains("/arm64-v8a/") || it.startsWith("opencc/data/") || it.startsWith("licenses/") }
        file.writeText(Json.encodeToString(manifest.copy(abis = listOf("arm64-v8a"), files = files)))
        val output = temporary.newFolder()
        RimeSdkArchive.copyDevelopment(source, output, listOf("arm64-v8a"))
        assertTrue(File(output, "librime/arm64-v8a/lib/librime.a").isFile)
        assertFalse(File(output, "librime/x86_64/lib/librime.a").exists())
        assertThrows(IllegalArgumentException::class.java) {
            RimeSdkArchive.copyDevelopment(source, temporary.newFolder(), listOf("x86_64"))
        }
    }

    @Test fun evoSdkUsesTheLoggingBackendDeclaredInItsManifest() {
        val source = developmentFixture()
        val file = File(source, "sdk-manifest.json")
        val legacy = Json.decodeFromString<RimeSdkManifest>(file.readText()).copy(engine_family = "evo")
        val abi = "arm64-v8a"
        val archive = "spdlog/$abi/lib/libspdlog.a"
        val legacyOutput = temporary.newFolder()
        file.writeText(Json.encodeToString(legacy))
        RimeSdkArchive.copyDevelopment(source, legacyOutput, listOf(abi))
        assertTrue(File(legacyOutput, archive).isFile)

        val withoutSpdlog = legacy.copy(files = legacy.files.filterKeys { !it.startsWith("spdlog/") })
        file.writeText(Json.encodeToString(withoutSpdlog))
        assertThrows(IllegalArgumentException::class.java) {
            RimeSdkArchive.copyDevelopment(source, temporary.newFolder(), listOf(abi))
        }

        val builtinOutput = temporary.newFolder()
        file.writeText(Json.encodeToString(withoutSpdlog.copy(logging_backend = "builtin")))
        RimeSdkArchive.copyDevelopment(source, builtinOutput, listOf(abi))
        assertTrue(File(builtinOutput, "librime/$abi/lib/librime.a").isFile)
        assertFalse(File(builtinOutput, archive).exists())
    }

    @Test fun aLocalSdkCannotRunAReleaseTask() {
        val (_, lock) = fixture()
        val project = temporary.newFolder()
        File(project, "settings.gradle").writeText("rootProject.name = 'local-sdk-release-guard'")
        File(project, "build.gradle").writeText("""
            plugins { id 'org.fcitx.fcitx5.android.rime-sdk' }
            tasks.register('assembleRelease') { dependsOn 'prepareRimeSdk' }
        """.trimIndent())
        File(project, "native/rime-sdk.lock.json").apply { parentFile.mkdirs(); writeText(Json.encodeToString(lock)) }
        val result = fixtureRunner(project)
            .withArguments("assembleRelease", "--offline", "--max-workers=1", "-PlocalRimeSdkDir=${developmentFixture().absolutePath}")
            .buildAndFail()
        assertTrue(result.output.contains("restricted to Debug"))
        assertFalse(File(project, "native/rime-sdk").exists())
    }
}
