// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.copy

import com.intellij.codeInspection.util.IntentionName
import com.intellij.modcommand.ActionContext
import com.intellij.modcommand.ModCommandAction
import com.intellij.modcommand.Presentation
import com.intellij.model.SymbolPointer
import com.intellij.openapi.application.readAction
import com.intellij.openapi.vfs.findDocument
import com.intellij.openapi.vfs.findPsiFile
import com.intellij.psi.PsiElement
import com.intellij.refactoring.RefactoringBundle
import com.intellij.refactoring.modplan.ModPlanCommandAction
import com.intellij.refactoring.modplan.ModPlanOptionValues
import com.intellij.refactoring.modplan.ModPlanRequest
import com.intellij.refactoring.modplan.copy.ModPlanCopyOptions
import com.intellij.refactoring.modplan.copy.ModPlanCopyRefactoring
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.project
import com.jetbrains.ls.api.core.util.findVirtualFile
import com.jetbrains.ls.api.core.util.toTextRange
import com.jetbrains.ls.api.core.withAnalysisContextAndFileSettings
import com.jetbrains.ls.api.features.codeActions.LSCodeActionProvider
import com.jetbrains.ls.api.features.impl.common.modcommands.LazyFix
import com.jetbrains.ls.api.features.impl.common.modcommands.ModCommandFix
import com.jetbrains.ls.api.features.impl.common.modcommands.applyFixCodeAction
import com.jetbrains.ls.api.features.impl.common.modcommands.registerLazyFixes
import com.jetbrains.ls.api.features.impl.common.modcommands.toLazyFix
import com.jetbrains.ls.api.features.language.LSLanguage
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.CodeAction
import com.jetbrains.lsp.protocol.CodeActionKind
import com.jetbrains.lsp.protocol.CodeActionParams
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow

/** The kinds of the code actions of the copy. */
object CopyActionKind {
    /** Copies the declaration or the file around the caret, or the directory of the file, and opens the copy. */
    val RefactorRewriteCopy: CodeActionKind = CodeActionKind("refactor.rewrite.copy")
}

/**
 * The copy of the declaration or the file around the caret, as a [ModCommandAction] of the languages in [supportedLanguages]. The client
 * answers the name and the place of the copy, and which existing files it overwrites, in the forms of `intellij/editOptions`. Without that
 * form the copy would keep the name and the place of the original, so a client that does not declare `editOptions` is not offered the
 * action.
 *
 * As the legacy copy action, the copy takes the leaf of the host file at the caret, with no resolve: a caret in a member, in a reference
 * to another class or in an injection copies the top-level declaration that contains it, a class in Java, also a function or a property in
 * Kotlin; a caret out of such a declaration, such as in the imports, copies the file.
 * LSP has no request on a directory, so a second action copies the directory of the file: a caret in `p/A.java` offers "Copy Class" and
 * "Copy directory p".
 *
 * @param copyTitle the text of the action that copies the given declaration, as the one of the legacy action
 * @param findCopiedDeclaration the top-level declaration that contains the leaf at the caret; null if the leaf is out of such a declaration
 */
class LSCommonCopyProvider(
    override val supportedLanguages: Set<LSLanguage>,
    private val copyTitle: (PsiElement) -> @IntentionName String,
    private val findCopiedDeclaration: (PsiElement) -> PsiElement?,
) : LSCodeActionProvider {
    override val providesOnlyKinds: Set<CodeActionKind> get() = setOf(CopyActionKind.RefactorRewriteCopy)

    context(server: LSServer, handlerContext: LspHandlerContext)
    override fun getCodeActions(params: CodeActionParams): Flow<CodeAction> {
        if (!server.config.clientSupportsEditOptions) return emptyFlow()
        return flow {
            val fixes = server.withAnalysisContextAndFileSettings(params.textDocument.uri.uri) {
                readAction {
                    val virtualFile = params.textDocument.findVirtualFile() ?: return@readAction emptyList()
                    val document = virtualFile.findDocument() ?: return@readAction emptyList()
                    val psiFile = virtualFile.findPsiFile(project) ?: return@readAction emptyList()
                    val selection = params.range.toTextRange(document)
                    val copiedDeclaration = psiFile.findElementAt(selection.startOffset)?.let(findCopiedDeclaration)
                    val target = copiedDeclaration ?: psiFile
                    val title = if (copiedDeclaration != null) {
                        copyTitle(copiedDeclaration)
                    }
                    else {
                        RefactoringBundle.message("copy.files.copy.file.0", psiFile.name)
                    }
                    val refactoring = ModPlanCopyRefactoring.getInstance()
                    val actionContext = ActionContext(project, psiFile, selection.startOffset, selection, null)
                    val createRequest = { copied: PsiElement ->
                        ModPlanRequest(project, listOf(SymbolPointer.of(copied)),
                                       ModPlanOptionValues.EMPTY.with(ModPlanCopyOptions.OPEN_IN_EDITOR, true))
                    }
                    // LSP creates only text files, so a copy of bytes is not offered.
                    val isCopyable = { request: ModPlanRequest ->
                        refactoring.isSupported(request) && !refactoring.hasBinaryCopies(request)
                    }
                    val targetRequest = createRequest(target)
                    val lazyFixes = mutableListOf<LazyFix>()
                    if (isCopyable(targetRequest)) {
                        ModPlanCommandAction(refactoring, targetRequest, target, title, false).toLazyFix(actionContext)?.let(lazyFixes::add)
                    }
                    // The copy of the root of the workspace would go out of the workspace, so it is not offered.
                    val directory = psiFile.containingDirectory?.takeIf { it.virtualFile.path != project.basePath }
                    // A walk over the directory on each request is slow, so only the file of the caret is checked, and the presentation
                    // does not check the directory; a file of bytes in the directory gives an error when the copy runs.
                    if (directory != null && isCopyable(createRequest(psiFile))) {
                        val directoryTitle = RefactoringBundle.message("copy.files.copy.directory.0", directory.name)
                        val directoryAction = object : ModPlanCommandAction(refactoring, createRequest(directory), directory,
                                                                            directoryTitle, false) {
                            override fun getPresentation(context: ActionContext): Presentation = Presentation.of(directoryTitle)
                        }
                        directoryAction.toLazyFix(actionContext)?.let(lazyFixes::add)
                    }
                    registerLazyFixes(server, virtualFile, lazyFixes).zip(lazyFixes) { data, fix -> ModCommandFix(fix.name, data) }
                }
            }
            for ((name, data) in fixes) {
                emit(applyFixCodeAction(name, CopyActionKind.RefactorRewriteCopy, data, emptyMap()))
            }
        }
    }
}
