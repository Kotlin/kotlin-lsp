// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.diagnostics

import com.intellij.codeInsight.daemon.ProblemHighlightFilter
import com.intellij.openapi.application.readAction
import com.intellij.openapi.diagnostic.getOrHandleException
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.vfs.findDocument
import com.intellij.openapi.vfs.findPsiFile
import com.intellij.psi.PsiFile
import com.jetbrains.ls.api.core.LSAnalysisContext
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.features.lsCollectInjectedFiles
import com.jetbrains.ls.api.core.features.toHostLspRange
import com.jetbrains.ls.api.core.project
import com.jetbrains.ls.api.core.util.editorAttributesToLspTags
import com.jetbrains.ls.api.core.util.findVirtualFile
import com.jetbrains.ls.api.core.util.isSource
import com.jetbrains.ls.api.core.util.toLspRange
import com.jetbrains.ls.api.core.util.toLspSeverityBounded
import com.jetbrains.ls.api.core.withAnalysisContextAndFileSettings
import com.jetbrains.ls.api.features.diagnostics.LSDiagnosticProvider
import com.jetbrains.ls.api.features.language.LSLanguage
import com.jetbrains.ls.api.features.withFileAnalysisWrappers
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.Diagnostic
import com.jetbrains.lsp.protocol.DocumentDiagnosticParams
import com.jetbrains.lsp.protocol.LSP
import com.jetbrains.lsp.protocol.Range
import com.jetbrains.lsp.protocol.StringOrInt
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.job
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.encodeToJsonElement

private val LOG = logger<LSCommonAnnotatorDiagnosticProvider>()

/**
 * Gives the problems of the annotators and the highlight visitors of a file as LSP diagnostics, as the general
 * highlighting pass of the IDE shows them. The tools run on the file and on each file injected into it. The code of a
 * diagnostic is the simple name of the tool class.
 *
 * Only a problem of [com.intellij.lang.annotation.HighlightSeverity.WEAK_WARNING] or higher is a diagnostic. A diagnostic
 * of the file carries its fixes, without the fixes that [quickFixBlacklist] holds. A diagnostic of an injected file has
 * no fixes. [LSCommonAnnotatorFixesCodeActionProvider] gives the code actions of the fixes, and the fixes of the silent
 * problems at the caret.
 */
class LSCommonAnnotatorDiagnosticProvider(
    override val supportedLanguages: Set<LSLanguage>,
    private val quickFixBlacklist: Blacklist = Blacklist(),
) : LSDiagnosticProvider {

    companion object {
        val diagnosticSource: DiagnosticSource = DiagnosticSource("annotator")
    }

    context(server: LSServer, handlerContext: LspHandlerContext)
    override fun getDiagnostics(params: DocumentDiagnosticParams): Flow<Diagnostic> = flow {
        if (!params.textDocument.isSource()) return@flow
        val job = currentCoroutineContext().job
        server.withAnalysisContextAndFileSettings(params.textDocument.uri.uri) {
            withFileAnalysisWrappers(params.textDocument, project) {
                readAction {
                    val virtualFile = params.textDocument.findVirtualFile() ?: return@readAction emptyList()
                    val document = virtualFile.findDocument() ?: return@readAction emptyList()
                    val psiFile = virtualFile.findPsiFile(project) ?: return@readAction emptyList()
                    if (!ProblemHighlightFilter.shouldHighlightFile(psiFile)) return@readAction emptyList()
                    val fileDiagnostics = collectAnnotatorInfos(psiFile, job)
                        .filter { it.info.isReportedProblem }
                        .map { it.toDiagnostic(TextRange(it.info.startOffset, it.info.endOffset).toLspRange(document), diagnosticData(psiFile, it)) }
                    val injectedDiagnostics = lsCollectInjectedFiles(psiFile, job).flatMap { injected ->
                        collectAnnotatorInfos(injected.psiFile, job)
                            .filter { it.info.isReportedProblem }
                            .mapNotNull { annotatorInfo ->
                                val range = injected.toHostLspRange(TextRange(annotatorInfo.info.startOffset, annotatorInfo.info.endOffset), document)
                                range?.let { annotatorInfo.toDiagnostic(it, data = null) }
                            }
                    }
                    fileDiagnostics + injectedDiagnostics
                }
            }
        }.forEach { diagnostic -> emit(diagnostic) }
    }

    /** The data of the diagnostic of [annotatorInfo] in [psiFile], with its fixes. Must run in the read action that made the info. */
    context(server: LSServer, _: LSAnalysisContext)
    private fun diagnosticData(psiFile: PsiFile, annotatorInfo: LSAnnotatorInfo): JsonElement? {
        val data = runCatching {
            SimpleDiagnosticData(diagnosticSource, annotatorInfo.info.toDiagnosticQuickfixData(psiFile, quickFixBlacklist))
        }.getOrHandleException {
            LOG.warn("Failed to create diagnostic data for the problem ${annotatorInfo.info.description}", it)
        }
        return data?.let { LSP.json.encodeToJsonElement<SimpleDiagnosticData>(it) }
    }

    private fun LSAnnotatorInfo.toDiagnostic(range: Range, data: JsonElement?): Diagnostic = Diagnostic(
        range = range,
        severity = info.severity.toLspSeverityBounded(),
        message = info.description.orEmpty(),
        code = StringOrInt.string(toolClass.simpleName),
        tags = editorAttributesToLspTags(info.type.attributesKey.externalName),
        data = data,
    )
}
