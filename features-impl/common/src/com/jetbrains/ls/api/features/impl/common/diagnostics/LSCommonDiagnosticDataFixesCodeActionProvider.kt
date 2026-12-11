// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.diagnostics

import com.intellij.openapi.application.readAction
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.util.findVirtualFile
import com.jetbrains.ls.api.features.codeActions.LSCodeActionProvider
import com.jetbrains.ls.api.features.impl.common.modcommands.applyFixCodeAction
import com.jetbrains.ls.api.features.language.LSLanguage
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.CodeAction
import com.jetbrains.lsp.protocol.CodeActionKind
import com.jetbrains.lsp.protocol.CodeActionParams
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Provides the quick fixes that a diagnostic provider stores in the [SimpleDiagnosticData] of its diagnostics
 * with [diagnosticSource].
 */
class LSCommonDiagnosticDataFixesCodeActionProvider(
    override val supportedLanguages: Set<LSLanguage>,
    private val diagnosticSource: DiagnosticSource,
) : LSCodeActionProvider {
    override val providesOnlyKinds: Set<CodeActionKind> = setOf(CodeActionKind.QuickFix)

    context(server: LSServer, handlerContext: LspHandlerContext)
    override fun getCodeActions(params: CodeActionParams): Flow<CodeAction> = flow {
        val diagnostics = params
            .diagnosticData<SimpleDiagnosticData>()
            .filter { it.data.diagnosticSource == diagnosticSource && it.data.fixes.isNotEmpty() }
            .ifEmpty { return@flow }
        server.withAnalysisContext {
            readAction {
                val fileUrl = params.textDocument.findVirtualFile()?.url
                diagnostics.flatMap { data ->
                    data.data.fixes.filter { it.canRun(fileUrl) }.map { quickFix ->
                        // The stamps taken when the diagnostic was computed, so a fix of an older text is refused.
                        val stamps = quickFix.listingStamps(fileUrl)
                        applyFixCodeAction(quickFix.name, CodeActionKind.QuickFix, quickFix.modCommandData, stamps, data.diagnostic)
                    }
                }
            }
        }.forEach { codeAction -> emit(codeAction) }
    }
}
