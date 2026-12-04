// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.diagnostics

import com.intellij.codeInsight.intention.IntentionManager
import com.intellij.codeInspection.LocalInspectionToolSession
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.codeInspection.ex.InspectionManagerEx
import com.intellij.modcommand.ActionContext
import com.intellij.modcommand.ModCommandAction
import com.intellij.openapi.application.readAction
import com.intellij.openapi.diagnostic.getOrHandleException
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.vfs.findDocument
import com.intellij.openapi.vfs.findPsiFile
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementVisitor
import com.intellij.psi.PsiFile
import com.intellij.psi.util.parents
import com.jetbrains.ls.api.core.LSAnalysisContext
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.features.InspectionProfilePatcher
import com.jetbrains.ls.api.core.features.LSInspections
import com.jetbrains.ls.api.core.features.LSInspections.range
import com.jetbrains.ls.api.core.project
import com.jetbrains.ls.api.core.util.findVirtualFile
import com.jetbrains.ls.api.core.util.isSource
import com.jetbrains.ls.api.core.util.toTextRange
import com.jetbrains.ls.api.core.withAnalysisContextAndFileSettings
import com.jetbrains.ls.api.features.codeActions.LSCodeActionProvider
import com.jetbrains.ls.api.features.impl.common.modcommands.applyFixCodeAction
import com.jetbrains.ls.api.features.impl.common.modcommands.stamps
import com.jetbrains.ls.api.features.impl.common.modcommands.toModCommandFixes
import com.jetbrains.ls.api.features.language.LSLanguage
import com.jetbrains.ls.api.features.withFileAnalysisWrappers
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.CodeAction
import com.jetbrains.lsp.protocol.CodeActionKind
import com.jetbrains.lsp.protocol.CodeActionParams
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

private val LOG = logger<LSCommonIntentionFixesCodeActionProvider>()

/**
 * @param fileFilter returns `false` for a file that gets no code actions of this provider.
 * @param converter an optional function that adapts ModCommand-based intention actions to LSP
 * (e.g., for specific actions, it may modify it somehow to avoid using unsupported LSP stuff).
 */
class LSCommonIntentionFixesCodeActionProvider(
    override val supportedLanguages: Set<LSLanguage>,
    private val intentionBlacklist: Blacklist = Blacklist(),
    private val quickFixBlacklist: Blacklist = Blacklist(),
    private val inspectionProfilePatcher: InspectionProfilePatcher = InspectionProfilePatcher(),
    private val fileFilter: (PsiFile) -> Boolean = { true },
    private val converter: (ModCommandAction) -> ModCommandAction = {it}
) : LSCodeActionProvider {
    private val lsInspectionManager = LSInspectionManager(quickFixBlacklist)

    override val providesOnlyKinds: Set<CodeActionKind> get() = setOf(codeActionKind)

    context(server: LSServer, handlerContext: LspHandlerContext)
    override fun getCodeActions(params: CodeActionParams): Flow<CodeAction> = flow {
        if (!params.textDocument.isSource()) return@flow

        server.withAnalysisContextAndFileSettings(params.textDocument.uri.uri) {
            withFileAnalysisWrappers(params.textDocument, project) {
                readAction {
                    val virtualFile = params.textDocument.findVirtualFile() ?: return@readAction emptyList()
                    val document = virtualFile.findDocument() ?: return@readAction emptyList()
                    val psiFile = virtualFile.findPsiFile(project) ?: return@readAction emptyList()
                    if (!fileFilter(psiFile)) return@readAction emptyList()
                    val range = params.range.toTextRange(document)
                    val offset = range.startOffset
                    val psiElement = psiFile.findElementAt(offset)

                    // TODO(bartekpacia): centralize common logging so it's not repeated N times across all LS*Providers
                    LOG.debug("request textDocument/diagnostic for ${virtualFile.name}")

                    val selection = selectionOf(params, range)
                    val codeActions =
                        (infoInspections(psiFile, offset, psiElement) + intentions(psiFile, offset, selection))
                        .toList()

                    return@readAction codeActions
                }
            }
        }.forEach { codeAction -> emit(codeAction) }
    }

    context(server: LSServer, _: LSAnalysisContext)
    private fun infoInspections(psiFile: PsiFile, offset: Int, psiElement: PsiElement?): Sequence<CodeAction> {
        if (psiElement == null) return emptySequence()
        val importInspectionProfile = server.config.importInspectionProfile
        val project = psiFile.project
        val inspectionManager = InspectionManagerEx(project)
        val problemsHolder = ProblemsHolder(inspectionManager, psiFile, true)
        val infoInspections = LSInspections.getLocalInspections(
            psiFile, inspectionProfilePatcher, true, importInspectionProfile = importInspectionProfile,
        ) + LSInspections.getSharedLocalInspectionsFromGlobalTools(
            psiFile, psiFile.language, inspectionProfilePatcher, true, importInspectionProfile = importInspectionProfile,
        )
        val normalInspections = LSInspections.getLocalInspections(
            psiFile, inspectionProfilePatcher, false, importInspectionProfile = importInspectionProfile,
        ) + LSInspections.getSharedLocalInspectionsFromGlobalTools(
            psiFile, psiFile.language, inspectionProfilePatcher, false, importInspectionProfile = importInspectionProfile,
        )
        val fileRange = psiFile.textRange
        val fileUrl = psiFile.virtualFile?.url
        val session = LocalInspectionToolSession(psiFile, fileRange, fileRange, null)
        val result = mutableListOf<CodeAction>()
        for ((isInfo, list) in listOf(false to normalInspections, true to infoInspections)) {
            for (configuredInspection in list) {
                val localInspection = configuredInspection.tool
                val visitor = localInspection.buildVisitor(problemsHolder, true, session)
                if (visitor == PsiElementVisitor.EMPTY_VISITOR) continue
                // Same lifecycle as InspectionEngine: some inspections set up state in inspectionStarted
                // and report problems in inspectionFinished.
                runCatching {
                    localInspection.inspectionStarted(session, true)
                    psiElement.parents(true).forEach { element -> element.accept(visitor) }
                    localInspection.inspectionFinished(session, problemsHolder)
                }.getOrHandleException {
                    LOG.warn(it)
                }
                for (descriptor in problemsHolder.results) {
                    if ((isInfo || descriptor.highlightType == ProblemHighlightType.INFORMATION) &&
                        !LSInspections.isSuppressed(localInspection, descriptor)
                    ) {
                        val range = descriptor.range() ?: continue
                        if (!range.containsOffset(offset)) continue
                        for (fix in lsInspectionManager.createDiagnosticData(descriptor).fixes) {
                            result.add(applyFixCodeAction(fix.name, codeActionKind, fix.modCommandData, fix.listingStamps(fileUrl)))
                        }
                    }
                }
                problemsHolder.clearResults()
            }
        }
        return result.asSequence()
    }

    context(server: LSServer, _: LSAnalysisContext)
    private fun intentions(psiFile: PsiFile, offset: Int, selection: TextRange): Sequence<CodeAction> {
        val actionContext = ActionContext(psiFile.project, psiFile, offset, selection, null)
        val fileUrl = psiFile.virtualFile?.url

        return IntentionManager.getInstance()
            .getAvailableIntentions(languageIds)
            .asSequence()
            .mapNotNull { intentionAction -> intentionAction.asModCommandAction() }
            .filterNot { modCommandAction ->
                val actionClass = modCommandAction.javaClass.name
                val blacklistEntry = quickFixBlacklist.getImplementationBlacklistEntry(actionClass)
                if (blacklistEntry != null) {
                    LOG.trace("Quick fix $actionClass is blacklisted because of ${blacklistEntry.reason}")
                    true
                } else {
                    false
                }
            }
            .filterNot { modCommandAction -> intentionBlacklist.containsImplementation(modCommandAction.javaClass.name) }
            .map(converter)
            .flatMap { modCommandAction -> modCommandAction.toModCommandFixes(actionContext) }
            .map { fix -> applyFixCodeAction(fix.name, codeActionKind, fix.data, fix.data.stamps(fileUrl), priority = fix.priority) }
    }

    private val codeActionKind: CodeActionKind = CodeActionKind.Refactor

    private val languageIds: List<String> get() = supportedLanguages.map { language -> language.intellijLanguage.id }
}

/**
 * The editor selection the intentions see: the request [range], unless it is empty or is the range of one of the
 * diagnostics of the request. A client (VS Code, Draft) asks for the range of a diagnostic when the caret is inside it
 * with no selection, so such a range is a caret, not a selection, whatever the trigger kind; otherwise the client
 * sends its selection. The caret stays at the range start in any case: LSP does not send it, and the start is
 * where it is for an empty range.
 */
internal fun selectionOf(params: CodeActionParams, range: TextRange): TextRange {
    val isDiagnosticRange = params.context.diagnostics.any { diagnostic -> diagnostic.range == params.range }
    return if (range.isEmpty || isDiagnosticRange) TextRange(range.startOffset, range.startOffset) else range
}
