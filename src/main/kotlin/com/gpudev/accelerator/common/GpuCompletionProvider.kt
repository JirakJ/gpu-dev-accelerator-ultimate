/*
 * Copyright (c) 2026 Jakub Jirák.
 * Licensed under the Apache License, Version 2.0. See LICENSE for details.
 */
package com.gpudev.accelerator.common

import com.gpudev.accelerator.lsp.ClangdLspServerSupportProvider
import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.CompletionProvider
import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.util.ProcessingContext

/** Catalog-backed completion with signatures, shared by all GPU languages. */
class GpuCompletionProvider(private val languageId: String) : CompletionProvider<CompletionParameters>() {

    override fun addCompletions(
        parameters: CompletionParameters,
        context: ProcessingContext,
        result: CompletionResultSet
    ) {
        // clangd provides real, context-aware CUDA completion; don't duplicate it with catalog entries.
        if (languageId == "CUDA" && ClangdLspServerSupportProvider.isRunning(parameters.position.project)) return
        for (entry in GpuApiCatalog.forLanguage(languageId)) {
            result.addElement(
                LookupElementBuilder.create(entry.name)
                    .withTypeText(languageId)
                    .withTailText("  ${entry.signature}", true)
                    .withBoldness(true)
            )
        }
    }
}
