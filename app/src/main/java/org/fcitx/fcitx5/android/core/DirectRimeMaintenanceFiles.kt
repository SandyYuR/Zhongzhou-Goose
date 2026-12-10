/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.core

import android.content.Context
import kotlinx.serialization.json.Json
import org.fcitx.fcitx5.android.data.PreparedRimeInstall
import org.fcitx.fcitx5.android.data.RimeInstallPolicy
import org.fcitx.fcitx5.android.data.RimeAssistantFiles
import org.fcitx.fcitx5.android.data.RimeResourceImports
import org.fcitx.fcitx5.android.data.WanxiangAdvancedFiles
import org.fcitx.fcitx5.android.data.WanxiangPayload
import org.fcitx.fcitx5.android.data.WanxiangProtection
import org.fcitx.fcitx5.android.data.WanxiangYaml
import org.fcitx.fcitx5.android.ui.main.rimeupdate.RimeSchemeUpdates
import org.fcitx.fcitx5.android.ui.main.wanxiang.WanxiangSelection
import org.fcitx.fcitx5.android.ui.main.wanxiang.WanxiangExtraDictionaries
import org.fcitx.fcitx5.android.ui.main.wanxiang.WanxiangUpdates
import java.util.UUID
import java.io.File
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.io.IOException
import org.fcitx.fcitx5.android.data.RimeProfileRestorePlan

/** Synchronous update preparation performed on the native owner before it is stopped. */
internal object DirectRimeMaintenanceFiles {
    /** The only destructive deployment path. The caller must hold maintenance and stop Rime.
     * No user-supplied relative path and no traversal through symlinks into source/user data. */
    fun clearCompiledResources(user: File, shared: File) {
        val root = user.canonicalFile
        require(root.isDirectory) { "Rime 工作目录不存在" }
        val build = File(root, "build").toPath()
        if (Files.notExists(build, LinkOption.NOFOLLOW_LINKS)) return
        require(Files.isDirectory(build, LinkOption.NOFOLLOW_LINKS)) {
            "build 不是普通目录，已取消清理"
        }
        require(!RimeProfileRestorePlan.overlap(build.toFile(), shared.canonicalFile)) {
            "编译目录与共享数据目录重叠，已取消清理"
        }
        val compiledOnly = requireNotNull(build.toFile().listFiles()) { "无法读取编译目录" }.firstOrNull {
            it.name.endsWith(".schema.yaml") && Files.isRegularFile(it.toPath(), LinkOption.NOFOLLOW_LINKS) &&
                !File(root, it.name).isFile && !File(shared, it.name).isFile
        }
        require(compiledOnly == null) { "${compiledOnly?.name} 只有编译产物，请先补齐方案源文件或使用普通部署" }
        // walkFileTree does not follow symbolic links by default, including dangling links.
        Files.walkFileTree(build, object : SimpleFileVisitor<Path>() {
            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                Files.delete(file)
                return FileVisitResult.CONTINUE
            }

            override fun postVisitDirectory(dir: Path, error: IOException?): FileVisitResult {
                if (error != null) throw error
                Files.delete(dir)
                return FileVisitResult.CONTINUE
            }
        })
    }

    fun prepareSettings(
        context: Context,
        directConfig: DirectRimeConfig,
        raw: RawConfig,
    ): PreparedRimeInstall {
        val id = UUID.fromString(raw.findByName("RequestId")!!.value)
        val job = WanxiangPayload.child(context.noBackupFilesDir.canonicalFile, "wanxiang-settings/$id")
        val planFile = WanxiangPayload.child(job, "plan.json")
        require(planFile.isFile && planFile.length() <= 256 * 1024)
        val plan = Json.decodeFromString<WanxiangAdvancedFiles.Plan>(planFile.readText())
        directConfig.requireUpdateTarget(plan.profile, plan.path)
        WanxiangAdvancedFiles.verify(directConfig.user, plan.expected)
        val payload = WanxiangPayload.child(job, "payload")
        payload.listFiles().orEmpty().forEach { file ->
            require(WanxiangAdvancedFiles.writable(file.name) && plan.expected.containsKey(file.name))
            require(
                WanxiangPayload.child(payload.canonicalFile, file.name) == file.absoluteFile &&
                    file.isFile && file.length() <= WanxiangYaml.MAX_TEXT,
            )
            if (!file.name.endsWith(".dict.yaml")) WanxiangYaml().document(file.readText())
        }
        return PreparedRimeInstall(directConfig.user, payload, RimeInstallPolicy.SETTINGS)
    }

    fun prepareAssistant(
        context: Context,
        directConfig: DirectRimeConfig,
        raw: RawConfig,
    ): PreparedRimeInstall {
        val id = UUID.fromString(raw.findByName("RequestId")!!.value)
        val job = WanxiangPayload.child(context.noBackupFilesDir.canonicalFile, "rime-assistant/$id")
        val plan = RimeAssistantFiles.readPlan(job)
        directConfig.requireUpdateTarget(plan.target.profile, plan.target.path)
        val payload = RimeAssistantFiles.validatedPayload(job, directConfig.user, plan)
        val source = RimeAssistantFiles.capture(plan.target)
        require(source.expected == plan.expected.filterValues { it != null })
        val completed = RimeAssistantFiles.saveCompletion(id, source, plan)
        return PreparedRimeInstall(
            directConfig.user, payload, RimeInstallPolicy.CUSTOM_UPDATE,
            validateAfterRecovery = {
                directConfig.requireUpdateTarget(plan.target.profile, plan.target.path)
                RimeAssistantFiles.validatedPayload(job, directConfig.user, plan)
            },
            onInstalled = completed,
        )
    }

    fun prepareAssistantUndo(
        context: Context,
        directConfig: DirectRimeConfig,
        raw: RawConfig,
    ): PreparedRimeInstall {
        val id = UUID.fromString(raw.findByName("RequestId")!!.value)
        val record = RimeAssistantFiles.takeUndo(id)
        directConfig.requireUpdateTarget(record.target.profile, record.target.path)
        val payload = RimeAssistantFiles.stageUndo(
            WanxiangPayload.child(context.noBackupFilesDir.canonicalFile, "rime-assistant-undo/$id"),
            record, directConfig.user,
        )
        return PreparedRimeInstall(
            directConfig.user, payload, RimeInstallPolicy.CUSTOM_UPDATE,
            validateAfterRecovery = {
                directConfig.requireUpdateTarget(record.target.profile, record.target.path)
                RimeAssistantFiles.validateUndo(payload, record, directConfig.user)
            },
            assistantUndo = record,
            onInstalled = record::completed,
        )
    }

    fun prepareCustomUpdate(
        context: Context,
        directConfig: DirectRimeConfig,
        raw: RawConfig,
    ): PreparedRimeInstall? {
        val id = UUID.fromString(raw.findByName("RequestId")!!.value)
        val request = RimeSchemeUpdates.request(context, id)
        directConfig.requireUpdateTarget(request.target.profile, request.target.path)
        val job = RimeSchemeUpdates.directory(context, id)
        require(WanxiangPayload.child(job, "prepared").isFile) { "更新资源尚未准备完成" }
        val payload = WanxiangPayload.child(job, "payload")
        RimeResourceImports.protectUpdate(payload, directConfig.user)
        if (payload.walkTopDown().none { it.isFile }) return null
        return PreparedRimeInstall(directConfig.user, payload, RimeInstallPolicy.CUSTOM_UPDATE)
    }

    fun prepareWanxiangUpdate(
        context: Context,
        directConfig: DirectRimeConfig,
        raw: RawConfig,
        shared: File = directConfig.user,
    ): PreparedRimeInstall? {
        directConfig.requireUpdateTarget(
            raw.findByName("Profile")!!.value,
            raw.findByName("Path")!!.value,
        )
        val id = UUID.fromString(raw.findByName("RequestId")!!.value)
        val payload = WanxiangPayload.child(
            context.noBackupFilesDir.canonicalFile,
            "wanxiang-updates/$id/payload",
        )
        val selection = WanxiangUpdates.jobSelection(context, id)
        val protection = WanxiangProtection(selection.protection)
        protection.filter(payload, directConfig.user)
        if (payload.walkTopDown().none { it.isFile }) return null
        // Validate remote payload with the original narrow allowlist before adding
        // locally generated patch/manifest data. User protection still filters downloads.
        payload.walkTopDown().filter(File::isFile).forEach {
            require(WanxiangPayload.resource(it.relativeTo(payload).invariantSeparatorsPath, allowOverrides = true))
        }
        if (selection.scheme == WanxiangSelection.Scheme.PRO)
            WanxiangExtraDictionaries.verifyAuxiliary(payload.parentFile!!, payload, directConfig.user)
        val mount = if (selection.scheme == WanxiangSelection.Scheme.EVO && selection.autoMountExtras == true)
            RimeResourceImports.prepareWanxiangExtras(directConfig.user, shared, payload, selection.extraDictionaries, protection)
            else null
        return PreparedRimeInstall(directConfig.user, payload,
            if (mount == null) RimeInstallPolicy.WANXIANG_UPDATE else RimeInstallPolicy.CUSTOM_UPDATE,
            extraMount = mount)
    }
}
