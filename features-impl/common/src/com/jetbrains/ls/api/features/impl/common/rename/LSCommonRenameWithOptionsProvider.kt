// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.rename

import com.intellij.modcommand.ActionContext
import com.intellij.openapi.application.readAction
import com.intellij.openapi.vfs.findDocument
import com.intellij.openapi.vfs.findPsiFile
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.project
import com.jetbrains.ls.api.core.util.findVirtualFile
import com.jetbrains.ls.api.core.util.toTextRange
import com.jetbrains.ls.api.core.withAnalysisContextAndFileSettings
import com.jetbrains.ls.api.features.codeActions.LSCodeActionProvider
import com.jetbrains.ls.api.features.impl.common.modcommands.ModCommandFix
import com.jetbrains.ls.api.features.impl.common.modcommands.applyFixCodeAction
import com.jetbrains.ls.api.features.impl.common.modcommands.registerLazyFixes
import com.jetbrains.ls.api.features.impl.common.modcommands.toLazyFix
import com.jetbrains.ls.api.features.language.LSLanguage
import com.jetbrains.ls.api.features.withFileAnalysisWrappers
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.CodeAction
import com.jetbrains.lsp.protocol.CodeActionKind
import com.jetbrains.lsp.protocol.CodeActionParams
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** The kinds of the code actions of the rename. */
object RenameActionKind {
    /** Renames the symbol at the caret after a form that asks the new name and the search in comments and text occurrences. */
    val RefactorRewriteRename: CodeActionKind = CodeActionKind("refactor.rewrite.rename")
}

/**
 * The rename of the symbol at the caret with the search options, see [LSRenameProviderBase.createRenameWithOptionsAction]. F2 renames with
 * no search, so this action is the way to rename the name in comments and text occurrences too. The action is offered without a search,
 * as a lazy fix, and only to a client that declares `editOptions`: the form of the action asks the new name.
 */
class LSCommonRenameWithOptionsProvider(private val renameProvider: LSRenameProviderBase) : LSCodeActionProvider {
    override val supportedLanguages: Set<LSLanguage> get() = renameProvider.supportedLanguages

    override val providesOnlyKinds: Set<CodeActionKind> get() = setOf(RenameActionKind.RefactorRewriteRename)

    context(server: LSServer, handlerContext: LspHandlerContext)
    override fun getCodeActions(params: CodeActionParams): Flow<CodeAction> = flow {
        // The form of the inline rename of Light has the same options, so Light does not need the action.
        if (!server.config.clientSupportsEditOptions || server.config.clientSupportsInlineRename) return@flow
        val fixes = server.withAnalysisContextAndFileSettings(params.textDocument.uri.uri) {
            withFileAnalysisWrappers(params.textDocument, project) {
                readAction {
                    val virtualFile = params.textDocument.findVirtualFile() ?: return@readAction emptyList()
                    val document = virtualFile.findDocument() ?: return@readAction emptyList()
                    val psiFile = virtualFile.findPsiFile(project) ?: return@readAction emptyList()
                    val selection = params.range.toTextRange(document)
                    val action = renameProvider.createRenameWithOptionsAction(psiFile, document, selection.startOffset)
                                 ?: return@readAction emptyList()
                    val actionContext = ActionContext(project, psiFile, selection.startOffset, selection, null)
                    val fix = action.toLazyFix(actionContext) ?: return@readAction emptyList()
                    registerLazyFixes(server, virtualFile, listOf(fix)).map { ModCommandFix(fix.name, it) }
                }
            }
        }
        for ((name, data) in fixes) {
            emit(applyFixCodeAction(name, RenameActionKind.RefactorRewriteRename, data, emptyMap()))
        }
    }
}
