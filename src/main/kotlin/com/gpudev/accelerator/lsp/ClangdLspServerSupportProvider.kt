/*
 * Copyright (c) 2026 Jakub Jirák.
 * Licensed under the Apache License, Version 2.0. See LICENSE for details.
 */
// 2026.x renamed the LSP API (LspServer* -> LspClient*) and deprecated the old names. The new names
// do not exist in 2025.3 (pluginSinceBuild), so the deprecated ones are used on purpose.
@file:Suppress("DEPRECATION")

package com.gpudev.accelerator.lsp

import com.gpudev.accelerator.settings.GpuDevSettings
import com.gpudev.accelerator.tools.GpuToolchain
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.notification.NotificationAction
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Key
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.lsp.api.LspServerManager
import com.intellij.platform.lsp.api.LspServerState
import com.intellij.platform.lsp.api.LspServerSupportProvider
import com.intellij.platform.lsp.api.ProjectWideLspServerDescriptor

/**
 * Starts clangd for CUDA sources, giving go to declaration, find usages, hover and
 * semantic diagnostics through the IDE's built-in LSP client.
 */
class ClangdLspServerSupportProvider : LspServerSupportProvider {

    override fun fileOpened(
        project: Project,
        file: VirtualFile,
        serverStarter: LspServerSupportProvider.LspServerStarter,
    ) {
        if (!ClangdConfig.isCudaFile(file.extension)) return
        val settings = GpuDevSettings.getInstance().state
        if (!settings.clangdEnabled) return
        val clangd = resolveClangd()
        if (clangd == null) {
            notifyMissingOnce(project)
            return
        }
        serverStarter.ensureServerStarted(ClangdLspServerDescriptor(project, clangd))
    }

    private fun notifyMissingOnce(project: Project) {
        if (project.getUserData(MISSING_NOTIFIED) == true) return
        project.putUserData(MISSING_NOTIFIED, true)
        NotificationGroupManager.getInstance()
            .getNotificationGroup("GPU Dev Accelerator")
            .createNotification(
                "clangd not found",
                "Install clangd (e.g. <code>apt install clangd</code>, <code>brew install llvm</code>) " +
                    "or set its path to enable go to declaration and find usages in CUDA files.",
                NotificationType.INFORMATION,
            )
            .addAction(NotificationAction.createSimpleExpiring("Open settings") {
                ShowSettingsUtil.getInstance().showSettingsDialog(project, "GPU Dev Accelerator")
            })
            .notify(project)
    }

    companion object {
        private val MISSING_NOTIFIED = Key.create<Boolean>("gpudev.clangd.missingNotified")

        fun resolveClangd(): String? = GpuToolchain.resolve(GpuDevSettings.getInstance().state.clangdPath, "clangd")

        /** True when a clangd server is running for [project]; catalog completion then stays out of the way. */
        fun isRunning(project: Project): Boolean =
            LspServerManager.getInstance(project)
                .getServersForProvider(ClangdLspServerSupportProvider::class.java)
                .any { it.state == LspServerState.Running }
    }
}

class ClangdLspServerDescriptor(project: Project, private val clangdPath: String) :
    ProjectWideLspServerDescriptor(project, "clangd (CUDA)") {

    override fun isSupportedFile(file: VirtualFile): Boolean = ClangdConfig.isCudaFile(file.extension)

    override fun getLanguageId(file: VirtualFile): String = "cuda-cpp"

    override fun createCommandLine(): GeneralCommandLine {
        val settings = GpuDevSettings.getInstance().state
        return GeneralCommandLine(listOf(clangdPath) + ClangdConfig.arguments(settings.clangdArgs))
            .withWorkDirectory(project.basePath)
            .withCharset(Charsets.UTF_8)
    }

    /** clangd-specific: flags for files without a compile_commands.json entry. */
    override fun createInitializationOptions(): Any {
        val settings = GpuDevSettings.getInstance().state
        val cudaPath = ClangdConfig.detectCudaPath(System.getenv(), GpuToolchain.nvcc())
        val flags = ClangdConfig.fallbackFlags(cudaPath, settings.gpuArch, ClangdConfig.cudaVersion(cudaPath))
        return mapOf("fallbackFlags" to flags)
    }
}
