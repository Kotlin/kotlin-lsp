// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.selectionRange

import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.features.LSLanguageSpecificConfigurationEntry
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.SelectionRange
import com.jetbrains.lsp.protocol.SelectionRangeParams

interface LSSelectionRangeProvider : LSLanguageSpecificConfigurationEntry {
    /**
     * One selection range for each position of [params], in the same order. A range has its parent ranges, from the
     * smallest to the largest. Null when the provider has no answer for the document.
     */
    context(server: LSServer, handlerContext: LspHandlerContext)
    suspend fun getSelectionRanges(params: SelectionRangeParams): List<SelectionRange>?
}
