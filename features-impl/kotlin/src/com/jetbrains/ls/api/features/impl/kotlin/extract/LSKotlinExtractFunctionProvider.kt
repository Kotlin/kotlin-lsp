// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.kotlin.extract

import com.intellij.diagnostic.rethrowControlFlowException
import com.intellij.openapi.application.readAction
import com.intellij.openapi.command.writeCommandAction
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.SmartPointerManager
import com.intellij.psi.util.startOffset
import com.intellij.refactoring.util.CommonRefactoringUtil
import com.jetbrains.ls.api.core.LSAnalysisContext
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.project
import com.jetbrains.ls.api.core.util.findPsiFile
import com.jetbrains.ls.api.core.util.toLspRange
import com.jetbrains.ls.api.core.util.uri
import com.jetbrains.ls.api.features.LspServerBundle
import com.jetbrains.ls.api.features.commands.LspCommand
import com.jetbrains.ls.api.features.impl.common.extract.ExtractActionKind
import com.jetbrains.ls.api.features.impl.common.utils.LSRefactoringMemberProviderBase
import com.jetbrains.ls.api.features.impl.kotlin.language.LSKotlinLanguage
import com.jetbrains.ls.api.features.language.LSLanguage
import com.jetbrains.ls.api.features.textEdits.TextEditsComputer.DiffGranularity
import com.jetbrains.ls.api.features.textEdits.TextEditsComputer.computeTextEdits
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.CodeActionKind
import com.jetbrains.lsp.protocol.DocumentUri
import com.jetbrains.lsp.protocol.TextDocumentEdit
import com.jetbrains.lsp.protocol.TextDocumentIdentifier
import org.jetbrains.kotlin.analysis.api.permissions.KaAllowAnalysisFromWriteAction
import org.jetbrains.kotlin.analysis.api.permissions.KaAllowAnalysisOnEdt
import org.jetbrains.kotlin.analysis.api.permissions.allowAnalysisFromWriteAction
import org.jetbrains.kotlin.analysis.api.permissions.allowAnalysisOnEdt
import org.jetbrains.kotlin.idea.k2.refactoring.extractFunction.KotlinFirExtractFunctionHandler
import org.jetbrains.kotlin.idea.refactoring.introduce.IntroduceRefactoringException
import org.jetbrains.kotlin.psi.KtFile

internal object LSKotlinExtractFunctionProvider :
    LSRefactoringMemberProviderBase<LSKotlinExtractFunctionProvider.ExtractFunctionContext>() {

    override val commandName: String = "refactor.extract.function.kotlin"
    override val descriptorTitle: @LspCommand String = LspServerBundle.message("command.extract.to.function")
    override val actionKind: CodeActionKind = ExtractActionKind.RefactorExtractFunction
    override val supportedLanguages: Set<LSLanguage> = setOf(LSKotlinLanguage)

    private val LOG = Logger.getInstance(LSKotlinExtractFunctionProvider::class.java)

    context(analysisContext: LSAnalysisContext)
    override fun getChoices(file: VirtualFile, selectedRange: TextRange): ChoicesResult? {
        val psiFile = file.findPsiFile() as? KtFile ?: return null
        return prepareExtraction(psiFile, selectedRange)?.use { extraction ->
            val errors = extraction.errorMessages
            if (errors != null) {
                ChoicesResult.Error(errors.joinToString("\n"))
            } else {
                ChoicesResult.Choices(listOf(descriptorTitle), extraction.selection)
            }
        }
    }

    context(analysisContext: LSAnalysisContext)
    override fun getWriteContext(file: VirtualFile, selection: TextRange, choice: String): ExtractFunctionContext =
        ExtractFunctionContext(file.findPsiFile() as KtFile, selection)

    @OptIn(KaAllowAnalysisOnEdt::class, KaAllowAnalysisFromWriteAction::class)
    context(server: LSServer, analysisContext: LSAnalysisContext, handlerContext: LspHandlerContext)
    override suspend fun executeRefactoring(context: ExtractFunctionContext): RefactoringResult {
        val oldText = readAction { context.file.fileDocument.text }
        val declaration = writeCommandAction(project, descriptorTitle) {
            allowAnalysisOnEdt {
                allowAnalysisFromWriteAction {
                    prepareExtraction(context.file, context.selection)?.use { extraction ->
                        check(extraction.errorMessages == null) { extraction.errorMessages.orEmpty() }
                        SmartPointerManager.createPointer(extraction.extract())
                    }
                }
            }
        } ?: return RefactoringResult.EMPTY

        return readAction {
            val document = context.file.fileDocument
            val uri = DocumentUri(context.file.virtualFile.uri)
            val nameIdentifier = declaration.element?.nameIdentifier
            if (nameIdentifier != null) {
                RefactoringResult(
                    listOf(
                        TextDocumentEdit(
                            TextDocumentIdentifier(uri, server.documents.getVersion(uri.uri)),
                            computeTextEdits(oldText, document.text, granularity = DiffGranularity.WORD),
                        )
                    ),
                    TextRange(nameIdentifier.startOffset, nameIdentifier.startOffset).toLspRange(document),
                )
            } else {
                RefactoringResult.EMPTY
            }
        }
    }

    private fun prepareExtraction(file: KtFile, selection: TextRange): KotlinFirExtractFunctionHandler.ExtractedResult? = try {
        KotlinFirExtractFunctionHandler.prepareExtractedResult(file, selection)
    } catch (_: IntroduceRefactoringException) {
        null
    } catch (_: CommonRefactoringUtil.RefactoringErrorHintException) {
        null
    } catch (e: Exception) {
        rethrowControlFlowException(e)
        LOG.error("Unexpected exception during extract function", e)
        null
    }

    internal data class ExtractFunctionContext(val file: KtFile, val selection: TextRange)
}