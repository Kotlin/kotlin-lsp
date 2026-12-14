// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.processors

import com.intellij.diagnostic.rethrowControlFlowException
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.openapi.application.writeIntentReadAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.text.StringUtil
import com.intellij.psi.PsiFile
import com.intellij.usageView.UsageInfo
import com.intellij.util.IncorrectOperationException
import com.jetbrains.analyzer.api.FileUrl
import com.jetbrains.analyzer.api.fileUrl
import com.jetbrains.ls.api.core.LSAnalysisContext
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.processors.LSBaseRefactoringProcessor
import com.jetbrains.ls.api.core.processors.LSRenameProcessor
import com.jetbrains.ls.api.core.processors.RefactoringConflictsException
import com.jetbrains.ls.api.core.processors.RefactoringErrorCategory
import com.jetbrains.ls.api.core.processors.RefactoringPlan
import com.jetbrains.ls.api.core.processors.planRefactoring
import com.jetbrains.ls.api.core.processors.renameFailureMessage
import com.jetbrains.ls.api.core.processors.throwRefactoringError
import com.jetbrains.ls.api.core.processors.throwRenameFailure
import com.jetbrains.ls.api.core.processors.writeRefactoring
import com.jetbrains.ls.api.core.project
import com.jetbrains.ls.api.core.util.getLspLocationForDefinition
import com.jetbrains.ls.api.features.LspServerBundle
import com.jetbrains.ls.api.features.commands.versionedEdit
import com.jetbrains.ls.api.features.textEdits.TextEditsComputer.DiffGranularity
import com.jetbrains.ls.api.features.textEdits.TextEditsComputer.computeTextEdits
import com.jetbrains.ls.api.features.textEdits.fileChanges
import com.jetbrains.ls.kotlinLsp.requests.core.ModCommandData
import com.jetbrains.ls.kotlinLsp.requests.core.confirmConflicts
import com.jetbrains.ls.snapshot.api.impl.core.asURI
import com.jetbrains.ls.snapshot.api.impl.core.toFileUrl
import com.jetbrains.lsp.implementation.LspException
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.implementation.lspClient
import com.jetbrains.lsp.implementation.throwLspError
import com.jetbrains.lsp.protocol.CreateFile
import com.jetbrains.lsp.protocol.DeleteFile
import com.jetbrains.lsp.protocol.DocumentUri
import com.jetbrains.lsp.protocol.ErrorCodes
import com.jetbrains.lsp.protocol.FileChange
import com.jetbrains.lsp.protocol.MessageType
import com.jetbrains.lsp.protocol.RenameFile
import com.jetbrains.lsp.protocol.RenameRequestType
import com.jetbrains.lsp.protocol.ShowMessageNotificationType
import com.jetbrains.lsp.protocol.ShowMessageParams
import com.jetbrains.lsp.protocol.TextDocumentEdit
import com.jetbrains.lsp.protocol.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.annotations.ApiStatus
import org.jetbrains.annotations.TestOnly


/**
 * See JavaDoc of [doRefactoring] overload.
 */
context(server: LSServer, _: LSAnalysisContext, _: LspHandlerContext)
suspend fun doRefactoring(
    processor: LSBaseRefactoringProcessor,
    granularity: DiffGranularity,
    uriToSkip: URI?,
    showNotificationWithError : Boolean
): List<FileChange> = doRefactoring(processor, granularity, listOfNotNull(uriToSkip), showNotificationWithError)

/**
 * Executes [com.jetbrains.ls.api.core.processors.LSRefactoringProcessor], and returns diff after its changes
 *
 * @param granularity granularity with which difference between files should be calculated,
 *  see [com.jetbrains.ls.api.features.textEdits.TextEditsComputer.computeTextEdits].
 * @param uriToSkip paths under which file operations should be ignored. This usually happens when
 *  `workspace/willRenameFiles` request is called. IntelliJ engine will simulate the whole refactoring
 *  operation and possibly return the result, including move of the files in the params.
 *  Such changes should be ignored as they are handled by the client.
 *  @param showNotificationWithError whether to send a notification to the client in case of error occurred.
 */
context(server: LSServer, _: LSAnalysisContext, _: LspHandlerContext)
suspend fun doRefactoring(
    processor: LSBaseRefactoringProcessor,
    granularity: DiffGranularity,
    uriToSkip: List<URI>,
    showNotificationWithError : Boolean
): List<FileChange> {
    val originals = try {
        executeRefactoringProcessor(project, processor) ?: return emptyList()
    } catch (ex: Throwable) {
        failRefactoring(ex, showNotificationWithError)
    }

    LSRefactoringTestHooks.beforeChanges?.invoke()
    return computeRefactoringChanges(originals, granularity, uriToSkip)
}

/** Converts a refactoring failure into an LSP error. */
context(_: LspHandlerContext)
internal suspend fun failRefactoring(ex: Throwable, showNotificationWithError: Boolean): Nothing {
    rethrowControlFlowException(ex)
    when (ex) {
        is LspException -> throw ex
        else -> {
            val cause = refactoringErrorCause(ex)
            val message = cause.message ?: LspServerBundle.message("error.performing.refactoring")

            if (showNotificationWithError) {
                notifyRefactoringError(message)
            }

            when {
                ex is RefactoringConflictsException ->
                    throwRefactoringError(message, RefactoringErrorCategory.CONFLICT, conflicts = ex.conflicts, cause = ex)
                // The platform states with it that the operation cannot be done.
                cause is IncorrectOperationException ->
                    throwRefactoringError(message, RefactoringErrorCategory.REFUSAL, cause = cause)
                else -> throwLspError(
                    RenameRequestType,
                    message,
                    Unit,
                    ErrorCodes.InvalidParams,
                    cause
                )
            }
        }
    }
}

/** Reports the [LSRenameProcessor.failure] of [processor] as an LSP error. Returns when the rename ran. */
context(_: LspHandlerContext)
suspend fun failRenameIfRefused(processor: LSRenameProcessor, showNotificationWithError: Boolean) {
    val failure = processor.failure ?: return
    val fallbackMessage = LspServerBundle.message("error.performing.refactoring")
    if (showNotificationWithError) {
        notifyRefactoringError(renameFailureMessage(failure) ?: fallbackMessage)
    }
    throwRenameFailure(failure, fallbackMessage)
}

context(_: LspHandlerContext)
private suspend fun notifyRefactoringError(message: String) {
    lspClient.notify(
        ShowMessageNotificationType,
        ShowMessageParams(MessageType.Error, message)
    )
}

/** Prefers the first [IncorrectOperationException] in the cause chain. It carries the readable message. */
internal fun refactoringErrorCause(ex: Throwable): Throwable =
    generateSequence(ex) { it.cause?.takeIf { c -> c != it } }
        .filterIsInstance<IncorrectOperationException>()
        .firstOrNull() ?: ex

/** Computes the response changes after a refactoring: text edits against [originals] plus the tracked file operations. */
context(server: LSServer, _: LSAnalysisContext, _: LspHandlerContext)
private suspend fun computeRefactoringChanges(
    originals: Map<FileUrl, Pair<PsiFile, String>>,
    granularity: DiffGranularity,
    urisToSkip: List<URI>,
): List<FileChange> {
    val edits = originals.map { [oldUrl, fileToOriginalText] ->
        val (file, original) = fileToOriginalText

        val uri = DocumentUri(oldUrl.asURI())
        val newText = readAction { file.text }
        val textEdits = computeTextEdits(original, newText, granularity)
        lspClient.versionedEdit(uri, original, textEdits)
    }

    val filteredChanges = readAction {
        // In `workspace/willRenameFiles` request, the rename of the file/directory itself is handled
        // on the client side. Though we track it, we need to filter it out to avoid excessive data
        // transfer and conflicts.
        server.fileChanges()
            .filterNot {
                when (it) {
                    is CreateFile -> urisToSkip.any { uriToSkip -> isParentUri(uriToSkip, it.uri.uri) }
                    is DeleteFile -> urisToSkip.any { uriToSkip -> isParentUri(uriToSkip, it.uri.uri) }
                    is RenameFile -> urisToSkip.any { uriToSkip -> isParentUri(uriToSkip, it.oldUri.uri) }
                    is TextDocumentEdit -> urisToSkip.any { uriToSkip -> isParentUri(uriToSkip, it.textDocument.uri.uri) }
                }
            }
    }
    return edits + filteredChanges
}

private fun isParentUri(parent: URI?, candidate: URI): Boolean {
    val url = parent?.toFileUrl() ?: return false
    var candidateUrl = candidate.toFileUrl()
    while (candidateUrl != null) {
        if (url == candidateUrl) return true
        candidateUrl = candidateUrl.parent
    }
    return false
}

context(server: LSServer, _: LspHandlerContext)
private suspend fun executeRefactoringProcessor(project: Project, processor: LSBaseRefactoringProcessor): Map<FileUrl, Pair<PsiFile, String>>? {
    return withContext(Dispatchers.EDT) {
        val prepared = writeIntentReadAction {
            val plan = planRefactoring(project, processor, throwIfConflicts = !server.config.clientSupportsConflictView)
                ?: return@writeIntentReadAction null
            val originals = saveFileTexts(processor, plan.usages)
            val command = createConflictCommand(plan)

            PreparedRefactoring(plan.usages, originals, command)
        } ?: return@withContext emptyMap()

        val documentVersions = {
            (prepared.originals.keys.map { it.asURI() } + server.documents.openDocuments())
                .distinct().associateWith { server.documents.getVersion(it) } }
        if (prepared.showConflicts != null && !prepared.showConflicts(documentVersions)) return@withContext null

        writeIntentReadAction { writeRefactoring(project, processor, prepared.usages) }
        prepared.originals
    }
}

context(server: LSServer, _: LspHandlerContext)
private fun createConflictCommand(plan: RefactoringPlan): ShowConflictsCommand? {
    if (plan.conflicts.isEmpty() || !server.config.clientSupportsConflictView) return null

    val conflicts = plan.conflicts.entrySet().map { (key, value) ->
        ModCommandData.ShowConflicts.Conflict(
            messages = value.map { StringUtil.removeHtmlTags(it, true) },
            location = key.getLspLocationForDefinition()
        )
    }
    val data = ModCommandData.ShowConflicts(conflicts)
    return { watchVersions -> confirmConflicts(data, lspClient) { watchVersions() } }
}

/** The URL and the text of each file to save, before the refactoring writes. */
private fun saveFileTexts(processor: LSBaseRefactoringProcessor, usages: Array<UsageInfo>): Map<FileUrl, Pair<PsiFile, String>> {
    return processor.getFilesToSave(usages)
        .mapNotNull { file -> file.virtualFile?.let { file to it.fileUrl } }
        .distinctBy { it.second }
        .associate { (file, fileUrl) -> fileUrl to (file to file.text) }
}

private class PreparedRefactoring(
    val usages: Array<UsageInfo>,
    val originals: Map<FileUrl, Pair<PsiFile, String>>,
    val showConflicts: ShowConflictsCommand?,
)

typealias ShowConflictsCommand = suspend (() -> Map<URI, Int?>) -> Boolean

@ApiStatus.Internal
object LSRefactoringTestHooks {
    @Volatile
    internal var beforeChanges: (suspend () -> Unit)? = null

    /**
     * Runs [body] with [action] as [beforeChanges]. The action can change a document after the conflict question,
     * as a client does when the user types while the server computes the changes.
     */
    @TestOnly
    suspend fun <T> withActionBeforeChanges(action: suspend () -> Unit, body: suspend () -> T): T {
        beforeChanges = action
        try {
            return body()
        } finally {
            beforeChanges = null
        }
    }
}