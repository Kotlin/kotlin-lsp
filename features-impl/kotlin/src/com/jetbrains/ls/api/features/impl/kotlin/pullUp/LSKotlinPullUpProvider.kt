// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.kotlin.pullUp

import com.intellij.modcommand.ActionContext
import com.intellij.openapi.application.readAction
import com.intellij.openapi.vfs.findDocument
import com.intellij.openapi.vfs.findPsiFile
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.project
import com.jetbrains.ls.api.core.util.findVirtualFile
import com.jetbrains.ls.api.core.util.isSource
import com.jetbrains.ls.api.core.util.toTextRange
import com.jetbrains.ls.api.core.withAnalysisContextAndFileSettings
import com.jetbrains.ls.api.features.codeActions.LSCodeActionProvider
import com.jetbrains.ls.api.features.impl.common.modcommands.ModCommandFix
import com.jetbrains.ls.api.features.impl.common.modcommands.applyFixCodeAction
import com.jetbrains.ls.api.features.impl.common.modcommands.registerLazyFixes
import com.jetbrains.ls.api.features.impl.common.modcommands.toLazyFix
import com.jetbrains.ls.api.features.impl.kotlin.language.LSKotlinLanguage
import com.jetbrains.ls.api.features.language.LSLanguage
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.CodeAction
import com.jetbrains.lsp.protocol.CodeActionKind
import com.jetbrains.lsp.protocol.CodeActionParams
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.jetbrains.kotlin.idea.k2.refactoring.pullUp.createKotlinPullUpAction
import org.jetbrains.kotlin.psi.KtClassBody
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtNamedDeclaration
import org.jetbrains.kotlin.psi.KtParameter

/** The kind of the pull up action. It is the kind of the Java pull up action, so a client treats both the same. */
private val RefactorRewritePullUp: CodeActionKind = CodeActionKind("refactor.rewrite.pullUp")

/**
 * The "Pull Members Up" action of the Kotlin class at the caret, or of the class of the declaration at the caret. The declaration at the
 * caret starts selected in the form. The pull up itself is in [createKotlinPullUpAction]: this provider only finds the class and the
 * declaration, and turns the action into a lazy fix.
 */
internal object LSKotlinPullUpProvider : LSCodeActionProvider {
    override val supportedLanguages: Set<LSLanguage> get() = setOf(LSKotlinLanguage)

    override val providesOnlyKinds: Set<CodeActionKind> get() = setOf(RefactorRewritePullUp)

    context(server: LSServer, handlerContext: LspHandlerContext)
    override fun getCodeActions(params: CodeActionParams): Flow<CodeAction> = flow {
        if (!params.textDocument.isSource()) return@flow
        val fixes = server.withAnalysisContextAndFileSettings(params.textDocument.uri.uri) {
            readAction {
                val virtualFile = params.textDocument.findVirtualFile() ?: return@readAction emptyList()
                val document = virtualFile.findDocument() ?: return@readAction emptyList()
                val psiFile = virtualFile.findPsiFile(project) ?: return@readAction emptyList()
                val selection = params.range.toTextRange(document)
                val leaf = psiFile.findElementAt(selection.startOffset) ?: return@readAction emptyList()
                // The caret gives the source class and the member that starts selected:
                // 1. on `A` of `class A : Mid()`: the class `A`, and no member;
                // 2. on `a` of `fun bar(a: Int)` in `A`: the class `A` and the member `bar`, as the test data `kotlin/parameterAtCaret`;
                // 3. on a blank line of the body of `A`: the class `A`, and no member.
                val declaration = findClassOrMember(leaf)
                val sourceClass = declaration as? KtClassOrObject
                                  ?: PsiTreeUtil.getParentOfType(declaration ?: leaf, KtClassOrObject::class.java)
                                  ?: return@readAction emptyList()
                val member = declaration?.takeIf { it !== sourceClass }
                val action = createKotlinPullUpAction(project, sourceClass, member) ?: return@readAction emptyList()
                val actionContext = ActionContext(project, psiFile, selection.startOffset, selection, null)
                val fix = action.toLazyFix(actionContext) ?: return@readAction emptyList()
                registerLazyFixes(server, virtualFile, listOf(fix)).map { ModCommandFix(fix.name, it) }
            }
        }
        for ((name, data) in fixes) {
            emit(applyFixCodeAction(name, RefactorRewritePullUp, data, emptyMap()))
        }
    }

    /**
     * @return the nearest class or member of a class around [leaf]: a declaration of a class body, or a property of a primary
     * constructor. For example, the caret on `a` in `fun foo(a: Int)` gives `foo`, as a parameter of a function is no member. The caret
     * on `n` in `class B(val n: Int)` gives `n`, and the caret on `x` in `val x = 1` of a function body gives the function.
     */
    private fun findClassOrMember(leaf: PsiElement): KtNamedDeclaration? =
        generateSequence(PsiTreeUtil.getParentOfType(leaf, KtNamedDeclaration::class.java, false)) {
            PsiTreeUtil.getParentOfType(it, KtNamedDeclaration::class.java, true)
        }.firstOrNull { it is KtClassOrObject || it.parent is KtClassBody || (it is KtParameter && it.hasValOrVar()) }
}
