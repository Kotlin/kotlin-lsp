// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.selectionRange

import com.intellij.codeInsight.editorActions.SelectWordHandler
import com.intellij.diagnostic.rethrowControlFlowException
import com.intellij.lang.injection.InjectedLanguageManager
import com.intellij.openapi.application.readAction
import com.intellij.openapi.diagnostic.fileLogger
import com.intellij.openapi.editor.Document
import com.intellij.openapi.editor.EditorSettings
import com.intellij.openapi.editor.impl.ImaginaryEditor
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.vfs.findDocument
import com.intellij.openapi.vfs.findPsiFile
import com.intellij.psi.PsiFile
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.features.LSInjectedFile
import com.jetbrains.ls.api.core.features.lsFindInjectedFileAt
import com.jetbrains.ls.api.core.project
import com.jetbrains.ls.api.core.util.findVirtualFile
import com.jetbrains.ls.api.core.util.offsetByPosition
import com.jetbrains.ls.api.core.util.toLspRange
import com.jetbrains.ls.api.features.language.LSLanguage
import com.jetbrains.ls.api.features.selectionRange.LSSelectionRangeProvider
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.Range
import com.jetbrains.lsp.protocol.SelectionRange
import com.jetbrains.lsp.protocol.SelectionRangeParams
import java.lang.reflect.Proxy

private val LOG = fileLogger()

/**
 * The selection ranges of the "Extend Selection" action of the IDE: each step of [SelectWordHandler] from a position,
 * with the `extendWordSelectionHandler` extensions of the languages.
 *
 * In an injected fragment, the steps start in the injected file, as the action starts in the injected editor. They
 * continue in the host file after the range that covers the injected text, or after a range that is not one editable
 * fragment. A position without a range gets an empty range at the position.
 */
class LSCommonSelectionRangeProvider(override val supportedLanguages: Set<LSLanguage>) : LSSelectionRangeProvider {
    context(server: LSServer, handlerContext: LspHandlerContext)
    override suspend fun getSelectionRanges(params: SelectionRangeParams): List<SelectionRange>? = server.withAnalysisContext {
        readAction {
            val virtualFile = params.textDocument.findVirtualFile() ?: return@readAction null
            val psiFile = virtualFile.findPsiFile(project) ?: return@readAction null
            val document = virtualFile.findDocument() ?: return@readAction null
            params.positions.map { position ->
                val offset = document.offsetByPosition(position)
                val ranges = selectionRanges(project, psiFile, document, offset)
                ranges.foldRight(null as SelectionRange?) { range, parent -> SelectionRange(range.toLspRange(document), parent) }
                ?: SelectionRange(Range(position, position))
            }
        }
    }
}

/** The ranges of the steps from [offset] of [hostFile], from the smallest to the whole document, in the host document. */
private fun selectionRanges(project: Project, hostFile: PsiFile, hostDocument: Document, offset: Int): List<TextRange> {
    val ranges = ArrayList<TextRange>()
    lsFindInjectedFileAt(hostFile, offset)?.let { (injected, injectedOffset) -> injectedRanges(project, injected, injectedOffset, ranges) }
    val start = ranges.lastOrNull() ?: TextRange(offset, offset)
    steps(project, hostDocument, offset, start) { range ->
        ranges.add(range)
        true
    }
    return ranges
}

/**
 * Adds the host ranges of the steps in [injected] from [offset], while a step is one editable fragment.
 * The last range covers the injected text, or it is the last step before the steps leave the editable text.
 */
private fun injectedRanges(project: Project, injected: LSInjectedFile, offset: Int, ranges: MutableList<TextRange>) {
    val window = injected.documentWindow
    val manager = InjectedLanguageManager.getInstance(project)
    steps(project, window, offset, TextRange(offset, offset)) { range ->
        // As SelectWordHandler.isInsideEditableInjection: a step that is not one editable fragment continues in the host.
        val editable = manager.intersectWithAllEditableFragments(injected.psiFile, range)
        if (editable.size != 1 || editable.single() != range) return@steps false
        ranges.add(window.injectedToHost(range))
        range.length < window.textLength
    }
}

/**
 * Runs the steps of [SelectWordHandler] in [document] from the caret at [offset] and the selection [start]. Each step
 * gives its range to [accept], and the steps stop when [accept] returns `false`, or at the whole document.
 * As the IDE action, the steps also stop when a word selection handler fails. The steps before it stay.
 */
private fun steps(project: Project, document: Document, offset: Int, start: TextRange, accept: (TextRange) -> Boolean) {
    val editor = SelectionEditor(project, document)
    val caret = editor.caretModel.primaryCaret
    caret.moveToOffset(offset)
    var selection = start
    while (selection.length < document.textLength) {
        ProgressManager.checkCanceled()
        caret.setSelection(selection.startOffset, selection.endOffset)
        val next = try {
            SelectWordHandler.nextSelectionRange(caret, project)
        } catch (e: Throwable) {
            rethrowControlFlowException(e)
            LOG.error("Cannot select a word at $offset", e)
            null
        } ?: return
        if (next == selection || !next.contains(selection)) return
        if (!accept(next)) return
        selection = next
    }
}

/** The editor of the steps. A word selection handler reads [EditorSettings.isCamelWords] of it. */
private class SelectionEditor(project: Project, document: Document) : ImaginaryEditor(project, document) {
    override fun getSettings(): EditorSettings = SelectionEditorSettings
}

/** The settings of [SelectionEditor]: camel words are off, as in the default settings of the IDE. Other settings throw. */
private object SelectionEditorSettings : EditorSettings by unsupportedEditorSettings() {
    override fun isCamelWords(): Boolean = false
}

private fun unsupportedEditorSettings(): EditorSettings =
    Proxy.newProxyInstance(EditorSettings::class.java.classLoader, arrayOf(EditorSettings::class.java)) { _, method, _ ->
        throw UnsupportedOperationException("EditorSettings.${method.name} of a selection range step")
    } as EditorSettings
