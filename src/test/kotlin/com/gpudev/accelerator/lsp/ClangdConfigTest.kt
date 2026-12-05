/*
 * Copyright (c) 2026 Jakub Jirák.
 * Licensed under the Apache License, Version 2.0. See LICENSE for details.
 */
package com.gpudev.accelerator.lsp

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class ClangdConfigTest {

    @Test
    fun `recognises CUDA extensions only`() {
        assertTrue(ClangdConfig.isCudaFile("cu"))
        assertTrue(ClangdConfig.isCudaFile("CUH"))
        assertFalse(ClangdConfig.isCudaFile("cl"))
        assertFalse(ClangdConfig.isCudaFile("metal"))
        assertFalse(ClangdConfig.isCudaFile(null))
    }

    @Test
    fun `user arguments are appended after defaults`() {
        val args = ClangdConfig.arguments("--compile-commands-dir=build  -j=4")
        assertEquals(listOf("--background-index", "--header-insertion=never", "--compile-commands-dir=build", "-j=4"), args)
    }

    @Test
    fun `splitArgs honours quotes`() {
        assertEquals(listOf("--a=x y", "b", ""), ClangdConfig.splitArgs("\"--a=x y\" b ''"))
        assertEquals(emptyList<String>(), ClangdConfig.splitArgs("   "))
    }

    @Test
    fun `fallback flags include cuda path and valid arch`() {
        val flags = ClangdConfig.fallbackFlags("/opt/cuda", "sm_86", 12040)
        assertEquals(
            listOf("-xcuda", "--cuda-path=/opt/cuda", "--no-cuda-version-check", "-nocudalib", "--cuda-gpu-arch=sm_86"),
            flags,
        )
    }

    @Test
    fun `fallback flags skip invalid arch and missing path`() {
        val flags = ClangdConfig.fallbackFlags(null, "compute_80; rm -rf", null)
        assertEquals(listOf("-xcuda", "--no-cuda-version-check", "-nocudalib"), flags)
    }

    @Test
    fun `CUDA 13 pins an SDK version that uses the modern launch API`() {
        val flags = ClangdConfig.fallbackFlags("/usr/local/cuda-13.2", "", 13020)
        val i = flags.indexOf("-Xclang")
        assertTrue(i >= 0)
        assertEquals("-target-sdk-version=9.2", flags[i + 1])
    }

    @Test
    fun `cuda path prefers CUDA_HOME then nvcc toolkit`() {
        val existing = setOf("/env/cuda/include/cuda_runtime.h", "/tk/include/cuda_runtime.h")
        val exists = { f: File -> f.path in existing }
        assertEquals("/env/cuda", ClangdConfig.detectCudaPath(mapOf("CUDA_HOME" to "/env/cuda"), "/tk/bin/nvcc", exists))
        assertEquals("/tk", ClangdConfig.detectCudaPath(emptyMap(), "/tk/bin/nvcc", exists))
        assertNull(ClangdConfig.detectCudaPath(emptyMap(), null) { false })
    }

    @Test
    fun `reads CUDA_VERSION from cuda h`() {
        val header = "/* hdr */\n#define CUDA_VERSION 13020\n"
        assertEquals(13020, ClangdConfig.cudaVersion("/tk") { header })
        assertNull(ClangdConfig.cudaVersion("/tk") { "nothing" })
        assertNull(ClangdConfig.cudaVersion(null) { header })
    }
}
