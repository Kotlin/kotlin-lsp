// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.kotlin.inline

import com.intellij.codeInsight.TargetElementUtil
import com.intellij.openapi.application.readAction
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.impl.ImaginaryEditor
import com.intellij.openapi.util.Ref
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.findDocument
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiReference
import com.intellij.refactoring.RefactoringBundle
import com.intellij.refactoring.actions.BaseRefactoringAction
import com.intellij.refactoring.listeners.RefactoringEventData
import com.intellij.refactoring.listeners.impl.RefactoringTransaction
import com.intellij.usageView.UsageInfo
import com.intellij.util.containers.MultiMap
import com.jetbrains.ls.api.core.LSAnalysisContext
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.processors.LSRefactoringProcessor
import com.jetbrains.ls.api.core.processors.runReadActionInBgt
import com.jetbrains.ls.api.core.project
import com.jetbrains.ls.api.core.util.findPsiFile
import com.jetbrains.ls.api.core.util.isSource
import com.jetbrains.ls.api.core.util.toLspRange
import com.jetbrains.ls.api.core.util.uri
import com.jetbrains.ls.api.features.LspServerBundle
import com.jetbrains.ls.api.features.commands.LspCommand
import com.jetbrains.ls.api.features.impl.common.inline.InlineActionKind
import com.jetbrains.ls.api.features.impl.common.processors.doRefactoring
import com.jetbrains.ls.api.features.impl.common.utils.LSRefactoringMemberProviderBase
import com.jetbrains.ls.api.features.impl.common.utils.findElementUnderCaret
import com.jetbrains.ls.api.features.impl.kotlin.language.LSKotlinLanguage
import com.jetbrains.ls.api.features.language.LSLanguage
import com.jetbrains.ls.api.features.textEdits.TextEditsComputer.DiffGranularity
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.CodeActionKind
import org.jetbrains.annotations.Nls
import org.jetbrains.kotlin.idea.base.resources.KotlinBundle
import org.jetbrains.kotlin.idea.codeinsight.utils.isRecursive
import org.jetbrains.kotlin.idea.k2.refactoring.inline.KotlinInlineFunctionProcessor
import org.jetbrains.kotlin.idea.refactoring.inline.AbstractKotlinInlineFunctionHandler
import org.jetbrains.kotlin.psi.KtNamedFunction

internal object LSKotlinInlineFunctionProvider :
    LSRefactoringMemberProviderBase<LSKotlinInlineFunctionProvider.InlineFunctionContext>() {

    override val commandName: String = "refactor.inline.function.kotlin"
    override val descriptorTitle: @LspCommand String = LspServerBundle.message("command.inline.function")
    override val actionKind: CodeActionKind = InlineActionKind.RefactorInlineMethod
    override val supportedLanguages: Set<LSLanguage> = setOf(LSKotlinLanguage)

    context(analysisContext: LSAnalysisContext)
    override fun getChoices(file: VirtualFile, selectedRange: TextRange): ChoicesResult? {
        val psiFile = file.findPsiFile() ?: return null
        val editor = ImaginaryEditor(analysisContext.project, psiFile.fileDocument)
        val function = findFunction(editor, psiFile, selectedRange) ?: return null
        if (!function.hasBody()) return ChoicesResult.Error(AbstractKotlinInlineFunctionHandler.noBodyToInlineFunctionConflictMessage(function))
        // Inlining a library function ("All usages in the project") is not supported yet.
        // The analysis snapshot is read-only, so `isWritable` cannot tell a library from a source file here.
        val declarationFile = function.containingFile.virtualFile ?: return null
        if (!declarationFile.uri.isSource()) return null
        val reference = findReference(editor, selectedRange, function)

        if (function.isRecursive()) {
            if (reference == null) {
                return ChoicesResult.Error(
                    RefactoringBundle.getCannotRefactorMessage(
                        KotlinBundle.message("text.inline.recursive.function.is.supported.only.on.references")
                    )
                )
            }
            return ChoicesResult.Choices(listOf(thisUsageOnlyTitle), selectedRange)
        }

        val choices = buildList {
            add(removeFunctionTitle)
            add(keepFunctionTitle)
            if (reference != null) add(thisUsageOnlyTitle)
        }
        return ChoicesResult.Choices(choices, selectedRange)
    }

    context(analysisContext: LSAnalysisContext)
    override fun getWriteContext(file: VirtualFile, selection: TextRange, choice: String): InlineFunctionContext {
        val psiFile = file.findPsiFile() ?: error("PSI file not found for: ${file.path}")
        val editor = ImaginaryEditor(analysisContext.project, psiFile.fileDocument)
        val function = findFunction(editor, psiFile, selection)
            ?: error("The function is not found at the listed position.")
        return InlineFunctionContext(
            file = file,
            selection = selection,
            function = function,
            reference = findReference(editor, selection, function),
            inlineThisOnly = choice == thisUsageOnlyTitle,
            deleteAfter = choice == removeFunctionTitle,
        )
    }

    context(server: LSServer, analysisContext: LSAnalysisContext, handlerContext: LspHandlerContext)
    override suspend fun executeRefactoring(context: InlineFunctionContext): RefactoringResult {
        val document = context.file.findDocument() ?: error("Document not found for file: ${context.file.path}")
        val marker = document.createRangeMarker(context.selection)
        // The constructor computes the refactoring scope from the PSI.
        val processor = readAction {
            KotlinInlineFunctionProcessor(
                declaration = context.function,
                reference = context.reference,
                inlineThisOnly = context.inlineThisOnly,
                deleteAfter = context.deleteAfter,
                editor = null,
                project = project,
            )
        }
        val edits = doRefactoring(
            processor = LSKotlinInlineFunctionProcessor(
                declaration = context.function,
                processor = processor,
            ),
            granularity = DiffGranularity.WORD,
            uriToSkip = null,
            showNotificationWithError = true,
        )
        val range = readAction { if (marker.isValid) marker.textRange.toLspRange(document) else null }
        return RefactoringResult(changes = edits, navigationRange = range)
    }

    /**
     * @see BaseRefactoringAction.getElementAtCaret
     */
    private fun findFunction(editor: Editor, file: PsiFile, range: TextRange): KtNamedFunction? {
        val candidate = findElementUnderCaret(editor, range.endOffset) ?: BaseRefactoringAction.getElementAtCaret(editor, file)
        val function = candidate?.navigationElement as? KtNamedFunction ?: return null
        if (function.nameIdentifier == null) return null
        return function
    }

    /** The reference under the caret, when it points at [function]. */
    private fun findReference(editor: Editor, range: TextRange, function: KtNamedFunction): PsiReference? {
        val reference = TargetElementUtil.findReference(editor, range.endOffset) ?: return null
        return reference.takeIf { it.resolve()?.navigationElement == function }
    }

    private val removeFunctionTitle: @Nls String get() = LspServerBundle.message("command.inline.function.all.usages.remove.function")
    private val keepFunctionTitle: @Nls String get() = LspServerBundle.message("command.inline.function.all.usages.keep.function")
    private val thisUsageOnlyTitle: @Nls String get() = LspServerBundle.message("command.inline.function.this.usage.keep.function")

    internal data class InlineFunctionContext(
        val file: VirtualFile,
        val selection: TextRange,
        val function: KtNamedFunction,
        val reference: PsiReference?,
        val inlineThisOnly: Boolean,
        val deleteAfter: Boolean,
    )
}

/**
 * Runs [KotlinInlineFunctionProcessor] with conflict reporting through the language server.
 */
private class LSKotlinInlineFunctionProcessor(
    private val declaration: KtNamedFunction,
    private val processor: KotlinInlineFunctionProcessor,
) : LSRefactoringProcessor {
    override fun findUsages(): Array<UsageInfo> = processor.findUsages()

    override fun collectConflicts(refUsages: Ref<Array<UsageInfo>>, conflicts: MultiMap<PsiElement, String>) {
        runReadActionInBgt(declaration.project) {
            processor.collectConflicts(refUsages.get(), conflicts)
        }
    }

    override fun processUsages(initialUsages: Array<UsageInfo>): Array<UsageInfo> = initialUsages

    override fun getFilesToSave(usages: Array<UsageInfo>): List<PsiFile> =
        usages.mapNotNull { it.file } + listOfNotNull(declaration.containingFile)

    override fun performRefactoring(usages: Array<UsageInfo>, transaction: RefactoringTransaction) {
        processor.performRefactoring(usages)
    }

    override fun createEventData(): RefactoringEventData = RefactoringEventData().apply { addElement(declaration) }
}
