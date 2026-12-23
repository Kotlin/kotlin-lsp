// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.diagnostics

import com.intellij.openapi.application.readAction
import com.intellij.openapi.vfs.findPsiFile
import com.jetbrains.ls.api.core.LSAnalysisContext
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.features.InspectionProfilePatcher
import com.jetbrains.ls.api.core.features.LSInspections
import com.jetbrains.ls.api.core.project
import com.jetbrains.ls.api.core.util.findVirtualFile
import com.jetbrains.ls.api.core.util.isSource
import com.jetbrains.ls.api.core.util.toLspRange
import com.jetbrains.ls.api.core.withAnalysisContextAndFileSettings
import com.jetbrains.ls.api.features.codeActions.LSCodeActionProvider
import com.jetbrains.ls.api.features.impl.common.modcommands.applyFixCodeAction
import com.jetbrains.ls.api.features.language.LSLanguage
import com.jetbrains.ls.api.features.withFileAnalysisWrappers
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.CodeAction
import com.jetbrains.lsp.protocol.CodeActionKind
import com.jetbrains.lsp.protocol.CodeActionParams
import com.jetbrains.lsp.protocol.Diagnostic
import com.jetbrains.lsp.protocol.LSP
import com.jetbrains.lsp.protocol.Range
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.encodeToJsonElement

/**
 * The quick fixes of an inspection diagnostic.
 *
 * A diagnostic of the editor carries its fixes in its data. A diagnostic of a batch run
 * ([LSCommonInspectionDiagnosticProvider.batchDiagnosticSource]) carries none: this provider runs the inspection named by
 * its code on the file again, in batch mode as the run did, and offers the fixes of the problem with the same range and
 * message. When the file changed since the run, no problem matches and there are no fixes.
 *
 * [inspectionProfilePatcher] and [quickFixBlacklist] must be the ones of the diagnostic provider, so the second run
 * reports the same problems with the same fixes.
 */
class LSCommonInspectionFixesCodeActionProvider(
    override val supportedLanguages: Set<LSLanguage>,
    private val inspectionProfilePatcher: InspectionProfilePatcher = InspectionProfilePatcher(),
    quickFixBlacklist: Blacklist = Blacklist(),
) : LSCodeActionProvider {
    private val lsInspectionManager = LSInspectionManager(quickFixBlacklist)

    override val providesOnlyKinds: Set<CodeActionKind> = setOf(CodeActionKind.QuickFix)

    context(server: LSServer, handlerContext: LspHandlerContext)
    override fun getCodeActions(params: CodeActionParams): Flow<CodeAction> = flow {
        val diagnostics = params.diagnosticData<SimpleDiagnosticData>()
        val liveDiagnostics = diagnostics.filter { it.data.diagnosticSource == LSCommonInspectionDiagnosticProvider.diagnosticSource }
        if (liveDiagnostics.isNotEmpty()) {
            server.withAnalysisContext {
                readAction {
                    val fileUrl = params.textDocument.findVirtualFile()?.url
                    liveDiagnostics
                        .map { data -> data.diagnostic to data.data.fixes.filter { it.canRun(fileUrl) } }
                        .withoutFixesOfOuterDiagnostics()
                        .map { (diagnostic, quickFix) -> quickFix.toCodeAction(fileUrl, diagnostic) }
                }
            }.forEach { codeAction -> emit(codeAction) }
        }

        val batchDiagnostics = diagnostics
            .filter { it.data.diagnosticSource == LSCommonInspectionDiagnosticProvider.batchDiagnosticSource }
            .map { it.diagnostic }
        if (batchDiagnostics.isNotEmpty() && params.textDocument.isSource()) {
            batchFixes(params, batchDiagnostics).forEach { codeAction -> emit(codeAction) }
        }
    }

    /** Runs the inspections of [diagnostics] on the file again and gives the fixes of the problems that match them. */
    context(server: LSServer)
    private suspend fun batchFixes(params: CodeActionParams, diagnostics: List<Diagnostic>): List<CodeAction> {
        val inspectionIds = diagnostics.mapNotNullTo(mutableSetOf()) { it.code?.value?.content }
        if (inspectionIds.isEmpty()) return emptyList()
        return server.withAnalysisContextAndFileSettings(params.textDocument.uri.uri) {
            withFileAnalysisWrappers(params.textDocument, project) {
                val psiFile = readAction {
                    params.textDocument.findVirtualFile()?.findPsiFile(project)
                } ?: return@withFileAnalysisWrappers emptyList()
                val document = readAction { psiFile.fileDocument }
                val problems = LSInspections.runInspectionsOn(
                    psiFile = psiFile,
                    language = psiFile.language,
                    toLspRange = { it.toLspRange(document) },
                    onTheFly = false,
                    inspectionProfilePatcher = inspectionProfilePatcher,
                    importInspectionProfile = server.config.importInspectionProfile,
                    diagnosticDataFactory = { _, problemDescriptor ->
                        LSP.json.encodeToJsonElement(lsInspectionManager.createDiagnosticData(problemDescriptor))
                    },
                    inspectionIds = inspectionIds,
                )
                // The fixes were stamped in this context, when they were computed, so the stamps match their text.
                readAction {
                    val fileUrl = psiFile.virtualFile?.url
                    diagnostics
                        .map { diagnostic ->
                            val problem = problems.firstOrNull {
                                it.code == diagnostic.code && it.range == diagnostic.range && it.message == diagnostic.message
                            }
                            diagnostic to problem?.diagnosticData<SimpleDiagnosticData>()?.fixes.orEmpty()
                        }
                        .withoutFixesOfOuterDiagnostics()
                        .map { (diagnostic, quickFix) -> quickFix.toCodeAction(fileUrl, diagnostic) }
                }
            }
        }
    }

    /**
     * The code action of [this] fix of [diagnostic] in the file of [fileUrl]. Must run in a read action.
     *
     * The fix of a live diagnostic was computed when the diagnostic was reported, and it carries the stamps of the
     * text of that time, so the execution refuses it when the text changed since. See [listingStamps].
     */
    context(_: LSAnalysisContext)
    private fun SimpleDiagnosticQuickfixData.toCodeAction(fileUrl: String?, diagnostic: Diagnostic): CodeAction =
        applyFixCodeAction(name, CodeActionKind.QuickFix, modCommandData, listingStamps(fileUrl), diagnostic)
}

/**
 * The fixes of [this] diagnostics, each with its diagnostic, without a fix that an outer diagnostic of the same
 * inspection has with the same name.
 *
 * Two warnings of one inspection can cover the caret, such as a condition that is always false and a part of it.
 * The IDE then shows each fix name once, with the fix of the outer warning (see `CachedIntentions`).
 * See [outerDiagnosticsOf] for the outer diagnostic.
 */
internal fun List<Pair<Diagnostic, List<SimpleDiagnosticQuickfixData>>>.withoutFixesOfOuterDiagnostics(): List<Pair<Diagnostic, SimpleDiagnosticQuickfixData>> =
    flatMapIndexed { index, (diagnostic, fixes) ->
        val outerFixNames = outerDiagnosticsOf(index) { it.first }.flatMapTo(HashSet()) { (_, outerFixes) -> outerFixes.map { fix -> fix.name } }
        fixes.filter { fix -> fix.name !in outerFixNames }.map { fix -> diagnostic to fix }
    }

/**
 * The elements of [this] list with an outer diagnostic of the diagnostic of the element at [index].
 * An outer diagnostic has the same code, and its range contains the other range.
 * Of two diagnostics with the same range, the first one is the outer one.
 */
internal fun <T> List<T>.outerDiagnosticsOf(index: Int, diagnosticOf: (T) -> Diagnostic): List<T> {
    val diagnostic = diagnosticOf(this[index])
    return filterIndexed { outerIndex, element ->
        val outer = diagnosticOf(element)
        outerIndex != index && outer.code == diagnostic.code && outer.range.encloses(diagnostic.range, sameRange = outerIndex < index)
    }
}

/** Whether [this] range contains [other]. [sameRange] is the answer when the ranges are equal. */
private fun Range.encloses(other: Range, sameRange: Boolean): Boolean =
    if (this == other) sameRange else other.start in this && other.end in this
