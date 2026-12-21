// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.completion

import com.intellij.codeInsight.completion.PrefixMatcher
import com.intellij.codeInsight.completion.impl.CamelHumpMatcher
import com.intellij.codeInsight.lookup.Lookup
import com.intellij.codeInsight.lookup.LookupElement
import com.intellij.codeInsight.lookup.LookupElementPresentation
import com.intellij.lang.Language
import com.intellij.openapi.application.edtWriteAction
import com.intellij.openapi.application.invokeAndWaitIfNeeded
import com.intellij.openapi.application.readAction
import com.intellij.openapi.application.runWriteAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.findDocument
import com.intellij.openapi.vfs.findPsiFile
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiFile
import com.jetbrains.analyzer.codeServer.ServerCompletionProcess
import com.jetbrains.analyzer.codeServer.createCompletionProcess
import com.jetbrains.analyzer.codeServer.insertCompletion
import com.jetbrains.analyzer.codeServer.takeCaretInsideTabOutScope
import com.jetbrains.analyzer.codeServer.performCompletion
import com.jetbrains.ls.api.core.LSAnalysisContext
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.project
import com.jetbrains.ls.api.core.util.findVirtualFile
import com.jetbrains.ls.api.core.util.offsetByPosition
import com.jetbrains.ls.api.core.util.positionByOffset
import com.jetbrains.ls.api.core.withAnalysisContextAndFileSettings
import com.jetbrains.ls.api.features.LSFileAnalysisWrapper
import com.jetbrains.ls.api.features.LspServerBundle
import com.jetbrains.ls.api.features.commands.LSCommandDescriptor
import com.jetbrains.ls.api.features.commands.applyEditOrRefuse
import com.jetbrains.ls.api.features.commands.versionedEdit
import com.jetbrains.ls.api.features.completion.LSCompletionCandidate
import com.jetbrains.ls.api.features.completion.LSCompletionItemKindProvider
import com.jetbrains.ls.api.features.completion.LSCompletionRequestNumber
import com.jetbrains.ls.api.features.configuration.LSUniqueConfigurationEntry
import com.jetbrains.ls.api.features.impl.common.hover.LSHoverProviderBase.LSMarkdownDocProvider.Companion.getMarkdownDoc
import com.jetbrains.ls.api.features.language.LSLanguage
import com.jetbrains.ls.api.features.resolve.ResolveDataWithConfigurationEntryId
import com.jetbrains.ls.api.features.textEdits.TextEditsComputer
import com.jetbrains.ls.api.core.util.isSource
import com.jetbrains.ls.snapshot.api.impl.core.CompletionItemId
import com.jetbrains.ls.snapshot.api.impl.core.CompletionItemWithObject
import com.jetbrains.ls.snapshot.api.impl.core.LatestCompletionSessionComponent
import com.jetbrains.ls.api.features.impl.common.utils.showDocumentIfSupported
import com.jetbrains.lsp.implementation.lspClient
import com.jetbrains.lsp.implementation.throwLspError
import com.jetbrains.lsp.protocol.Command
import com.jetbrains.lsp.protocol.CompletionItem
import com.jetbrains.lsp.protocol.CompletionItemLabelDetails
import com.jetbrains.lsp.protocol.CompletionList
import com.jetbrains.lsp.protocol.CompletionParams
import com.jetbrains.lsp.protocol.CompletionResolveRequestType
import com.jetbrains.lsp.protocol.CompletionTriggerKind
import com.jetbrains.lsp.protocol.ErrorCodes
import com.jetbrains.lsp.protocol.LSP
import com.jetbrains.lsp.protocol.MarkupContent
import com.jetbrains.lsp.protocol.MarkupKindType
import com.jetbrains.lsp.protocol.MessageType
import com.jetbrains.lsp.protocol.Position
import com.jetbrains.lsp.protocol.Range
import com.jetbrains.lsp.protocol.ShowDocumentParams
import com.jetbrains.lsp.protocol.ShowMessageNotificationType
import com.jetbrains.lsp.protocol.ShowMessageParams
import com.jetbrains.lsp.protocol.StringOrMarkupContent
import com.jetbrains.lsp.protocol.TextEdit
import com.jetbrains.lsp.protocol.WorkspaceEdit
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import org.jetbrains.annotations.TestOnly

class LSCompletionProviderHelper(
    private val language: LSLanguage,
    private val uniqueId: LSUniqueConfigurationEntry.UniqueId,
    private val applyCompletionCommandKey: String,
    private val completionDataKey: String,
    private val restoreTabOutScopeCaret: Boolean = false,
    private val completionChar: Char = Lookup.AUTO_INSERT_SELECT_CHAR,
    private val analysisWrapper: LSFileAnalysisWrapper? = null,
    private val asyncInsertion: AsyncInsertion? = null,
    private val itemResolver: ItemResolver? = null,
) {

    /**
     * The insert of a language whose insert handlers finish their work later, in coroutines of their own.
     * With it, the copy of [FileForModificationProvider] must stay usable after [FileForModificationProvider.withFileForModification].
     */
    interface AsyncInsertion {
        /**
         * Runs [insert], then waits for the work that the insert handlers started in [project] during [insert].
         * It runs outside the EDT.
         */
        suspend fun <T> insertAndAwait(project: Project, insert: suspend () -> T): T
    }

    /** Adds the expensive parts of an item in the resolve request: the detail and the documentation, for example. */
    interface ItemResolver {
        /** [item] with the expensive parts of [lookup]. [item] already has the documentation of the PSI element of [lookup]. */
        context(analysisContext: LSAnalysisContext)
        suspend fun resolve(lookup: LookupElement, item: CompletionItem): CompletionItem
    }

    interface FileForModificationProvider {
        context(analysisContext: LSAnalysisContext)
        fun <T> withFileForModification(physicalPsiFile: PsiFile, action: (fileForModification: PsiFile) -> T): T
    }

    /**
     * Context of a globally arranged lookup element.
     *
     * [physicalPsiFile] and [caretOffset] refer to the source document.
     * [prefix] is computed lazily so an override that falls back to standard conversion
     * does not resolve the item matcher before legacy filtering and rendering.
     */
    class LookupElementContext internal constructor(
        val lookupElement: LookupElement,
        val physicalPsiFile: PsiFile,
        val caretOffset: Int,
        val sortText: String,
        itemMatcherProvider: () -> PrefixMatcher,
    ) {
        private val itemMatcher: PrefixMatcher by lazy(LazyThreadSafetyMode.NONE, itemMatcherProvider)

        val prefix: String
            get() = itemMatcher.prefix
    }

    /** An optional replacement for the standard retained-object conversion of a lookup element. */
    sealed interface LookupElementOverride {
        /** Sends [item] without retaining the lookup element in the completion session. */
        data class Item(val item: CompletionItem) : LookupElementOverride

        /** Omits the lookup element from the response. */
        data object Skip : LookupElementOverride
    }

    fun createCommandDescriptors(fileForModificationProvider: FileForModificationProvider): List<LSCommandDescriptor> = listOf(
            LSCommandDescriptor(
                title = LspServerBundle.message("command.apply.completion.item"),
                name = applyCompletionCommandKey,
                executor = { arguments ->
                    val server = contextOf<LSServer>()
                    require(arguments.size == 1) { "Expected 1 argument, got: ${arguments.size}" }
                    val id = arguments[0]
                    when (val completion = server[LatestCompletionSessionComponent].get(CompletionItemId.fromJson(id)) as LSCompletion?) {
                        null -> {
                            lspClient.notify(
                                notificationType = ShowMessageNotificationType,
                                params = ShowMessageParams(MessageType.Error, LspServerBundle.message("error.session.expired")),
                            )
                        }

                        else -> {
                            server.withAnalysisContextAndFileSettings(completion.params.textDocument.uri.uri) {
                                val insertionResult = wrapped { applyCompletion(completion, fileForModificationProvider) }
                                lspClient.applyEditOrRefuse(
                                    label = null,
                                    edit = WorkspaceEdit(
                                        documentChanges = listOf(
                                            lspClient.versionedEdit(
                                                completion.params.textDocument.uri, insertionResult.sourceText, insertionResult.edits,
                                            )
                                        )
                                    ),
                                )
                                lspClient.showDocumentIfSupported(
                                    ShowDocumentParams(
                                        uri = completion.params.textDocument.uri.uri,
                                        external = false,
                                        takeFocus = true,
                                        selection = Range(insertionResult.caretPosition, insertionResult.caretPosition)
                                    )
                                )
                            }
                        }
                    }

                    JsonPrimitive(true)
                }
            )
        )

    /**
     * Runs standard completion and optionally overrides conversion of individual globally arranged lookup elements.
     * Returning `null` applies that filter and the standard legacy conversion,
     * while [LookupElementOverride.Item] and [LookupElementOverride.Skip] bypass it.
     */
    context(server: LSServer)
    suspend fun provideCompletion(
        params: CompletionParams,
        lookupElementOverride: ((LookupElementContext) -> LookupElementOverride?)? = null,
    ): CompletionList {
        if (!params.textDocument.isSource()) return CompletionList.EMPTY

        beforeRequestNumberForTests?.invoke()
        // Tells the order of the requests: the items of an older request do not replace the items of a later one.
        // The request took its number when its handler started. A caller outside a completion request takes it here.
        val request = (currentCoroutineContext()[LSCompletionRequestNumber] ?: LSCompletionRequestNumber.next()).number
        val entries = server.withAnalysisContextAndFileSettings(params.textDocument.uri.uri) { wrapped {
            readAction {
                params.textDocument.findVirtualFile()?.let { file ->
                    file.findPsiFile(project)?.let { psiFile ->
                        file.findDocument()?.offsetByPosition(params.position)?.let { offset ->
                            psiFile to offset
                        }
                    }
                }
            }?.let { (psiFile, offset) ->
                val completionProcess = edtWriteAction {
                    createCompletionProcess(
                        project = project,
                        file = psiFile,
                        offset = offset,
                        invocationCount = computeInvocationCount(params.context?.triggerKind)
                    )
                }
                readAction {
                    val lookupElements = performCompletion(completionProcess)
                    lookupElements.mapIndexedNotNull { index, lookup ->
                        val sortText = getSortedFieldByIndex(index)
                        val itemMatcherProvider = { completionProcess.arranger.itemMatcher(lookup) }
                        val override = lookupElementOverride?.invoke(
                            LookupElementContext(
                                lookupElement = lookup,
                                physicalPsiFile = psiFile,
                                caretOffset = offset,
                                sortText = sortText,
                                itemMatcherProvider = itemMatcherProvider,
                            )
                        )
                        when (override) {
                            is LookupElementOverride.Item -> CompletionEntry(override.item, null)
                            LookupElementOverride.Skip -> null
                            null -> createLegacyCompletionEntry(params, lookup, sortText, itemMatcherProvider)
                        }
                    }
                }
            } ?: emptyList()
        } }
        server.update(LatestCompletionSessionComponent) { state ->
            state.replace(request, entries.mapNotNull { it.itemWithObject })
        }
        return CompletionList(isIncomplete = true, items = entries.map { it.item })
    }

    context(server: LSServer)
    private fun createLegacyCompletionEntry(
        params: CompletionParams,
        lookup: LookupElement,
        sortText: String,
        itemMatcherProvider: () -> PrefixMatcher,
    ): CompletionEntry {
        val lookupPresentation = LookupElementPresentation().also(lookup::renderElement)
        val itemMatcher = itemMatcherProvider()
        val key = server[LatestCompletionSessionComponent].nextId()
        val itemWithObject = CompletionItemWithObject(
            item = CompletionItem(
                label = lookupPresentation.itemText ?: lookup.lookupString,
                sortText = sortText,
                labelDetails = CompletionItemLabelDetails(
                    detail = lookupPresentation.tailText,
                    description = lookupPresentation.typeText,
                ),
                kind = LSCompletionItemKindProvider.getKind(CompletionCandidate(lookup, language)),
                textEdit = CompletionItem.Edit.emptyAtPosition(params.position),
                command = Command(
                    LspServerBundle.message("command.apply.completion"),
                    command = applyCompletionCommandKey,
                    arguments = listOf(key.toJson())
                ),
                data = JsonObject(
                    mapOf(
                        completionDataKey to key.toJson(),
                        ResolveDataWithConfigurationEntryId::configurationEntryId.name to LSP.json.encodeToJsonElement(uniqueId)
                    )
                ),
            ),
            key = key,
            obj = LSCompletion(params, lookup, itemMatcher)
        )
        return CompletionEntry(itemWithObject.item, itemWithObject)
    }

    context(server: LSServer)
    suspend fun resolveCompletion(completionItem: CompletionItem, fileForModificationProvider: FileForModificationProvider): CompletionItem? {
        val completionDataValue = completionItem.data?.jsonObject?.get(completionDataKey) ?: return completionItem

        val completionData = server[LatestCompletionSessionComponent].get(CompletionItemId.fromJson(completionDataValue)) as LSCompletion?
        // Only a former resolve gives edits to an item. The session does not have the item anymore, so the edits
        // cannot be made again for the text of the document, and the old ones must not look like a new result.
        if (completionData == null && completionItem.additionalTextEdits != null) {
            throwLspError(CompletionResolveRequestType, LspServerBundle.message("error.session.expired"), Unit, ErrorCodes.ContentModified)
        }
        return completionData?.let {
            server.withAnalysisContextAndFileSettings(completionData.params.textDocument.uri.uri) { wrapped {
                val documentedItem = completionItem.copy(
                    documentation = readAction { computeDocumentation(completionData.lookup) },
                )
                val completionItem = itemResolver?.resolve(completionData.lookup, documentedItem) ?: documentedItem
                // https://youtrack.jetbrains.com/issue/LSP-319/Fix-completion-in-Air
                val isAir = server.config.clientName == "JetBrains Air"
                if (isAir) {
                    val insRes = applyCompletion(completionData, fileForModificationProvider)
                    completionItem.copy(
                        additionalTextEdits = insRes.edits,
                        command = Command(
                            title = LspServerBundle.message("command.move.cursor"),
                            command = "cursorMove",
                            arguments = listOf(
                                buildJsonObject {
                                    put("to", "offset")
                                    put("value", insRes.caretOffset)
                                }
                            )
                        )
                    )
                } else {
                    completionItem
                }
            } }
        }
    }

    /** Runs [body] in [analysisWrapper], or only runs it. */
    context(analysisContext: LSAnalysisContext)
    private suspend fun <T> wrapped(body: suspend () -> T): T {
        val analysisWrapper = analysisWrapper ?: return body()
        return analysisWrapper.wrapAnalysis(project) { body() }
    }

    private fun computeDocumentation(lookup: LookupElement): StringOrMarkupContent? {
        return lookup.psiElement
            ?.let { getMarkdownDoc(it) }
            ?.let { StringOrMarkupContent(MarkupContent(MarkupKindType.Markdown, it)) }
    }

    /**
     * Inserts the item of [completion] into a copy of its file and gives the edits of the insert.
     * With [asyncInsertion], the edits also have the work that the insert handler finished later, for example an import.
     */
    context(analysisContext: LSAnalysisContext)
    private suspend fun applyCompletion(
        completion: LSCompletion,
        fileForModificationProvider: FileForModificationProvider,
    ): CompletionInsertionResult {
        val asyncInsertion = asyncInsertion
            ?: return invokeAndWaitIfNeeded {
                runWriteAction {
                    val physicalPsiFile = findPhysicalPsiFile(completion)
                    fileForModificationProvider.withFileForModification(physicalPsiFile) { fileForModification ->
                        insertionResult(physicalPsiFile.text, fileForModification, insert(completion, fileForModification))
                    }
                }
            }
        val (initialText, fileForModification, completionProcess) = asyncInsertion.insertAndAwait(project) {
            invokeAndWaitIfNeeded {
                runWriteAction {
                    val physicalPsiFile = findPhysicalPsiFile(completion)
                    val fileForModification = fileForModificationProvider.withFileForModification(physicalPsiFile) { it }
                    Triple(physicalPsiFile.text, fileForModification, insert(completion, fileForModification))
                }
            }
        }
        // The later work can leave the document of the copy uncommitted, and the edits come from the PSI text.
        return invokeAndWaitIfNeeded {
            runWriteAction {
                val psiDocumentManager = PsiDocumentManager.getInstance(project)
                val document = fileForModification.fileDocument
                psiDocumentManager.doPostponedOperationsAndUnblockDocument(document)
                psiDocumentManager.commitDocument(document)
                insertionResult(initialText, fileForModification, completionProcess)
            }
        }
    }

    context(analysisContext: LSAnalysisContext)
    private fun findPhysicalPsiFile(completion: LSCompletion): PsiFile {
        val physicalVirtualFile = requireNotNull(completion.params.textDocument.findVirtualFile()) {
            "virtual file not found for ${completion.params.textDocument}"
        }
        return requireNotNull(physicalVirtualFile.findPsiFile(project)) {
            "psi file not found for $physicalVirtualFile"
        }
    }

    /** Inserts the item of [completion] into [fileForModification], and gives the completion process of the insert. */
    private fun insert(completion: LSCompletion, fileForModification: PsiFile): ServerCompletionProcess {
        val project = fileForModification.project
        val caretBefore = fileForModification.fileDocument.offsetByPosition(completion.params.position)
        val completionProcess = createCompletionProcess(project, fileForModification, caretBefore)
        completionProcess.arranger.registerMatcher(
            completion.lookup,
            CamelHumpMatcher(completion.itemMatcher.prefix)
        )
        insertCompletion(project, fileForModification, completion.lookup, completionProcess.parameters!!, completionChar)
        return completionProcess
    }

    /** The edits from [initialText] to the text of [fileForModification], and the caret of [completionProcess]. */
    private fun insertionResult(
        initialText: String,
        fileForModification: PsiFile,
        completionProcess: ServerCompletionProcess,
    ): CompletionInsertionResult {
        val edits = TextEditsComputer.computeTextEdits(initialText, fileForModification.text)
        val caretAfter = if (restoreTabOutScopeCaret) {
            takeCaretInsideTabOutScope(completionProcess.editor) ?: completionProcess.caret.offset
        } else {
            completionProcess.caret.offset
        }
        return CompletionInsertionResult(initialText, edits, fileForModification.fileDocument.positionByOffset(caretAfter), caretAfter)
    }

    private fun computeInvocationCount(triggerKind: CompletionTriggerKind?): Int {
        return when (triggerKind) {
            CompletionTriggerKind.TriggerCharacter,
            CompletionTriggerKind.TriggerForIncompleteCompletions -> 0

            else -> 1
        }
    }

    companion object {
        /** Runs at the start of [provideCompletion], before the request reads its number. Set only in tests. */
        @get:TestOnly
        @set:TestOnly
        @Volatile
        var beforeRequestNumberForTests: (suspend () -> Unit)? = null
    }

    private data class CompletionEntry(
        val item: CompletionItem,
        val itemWithObject: CompletionItemWithObject<LSCompletion>?,
    )

    private data class CompletionCandidate(private val lookup: LookupElement, private val lsLanguage: LSLanguage) : LSCompletionCandidate {
        override val language: Language = lsLanguage.intellijLanguage
        override val result: Any = lookup.psiElement ?: lookup.`object`
    }

    /** [edits] refer to [sourceText], the text of the document before the insertion. */
    private data class CompletionInsertionResult(
        val sourceText: String,
        val edits: List<TextEdit>,
        val caretPosition: Position,
        val caretOffset: Int,
    )
}
