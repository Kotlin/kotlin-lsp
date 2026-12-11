// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.selectionRange

import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.features.LSConfiguration
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.SelectionRange
import com.jetbrains.lsp.protocol.SelectionRangeParams
import kotlinx.coroutines.withContext

object LSSelectionRange {
    /** The answer of the first provider of the document that has one. Null when no provider has an answer. */
    context(server: LSServer, configuration: LSConfiguration, handlerContext: LspHandlerContext)
    suspend fun getSelectionRanges(params: SelectionRangeParams): List<SelectionRange>? {
        // The configuration in the coroutine context gives the providers their LSFileAnalysisWrapper entries.
        return withContext(configuration) {
            configuration.entriesFor<LSSelectionRangeProvider>(params.textDocument).firstNotNullOfOrNull { it.getSelectionRanges(params) }
        }
    }
}
