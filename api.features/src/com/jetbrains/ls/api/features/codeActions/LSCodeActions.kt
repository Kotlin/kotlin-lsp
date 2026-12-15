// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.codeActions

import com.intellij.openapi.application.readAction
import com.intellij.openapi.vfs.findPsiFile
import com.intellij.platform.diagnostic.telemetry.Scope
import com.intellij.platform.diagnostic.telemetry.TelemetryManager
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.project
import com.jetbrains.ls.api.core.util.findVirtualFile
import com.jetbrains.ls.api.core.util.isSource
import com.jetbrains.ls.api.features.LSConfiguration
import com.jetbrains.ls.api.features.partialResults.LSConcurrentResponseHandler
import com.jetbrains.ls.api.features.utils.traceProvider
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.CodeAction
import com.jetbrains.lsp.protocol.CodeActionKind
import com.jetbrains.lsp.protocol.CodeActionParams
import com.jetbrains.lsp.protocol.TextDocumentIdentifier
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext

object LSCodeActions {
    val scope: Scope = Scope("lsp.codeActions")
    private val tracer = TelemetryManager.getTracer(scope)

    /**
     * Gives the code actions of all providers. The providers work concurrently.
     * The response lists the actions by [LSCodeActionProvider.group], then by their rank ([withRank]), then in the order of the
     * providers in the configuration.
     * Thus, a client menu, such as "Source Action..." in VS Code, shows the actions in the same order for each request.
     */
    context(server: LSServer, configuration: LSConfiguration, handlerContext: LspHandlerContext)
    suspend fun getCodeActions(params: CodeActionParams): List<CodeAction> {
        // The configuration in the coroutine context gives the providers their LSFileAnalysisWrapper entries.
        return withContext(configuration) {
            LSConcurrentResponseHandler.streamResultsIfPossibleOrRespondDirectly(
                partialResultToken = params.partialResultToken,
                resultSerializer = CodeAction.serializer(),
                providers = getProviders(params),
                listingOrder = { codeActionProvider -> codeActionProvider.group.ordinal },
                // The sort is stable, so the actions with the same rank keep the order of their providers in the configuration.
                arrangeGroup = { codeActions -> codeActions.sortedBy { it.rank }.map { it.withoutRank() } },
                getResults = { codeActionProvider ->
                    tracer.traceProvider(
                        spanName = "provider.codeAction",
                        provider = codeActionProvider,
                        resultsFlow = codeActionProvider
                            .getCodeActions(params)
                            .onEach { codeAction -> codeAction.ensureCanBeProvidedBy(codeActionProvider) },
                    )
                },
            )
        }
    }

    context(configuration: LSConfiguration)
    fun supportedCodeActionKinds(): List<CodeActionKind> {
        return configuration.entries<LSCodeActionProvider>().flatMapTo(mutableSetOf()) { it.providesOnlyKinds }.toList()
    }

    private fun CodeAction.ensureCanBeProvidedBy(provider: LSCodeActionProvider) {
        check(kind in provider.providesOnlyKinds) {
            "Code action $title is not supported by ${provider.javaClass.name}. The only supported kinds are: ${provider.providesOnlyKinds.joinToString()}"
        }
    }

    context(server: LSServer, configuration: LSConfiguration)
    private suspend fun getProviders(params: CodeActionParams): List<LSCodeActionProvider> {
        // A library or light document is read-only: an action there could only edit text the client must not change
        if (!params.textDocument.isSource()) return emptyList()
        if (!acceptsFile(params.textDocument)) return emptyList()
        val all = configuration.entriesFor<LSCodeActionProvider>(params.textDocument)
        val only = params.context.only ?: return all
        return all.filter { provider ->
            provider.providesOnlyKinds.any { provided -> only.any { requested -> provided.isKindOf(requested) } }
        }
    }

    /** False when an [LSCodeActionFileFilter] of the language of [document] rejects its file. */
    context(server: LSServer, configuration: LSConfiguration)
    private suspend fun acceptsFile(document: TextDocumentIdentifier): Boolean {
        val filters = configuration.entriesFor<LSCodeActionFileFilter>(document)
        if (filters.isEmpty()) return true
        return server.withAnalysisContext {
            readAction {
                val psiFile = document.findVirtualFile()?.findPsiFile(project) ?: return@readAction true
                filters.all { filter -> filter.acceptsFile(psiFile) }
            }
        }
    }
}
