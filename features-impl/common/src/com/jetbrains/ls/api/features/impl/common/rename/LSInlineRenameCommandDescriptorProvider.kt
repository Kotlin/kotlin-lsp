// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.rename

import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.features.LSConfiguration
import com.jetbrains.ls.api.features.LspServerBundle
import com.jetbrains.ls.api.features.commands.LSCommandDescriptor
import com.jetbrains.ls.api.features.commands.LSCommandDescriptorProvider
import com.jetbrains.ls.api.features.rename.InlineRenameData
import com.jetbrains.ls.api.features.rename.LSRename
import com.jetbrains.lsp.protocol.LSP
import com.jetbrains.lsp.protocol.PrepareRenameParams
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement

/**
 * Provides the `prepareInlineRename` command. The argument is a [PrepareRenameParams], and the answer is an [InlineRenameData], or
 * null if the rename at the position has no inline edit. A client lists the command in `executeCommandProvider.commands` to know that
 * the server supports the inline rename.
 */
object LSInlineRenameCommandDescriptorProvider : LSCommandDescriptorProvider {
    override val commandDescriptors: List<LSCommandDescriptor> = listOf(
        LSCommandDescriptor(LspServerBundle.message("command.prepare.inline.rename"), "prepareInlineRename") { arguments ->
            if (!contextOf<LSServer>().config.clientSupportsInlineRename) return@LSCommandDescriptor JsonNull
            val params = LSP.json.decodeFromJsonElement<PrepareRenameParams>(arguments[0])
            val configuration = currentCoroutineContext()[LSConfiguration] ?: return@LSCommandDescriptor JsonNull
            val data = context(configuration) { LSRename.prepareInlineRename(params) }
            data?.let { LSP.json.encodeToJsonElement<InlineRenameData>(it) } ?: JsonNull
        },
    )
}
