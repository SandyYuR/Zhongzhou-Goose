/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.data

import org.apache.commons.compress.archivers.zip.ZipFile
import org.fcitx.directrime.ProfileArchive
import org.fcitx.fcitx5.android.utils.FilePathGuard
import org.fcitx.fcitx5.android.utils.FileUtil
import org.fcitx.fcitx5.android.utils.singleTopLevelDirectory
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.Locale

/** Adds source files without importing a machine's profile or selecting any schemas. */
internal class RimeSchemeAddition(
    private val archive: File,
    private val user: File,
    private val expected: String,
    private val shared: File? = null,
) {
    data class Plan(
        val added: List<String>,
        val kept: List<String>,
        val excluded: List<String>,
        val signature: String,
    ) {
        val hasNewSchema = added.any(::isSchema)
    }

    private var job: File? = null
    private var schemas = emptyList<String>()

    /** Called by runStaged on an interruptible IO worker. */
    fun stage(): PreparedRimeInstall {
        val plan = preview(archive, user, shared)
        require(plan.signature == expected) { "压缩包或工作目录内容已改变，请重新确认导入清单" }
        require(plan.hasNewSchema) { "当前工作目录没有可新增的方案，已跳过其余文件" }
        val folder = Files.createTempDirectory(archive.parentFile!!.toPath(), "scheme-").toFile()
        job = folder
        val payload = File(folder, "payload")
        archive.inputStream().buffered().use { ProfileArchive.extract(it, payload, schemaPack = true) }
        val incoming = plan.added.toHashSet()
        // Match local ZIP headers against the central directory used to show the plan.
        val remaining = (plan.added + plan.kept + plan.excluded).toHashSet()
        for (file in payload.walkTopDown().onFail { _, error -> throw error }.filter(File::isFile)) {
            checkInterrupted()
            val path = file.relativeTo(payload).invariantSeparatorsPath
            require(remaining.remove(path)) { "压缩包目录与内容不符：$path" }
            if (path !in incoming) check(file.delete()) { "无法排除受保护的文件：$path" }
        }
        require(remaining.isEmpty()) { "压缩包缺少清单中的文件" }
        schemas = plan.added.filter(::isSchema).map { it.removeSuffix(SCHEMA_SUFFIX) }
        return PreparedRimeInstall(user, payload, RimeInstallPolicy.SCHEME_ADDITION, additionShared = shared, validateAfterRecovery = {
            val staged = payload.walkTopDown().onFail { _, error -> throw error }.filter(File::isFile)
                .map { it.relativeTo(payload).invariantSeparatorsPath }.toSet()
            require(staged == incoming) { "暂存的方案清单已改变，请重新导入" }
            val protected = RimeResourceImports.protectedPaths(user)
            for (path in plan.added) {
                require(path !in protected && !alreadyPresent(user, shared, path)) { "目标文件已存在或受保护：$path" }
            }
            for (path in plan.kept) {
                require(alreadyPresent(user, shared, path)) { "已有文件已变化：$path" }
            }
        })
    }

    fun verifyDeployment(selection: String, degraded: Boolean, deploySchema: (String) -> Boolean) {
        check(!degraded) { "部分方案部署失败，已取消添加，请查看实时日志" }
        val available = selection.lineSequence().mapNotNull { line ->
            val fields = line.split('\t', limit = 3)
            if (fields.size == 3 && (fields[0] == "0" || fields[0] == "1")) fields[1] else null
        }.toSet()
        schemas.forEach { id ->
            check(id in available) { "引擎未识别方案 $id，请检查方案 ID、文件名及依赖" }
            // The selector lists source files. Workspace deployment only compiles enabled dictionaries.
            check(deploySchema(id)) { "方案 $id 编译失败，请检查方案配置和词库依赖" }
        }
    }

    fun discard() {
        job?.let { FileUtil.removeFile(it) }
        job = null
    }

    companion object {
        const val MAX_ARCHIVE_BYTES = 512L * 1024 * 1024
        private const val SCHEMA_SUFFIX = ".schema.yaml"
        private val allowedExtensions = setOf("yaml", "lua", "json", "txt", "tsv", "ocd", "ocd2", "gram", "dlm")
        private val excludedDirectories = setOf(RimeResourceImports.DIRECTORY, "custom", "backup")
        private val global = setOf(
            "default.yaml", "rime.lua", "key_bindings.yaml", "punctuation.yaml", "symbols.yaml",
            "squirrel.yaml", "weasel.yaml", "fcitx5.yaml", "ibus_rime.yaml", "trime.yaml", "wanxiang_ime.yaml",
            "stroke-filter.tsv", "version.txt"
        )

        private fun checkInterrupted() {
            if (Thread.currentThread().isInterrupted) throw InterruptedException("导入已取消")
        }

        fun isSchema(path: String) = '/' !in path && !path.startsWith('.') && path.endsWith(SCHEMA_SUFFIX)

        fun resource(path: String): Boolean {
            if (!RimeSchemePayload.resource(path) || WanxiangPayload.protected(path)) return false
            val parts = path.lowercase(Locale.ROOT).split('/')
            val name = parts.last()
            return parts.none { it in excludedDirectories } &&
                name !in global && name.substringAfterLast('.', "") in allowedExtensions
        }

        private fun destination(user: File, path: String): File {
            val file = WanxiangPayload.child(user, path)
            require(!file.exists() || file.isFile) { "目标位置已有同名目录：$path" }
            var parent = file.parentFile!!
            while (parent != user) {
                require(!parent.exists() || parent.isDirectory) { "目标目录与现有文件冲突：$path" }
                parent = checkNotNull(parent.parentFile)
            }
            return file
        }

        // A new source would turn the only compiled copy into a disposable cache when
        // DirectRimeDeploymentInputs invalidates source-backed configurations.
        private fun alreadyPresent(user: File, shared: File?, path: String): Boolean =
            destination(user, path).isFile || (isSchema(path) && destination(user, "build/$path").isFile &&
                !hasSharedSource(shared, path))

        fun hasSharedSource(shared: File?, path: String) = shared != null && WanxiangPayload.child(shared, path).isFile

        private fun paths(archive: File): List<String> {
            val files = mutableListOf<String>()
            val top = mutableSetOf<String>()
            val seen = sortedSetOf<String>(String.CASE_INSENSITIVE_ORDER)
            ZipFile.builder().setFile(archive).get().use { zip ->
                for (entry in zip.entries.asSequence()) {
                    checkInterrupted()
                    require(!entry.isUnixSymlink) { "方案包不能包含符号链接：${entry.name}" }
                    require(!entry.name.startsWith('/')) { "无效的绝对路径" }
                    val name = entry.name.split('/').filter { it.isNotEmpty() && it != "." }.joinToString("/")
                    WanxiangPayload.relative(name)
                    require(name.length <= 1024 && name.none(Char::isISOControl)) { "压缩包路径无效" }
                    require(seen.size < WanxiangPayload.MAX_ENTRIES && seen.add(name)) { "压缩包文件过多或路径重复：$name" }
                    top += name.substringBefore('/')
                    if (!entry.isDirectory) files.add(name)
                }
            }
            val wrapper = singleTopLevelDirectory(top, files.any { '/' !in it })
            if (wrapper == null) return files
            // Never turn a lone build/, sync/ or imported-data directory into a source root.
            require(!WanxiangPayload.runtimeState(wrapper) && wrapper.lowercase(Locale.ROOT) !in excludedDirectories) {
                "不能从运行数据或个人配置目录导入方案"
            }
            return files.map { it.removePrefix("$wrapper/") }
        }

        fun preview(archive: File, user: File, shared: File? = null): Plan {
            require(archive.isFile && archive.length() in 1..MAX_ARCHIVE_BYTES && !FilePathGuard.isRedirected(archive)) {
                "临时方案包已失效，请重新选择"
            }
            require(user.isDirectory && user.canRead() && user.canWrite() && !FilePathGuard.isRedirected(user)) {
                "无法读写当前工作目录，请检查存储权限"
            }
            val files = paths(archive)
            require(files.any(::isSchema)) { "压缩包根目录需包含 .schema.yaml 方案源文件" }
            val protected = RimeResourceImports.protectedPaths(user)
            val added = mutableListOf<String>()
            val kept = mutableListOf<String>()
            val excluded = mutableListOf<String>()
            for (path in files) {
                checkInterrupted()
                when {
                    !resource(path) || path in protected -> excluded.add(path)
                    alreadyPresent(user, shared, path) -> kept.add(path)
                    else -> added.add(path)
                }
            }
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update(WanxiangAdvancedFiles.hash(archive, MAX_ARCHIVE_BYTES).toByteArray())
            for (group in listOf(added, kept, excluded)) {
                digest.update(0.toByte())
                group.forEach { digest.update((it + "\n").toByteArray()) }
            }
            return Plan(added, kept, excluded, digest.digest().toHexString())
        }
    }
}
