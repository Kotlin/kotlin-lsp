// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.diagnostics

import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.features.InspectionProfilePatcher
import com.jetbrains.ls.api.core.features.LSInspections
import com.jetbrains.ls.api.core.project
import com.jetbrains.ls.api.core.withAnalysisContextAndFileSettings
import com.jetbrains.ls.api.features.diagnostics.LSDiagnosticProvider
import com.jetbrains.ls.api.features.language.LSLanguage
import com.jetbrains.ls.api.features.withFileAnalysisWrappers
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.Diagnostic
import com.jetbrains.lsp.protocol.DiagnosticSeverity
import com.jetbrains.lsp.protocol.DiagnosticTag
import com.jetbrains.lsp.protocol.DocumentDiagnosticParams
import com.jetbrains.lsp.protocol.LSP
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.encodeToJsonElement


class LSCommonInspectionDiagnosticProvider(
    override val supportedLanguages: Set<LSLanguage>,
    private val inspectionProfilePatcher: InspectionProfilePatcher = InspectionProfilePatcher(),
    quickFixBlacklist: Blacklist = Blacklist(),
    private val unnecessaryAsHint: Boolean = false,
) : LSDiagnosticProvider {
    private val lsInspectionManager = LSInspectionManager(quickFixBlacklist)
    
    companion object {
        val diagnosticSource: DiagnosticSource = DiagnosticSource("inspection")

        /**
         * The source of a problem of a batch run (`intellij/inspectCode`). Such a problem carries no fixes: the inspection
         * fixes provider runs its inspection on the file again when the client asks for its code actions.
         */
        val batchDiagnosticSource: DiagnosticSource = DiagnosticSource("batchInspection")

        /** Whether [source] is an inspection problem, of the editor or of a batch run. */
        fun isInspectionSource(source: DiagnosticSource): Boolean = source == diagnosticSource || source == batchDiagnosticSource
    }

    context(server: LSServer, handlerContext: LspHandlerContext)
    override fun getDiagnostics(params: DocumentDiagnosticParams): Flow<Diagnostic> = flow {
        val onTheFly = true
        val importInspectionProfile = server.config.importInspectionProfile
        val diagnostics = server.withAnalysisContextAndFileSettings(params.textDocument.uri.uri) {
            withFileAnalysisWrappers(params.textDocument, project) {
                LSInspections.runInspections(
                    params, project, onTheFly, inspectionProfilePatcher,
                    importInspectionProfile = importInspectionProfile,
                ) { _, problemDescriptor ->
                    LSP.json.encodeToJsonElement(lsInspectionManager.createDiagnosticData(problemDescriptor))
                }
            }
        }
        diagnostics.forEach { diagnostic ->
            val isUnnecessary = diagnostic.tags?.contains(DiagnosticTag.Unnecessary) == true
            emit(if (unnecessaryAsHint && isUnnecessary) diagnostic.copy(severity = DiagnosticSeverity.Hint) else diagnostic)
        }
    }
}
