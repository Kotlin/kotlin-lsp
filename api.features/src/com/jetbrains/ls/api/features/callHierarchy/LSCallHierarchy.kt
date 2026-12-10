// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.callHierarchy

import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.features.LSConfiguration
import com.jetbrains.ls.api.features.resolve.getConfigurationEntryId
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.CallHierarchyIncomingCall
import com.jetbrains.lsp.protocol.CallHierarchyIncomingCallsParams
import com.jetbrains.lsp.protocol.CallHierarchyItem
import com.jetbrains.lsp.protocol.CallHierarchyOutgoingCall
import com.jetbrains.lsp.protocol.CallHierarchyOutgoingCallsParams
import com.jetbrains.lsp.protocol.CallHierarchyPrepareParams
import kotlinx.coroutines.withContext

/** A request runs with the configuration in its coroutine context, so that a provider finds the file analysis wrappers. */
object LSCallHierarchy {

    context(server: LSServer, configuration: LSConfiguration, handlerContext: LspHandlerContext)
    suspend fun prepareCallHierarchy(params: CallHierarchyPrepareParams): List<CallHierarchyItem>? = withContext(configuration) {
        val providers = configuration.entriesFor<LSCallHierarchyProvider>(params.textDocument)
        providers.firstNotNullOfOrNull { callHierarchyProvider -> callHierarchyProvider.prepareCallHierarchy(params) }
    }

    context(server: LSServer, configuration: LSConfiguration, handlerContext: LspHandlerContext)
    suspend fun incomingCalls(params: CallHierarchyIncomingCallsParams): List<CallHierarchyIncomingCall>? = withContext(configuration) {
        val providerId = getConfigurationEntryId(params.item.data) ?: return@withContext null
        val provider = configuration.entryById<LSCallHierarchyProvider>(providerId) ?: return@withContext null
        provider.incomingCalls(params)
    }

    context(server: LSServer, configuration: LSConfiguration, handlerContext: LspHandlerContext)
    suspend fun outgoingCalls(params: CallHierarchyOutgoingCallsParams): List<CallHierarchyOutgoingCall>? = withContext(configuration) {
        val providerId = getConfigurationEntryId(params.item.data) ?: return@withContext null
        val provider = configuration.entryById<LSCallHierarchyProvider>(providerId) ?: return@withContext null
        provider.outgoingCalls(params)
    }
}
