// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.extract

import com.intellij.modcommand.ActionContext
import com.intellij.modcommand.ModCommandAction
import com.intellij.openapi.application.readAction
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.util.findVirtualFile
import com.jetbrains.ls.api.core.withAnalysisContextAndFileSettings
import com.jetbrains.ls.api.features.codeActions.LSCodeActionProvider
import com.jetbrains.ls.api.features.impl.common.modcommands.applyFixCodeAction
import com.jetbrains.ls.api.features.impl.common.modcommands.toModCommandFixes
import com.jetbrains.ls.api.features.language.LSLanguage
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.CodeAction
import com.jetbrains.lsp.protocol.CodeActionKind
import com.jetbrains.lsp.protocol.CodeActionParams
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow

/**
 * The Introduce Parameter of the selected expression on the ModPlan engine, for the languages in [supportedLanguages]. The client answers
 * the questions of the popups of the refactoring, such as the method to add the parameter to, in the menus of `intellij/chooseAction`.
 * Java asks no name: the parameter gets the suggested one, and the client renames it inplace after the change; Kotlin asks the name in a
 * form of `intellij/editOptions`. Every run asks a menu, so a client that does not declare both `editOptions` and `actionChooser` is not
 * offered the action.
 *
 * The action is offered without a search, as a lazy fix: the usages of the method are searched only when the client runs it. A client
 * without `lazyIntentions` would get the fix performed at once, which is the whole search, so it is not offered the action.
 *
 * @param kind the kind of the action, see [ExtractActionKind.isOffered]
 * @param createAction the action of the expression or the local variable that the selection of the context holds, as the legacy handler
 * of the language takes them; null if there is none, or the refactoring does not apply to it. The menus are asked only when the client runs
 * the action.
 */
class LSCommonIntroduceParameterProvider(
    override val supportedLanguages: Set<LSLanguage>,
    private val kind: CodeActionKind,
    private val createAction: (ActionContext) -> ModCommandAction?,
) : LSCodeActionProvider {
    override val providesOnlyKinds: Set<CodeActionKind> get() = setOf(kind)

    context(server: LSServer, handlerContext: LspHandlerContext)
    override fun getCodeActions(params: CodeActionParams): Flow<CodeAction> {
        val config = server.config
        if (!config.clientSupportsLazyIntentions || !config.clientSupportsEditOptions || !config.clientSupportsActionChooser ||
            !ExtractActionKind.isOffered(kind, params)) {
            return emptyFlow()
        }
        return flow {
            val fixes = server.withAnalysisContextAndFileSettings(params.textDocument.uri.uri) {
                readAction {
                    val virtualFile = params.textDocument.findVirtualFile() ?: return@readAction emptyList()
                    val actionContext = createActionContext(virtualFile, params) ?: return@readAction emptyList()
                    createAction(actionContext)?.toModCommandFixes(actionContext) ?: emptyList()
                }
            }
            for (fix in fixes) {
                emit(applyFixCodeAction(fix.name, kind, fix.data, emptyMap(), priority = fix.priority))
            }
        }
    }
}
