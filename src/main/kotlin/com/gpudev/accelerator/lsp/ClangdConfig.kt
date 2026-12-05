/*
 * Copyright (c) 2026 Jakub Jirák.
 * Licensed under the Apache License, Version 2.0. See LICENSE for details.
 */
package com.gpudev.accelerator.lsp

import java.io.File

/**
 * Pure (IDE-independent) logic for launching clangd on CUDA sources: command-line arguments,
 * fallback compile flags and CUDA toolkit detection. Kept separate so it can be unit tested.
 */
object ClangdConfig {

    private const val FIRST_UNKNOWN_CUDA_VERSION = 13000

    /** Oldest SDK version (known to every clang with CUDA support) that uses __cudaPushCallConfiguration. */
    private const val MODERN_LAUNCH_SDK_VERSION = "9.2"

    val CUDA_EXTENSIONS = setOf("cu", "cuh")

    fun isCudaFile(extension: String?): Boolean = extension?.lowercase() in CUDA_EXTENSIONS

    /** clangd arguments. User-supplied [extraArgs] come last so they can override the defaults. */
    fun arguments(extraArgs: String): List<String> = buildList {
        add("--background-index")
        add("--header-insertion=never")
        addAll(splitArgs(extraArgs))
    }

    /**
     * Flags clangd uses for files that have no entry in compile_commands.json and no `.clangd`
     * config. Without them clangd parses a lone .cu file but cannot find the CUDA headers.
     */
    fun fallbackFlags(cudaPath: String?, gpuArch: String, cudaVersion: Int? = null): List<String> = buildList {
        add("-xcuda")
        if (cudaPath != null) add("--cuda-path=$cudaPath")
        // clang (as of 20) does not know CUDA 13+, treats the SDK as "unknown" and lowers kernel<<<...>>>
        // to the removed cudaConfigureCall API. Pin an SDK version that selects the modern launch API.
        if (cudaVersion != null && cudaVersion >= FIRST_UNKNOWN_CUDA_VERSION) {
            add("-Xclang")
            add("-target-sdk-version=$MODERN_LAUNCH_SDK_VERSION")
        }
        // Newer toolkits are often ahead of the clang that ships with clangd; navigation still works.
        add("--no-cuda-version-check")
        // clangd never generates code, so don't fail when the toolkit has no libdevice (e.g. distro packages).
        add("-nocudalib")
        val arch = gpuArch.trim()
        if (Regex("sm_\\d+[a-z]?").matches(arch)) add("--cuda-gpu-arch=$arch")
    }

    /**
     * Finds a CUDA toolkit root clang can use (it needs `include/cuda_runtime.h`).
     * Order: CUDA_HOME / CUDA_PATH, the toolkit that owns the resolved nvcc, then /usr/local/cuda.
     * Returns null to let clang auto-detect.
     */
    fun detectCudaPath(env: Map<String, String>, nvccPath: String?, exists: (File) -> Boolean = File::exists): String? {
        val candidates = buildList {
            env["CUDA_HOME"]?.let { add(File(it)) }
            env["CUDA_PATH"]?.let { add(File(it)) }
            nvccPath?.let { p ->
                val nvcc = File(p)
                val real = runCatching { nvcc.canonicalFile }.getOrDefault(nvcc)
                real.parentFile?.parentFile?.let { add(it) }
                nvcc.parentFile?.parentFile?.let { add(it) }
            }
            add(File("/usr/local/cuda"))
            add(File("/usr/lib/cuda"))
        }
        return candidates.firstOrNull { exists(File(it, "include/cuda_runtime.h")) }?.path
    }

    /** Reads `CUDA_VERSION` (e.g. 13020) from `<cudaPath>/include/cuda.h`, or null. */
    fun cudaVersion(cudaPath: String?, read: (File) -> String? = { f -> f.takeIf { it.isFile }?.readText() }): Int? {
        if (cudaPath == null) return null
        val text = runCatching { read(File(cudaPath, "include/cuda.h")) }.getOrNull() ?: return null
        return Regex("#define\\s+CUDA_VERSION\\s+(\\d+)").find(text)?.groupValues?.get(1)?.toIntOrNull()
    }

    /** Splits a flag string on whitespace, honouring simple single/double quotes. */
    fun splitArgs(text: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var quote: Char? = null
        var hasToken = false
        for (c in text) {
            when {
                quote != null && c == quote -> quote = null
                quote != null -> cur.append(c)
                c == '"' || c == '\'' -> { quote = c; hasToken = true }
                c.isWhitespace() -> {
                    if (hasToken) out += cur.toString()
                    cur.clear()
                    hasToken = false
                }
                else -> { cur.append(c); hasToken = true }
            }
        }
        if (hasToken) out += cur.toString()
        return out
    }
}
