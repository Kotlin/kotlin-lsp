// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.rename

import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.features.LSLanguageSpecificConfigurationEntry
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.FileRename
import com.jetbrains.lsp.protocol.PrepareRenameParams
import com.jetbrains.lsp.protocol.PrepareRenameResult
import com.jetbrains.lsp.protocol.RenameParams
import com.jetbrains.lsp.protocol.WorkspaceEdit

interface LSRenameProvider : LSLanguageSpecificConfigurationEntry {
    context(server: LSServer, handlerContext: LspHandlerContext)
    suspend fun rename(params: RenameParams): WorkspaceEdit?

    context(server: LSServer, handlerContext: LspHandlerContext)
    suspend fun prepareRename(params: PrepareRenameParams): PrepareRenameResult? = PrepareRenameResult.Default(true)

    /** The ranges that the client edits in the editor for the rename at the position of [params], or null to rename with no inline edit. */
    context(server: LSServer, handlerContext: LspHandlerContext)
    suspend fun prepareInlineRename(params: PrepareRenameParams): InlineRenameData? = null

    /**
     * The edits of the rename of a file. The same old and new URI in [params] asks the new name: the provider asks it in its rename form,
     * or returns null if it has no form. For example, the client renames `Foo.java` in the project view and sends `Foo.java -> Foo.java`.
     */
    context(server: LSServer, handlerContext: LspHandlerContext)
    suspend fun renameFile(params: FileRename): WorkspaceEdit?
}
