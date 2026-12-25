/* SPDX-License-Identifier: LGPL-2.1-or-later */
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.gradle.api.DefaultTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.ListProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.register
import java.io.File
import java.net.URI
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import java.util.zip.ZipFile

@Serializable
internal data class RimeSdkLock(
    val schema_version: Int,
    val repository: String,
    val tag: String,
    val asset: String,
    val sha256: String,
    val librime_commit: String,
    val upstream_commit: String,
    val abis: List<String>
) {
    fun validate() {
        require(schema_version == 1) { "Unsupported Rime SDK lock version" }
        require(repository.matches(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")))
        require(tag.matches(Regex("android-sdk-[A-Za-z0-9_.-]+")))
        require(asset == "rime-android-sdk.zip")
        require(sha256.matches(Regex("[0-9a-f]{64}")))
        require(listOf(librime_commit, upstream_commit).all { it.matches(Regex("[0-9a-f]{40}")) })
        require(abis == listOf("arm64-v8a", "x86_64"))
    }

    val url get() = "https://github.com/$repository/releases/download/$tag/$asset"
}

@Serializable
internal data class RimeSdkManifest(
    val schema_version: Int,
    val librime_commit: String,
    val upstream_commit: String,
    val abis: List<String>,
    val sources_lock_sha256: String,
    val files: Map<String, String>,
    val development: Boolean = false,
    val source_tree: String? = null,
    val engine_family: String? = null,
    val logging_backend: String? = null
)

@Serializable
internal data class EvoReleaseLock(
    val repository: String,
    val commit: String,
    val lua_repository: String,
    val lua_commit: String,
    val octagram_repository: String,
    val octagram_commit: String
) {
    fun validate() {
        require(repository == "amzxyz/librime-evo" &&
            lua_repository == "amzxyz/librime-evo-lua" &&
            octagram_repository == "amzxyz/librime-evo-octagram") { "Unexpected EVO repository" }
        require(listOf(commit, lua_commit, octagram_commit).all { it.matches(Regex("[0-9a-f]{40}")) })
    }

    fun validateSdk(source: File, manifest: RimeSdkManifest, requiredAbis: List<String>) {
        validate()
        require(manifest.engine_family == "evo" && manifest.librime_commit == commit &&
            manifest.upstream_commit == commit && manifest.abis.containsAll(requiredAbis)) {
            "Release SDK does not match the locked EVO revision or requested ABIs"
        }
        for (abi in requiredAbis) {
            val provenance = Json.parseToJsonElement(
                File(source, "librime/$abi/share/rime/source-manifest.json").readText()
            ).jsonObject
            val expected = mapOf("librime_repository" to repository, "librime_commit" to commit,
                "source_tree" to manifest.source_tree, "lua_commit" to lua_commit,
                "octagram_commit" to octagram_commit, "abi" to abi, "link_smoke_test" to "passed")
            require(expected.all { (key, value) -> value != null &&
                provenance[key]?.jsonPrimitive?.content == value }) { "Invalid release EVO provenance for $abi" }
        }
    }
}

internal object RimeSdkArchive {
    private val libraries = mapOf(
        "librime" to "librime.a", "spdlog" to "libspdlog.a", "leveldb" to "libleveldb.a",
        "lua" to "liblua_static.a", "marisa" to "libmarisa.a", "opencc" to "libopencc.a",
        "yaml-cpp" to "libyaml-cpp.a"
    )

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(65536)
            while (true) {
                val length = input.read(buffer)
                if (length < 0) break
                digest.update(buffer, 0, length)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun extract(archive: File, destination: File, lock: RimeSdkLock) {
        lock.validate()
        require(sha256(archive) == lock.sha256) { "Rime SDK archive checksum mismatch" }
        ZipFile(archive).use { zip ->
            val entries = zip.entries().asSequence().toList()
            val names = entries.map { it.name }
            require(names.size == names.toSet().size) { "Duplicate SDK file" }
            require(names.all { name ->
                '\\' !in name && ':' !in name && name.split('/').all { it.isNotEmpty() && it != "." && it != ".." }
            }) { "Invalid SDK path" }
            val manifestEntry = zip.getEntry("sdk-manifest.json") ?: error("Missing SDK manifest")
            val manifest = zip.getInputStream(manifestEntry).use {
                Json.decodeFromString<RimeSdkManifest>(it.reader().readText())
            }
            require(!manifest.development) { "A development SDK cannot replace a pinned release" }
            require(manifest.schema_version == 1 && manifest.librime_commit == lock.librime_commit &&
                manifest.upstream_commit == lock.upstream_commit && manifest.abis.containsAll(lock.abis)) {
                "Rime SDK source/version does not match the lock"
            }
            require(names.toSet() == manifest.files.keys + "sdk-manifest.json") { "SDK file list mismatch" }
            require(manifest.files.keys.all { it.substringBefore('/') in libraries.keys + "licenses" }) {
                "Unexpected SDK component"
            }
            for (abi in lock.abis) {
                for ((library, filename) in libraries) {
                    require("$library/$abi/lib/$filename" in manifest.files) { "Missing $abi/$filename" }
                }
                require("librime/$abi/include/rime_api.h" in manifest.files)
                require("librime/$abi/share/rime/source-manifest.json" in manifest.files)
            }
            require("opencc/data/s2t.json" in manifest.files && "licenses/librime-LICENSE" in manifest.files)
            destination.mkdirs()
            val selectedAbis = lock.abis.toSet()
            for (entry in entries) {
                require(!entry.isDirectory) { "Unexpected SDK directory entry" }
                val parts = entry.name.split('/')
                if (parts.size >= 3 && parts[0] in libraries.keys && parts[1] in manifest.abis && parts[1] !in selectedAbis)
                    continue
                val target = File(destination, entry.name)
                target.parentFile.mkdirs()
                zip.getInputStream(entry).use { input -> target.outputStream().use { input.copyTo(it) } }
                if (entry.name != "sdk-manifest.json") {
                    require(sha256(target) == manifest.files[entry.name]) { "SDK file checksum mismatch: ${entry.name}" }
                }
            }
            // 清单必须只描述实际提取的文件，否则宿主机编译会按 abis[0] 去找已被筛掉的 32 位头文件。
            val keptFiles = manifest.files.filterKeys { name ->
                val parts = name.split('/')
                !(parts.size >= 3 && parts[0] in libraries.keys && parts[1] in manifest.abis && parts[1] !in selectedAbis)
            }
            File(destination, "sdk-manifest.json").writeText(
                Json.encodeToString(manifest.copy(abis = lock.abis, files = keptFiles))
            )
        }
    }

    fun copyDevelopment(source: File, destination: File, requiredAbis: List<String>): RimeSdkManifest =
        verifyDirectory(source, requiredAbis, development = true, destination = destination)

    fun verifyDirectory(
        source: File,
        requiredAbis: List<String>,
        development: Boolean,
        destination: File? = null
    ): RimeSdkManifest {
        val root = source.toPath().toRealPath()
        val manifestFile = File(source, "sdk-manifest.json")
        val manifest = Json.decodeFromString<RimeSdkManifest>(manifestFile.readText())
        require(manifest.schema_version == 1 && manifest.development == development &&
            manifest.source_tree?.matches(Regex("[0-9a-f]{40}")) == true &&
            listOf(manifest.librime_commit, manifest.upstream_commit).all { it.matches(Regex("[0-9a-f]{40}")) } &&
            manifest.sources_lock_sha256.matches(Regex("[0-9a-f]{64}"))) { "Invalid SDK provenance" }
        require(manifest.abis.isNotEmpty() && manifest.abis.distinct() == manifest.abis &&
            manifest.abis.all { it in Versions.supportedABIs } && manifest.abis.containsAll(requiredAbis)) {
            "SDK does not contain the requested ABIs: $requiredAbis"
        }
        for (name in manifest.files.keys) {
            require('\\' !in name && ':' !in name && name.split('/').all { it.isNotEmpty() && it != "." && it != ".." }) {
                "Invalid SDK path"
            }
            require(name.substringBefore('/') in libraries.keys + "licenses") { "Unexpected SDK component" }
        }
        require(manifest.engine_family == null || manifest.engine_family == "evo")
        val builtinLogging = manifest.logging_backend == "builtin"
        require(manifest.logging_backend == null || manifest.logging_backend == "spdlog" ||
            (builtinLogging && manifest.engine_family == "evo")) {
            "Unsupported SDK logging backend"
        }
        if (builtinLogging) {
            require(manifest.files.keys.none { it.startsWith("spdlog/") }) {
                "SDK with built-in logging contains spdlog"
            }
        }
        val engineLibraries = if (manifest.engine_family == "evo")
            libraries - setOf("lua", "opencc") else libraries
        val requiredLibraries = if (builtinLogging) engineLibraries - "spdlog" else engineLibraries
        for (abi in manifest.abis) {
            for ((library, filename) in requiredLibraries) require("$library/$abi/lib/$filename" in manifest.files)
            require("librime/$abi/include/rime_api.h" in manifest.files)
            require("librime/$abi/share/rime/source-manifest.json" in manifest.files)
        }
        require("opencc/data/s2t.json" in manifest.files && "licenses/librime-LICENSE" in manifest.files)
        for ((name, digest) in manifest.files) {
            val input = File(source, name)
            require(input.toPath().toRealPath().startsWith(root)) { "SDK link escapes its directory" }
            val verified = if (destination == null) input else File(destination, name).also { output ->
                output.parentFile.mkdirs()
                input.inputStream().use { stream -> output.outputStream().use { stream.copyTo(it) } }
            }
            require(sha256(verified) == digest) { "SDK file checksum mismatch: $name" }
        }
        // Serialize the manifest that was validated, even if the producer updates its directory.
        destination?.resolve("sdk-manifest.json")?.writeText(Json.encodeToString(manifest))
        return manifest
    }
}

abstract class PrepareRimeSdkTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val lockFile: RegularFileProperty

    @get:OutputDirectory
    abstract val sdkDirectory: DirectoryProperty

    @get:Internal
    abstract val cacheDirectory: DirectoryProperty

    @get:Input
    abstract val offline: Property<Boolean>

    @get:InputDirectory
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val localSdkDirectory: DirectoryProperty

    @get:Input
    abstract val evoSources: Property<String>

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val referenceLock: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val evoBuilder: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val evoRecipe: RegularFileProperty

    @get:Input
    abstract val verifyLocalEvo: Property<Boolean>

    @get:Input
    abstract val requiredAbis: ListProperty<String>

    @get:Input
    val minimumAndroidApi: Int
        get() = Versions.minSdk

    @TaskAction
    fun prepare() {
        val lock = Json.decodeFromString<RimeSdkLock>(lockFile.get().asFile.readText())
        lock.validate()
        val snapshot = evoSources.get()
        val evoLock = Json.decodeFromString<EvoReleaseLock>(snapshot)
        evoLock.validate()
        val destination = sdkDirectory.get().asFile
        val abis = requiredAbis.get()
        destination.parentFile.mkdirs()
        // Serialize with other Gradle processes sharing this generated SDK.
        FileChannel.open(File(destination.parentFile, ".rime-sdk.lock").toPath(),
            StandardOpenOption.CREATE, StandardOpenOption.WRITE).use { channel ->
            channel.lock().use {
                // The builder and the seal must use exactly the snapshot Gradle fingerprinted.
                val sourceLock = temporaryDir.resolve("evo-release.lock.json").apply { writeText(snapshot) }
                fun fingerprint(sources: File) = listOf(lockFile.get().asFile, sources, evoBuilder.get().asFile, evoRecipe.get().asFile)
                    .joinToString("\n", prefix = "$minimumAndroidApi\n") { RimeSdkArchive.sha256(it) }
                val buildInputs = fingerprint(sourceLock)
                val buildRecord = ".locked-evo-build-inputs"
                fun verifyInputs(sdk: File) {
                    val saved = File(sdk, buildRecord).readText()
                    if (saved == buildInputs) return
                    // SDKs built before per-run snapshots hashed the checked-in JSON verbatim.
                    val reference = referenceLock.get().asFile
                    require(saved == fingerprint(reference) && Json.decodeFromString<EvoReleaseLock>(reference.readText()) == evoLock) {
                        "The source build inputs have changed"
                    }
                }
                if (localSdkDirectory.isPresent) {
                    val source = localSdkDirectory.get().asFile
                    require(source.canonicalFile != destination.canonicalFile) { "Local SDK must be separate from generated native/rime-sdk" }
                    val staging = Files.createTempDirectory(destination.parentFile.toPath(), ".rime-sdk-").toFile()
                    try {
                        if (verifyLocalEvo.get() && File(source, buildRecord).isFile) {
                            verifyInputs(source)
                            val manifest = RimeSdkArchive.verifyDirectory(source, abis, development = false, destination = staging)
                            evoLock.validateSdk(staging, manifest, abis)
                        } else {
                            val manifest = RimeSdkArchive.copyDevelopment(source, staging, abis)
                            if (verifyLocalEvo.get()) sealRelease(staging, manifest, evoLock, abis)
                        }
                        if (verifyLocalEvo.get()) {
                            File(staging, buildRecord).writeText(buildInputs)
                            sourceLock.copyTo(staging.resolve(sourceLock.name))
                        }
                        destination.deleteRecursively()
                        Files.move(staging.toPath(), destination.toPath())
                        logger.lifecycle("Prepared verified Rime SDK from $source")
                    } finally {
                        staging.deleteRecursively()
                    }
                    return
                }
                if (offline.get()) {
                    try {
                        verifyInputs(destination)
                        val manifest = RimeSdkArchive.verifyDirectory(destination, abis, development = false)
                        evoLock.validateSdk(destination, manifest, abis)
                        val installedSnapshot = destination.resolve(sourceLock.name)
                        if (!installedSnapshot.isFile || installedSnapshot.readText() != snapshot) {
                            sourceLock.copyTo(installedSnapshot, overwrite = true)
                        }
                    } catch (e: Exception) {
                        throw IllegalStateException(
                            "No verified EVO SDK for $abis. Run prepareRimeSdk online first. ${e.message}", e
                        )
                    }
                    logger.lifecycle("Reusing the verified EVO SDK for $abis")
                    return
                }
                val cache = cacheDirectory.get().asFile.apply { mkdirs() }
                val archive = File(cache, "${lock.sha256}.zip")
                if (!archive.isFile || RimeSdkArchive.sha256(archive) != lock.sha256) {
                    val download = Files.createTempFile(cache.toPath(), "download-", ".zip").toFile()
                    try {
                        logger.lifecycle("Downloading Rime SDK ${lock.tag}")
                        val connection = URI(lock.url).toURL().openConnection().apply {
                            connectTimeout = 30000
                            readTimeout = 120000
                        }
                        connection.getInputStream().use { input -> download.outputStream().use { input.copyTo(it) } }
                        require(RimeSdkArchive.sha256(download) == lock.sha256) { "Downloaded Rime SDK checksum mismatch" }
                        Files.move(download.toPath(), archive.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
                    } finally {
                        download.delete()
                    }
                }
                val staging = Files.createTempDirectory(destination.parentFile.toPath(), ".rime-sdk-").toFile()
                try {
                    RimeSdkArchive.extract(archive, staging, lock)
                    val evo = File(staging, "evo")
                    val command = mutableListOf("python3", evoBuilder.get().asFile.absolutePath,
                        "--lock", sourceLock.absolutePath,
                        "--dependencies", staging.absolutePath, "--output", evo.absolutePath)
                    abis.forEach { command.addAll(listOf("--abi", it)) }
                    val build = ProcessBuilder(command).redirectErrorStream(true).start()
                    build.inputStream.bufferedReader().useLines { lines ->
                        lines.forEach { logger.lifecycle(it) }
                    }
                    check(build.waitFor() == 0) { "Failed to build the locked EVO SDK" }
                    val verified = File(staging, "verified")
                    val manifest = RimeSdkArchive.copyDevelopment(evo, verified, abis)
                    sealRelease(verified, manifest, evoLock, abis)
                    File(verified, buildRecord).writeText(buildInputs)
                    sourceLock.copyTo(verified.resolve(sourceLock.name))
                    destination.deleteRecursively()
                    Files.move(verified.toPath(), destination.toPath())
                } finally {
                    staging.deleteRecursively()
                }
            }
        }
    }

    private fun sealRelease(
        directory: File,
        manifest: RimeSdkManifest,
        lock: EvoReleaseLock,
        abis: List<String>
    ) {
        lock.validateSdk(directory, manifest, abis)
        File(directory, "sdk-manifest.json").writeText(Json.encodeToString(manifest.copy(development = false)))
    }
}

class RimeSdkPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        require(target == target.rootProject) { "Apply rime-sdk only to the root project" }
        val localSdk = target.providers.gradleProperty("localRimeSdkDir")
        val lockedSdk = target.providers.gradleProperty("releaseEvoSdkDir")
        val explicitLock = target.providers.gradleProperty("evoSourceLock")
        val ciSnapshot = target.providers.environmentVariable("EVO_SOURCE_SNAPSHOT")
        require(!localSdk.isPresent || !lockedSdk.isPresent) { "Choose one Rime SDK source" }
        require(!explicitLock.isPresent || !ciSnapshot.isPresent) { "Choose one EVO source snapshot" }
        require(!localSdk.isPresent || (!explicitLock.isPresent && !ciSnapshot.isPresent)) {
            "A development SDK cannot be used with an EVO source snapshot"
        }
        target.gradle.taskGraph.whenReady {
            check(!localSdk.isPresent || allTasks.none { it.name.contains("Release", ignoreCase = true) }) {
                "localRimeSdkDir is restricted to Debug builds; release builds must use the pinned SDK"
            }
        }
        target.tasks.register<PrepareRimeSdkTask>("prepareRimeSdk") {
            group = "build setup"
            description = "Build and verify the locked Android EVO SDK"
            lockFile.set(target.layout.projectDirectory.file("native/rime-sdk.lock.json"))
            sdkDirectory.set(target.layout.projectDirectory.dir("native/rime-sdk"))
            cacheDirectory.set(File(target.gradle.gradleUserHomeDir, "caches/rime-sdk"))
            offline.set(target.gradle.startParameter.isOffline)
            requiredAbis.set(selectBuildAbis(target.buildAbiOverride, Versions.supportedABIs).toList())
            referenceLock.set(target.layout.projectDirectory.file("native/evo-release.lock.json"))
            val pinned = target.providers.fileContents(referenceLock).asText
            val sources = when {
                ciSnapshot.isPresent -> ciSnapshot
                explicitLock.isPresent -> target.providers.fileContents(target.layout.projectDirectory.file(explicitLock.get())).asText
                localSdk.isPresent || lockedSdk.isPresent -> pinned
                target.gradle.startParameter.isOffline -> target.providers.fileContents(
                    target.layout.projectDirectory.file("native/rime-sdk/evo-release.lock.json")
                ).asText.orElse(pinned)
                else -> target.providers.exec {
                    workingDir(target.projectDir)
                    commandLine("python3", "tools/resolve_evo_sources.py")
                }.standardOutput.asText
            }
            evoSources.set(sources.map { text ->
                require(text.isNotBlank()) { "Empty EVO source snapshot" }
                // Whitespace and field order must not invalidate an otherwise identical SDK seal.
                Json.encodeToString(Json.decodeFromString<EvoReleaseLock>(text))
            })
            evoBuilder.set(target.layout.projectDirectory.file("tools/prepare-evo-sdk.py"))
            evoRecipe.set(target.layout.projectDirectory.file("tools/build-evo-sdk.py"))
            verifyLocalEvo.set(lockedSdk.isPresent)
            localSdk.orElse(lockedSdk).orNull?.let { localSdkDirectory.set(target.file(it)) }
        }
    }
}
