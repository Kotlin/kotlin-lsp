// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.completion

import com.intellij.lang.ASTNode
import com.intellij.modcommand.ModCommand
import com.intellij.modcommand.ModCommandService
import com.intellij.modcompletion.ModCompletionItem
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.command.undo.UndoUtil
import com.intellij.openapi.editor.event.DocumentEvent
import com.intellij.openapi.editor.event.DocumentListener
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiFile
import com.intellij.psi.impl.BlockSupportImpl
import com.intellij.psi.impl.source.PsiFileImpl
import com.intellij.psi.impl.source.tree.FileElement
import com.intellij.psi.impl.source.tree.TreeUtil
import com.intellij.psi.tree.IReparseableElementTypeBase
import com.intellij.testFramework.LightVirtualFile
import org.jetbrains.annotations.ApiStatus

/**
 * The writable copies of [file] for all the items of a completion request.
 *
 * [ModCommand.psiUpdate] copies the file for each item that it performs. The copy of a big file with a parsed tree is slow.
 * [perform] gives the items a copy of a template instead. A template is a copy of [file] that is parsed from the text again:
 * its lazy elements, like the code blocks of Java, are not parsed, so a copy of the template copies only the nodes above them.
 *
 * The next item gets the same copy with the text of the template, if the item before changed the text only inside
 * a reparseable element, like a code block: the commit of the restored text then parses only this element.
 * A change outside such an element makes the commit parse the whole file, so the next item gets a new copy of the template.
 *
 * A template has the text of the file, or the text without the range that the caller deletes first, like the typed prefix.
 * The second form saves the deletion and its commit for each item.
 *
 * A [ModCommandService.ModCommandPsiCopyHandler] of the language must pass the copy requests to [take] and [takeWithoutRange].
 * A language without such a handler keeps a copy of the file per item.
 *
 * The object belongs to one request and one thread.
 *
 * A template does not have the copyable user data of the elements of [file], like a reformat mark.
 * The files of an analysis context have no such data.
 * In a copy that is used again, only the text is restored. Its user data, its document and its range markers stay.
 */
@ApiStatus.Internal
class ModCompletionSharedCopy(private val file: PsiFile) {
    /** The copies for each deleted range, with null for the whole text. A null value: the file gives no template. */
    private val copies = HashMap<TextRange?, Copies?>()
    private var available: Boolean = false

    /** True if the last [perform] used a copy of a template. */
    var wasTaken: Boolean = false
        private set

    /**
     * Runs [action], which performs one [ModCompletionItem]. The first copy of [file] that [action] asks for is a copy of a template.
     * A later request in the same [action], like the one of a nested [ModCommand.psiUpdate], gets a copy of the file itself.
     */
    fun <T> perform(action: () -> T): T {
        val previous = active.get()
        active.set(this)
        available = true
        wasTaken = false
        var completed = false
        try {
            val result = action()
            completed = true
            return result
        }
        finally {
            available = false
            active.set(previous)
            if (!completed) {
                copies.values.forEach { it?.drop() }
            }
        }
    }

    private fun takeCopy(range: TextRange?): PsiFile? {
        if (!available) return null
        val copy = copies.getOrPut(range) { createTemplate(range)?.let { Copies(file, it) } }?.take() ?: return null
        available = false
        wasTaken = true
        return copy
    }

    /**
     * A copy of [file] with the text of the file without [range], and with a tree that is parsed from this text.
     * The steps are the steps of [PsiFileImpl.clone], but the tree is not a copy of the tree of [file].
     * Null if [file] has no committed document, or [range] is not in the text.
     */
    private fun createTemplate(range: TextRange?): PsiFileImpl? {
        val original = file as? PsiFileImpl ?: return null
        val provider = original.viewProvider
        val document = provider.document ?: return null
        if (PsiDocumentManager.getInstance(original.project).isUncommited(document)) return null
        val contents = provider.contents
        if (range != null && range.endOffset > contents.length) return null
        val text: CharSequence =
            if (range == null) contents
            else StringBuilder(contents.length - range.length)
                .append(contents, 0, range.startOffset)
                .append(contents, range.endOffset, contents.length)
                .toString()

        val virtualFile = provider.virtualFile
        val copyFile = LightVirtualFile(virtualFile.name, virtualFile.fileType, text, virtualFile.charset, provider.modificationStamp)
        virtualFile.copyCopyableDataTo(copyFile)
        copyFile.originalFile = virtualFile
        UndoUtil.disableUndoFor(copyFile)
        copyFile.charset = virtualFile.charset
        val template = BlockSupportImpl.getFileCopy(original, provider.createCopy(copyFile))
        original.copyCopyableDataTo(template)
        if (provider.supportsSendingPsiEvents() || original.originalFile !== original) {
            template.originalFile = original
        }
        // Parses the file down to the lazy elements, so each copy of the template gets these nodes and does not parse the text.
        template.node.firstChildNode
        return template
    }

    /** The [template] of one text, and its copy that the items use. */
    private class Copies(private val file: PsiFile, private val template: PsiFileImpl) {
        private val originalText: String = template.viewProvider.contents.toString()
        private var copy: PsiFile? = null
        private var changes: ChangedRange? = null

        fun take(): PsiFile {
            copy?.takeIf { restore(it) }?.let { return it }
            val newCopy = template.copy() as PsiFile
            // The copy of a file copy has the virtual file of the template as its original file. A copy of the file has the file.
            (newCopy.viewProvider.virtualFile as? LightVirtualFile)?.originalFile = file.viewProvider.virtualFile
            val range = ChangedRange()
            newCopy.fileDocument.addDocumentListener(range)
            changes = range
            copy = newCopy
            return newCopy
        }

        fun drop() {
            copy = null
        }

        /**
         * Puts the text of the template back into [copy]. False if the copy is not in a state to use again,
         * or the commit of the text must parse the whole file.
         * Only tests compare the whole tree text with the text of the template.
         */
        private fun restore(copy: PsiFile): Boolean {
            val range = changes ?: return false
            if (!copy.isValid) return false
            val document = copy.fileDocument
            val manager = PsiDocumentManager.getInstance(copy.project)
            if (manager.isUncommited(document) || manager.isDocumentBlockedByPsi(document)) return false
            if (range.isChanged) {
                val start = range.start
                val tail = range.tail
                if (start + tail > originalText.length) return false
                val end = document.textLength - tail
                if (!isInReparseableElement(copy.node, start, end)) return false
                document.replaceString(start, end, originalText.substring(start, originalText.length - tail))
                manager.commitDocument(document)
                range.reset()
            }
            if (!copy.isValid || manager.isUncommited(document)) return false
            if (document.textLength != originalText.length || copy.textLength != originalText.length) return false
            if (ApplicationManager.getApplication().isUnitTestMode) {
                check(copy.textMatches(originalText)) { "The restored copy of ${file.name} has another text than the file" }
            }
            return true
        }

        /**
         * True if an element below the file that can be parsed again alone contains the text from [start] to [end].
         * [BlockSupportImpl] looks for such an element in the same way. Without it, a commit parses the whole file.
         */
        private fun isInReparseableElement(root: ASTNode, start: Int, end: Int): Boolean {
            val length = root.textLength
            if (length == 0) return false
            val first = root.findLeafElementAt(maxOf(0, start - 1)) ?: return false
            val last = root.findLeafElementAt(minOf(end, length - 1)) ?: return false
            var node: ASTNode? = TreeUtil.findCommonParent(first, last)
            while (node != null && node !is FileElement) {
                if (node.elementType is IReparseableElementTypeBase) return true
                node = node.treeParent
            }
            return false
        }
    }

    /** The part of a document that changed since the last [reset]: from [start] to [tail] characters before the end. */
    private class ChangedRange : DocumentListener {
        var start: Int = Int.MAX_VALUE
            private set
        var tail: Int = Int.MAX_VALUE
            private set

        val isChanged: Boolean
            get() = start != Int.MAX_VALUE

        override fun documentChanged(event: DocumentEvent) {
            start = minOf(start, event.offset)
            tail = minOf(tail, event.document.textLength - event.offset - event.newLength)
        }

        fun reset() {
            start = Int.MAX_VALUE
            tail = Int.MAX_VALUE
        }
    }

    companion object {
        private val active = ThreadLocal<ModCompletionSharedCopy?>()

        /**
         * A copy of [file], if an item of a request for [file] is performed on this thread and did not take a copy yet.
         * Null in each other case: the caller then makes a copy of its own.
         */
        fun take(file: PsiFile): PsiFile? = active(file)?.takeCopy(null)

        /** As [take], but the copy does not have the text of [range] of [file]. The copy is committed. */
        fun takeWithoutRange(file: PsiFile, range: TextRange): PsiFile? = active(file)?.takeCopy(range)

        private fun active(file: PsiFile): ModCompletionSharedCopy? = active.get()?.takeIf { it.file === file }
    }
}
