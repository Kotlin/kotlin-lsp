// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.rename

import com.intellij.codeInsight.TargetElementUtil
import com.intellij.codeInspection.util.IntentionName
import com.intellij.modcommand.ActionContext
import com.intellij.modcommand.ModTriggerFeatureUsed
import com.intellij.openapi.application.readAction
import com.intellij.openapi.editor.Document
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.util.text.StringUtil
import com.intellij.openapi.vfs.findDocument
import com.intellij.openapi.vfs.findPsiFile
import com.intellij.psi.PsiDirectoryContainer
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiFileSystemItem
import com.intellij.psi.PsiNamedElement
import com.intellij.psi.ReferenceRange
import com.intellij.psi.util.PsiUtilCore
import com.intellij.refactoring.RefactoringBundle
import com.intellij.refactoring.modplan.ModPlan
import com.intellij.refactoring.modplan.ModPlanCommandAction
import com.intellij.refactoring.modplan.ModPlanConflictKind
import com.intellij.refactoring.modplan.ModPlanOptionValues
import com.intellij.refactoring.modplan.rename.ModPlanInlineRename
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
import com.jetbrains.ls.api.features.LspServerBundle
import com.jetbrains.ls.api.features.impl.common.processors.doRefactoring
import com.jetbrains.ls.api.features.impl.common.processors.failRenameIfRefused
import com.jetbrains.ls.api.features.language.LSLanguage
import com.jetbrains.ls.api.features.rename.InlineRenameData
import com.jetbrains.ls.api.features.rename.LSRenameProvider
import com.jetbrains.ls.api.features.textEdits.TextEditsComputer.DiffGranularity
import com.jetbrains.ls.api.features.withAllFileAnalysisWrappers
import com.jetbrains.ls.kotlinLsp.requests.core.ModCommandData
import com.jetbrains.ls.kotlinLsp.requests.core.executeCommandForEdit
import com.jetbrains.ls.snapshot.api.impl.core.toFileUrl
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.implementation.lspClient
import com.jetbrains.lsp.protocol.FileRename
import com.jetbrains.lsp.protocol.MessageType
import com.jetbrains.lsp.protocol.PrepareRenameParams
import com.jetbrains.lsp.protocol.PrepareRenameResult
import com.jetbrains.lsp.protocol.RenameFile
import com.jetbrains.lsp.protocol.RenameParams
import com.jetbrains.lsp.protocol.RenameParamsIntellij
import com.jetbrains.lsp.protocol.ShowMessageNotificationType
import com.jetbrains.lsp.protocol.ShowMessageParams
import com.jetbrains.lsp.protocol.URI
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
     * [RenameContext.runsAutomaticRenamers]. The processor asks no question. It renames in [rename] and [renameFile] when the client does
     * not declare `editOptions`, or [renameWithModCommand] or [renameFileWithModPlan] falls back. In [rename], a client with `editOptions`
     * runs the renamers always. [renameFileWithModPlan] runs the same renamers as the processor.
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
        runRenameCommand(params.textDocument.uri.uri) { renameCommand(params) }

    context(server: LSServer, handlerContext: LspHandlerContext)
    private suspend fun runRenameCommand(uri: URI, createCommand: context(LSAnalysisContext) () -> ModCommandData?): WorkspaceEdit? =
        server.withAnalysisContextAndFileSettings(uri) {
            val command = readAction { createCommand() } ?: return@withAnalysisContextAndFileSettings null
            executeCommandForEdit(command, lspClient) ?: WorkspaceEdit(documentChanges = emptyList())
        }

    /** The command of the rename of [renameWithModCommand], or null if it falls back to [LSRenameProcessor]. */
    context(server: LSServer, _: LSAnalysisContext)
    private fun renameCommand(params: RenameParams): ModCommandData? {
        val virtualFile = params.findVirtualFile() ?: return null
        val document = virtualFile.findDocument() ?: return null
        val psiFile = virtualFile.findPsiFile(project) ?: return null
        val offset = document.offsetByPosition(params.position)
        val target = renameCustomizer.extractTargets(psiFile, offset).singleOrNull() ?: return null
        return createRenameCommand(psiFile, document, offset, target, params.newName, params.intellij)
    }

    /**
     * The command of the rename of the file of [params] with no new name: the rename form asks the new name. Null if the ModPlan engine
     * does not support the target.
     */
    context(server: LSServer, _: LSAnalysisContext)
    private fun renameFileCommand(params: FileRename): ModCommandData? {
        val virtualFile = params.oldUri.findVirtualFile() ?: return null
        val document = virtualFile.findDocument() ?: return null
        val psiFile = virtualFile.findPsiFile(project) ?: return null
        // The rename of a file renames its class with the same name, as the Java project view shows the class instead of the file.
        //   Foo.java with the class Foo  -> the class Foo, and the file follows it
        //   foo.txt                      -> the file
        val target = getTargetClass(psiFile, virtualFile.nameWithoutExtension) ?: psiFile
        return createRenameCommand(psiFile, document, 0, target, "", null)
    }

    context(server: LSServer, _: LSAnalysisContext)
    private fun createRenameCommand(
        psiFile: PsiFile,
        document: Document,
        offset: Int,
        target: PsiElement,
        newName: String,
        options: RenameParamsIntellij?,
    ): ModCommandData? {
        val searchValues = createSearchValues(newName, options)
        val action = createRenameAction(psiFile, document, offset, target, newName, searchValues,
                                        ModPlanRenameRefactoring.getInstance().title(), loadsRememberedValues = newName.isEmpty()) ?: return null
        val actionContext = ActionContext(project, psiFile, offset, TextRange.create(offset, offset), null)
        if (action.getPresentation(actionContext) == null) return null
        // The form of an empty name starts with the remembered values, so the values that the user chose in the editor are kept first.
        if (options?.searchInComments != null || options?.searchTextOccurrences != null) {
            ModPlanRenameRefactoring.findRenamedElement(project, target)?.let { renamed ->
                ModPlanInlineRename.rememberSearchOptions(renamed, options.searchInComments, options.searchTextOccurrences)
            }
        }
        return ModCommandData.from(action.perform(actionContext), actionContext, server)
    }

    /**
     * The action "Rename with Options…" of the target at [offset]. It asks the new name with the search options. They start
     * from the values that the settings remember, and the settings keep the answers. Then it asks the other questions of the rename, as
     * F2 does.
     *
     * @return null if the language renames with no ModPlan engine, or the target is a file or a directory
     */
    context(_: LSAnalysisContext)
    internal fun createRenameWithOptionsAction(psiFile: PsiFile, document: Document, offset: Int): ModPlanCommandAction? {
        if (!renamesWithModCommand) return null
        val target = renameCustomizer.extractTargets(psiFile, offset).singleOrNull() ?: return null
        if (target is PsiFileSystemItem) return null
        return createRenameAction(psiFile, document, offset, target, "", ModPlanOptionValues.EMPTY,
                                  LspServerBundle.message("command.rename.with.options"), loadsRememberedValues = true)
    }

    /**
     * @param newName               the new name; empty to ask it in the form of the search options, as "More options" of the inline
     *                              rename does
     * @param searchValues          the search options that the rename does not ask, and the start name of the form
     * @param loadsRememberedValues see [ModPlanCommandAction]
     * @return null if the target is a package of several directories: [prepareRenameProcessor] renames one directory of it
     */
    context(_: LSAnalysisContext)
    private fun createRenameAction(
        psiFile: PsiFile,
        document: Document,
        offset: Int,
        target: PsiElement,
        newName: String,
        searchValues: ModPlanOptionValues,
        text: @IntentionName String,
        loadsRememberedValues: Boolean,
    ): ModPlanCommandAction? {
        if (target is PsiDirectoryContainer) return null
        val startPlace = ModPlanRenameOptions.formatStartPlace(psiFile, TargetElementUtil.adjustOffset(psiFile, document, offset))
        val values = ModPlanRenameOptions.withRenamersOfSettings(searchValues)
            .with(ModPlanRenameOptions.SKIP_NON_PROJECT_USAGES, true)
            .with(ModPlanRenameOptions.START_PLACE, startPlace)
        val request = ModPlanRenameRefactoring.request(project, target, newName, substitute = true, values)
        return ModPlanCommandAction(ModPlanRenameRefactoring.getInstance(), request, target, text, loadsRememberedValues)
    }

    /**
     * The search options that the rename to [newName] does not ask, and the start name of the form.
     *
     * For example:
     * ```
     * F2 in VS Code, no options                                       -> no search in comments and text occurrences, not asked
     * the inline rename of Light with searchInComments = true         -> the search in comments, not asked
     * the rename of a file in Light, an empty name and no options     -> the form asks the name and the search
     * ```
     */
    private fun createSearchValues(newName: String, options: RenameParamsIntellij?): ModPlanOptionValues {
        var result = ModPlanOptionValues.EMPTY
        if (options == null) {
            if (newName.isEmpty()) return result
            return result.with(ModPlanRenameOptions.SEARCH_IN_COMMENTS, false).with(ModPlanRenameOptions.SEARCH_TEXT_OCCURRENCES, false)
        }
        options.searchInComments?.let { result = result.with(ModPlanRenameOptions.SEARCH_IN_COMMENTS, it) }
        options.searchTextOccurrences?.let { result = result.with(ModPlanRenameOptions.SEARCH_TEXT_OCCURRENCES, it) }
        options.nameInForm?.let { result = result.with(ModPlanRenameOptions.NAME_IN_FORM, it) }
        return result
    }

    /**
     * The inline rename of the target at the position of [params], as the IDE renames a member in the editor: the client edits the name
     * at the caret and its other ranges in the same file. The rename after it changes the whole project.
     *
     * Null if the language renames with no ModPlan engine, or the target is a file or a directory. If [prepareRename] refuses the target,
     * the error goes to the client. If [ModPlanInlineRename.find] rejects the target or asks the new name first, the answer has
     * [InlineRenameData.askNewNameInForm] and no occurrences, as the IDE opens its rename dialog. The rename also asks the new name first
     * if the text at the caret is not the name of the target.
     */
    context(server: LSServer, handlerContext: LspHandlerContext)
    override suspend fun prepareInlineRename(params: PrepareRenameParams): InlineRenameData? {
        if (!renamesWithModCommand) return null
        return server.withAnalysisContext {
            withAllFileAnalysisWrappers(project) { readAction { findPreparedRename(params)?.let { inlineRenameData(it) } } }
        }
    }

    private fun inlineRenameData(preparedRename: PreparedRename): InlineRenameData? {
        val prepared = preparedRename.result as? PrepareRenameResult.Labeled ?: return null
        val target = preparedRename.target
        if (target is PsiFileSystemItem || target is PsiDirectoryContainer || !preparedRename.isRenamedWithModPlan) return null
        val document = preparedRename.document
        val nameRange = TextRange(document.offsetByPosition(prepared.range.start), document.offsetByPosition(prepared.range.end))
        val renamedElement = preparedRename.renamedElement
        // The text at the caret names the target in another form, so the user cannot type over the name, as in the IDE.
        //   Kotlin bean.count, the target is the Java getter getCount  -> AskNewName
        val inlineRename = if (renamedElement == null) {
            ModPlanInlineRename.AskNewName
        }
        else {
            ModPlanInlineRename.find(target, renamedElement, preparedRename.psiFile, nameRange)
        }
        return when (inlineRename) {
            is ModPlanInlineRename.Accepted -> InlineRenameData(
                range = prepared.range,
                placeholder = prepared.placeholder,
                occurrences = inlineRename.occurrences.map { it.toLspRange(document) },
                searchInComments = inlineRename.searchInComments,
                searchTextOccurrences = inlineRename.searchTextOccurrences,
                commentOccurrences = inlineRename.commentOccurrences.map { it.toLspRange(document) },
            )
            // The IDE opens its rename dialog when the inline rename cannot start, so the client asks the form.
            //   a field with more ranges than inplace.rename.segments.limit  -> askNewNameInForm
            ModPlanInlineRename.AskNewName, ModPlanInlineRename.Rejected -> InlineRenameData(
                range = prepared.range,
                placeholder = prepared.placeholder,
                occurrences = emptyList(),
                searchInComments = null,
                searchTextOccurrences = null,
                askNewNameInForm = true,
            )
        }
    }

    /**
     * The range of the name at the position of [params]. The target search runs in each analysis wrapper of the
     * configuration, because a resolve in TypeScript can call the TSKotlin checker.
     */
    context(server: LSServer, handlerContext: LspHandlerContext)
    override suspend fun prepareRename(params: PrepareRenameParams): PrepareRenameResult? {
        return server.withAnalysisContext {
            withAllFileAnalysisWrappers(project) { readAction { findPreparedRename(params)?.result } }
        }
    }

    /**
     * What [findPreparedRename] finds at a position, so that [inlineRenameData] searches nothing again.
     *
     * @param result the answer of [prepareRename]
     * @param isRenamedWithModPlan whether the ModPlan engine supports [target]
     * @param renamedElement the element that the ModPlan rename renames, see [ModPlanRenameRefactoring.findRenamedElement]. Null if the
     * text at the caret is not the name of [target], or the ModPlan engine does not rename [target]
     */
    private class PreparedRename(
        val result: PrepareRenameResult,
        val psiFile: PsiFile,
        val document: Document,
        val target: PsiElement,
        val isRenamedWithModPlan: Boolean,
        val renamedElement: PsiElement?,
    )

    /** The target at the position of [params] with the range of its name. It throws a refusal if the target cannot be renamed there. */
    context(_: LSAnalysisContext)
    private fun findPreparedRename(params: PrepareRenameParams): PreparedRename? {
        val virtualFile = params.findVirtualFile() ?: return null
        val document = virtualFile.findDocument() ?: return null
        val offset = document.offsetByPosition(params.position)
        val psiFile = virtualFile.findPsiFile(project) ?: return null
        val target = renameCustomizer.extractTargets(psiFile, offset).singleOrNull()
        val isRenamedWithModPlan = target != null && canRenameWithModPlan(target)
        // The ModPlan engine refuses a vetoed target only after the user typed the new name, so it is refused here.
        val isVetoed = isRenamedWithModPlan && ModPlanRenameRefactoring.isVetoed(target)
        // LSRenameProcessor falls back to HeadlessRenameProcessor, so a target of it can be renamed too.
        if (target == null || isVetoed || !isRenamedWithModPlan && !HeadlessRenameProcessor.canRename(target)) {
            throwRefactoringError(
                RefactoringBundle.message("error.cannot.be.renamed"),
                RefactoringErrorCategory.REFUSAL,
                reason = HeadlessRenameFailure.TARGET_NOT_RENAMABLE.name,
            )
        }
        val adjustedOffset = TargetElementUtil.adjustOffset(psiFile, document, offset)
        // the client types the new name over the returned range, so only an identifier position can host it
        val text = document.charsSequence
        if (adjustedOffset >= text.length || !isNamePosition(text, adjustedOffset)) {
            throwRefactoringError(RefactoringBundle.message("error.cannot.be.renamed"), RefactoringErrorCategory.REFUSAL)
        }
        val leaf = PsiUtilCore.getElementAtOffset(psiFile, adjustedOffset)
        val range = if (leaf is PsiFile) {
            null
        }
        else {
            renameRangeAt(psiFile, adjustedOffset) ?: injectedLeafRange(psiFile, offset)
            ?: referenceRangeInLeaf(psiFile, leaf, adjustedOffset) ?: leaf.textRange
        }
        if (range == null || range.isEmpty) {
            return PreparedRename(PrepareRenameResult.Default(true), psiFile, document, target, isRenamedWithModPlan, null)
        }
        val placeholder = placeholderFor(range.substring(text.toString()))
        // The placeholder is the name of the renamed element, as the rename dialog of the IDE shows it, if the text under the caret is
        // the name of the target. Else the text names the target in another form, such as a Kotlin access of a Java getter.
        val renamedElement = if (isRenamedWithModPlan && (target as? PsiNamedElement)?.name == placeholder) {
            ModPlanRenameRefactoring.findRenamedElement(target.project, target)
        }
        else {
            null
        }
        val renamedName = (renamedElement as? PsiNamedElement)?.name ?: placeholder
        val result = PrepareRenameResult.Labeled(range.toLspRange(document), renamedName)
        return PreparedRename(result, psiFile, document, target, isRenamedWithModPlan, renamedElement)
    }

    private fun canRenameWithModPlan(target: PsiElement): Boolean {
        val request = ModPlanRenameRefactoring.request(target.project, target, "", substitute = true, ModPlanOptionValues.EMPTY)
        return ModPlanRenameRefactoring.getInstance().isSupported(request)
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
        if (params.oldUri == params.newUri) {
            // No new name: the rename form of ModPlan asks it. LSRenameProcessor asks no question.
            if (!renamesWithModCommand || !server.config.clientSupportsEditOptions) return null
            return runRenameCommand(params.oldUri) { renameFileCommand(params) }
        }
        // temporary, a client without `editOptions`, such as idecli, can stop at an error, so a conflict stays an error for it.
        if (renamesWithModCommand && server.config.clientSupportsEditOptions) {
            renameFileWithModPlan(params)?.let { return it }
        }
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

    /**
     * Renames the file of [params] as [LSRenameProcessor] does, with no question, but in the read analysis context. The client renames the
     * file after this request whatever the answer is, so a conflict does not stop the edits: the client shows it as a warning.
     *
     * @return the edits without the rename of the file itself; null if the ModPlan engine refuses the rename, so that [LSRenameProcessor]
     * renames the file or reports the refusal
     */
    context(server: LSServer, handlerContext: LspHandlerContext)
    private suspend fun renameFileWithModPlan(params: FileRename): WorkspaceEdit? =
        server.withAnalysisContextAndFileSettings(params.oldUri) {
            val [command, conflicts] = readAction { planFileRename(params) } ?: return@withAnalysisContextAndFileSettings null
            val edit = executeCommandForEdit(command, lspClient) ?: return@withAnalysisContextAndFileSettings null
            if (conflicts.isNotEmpty()) {
                lspClient.notify(ShowMessageNotificationType, ShowMessageParams(MessageType.Warning, conflicts.joinToString("\n")))
            }
            val renamedFile = params.oldUri.toFileUrl()
            edit.copy(documentChanges = edit.documentChanges?.filterNot { it is RenameFile && it.oldUri.uri.toFileUrl() == renamedFile })
        }

    /** The command of the rename of the file of [params] with the messages of its conflicts, see [renameFileWithModPlan]. */
    context(server: LSServer, _: LSAnalysisContext)
    private fun planFileRename(params: FileRename): Pair<ModCommandData, List<String>>? {
        // The file was already renamed on the previous step.
        if (params.newUri.findVirtualFile() != null) return null
        val nameChange = computeNameChange(params.oldUri, params.newUri, false) ?: return null
        val psiFile = params.oldUri.findVirtualFile()?.findPsiFile(project) ?: return null
        val target = getTargetClass(psiFile, nameChange.oldName.fileName) ?: psiFile
        val newName = if (target is PsiFile) { nameChange.newName.fullName() } else { nameChange.newName.fileName }
        val renamers = if (processorRunsAutomaticRenamers) {
            ModPlanRenameOptions.withRenamersOfSettings(ModPlanOptionValues.EMPTY)
        }
        else {
            ModPlanOptionValues.EMPTY
        }
        val refactoring = ModPlanRenameRefactoring.getInstance()
        val request = ModPlanRenameRefactoring.request(project, target, newName, substitute = true,
                                                       renamers.with(ModPlanRenameOptions.SKIP_NON_PROJECT_USAGES, true))
        if (!refactoring.isSupported(request)) return null
        val plan = refactoring.plan(request) as? ModPlan.AcceptedPlan ?: return null
        // After a rename of a class, the client applies the edits and then asks about the file of the class. That rename is counted already.
        //   Foo.java with the class Foo, F2 renames Foo to Baz  -> Foo.java holds Baz here, not counted again
        // The same state without that rename is not counted at all:
        //   Foo.java holds the class Baz and no class Foo, the user renames Foo.java to Baz.java in the file explorer
        val classWithNewName = getTargetClass(psiFile, nameChange.newName.fileName)
        // A language without such classes, such as SQL, gives the file itself.
        val isClassAlreadyRenamed = target == psiFile && classWithNewName != null && classWithNewName != psiFile
        val command = if (isClassAlreadyRenamed) {
            plan.execution.command
        }
        else {
            plan.execution.command.andThen(ModTriggerFeatureUsed(refactoring.id()))
        }
        val commandData = ModCommandData.from(command, ActionContext(project, psiFile, 0, TextRange.EMPTY_RANGE, null), server) ?: return null
        val conflicts = plan.conflicts.conflicts
            .filter { it.kind == ModPlanConflictKind.FIXABLE || it.kind == ModPlanConflictKind.BROKEN }
            .flatMap { conflict -> conflict.messages.map { StringUtil.removeHtmlTags(it, true) } }
        return commandData to conflicts
    }

    protected abstract fun getTargetClass(psiFile: PsiFile, name: String): PsiElement?
}
