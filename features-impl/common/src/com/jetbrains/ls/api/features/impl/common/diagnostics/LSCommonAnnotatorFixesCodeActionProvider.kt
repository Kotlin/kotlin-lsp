// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.diagnostics

import com.intellij.openapi.application.readAction
import com.intellij.openapi.vfs.findDocument
import com.intellij.openapi.vfs.findPsiFile
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.project
import com.jetbrains.ls.api.core.util.findVirtualFile
import com.jetbrains.ls.api.core.util.isSource
import com.jetbrains.ls.api.core.util.toTextRange
import com.jetbrains.ls.api.core.withAnalysisContextAndFileSettings
import com.jetbrains.ls.api.features.codeActions.LSCodeActionProvider
import com.jetbrains.ls.api.features.impl.common.modcommands.applyFixCodeAction
import com.jetbrains.ls.api.features.language.LSLanguage
import com.jetbrains.ls.api.features.withFileAnalysisWrappers
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.CodeAction
import com.jetbrains.lsp.protocol.CodeActionKind
import com.jetbrains.lsp.protocol.CodeActionParams
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.job

/**
 * The code actions of the annotator problems.
 *
 * A diagnostic of [LSCommonAnnotatorDiagnosticProvider] carries its fixes in its data, and they become quick fixes.
 * A silent problem (below [com.intellij.lang.annotation.HighlightSeverity.WEAK_WARNING]) is not a diagnostic. This
 * provider runs the annotators on the element at the start of the request range and on its parents, and gives the fixes
 * of the silent problems at that offset as refactorings, as [LSCommonIntentionFixesCodeActionProvider] does for the
 * silent inspection problems.
 *
 * [quickFixBlacklist] must be the one of the diagnostic provider.
 */
class LSCommonAnnotatorFixesCodeActionProvider(
    override val supportedLanguages: Set<LSLanguage>,
    private val quickFixBlacklist: Blacklist = Blacklist(),
) : LSCodeActionProvider {
    override val providesOnlyKinds: Set<CodeActionKind> = setOf(CodeActionKind.QuickFix, CodeActionKind.Refactor)

    context(server: LSServer, handlerContext: LspHandlerContext)
    override fun getCodeActions(params: CodeActionParams): Flow<CodeAction> = flow {
        if (!params.textDocument.isSource()) return@flow
        val job = currentCoroutineContext().job
        val diagnostics = params.diagnosticData<SimpleDiagnosticData>()
            .filter { it.data.diagnosticSource == LSCommonAnnotatorDiagnosticProvider.diagnosticSource }
        server.withAnalysisContextAndFileSettings(params.textDocument.uri.uri) {
            withFileAnalysisWrappers(params.textDocument, project) {
                readAction {
                    val virtualFile = params.textDocument.findVirtualFile() ?: return@readAction emptyList()
                    val fileUrl = virtualFile.url
                    val problemFixes = diagnostics.flatMap { data ->
                        data.data.fixes.filter { it.canRun(fileUrl) }.map { quickFix ->
                            // The stamps taken when the diagnostic was computed, so a fix of an older text is refused.
                            applyFixCodeAction(quickFix.name, CodeActionKind.QuickFix, quickFix.modCommandData, quickFix.listingStamps(fileUrl), data.diagnostic)
                        }
                    }
                    val document = virtualFile.findDocument() ?: return@readAction problemFixes
                    val psiFile = virtualFile.findPsiFile(project) ?: return@readAction problemFixes
                    val offset = params.range.toTextRange(document).startOffset
                    val silentFixes = collectAnnotatorInfosAt(psiFile, offset, job)
                        .filter { !it.info.isReportedProblem && offset in it.info.startOffset..it.info.endOffset }
                        .flatMap { it.info.toDiagnosticQuickfixData(psiFile, quickFixBlacklist) }
                        .map { quickFix -> applyFixCodeAction(quickFix.name, CodeActionKind.Refactor, quickFix.modCommandData, quickFix.listingStamps(fileUrl)) }
                    problemFixes + silentFixes
                }
            }
        }.forEach { codeAction -> emit(codeAction) }
    }
}
