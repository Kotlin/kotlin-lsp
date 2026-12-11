// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.modcommands

import com.intellij.codeInsight.intention.PriorityAction
import com.intellij.codeInsight.intention.preview.IntentionPreviewInfo
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.modcommand.ActionContext
import com.intellij.modcommand.ModCommand
import com.intellij.modcommand.ModCommandAction
import com.intellij.modcommand.ModCommandQuickFix
import com.intellij.modcommand.ModCommandWithContext
import com.intellij.openapi.application.readAction
import com.intellij.openapi.diagnostic.getOrHandleException
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.openapi.vfs.findDocument
import com.intellij.openapi.vfs.findPsiFile
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.project
import com.jetbrains.ls.api.core.util.uri
import com.jetbrains.ls.api.core.withAnalysisContextAndFileSettings
import com.jetbrains.ls.api.features.LspServerBundle
import com.jetbrains.ls.api.features.commands.refuseStaleDocument
import com.jetbrains.ls.api.features.withFileAnalysisWrappers
import com.jetbrains.ls.kotlinLsp.requests.core.ModCommandData
import com.jetbrains.ls.kotlinLsp.requests.core.executeCommand
import com.jetbrains.ls.snapshot.api.impl.core.LazyActionId
import com.jetbrains.ls.snapshot.api.impl.core.LazyActionSessionComponent
import com.jetbrains.ls.snapshot.api.impl.core.LazyActionSessionInfo
import com.jetbrains.ls.snapshot.api.impl.core.LazyActionSessionState
import com.jetbrains.lsp.implementation.LspClient
import com.jetbrains.lsp.protocol.DocumentUri
import com.jetbrains.lsp.protocol.MessageType
import com.jetbrains.lsp.protocol.ShowMessageNotificationType
import com.jetbrains.lsp.protocol.ShowMessageParams
import com.jetbrains.lsp.protocol.TextDocumentIdentifier
import com.jetbrains.lsp.protocol.URI

private val LOG = logger<LazyFix>()

/**
 * A fix that is offered to the client but is not performed yet.
 *
 * Performing a fix means running the code that computes its [ModCommand], which is the expensive part, and
 * which the user never asks for on most of the fixes a file produces. A [LazyFix] therefore travels to the
 * client as a [ModCommandData.LazyAction] reference into [LazyActionSessionComponent], and [executeLazyAction]
 * performs it only when the client asks to run it.
 *
 * A fix keeps the PSI of the analysis it was found in, so [perform] may find that the fix does not apply
 * anymore and return `null`.
 */
sealed class LazyFix(
    /** Where the fix was found. It also names the file the fix belongs to. */
    val context: ActionContext,
) {
    /** The name to show to the user. It is available without performing the fix. */
    abstract val name: String

    /** The priority of the fix in the IDE popup, or `null` for the normal priority. It orders the code actions. */
    abstract val priority: PriorityAction.Priority?

    /** The command of this fix, or `null` if the fix does not apply anymore. Must run in a read action. */
    abstract fun perform(): ModCommandWithContext?

    /**
     * The preview of this fix as the IDE computes it for the Intention popup, or `null` if the fix does not apply anymore.
     * Must run in a read action.
     */
    abstract fun preview(): IntentionPreviewInfo?

    /**
     * [context] re-anchored in the current analysis context, or `null` when its file url no longer resolves.
     *
     * A fix can be performed in an analysis context other than the one that found it. The kept file is not
     * valid there, so the file is resolved by its url again. Without this, the parts of the action that work
     * on [ActionContext.file], such as the caret tracking, silently degrade.
     */
    protected fun currentContext(findFileAgain: Boolean = false): ActionContext? =
        context.inCurrentAnalysisContext(findFileAgain)

    /**
     * A fix backed by a [ModCommandAction], which covers an intention, a compiler-error fix, and an inspection
     * fix that adapts to a [ModCommandAction].
     *
     * [findsFileAgain] is set for a choice of a [ModCommandData.ChooserSite]: its context has the offsets of a
     * newer text, so the fix always runs on the current file.
     */
    class OfAction(
        override val name: String,
        private val action: ModCommandAction,
        context: ActionContext,
        override val priority: PriorityAction.Priority? = null,
        private val findsFileAgain: Boolean = false,
    ) : LazyFix(context) {
        override fun perform(): ModCommandWithContext? {
            val currentContext = availableContext() ?: return null
            val command = runCatching {
                action.perform(currentContext)
            }.getOrHandleException {
                LOG.warn("Failed to perform mod command action $action", it)
            } ?: return null
            return ModCommandWithContext(currentContext, command)
        }

        override fun preview(): IntentionPreviewInfo? {
            val currentContext = availableContext() ?: return null
            return runCatching {
                action.generatePreview(currentContext)
            }.getOrHandleException {
                LOG.warn("Failed to generate the preview of mod command action $action", it)
            }
        }

        /** The current context, or `null` if the action does not apply in it. */
        private fun availableContext(): ActionContext? {
            val currentContext = currentContext(findsFileAgain) ?: return null
            // A null presentation means the same as `false` from IntentionAction#isAvailable, so it is how the
            // action reports that it does not apply anymore. A fix that was available when it was offered may
            // have become unavailable since.
            runCatching {
                action.getPresentation(currentContext)
            }.getOrHandleException {
                LOG.warn("Failed to get presentation from mod command action $action", it)
            } ?: return null
            return currentContext
        }

        override fun toString(): String = "OfAction($action)"
    }

    /**
     * A fix backed by a [ModCommandQuickFix], which cannot adapt to a [ModCommandAction] and takes the
     * [ProblemDescriptor] of the warning it fixes instead.
     */
    class OfQuickFix(
        override val name: String,
        private val quickFix: ModCommandQuickFix,
        private val descriptor: ProblemDescriptor,
        context: ActionContext,
    ) : LazyFix(context) {
        override val priority: PriorityAction.Priority? get() = (quickFix as? PriorityAction)?.priority

        override fun perform(): ModCommandWithContext? {
            // A ModCommandQuickFix has no presentation to ask, so the descriptor answers whether it still applies.
            if (descriptor.psiElement?.isValid != true) return null
            val command = runCatching {
                quickFix.perform(context.project, descriptor)
            }.getOrHandleException {
                LOG.warn("Failed to perform mod command quick fix $quickFix", it)
            } ?: return null
            return ModCommandWithContext(context, command)
        }

        override fun preview(): IntentionPreviewInfo? {
            if (descriptor.psiElement?.isValid != true) return null
            return runCatching {
                quickFix.generatePreview(context.project, descriptor)
            }.getOrHandleException {
                LOG.warn("Failed to generate the preview of mod command quick fix $quickFix", it)
            }
        }

        override fun toString(): String = "OfQuickFix($quickFix)"
    }
}

/**
 * [this] context with its file resolved again by its url, or `null` when the url no longer resolves. A valid file
 * stays as it is, unless [findFileAgain] is set. Must run in a read action.
 *
 * A file of an earlier analysis context can stay valid with its old text. [findFileAgain] is for a context whose
 * offsets point into a newer text, like the context of a [ModCommandData.ChooserSite].
 */
internal fun ActionContext.inCurrentAnalysisContext(findFileAgain: Boolean = false): ActionContext? {
    if (file.isValid && !findFileAgain) return this
    val virtualFile = VirtualFileManager.getInstance().findFileByUrl(file.viewProvider.virtualFile.url) ?: return null
    val psiFile = virtualFile.findPsiFile(project) ?: return null
    return withFile(psiFile)
}

/**
 * The [LazyFix] list of one [ModCommandData.LazyAction] session: the fixes of one file that one analysis found,
 * which [ModCommandData.LazyAction.index] selects from.
 */
class LazyActionSession(
    override val fileUrl: String,
    override val documentStamp: Long,
    val fileUri: URI,
    val fixes: List<LazyFix>,
) : LazyActionSessionInfo {
    override val actionCount: Int get() = fixes.size
}

/**
 * Stores [fixes] and returns the reference to each of them, in the same order.
 *
 * [isChooser] is set for the choices of a chooser, which [LazyActionSessionState.registerChoices] keeps.
 *
 * Must run in a read action, because it reads the document of [virtualFile].
 */
fun registerLazyFixes(
    server: LSServer,
    virtualFile: VirtualFile,
    fixes: List<LazyFix>,
    isChooser: Boolean = false,
): List<ModCommandData.LazyAction> {
    if (fixes.isEmpty()) return emptyList()
    val uri = virtualFile.uri
    val session = LazyActionSession(
        fileUrl = virtualFile.url,
        // A file without a document has no text to hash; its modification stamp still changes with the file.
        documentStamp = virtualFile.findDocument()?.let(DocumentStamp::of)?.value ?: virtualFile.modificationStamp,
        fileUri = uri,
        fixes = fixes,
    )
    val sessions = server[LazyActionSessionComponent]
    val id = if (isChooser) sessions.registerChoices(session) else sessions.register(session)
    return fixes.indices.map { index -> ModCommandData.LazyAction(id.id, index) }
}

/** The session and the fix [lazyAction] points to, or `null` if the session is gone. */
context(server: LSServer)
private fun resolveLazyFix(lazyAction: ModCommandData.LazyAction): Pair<LazyActionSession, LazyFix>? {
    // The component also keeps an EditOptionsSession, which is not a fix.
    val session = server[LazyActionSessionComponent].get(LazyActionId.of(lazyAction.sessionId)) as? LazyActionSession
    if (session == null) {
        LOG.info("The lazy action session ${lazyAction.sessionId} is gone")
        return null
    }
    val fix = session.fixes.getOrNull(lazyAction.index)
    if (fix == null) {
        LOG.warn("The index ${lazyAction.index} is out of bounds for a session with ${session.fixes.size} fixes")
        return null
    }
    return session to fix
}

/**
 * Whether the session of [lazyAction] still holds its fix. A change of the file drops the session, see
 * [LazyActionSessionComponent]. The answer does not tell whether the fix still applies.
 */
context(server: LSServer)
fun hasLazyFix(lazyAction: ModCommandData.LazyAction): Boolean {
    val session = server[LazyActionSessionComponent].get(LazyActionId.of(lazyAction.sessionId)) as? LazyActionSession ?: return false
    return lazyAction.index in session.fixes.indices
}

/** What [resolveLazyAction] found. */
sealed interface LazyActionResult {
    /** The command of the fix, converted for the client. */
    data class Resolved(val data: ModCommandData) : LazyActionResult

    /** The session is gone, or the fix does not apply anymore. */
    data object NotAvailable : LazyActionResult

    /** The fix was performed, but its command has no LSP representation. */
    data object NotSupported : LazyActionResult

    /** The message to show to the user, or `null` if the fix resolved. */
    val errorMessage: String?
        get() = when (this) {
            is Resolved -> null
            NotAvailable -> LspServerBundle.message("error.action.not.available")
            NotSupported -> LspServerBundle.message("error.fix.not.supported")
        }
}

/**
 * Performs [this] fix and converts the command it produced. Must run in a read action, in the analysis context
 * and in the [LSFileAnalysisWrapper][com.jetbrains.ls.api.features.LSFileAnalysisWrapper] entries of the file the fix
 * belongs to.
 *
 * The fix was offered without being performed, so two things that used to be settled before the client saw the
 * fix are only known here: whether the fix still applies, and whether its command has an LSP representation.
 */
private fun LazyFix.resolve(server: LSServer): LazyActionResult {
    val performed = perform() ?: return LazyActionResult.NotAvailable
    val data = ModCommandData.from(performed.command, performed.context, server)
    if (data == null) {
        LOG.info("The command ${performed.command} of the fix '$name' has no LSP representation")
        return LazyActionResult.NotSupported
    }
    return LazyActionResult.Resolved(data)
}

/** Performs [lazyAction] and converts the command it produced, without executing that command. */
context(server: LSServer)
suspend fun resolveLazyAction(lazyAction: ModCommandData.LazyAction): LazyActionResult {
    val (session, fix) = resolveLazyFix(lazyAction) ?: return LazyActionResult.NotAvailable
    return server.withAnalysisContextAndFileSettings(session.fileUri) {
        withFileAnalysisWrappers(TextDocumentIdentifier(DocumentUri(session.fileUri)), project) {
            readAction { fix.resolve(server) }
        }
    }
}

/**
 * The preview of [lazyAction], or `null` when the session is gone, the fix does not apply anymore, or its preview has no
 * [FixPreviewData] form. Nothing is executed.
 */
context(server: LSServer)
suspend fun previewLazyAction(lazyAction: ModCommandData.LazyAction): FixPreviewData? {
    val (session, fix) = resolveLazyFix(lazyAction) ?: return null
    return server.withAnalysisContextAndFileSettings(session.fileUri) {
        withFileAnalysisWrappers(TextDocumentIdentifier(DocumentUri(session.fileUri)), project) {
            readAction { fix.preview()?.toFixPreviewData() }
        }
    }
}

/**
 * Performs [lazyAction] and executes the command it produced. A failure is reported to the user as a message,
 * because the user did ask for the fix to run. A choice of a chooser is refused when one of its
 * [stamps][ModCommandData.LazyAction.stamps] changed, as a command of a listing is.
 */
context(server: LSServer)
suspend fun executeLazyAction(lazyAction: ModCommandData.LazyAction, client: LspClient) {
    val resolved = resolveLazyFix(lazyAction)
    if (resolved == null) {
        client.reportLazyActionFailure(LazyActionResult.NotAvailable)
        return
    }
    val (session, fix) = resolved
    server.withAnalysisContextAndFileSettings(session.fileUri) {
        val stamps = lazyAction.stamps
        if (stamps != null && !readAction { stamps.matchCurrent() }) {
            LOG.info("The documents changed since the chooser of the lazy action $lazyAction was shown: $stamps")
            client.refuseStaleDocument()
        }
        val result = withFileAnalysisWrappers(TextDocumentIdentifier(DocumentUri(session.fileUri)), project) {
            readAction { fix.resolve(server) }
        }
        when (result) {
            is LazyActionResult.Resolved -> executeCommand(result.data, client)
            else -> client.reportLazyActionFailure(result)
        }
    }
}

private suspend fun LspClient.reportLazyActionFailure(result: LazyActionResult) {
    notify(
        notificationType = ShowMessageNotificationType,
        params = ShowMessageParams(MessageType.Error, result.errorMessage ?: return),
    )
}
