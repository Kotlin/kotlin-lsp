// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.rename

import com.intellij.codeInsight.TargetElementUtil
import com.intellij.modcommand.ActionContext
import com.intellij.openapi.application.readAction
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.vfs.findDocument
import com.intellij.openapi.vfs.findPsiFile
import com.intellij.psi.PsiDirectoryContainer
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiNamedElement
import com.intellij.psi.ReferenceRange
import com.intellij.psi.util.PsiUtilCore
import com.intellij.refactoring.modplan.ModPlanCommandAction
import com.intellij.refactoring.modplan.ModPlanOptionValues
import com.intellij.refactoring.modplan.rename.ModPlanRenameOptions
import com.intellij.refactoring.modplan.rename.ModPlanRenameRefactoring
import com.intellij.refactoring.rename.HeadlessRenameFailure
import com.intellij.refactoring.rename.HeadlessRenameProcessor
import com.jetbrains.ls.api.core.LSAnalysisContext
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.features.hostRange
import com.jetbrains.ls.api.core.features.lsFindInjectedFileAt
import com.jetbrains.ls.api.core.processors.LSRenameCustomizer
import com.jetbrains.ls.api.core.processors.LSRenameProcessor
import com.jetbrains.ls.api.core.processors.RefactoringErrorCategory
import com.jetbrains.ls.api.core.processors.RenameContext
import com.jetbrains.ls.api.core.processors.prepareRenameProcessor
import com.jetbrains.ls.api.core.processors.throwRefactoringError
import com.jetbrains.ls.api.core.project
import com.jetbrains.ls.api.core.util.findVirtualFile
import com.jetbrains.ls.api.core.util.offsetByPosition
import com.jetbrains.ls.api.core.util.toLspRange
import com.jetbrains.ls.api.core.withAnalysisContextAndFileSettings
import com.jetbrains.ls.api.features.impl.common.processors.doRefactoring
import com.jetbrains.ls.api.features.impl.common.processors.failRenameIfRefused
import com.jetbrains.ls.api.features.language.LSLanguage
import com.jetbrains.ls.api.features.rename.LSRenameProvider
import com.jetbrains.ls.api.features.textEdits.TextEditsComputer.DiffGranularity
import com.jetbrains.ls.api.features.withAllFileAnalysisWrappers
import com.jetbrains.ls.kotlinLsp.requests.core.ModCommandData
import com.jetbrains.ls.kotlinLsp.requests.core.executeCommandForEdit
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.implementation.lspClient
import com.jetbrains.lsp.protocol.FileRename
import com.jetbrains.lsp.protocol.PrepareRenameParams
import com.jetbrains.lsp.protocol.PrepareRenameResult
import com.jetbrains.lsp.protocol.RenameParams
import com.jetbrains.lsp.protocol.WorkspaceEdit

abstract class LSRenameProviderBase(
    override val supportedLanguages: Set<LSLanguage>,
) : LSRenameProvider {
    /** What this language changes in the rename. */
    protected open val renameCustomizer: LSRenameCustomizer get() = LSRenameCustomizer.DEFAULT

    /** The unit of the diff that reports the text edits of a rename. */
    protected open val renameDiffGranularity: DiffGranularity get() = DiffGranularity.CHARACTER

    /**
     * Whether [rename] runs the ModPlan rename as a ModCommand, see [renameWithModCommand]. False renames with [LSRenameProcessor], which
     * asks no question.
     */
    protected open val renamesWithModCommand: Boolean get() = false

    /**
     * Whether [LSRenameProcessor] renames the related elements of the automatic renamers of the settings, see
     * [RenameContext.runsAutomaticRenamers]. The processor asks no question. It renames in [renameFile], and in [rename] when the client
     * does not declare `editOptions` or [renameWithModCommand] falls back. In [rename], a client with `editOptions` runs the renamers
     * always.
     */
    protected open val processorRunsAutomaticRenamers: Boolean get() = true

    context(server: LSServer, handlerContext: LspHandlerContext)
    override suspend fun rename(params: RenameParams): WorkspaceEdit {
        if (renamesWithModCommand && server.config.clientSupportsEditOptions) {
            renameWithModCommand(params)?.let { return it }
        }
        val changes = server.withWriteAnalysisContext {
            val runsAutomaticRenamers = processorRunsAutomaticRenamers || server.config.clientSupportsEditOptions
            val processor = context(project) { prepareRenameProcessor(params, renameCustomizer, runsAutomaticRenamers) }
                ?: return@withWriteAnalysisContext emptyList()
            doRefactoring(processor, renameDiffGranularity, null, showNotificationWithError = false)
                .also { (processor as? LSRenameProcessor)?.let { failRenameIfRefused(it, showNotificationWithError = false) } }
        }

        return WorkspaceEdit(documentChanges = renameCustomizer.clientChanges(changes))
    }

    /**
     * Renames the target of [params] with the [ModPlanCommandAction] of [ModPlanRenameRefactoring], as safe delete does. The client
     * answers the questions of the rename in the forms of `intellij/editOptions`, and confirms the conflicts, while the rename request
     * waits. The response of the request holds the edits, as the one of [LSRenameProcessor] does: a `workspace/applyEdit` with several
     * file renames is not reverted by one undo in VS Code (LSP-2672).
     *
     * The plan runs in the read analysis context, as the one of safe delete does: it writes only copies of the files. Every file of
     * that context is read-only, so the plan leaves out the usages by the content of the project, see
     * [ModPlanRenameOptions.SKIP_NON_PROJECT_USAGES].
     *
     * [rename] calls it only for a client that declares `editOptions`. A client without it, such as idecli, renames with
     * [LSRenameProcessor]: a refusal or a conflict is an error there.
     *
     * @return the edits of the rename, with no change if the user stopped it; null if the ModPlan engine does not support the target, or
     * the client cannot show its command, so that [LSRenameProcessor] renames it
     */
    context(server: LSServer, handlerContext: LspHandlerContext)
    private suspend fun renameWithModCommand(params: RenameParams): WorkspaceEdit? =
        server.withAnalysisContextAndFileSettings(params.textDocument.uri.uri) {
            val command = readAction { renameCommand(params) } ?: return@withAnalysisContextAndFileSettings null
            executeCommandForEdit(command, lspClient) ?: WorkspaceEdit(documentChanges = emptyList())
        }

    /** The command of the rename of [renameWithModCommand], or null if it falls back to [LSRenameProcessor]. */
    context(server: LSServer, _: LSAnalysisContext)
    private fun renameCommand(params: RenameParams): ModCommandData? {
        val virtualFile = params.findVirtualFile() ?: return null
        val document = virtualFile.findDocument() ?: return null
        val psiFile = virtualFile.findPsiFile(project) ?: return null
        val offset = document.offsetByPosition(params.position)
        val target = renameCustomizer.extractTargets(psiFile, offset).firstOrNull() ?: return null
        // A package of several directories renames one directory of it in prepareRenameProcessor.
        if (target is PsiDirectoryContainer) return null
        val refactoring = ModPlanRenameRefactoring.getInstance()
        val startPlace = ModPlanRenameOptions.formatStartPlace(psiFile, TargetElementUtil.adjustOffset(psiFile, document, offset))
        val request = ModPlanRenameRefactoring.request(
            project, target, params.newName, substitute = true,
            ModPlanRenameOptions.withRenamersOfSettings(ModPlanOptionValues.EMPTY).with(ModPlanRenameOptions.SKIP_NON_PROJECT_USAGES, true)
                .with(ModPlanRenameOptions.START_PLACE, startPlace))
        @Suppress("DialogTitleCapitalization")
        val action = ModPlanCommandAction(refactoring, request, target, refactoring.title(), false)
        val actionContext = ActionContext(project, psiFile, offset, TextRange.create(offset, offset), null)
        if (action.getPresentation(actionContext) == null) return null
        return ModCommandData.from(action.perform(actionContext), actionContext, server)
    }

    /**
     * The range of the name at the position of [params]. The target search runs in each analysis wrapper of the
     * configuration, because a resolve in TypeScript can call the TSKotlin checker.
     */
    context(server: LSServer, handlerContext: LspHandlerContext)
    override suspend fun prepareRename(params: PrepareRenameParams): PrepareRenameResult? {
        return server.withAnalysisContext {
            withAllFileAnalysisWrappers(project) { prepareRenameRange(params) }
        }
    }

    context(_: LSAnalysisContext)
    private suspend fun prepareRenameRange(params: PrepareRenameParams): PrepareRenameResult? = readAction {
        val virtualFile = params.findVirtualFile() ?: return@readAction null
        val document = virtualFile.findDocument() ?: return@readAction null
        val offset = document.offsetByPosition(params.position)
        val psiFile = virtualFile.findPsiFile(project) ?: return@readAction null
        val target = renameCustomizer.extractTargets(psiFile, offset).firstOrNull()
        if (target == null || !canRename(target)) {
            throwRefactoringError(
                "This element cannot be renamed",
                RefactoringErrorCategory.REFUSAL,
                reason = HeadlessRenameFailure.TARGET_NOT_RENAMABLE.name,
            )
        }
        val adjustedOffset = TargetElementUtil.adjustOffset(psiFile, document, offset)
        // the client types the new name over the returned range, so only an identifier position can host it
        val text = document.charsSequence
        if (adjustedOffset >= text.length || !isNamePosition(text, adjustedOffset)) {
            throwRefactoringError("Rename is not available at this position", RefactoringErrorCategory.REFUSAL)
        }
        val leaf = PsiUtilCore.getElementAtOffset(psiFile, adjustedOffset)
        if (leaf is PsiFile) return@readAction PrepareRenameResult.Default(true)
        val range = renameRangeAt(psiFile, adjustedOffset) ?: injectedLeafRange(psiFile, offset)
            ?: referenceRangeInLeaf(psiFile, leaf, adjustedOffset) ?: leaf.textRange
        if (range == null || range.isEmpty) return@readAction PrepareRenameResult.Default(true)
        val placeholder = placeholderFor(range.substring(text.toString()))
        PrepareRenameResult.Labeled(range.toLspRange(document), renamedNameOrPlaceholder(target, placeholder))
    }

    /**
     * The name of the element that the rename renames, as the rename dialog of the IDE shows it, if [placeholder] is the name of
     * [target]. Else [placeholder]: the text under the caret names [target] in another form, such as a Kotlin access of a Java getter.
     */
    private fun renamedNameOrPlaceholder(target: PsiElement, placeholder: String): String {
        if (!canRenameWithModPlan(target)) return placeholder
        if ((target as? PsiNamedElement)?.name != placeholder) return placeholder
        val renamedElement = ModPlanRenameRefactoring.findRenamedElement(target.project, target) as? PsiNamedElement
        return renamedElement?.name ?: placeholder
    }

    private fun canRenameWithModPlan(target: PsiElement): Boolean {
        val request = ModPlanRenameRefactoring.request(target.project, target, "", substitute = true, ModPlanOptionValues.EMPTY)
        return ModPlanRenameRefactoring.getInstance().isSupported(request)
    }

    /**
     * Whether [target] can be renamed: the ModPlan engine supports it, or [HeadlessRenameProcessor] renames it, as [LSRenameProcessor]
     * falls back to it.
     */
    private fun canRename(target: PsiElement): Boolean {
        return canRenameWithModPlan(target) || HeadlessRenameProcessor.canRename(target)
    }

    protected open fun placeholderFor(identifierText: String): String = identifierText

    /**
     * Whether the character at [offset] of [text] is a part of a name, so that the client can type a new name over its token.
     * A language with another form of a name overrides it.
     */
    protected open fun isNamePosition(text: CharSequence, offset: Int): Boolean = Character.isJavaIdentifierPart(text[offset])

    /**
     * The range the client edits when the name under the caret is a part of a bigger token, such as a
     * segment of a path in a string. Null takes the token under the caret.
     */
    protected open fun renameRangeAt(psiFile: PsiFile, offset: Int): TextRange? = null

    /** The host range of the token at [offset] in the injected file there, such as an alias in a JPQL query of a Java string. */
    private fun injectedLeafRange(psiFile: PsiFile, offset: Int): TextRange? {
        val (injectedFile, injectedOffset) = lsFindInjectedFileAt(psiFile, offset) ?: return null
        val injectedPsi = injectedFile.psiFile
        val adjustedOffset = TargetElementUtil.adjustOffset(injectedPsi, injectedFile.documentWindow, injectedOffset)
        val leaf = PsiUtilCore.getElementAtOffset(injectedPsi, adjustedOffset).takeIf { it !is PsiFile } ?: return null
        return injectedFile.hostRange(leaf.textRange, offset)
    }

    /**
     * The range of the reference at [offset] if it is a part of [leaf], such as a bean name in a string literal. Null if no reference is
     * there, or the reference covers the whole leaf.
     */
    private fun referenceRangeInLeaf(psiFile: PsiFile, leaf: PsiElement, offset: Int): TextRange? {
        val reference = psiFile.findReferenceAt(offset) ?: return null
        return ReferenceRange.getAbsoluteRanges(reference)
            .firstOrNull { it.containsOffset(offset) && leaf.textRange.contains(it) && it != leaf.textRange }
    }

    context(server: LSServer, handlerContext: LspHandlerContext)
    override suspend fun renameFile(params: FileRename): WorkspaceEdit? {
        val edits = server.withWriteAnalysisContext {
            val processor = readAction {
                // check that a file was already renamed on the previous step
                if (params.newUri.findVirtualFile() != null) return@readAction null

                val nameChange = computeNameChange(params.oldUri, params.newUri, false) ?: return@readAction null
                val virtualFile = params.oldUri.findVirtualFile() ?: return@readAction null
                val psiFile = virtualFile.findPsiFile(project) ?: return@readAction null
                val target = getTargetClass(psiFile, nameChange.oldName.fileName) ?: psiFile
                val newName = if (target is PsiFile) nameChange.newName.fullName() else nameChange.newName.fileName
                LSRenameProcessor.create(RenameContext(target, newName, runsAutomaticRenamers = processorRunsAutomaticRenamers))
            } ?: return@withWriteAnalysisContext null

            doRefactoring(processor, DiffGranularity.WORD, params.oldUri, true)
                .also { failRenameIfRefused(processor, showNotificationWithError = true) }
        }

        return WorkspaceEdit(documentChanges = edits)
    }

    protected abstract fun getTargetClass(psiFile: PsiFile, name: String): PsiElement?
}
