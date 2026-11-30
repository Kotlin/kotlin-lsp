// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.diagnostics

import com.intellij.platform.diagnostic.telemetry.Scope
import com.intellij.platform.diagnostic.telemetry.TelemetryManager
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.diagnosticsEnabled
import com.jetbrains.ls.api.features.LSConfiguration
import com.jetbrains.ls.api.features.partialResults.LSConcurrentResponseHandler
import com.jetbrains.ls.api.features.utils.traceProvider
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.DocumentDiagnosticParams
import com.jetbrains.lsp.protocol.DocumentDiagnosticReport
import com.jetbrains.lsp.protocol.DocumentDiagnosticReportKind
import kotlinx.coroutines.withContext

object LSDiagnostic {
    val scope: Scope = Scope("lsp.diagnostic")
    private val tracer = TelemetryManager.getTracer(scope)

    context(server: LSServer, configuration: LSConfiguration, handlerContext: LspHandlerContext)
    suspend fun getDiagnostics(params: DocumentDiagnosticParams): DocumentDiagnosticReport {
        if (!server.indexingProgress.value.diagnosticsEnabled) {
            return DocumentDiagnosticReport.EMPTY_FULL
        }

        // partial results in diagnotics, according to the LSP spec (https://microsoft.github.io/language-server-protocol/specifications/lsp/3.17/specification/#documentDiagnosticReportPartialResult),
        // support only partial results for related diagnostics, not for the diagnostics for the current document,
        // so we just collect results concurrently from all handlers
        // The configuration in the coroutine context gives the providers their LSFileAnalysisWrapper entries.
        val diagnostics = withContext(configuration) {
            LSConcurrentResponseHandler.respondDirectlyWithResultsCollectedConcurrently(
                providers = configuration.entriesFor<LSDiagnosticProvider>(params.textDocument),
                getResults = { diagnosticProvider ->
                    tracer.traceProvider(
                        spanName = "provider.diagnostic",
                        provider = diagnosticProvider,
                        resultsFlow = diagnosticProvider.getDiagnostics(params),
                    )
                },
            )
        }

        return DocumentDiagnosticReport(
            DocumentDiagnosticReportKind.Full,
            resultId = null,
            items = diagnostics,
            relatedDocuments = null,
        )
    }

    context(server: LSServer, configuration: LSConfiguration, handlerContext: LspHandlerContext)
    suspend fun getCompilationErrors(params: DocumentDiagnosticParams): DocumentDiagnosticReport {
        if (!server.indexingProgress.value.diagnosticsEnabled) {
            return DocumentDiagnosticReport.EMPTY_FULL
        }

        val diagnostics = withContext(configuration) {
            LSConcurrentResponseHandler.respondDirectlyWithResultsCollectedConcurrently(
                providers = configuration.entriesFor<LSCompilationDiagnosticProvider>(params.textDocument),
                getResults = { diagnosticProvider -> diagnosticProvider.getCompilationErrors(params) },
            )
        }

        return DocumentDiagnosticReport(
            kind = DocumentDiagnosticReportKind.Full,
            resultId = null,
            items = diagnostics,
            relatedDocuments = null,
        )
    }
}
