// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.completion

import com.intellij.openapi.application.readAction
import com.intellij.openapi.vfs.findPsiFile
import com.intellij.psi.PsiFile
import com.intellij.psi.impl.source.PsiFileImpl
import com.intellij.testFramework.LightVirtualFile
import com.jetbrains.ls.api.core.LSAnalysisContext
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.features.lsFindInjectedFileAt
import com.jetbrains.ls.api.core.project
import com.jetbrains.ls.api.core.util.findVirtualFile
import com.jetbrains.ls.api.core.util.isSource
import com.jetbrains.ls.api.core.util.offsetByPosition
import com.jetbrains.ls.api.core.withAnalysisContextAndFileSettings
import com.jetbrains.ls.api.features.commands.LSCommandDescriptor
import com.jetbrains.ls.api.features.completion.LSCompletionProvider
import com.jetbrains.ls.api.features.configuration.LSUniqueConfigurationEntry
import com.jetbrains.ls.api.features.language.LSLanguage
import com.jetbrains.ls.api.features.textEdits.PsiFileTextEditsCollector
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.CompletionItem
import com.jetbrains.lsp.protocol.CompletionList
import com.jetbrains.lsp.protocol.CompletionParams

/**
 * Completion in the files of [language] through ModCompletion: the items come from the providers registered for the language.
 * Inside a language injection without ModCompletion providers, the legacy completion of the injected language runs.
 *
 * @param injectionCommandName the command that applies an item completed inside such an injection; a command descriptor provider
 * of the language registers [injectionCommandDescriptors] under it
 * @param injectionCompletionDataKey the key of the resolve data of such an item
 */
abstract class LSModCompletionProviderBase(
    language: LSLanguage,
    final override val uniqueId: LSUniqueConfigurationEntry.UniqueId,
    injectionCommandName: String,
    injectionCompletionDataKey: String,
) : LSCompletionProvider {
    final override val supportedLanguages: Set<LSLanguage> = setOf(language)

    /** Only the items of [injectionHelper] carry resolve data; the ModCompletion items are returned unchanged. */
    final override val supportsResolveRequest: Boolean
        get() = true

    /**
     * The file the helper inserts an injected item into: a copy of the host whose original file is the host, so the
     * copy resolves like the host does.
     */
    private val fileForModificationProvider: LSCompletionProviderHelper.FileForModificationProvider =
        object : LSCompletionProviderHelper.FileForModificationProvider {
            context(analysisContext: LSAnalysisContext)
            override fun <T> withFileForModification(physicalPsiFile: PsiFile, action: (fileForModification: PsiFile) -> T): T {
                val fileForModification = PsiFileTextEditsCollector.FileForModificationFactory.forLanguage(physicalPsiFile.language)
                    .createFileForModifications(physicalPsiFile)
                (fileForModification as? PsiFileImpl)?.setOriginalFile(physicalPsiFile)
                // The resolve scope of a copy of this copy (completion inserts its dummy identifier into one) follows the
                // virtual files to the root original and asserts that it is the virtual file of the root original PSI file.
                (fileForModification.viewProvider.virtualFile as? LightVirtualFile)?.originalFile = physicalPsiFile.viewProvider.virtualFile
                return action(fileForModification)
            }
        }

    /**
     * Completes at a caret inside a language injection (LSP-1991). ModCompletion sees only the host,
     * so the injected language's contributors run through the legacy completion process instead. It shares
     * [uniqueId] with this provider, so resolve requests of its items come back here.
     */
    private val injectionHelper = LSCompletionProviderHelper(
        language = language,
        uniqueId = uniqueId,
        applyCompletionCommandKey = injectionCommandName,
        completionDataKey = injectionCompletionDataKey,
    )

    /** The commands that apply the items completed inside a language injection, registered under `injectionCommandName`. */
    val injectionCommandDescriptors: List<LSCommandDescriptor> = injectionHelper.createCommandDescriptors(fileForModificationProvider)

    context(server: LSServer, handlerContext: LspHandlerContext)
    final override suspend fun provideCompletion(params: CompletionParams): CompletionList {
        if (!params.textDocument.isSource()) return CompletionList.EMPTY
        var inLegacyInjection = false
        val completionsList = server.withAnalysisContextAndFileSettings(params.textDocument.uri.uri) {
            readAction {
                val virtualFile = params.textDocument.findVirtualFile() ?: return@readAction null
                val psiFile = virtualFile.findPsiFile(project) ?: return@readAction null
                val hostOffset = psiFile.fileDocument.offsetByPosition(params.position)
                val (injected, injectedOffset) = lsFindInjectedFileAt(psiFile, hostOffset)
                    ?: return@readAction LSModCompletion.completeInReadAction(psiFile, hostOffset)
                if (!LSModCompletion.hasOwnModCompletionProviders(injected.psiFile.language)) {
                    inLegacyInjection = true
                    return@readAction null
                }
                LSModCompletion.completeInjectedInReadAction(psiFile, hostOffset, injected, injectedOffset)
            }
        }
        if (inLegacyInjection) return injectionHelper.provideCompletion(params)
        return completionsList ?: CompletionList(isIncomplete = false, items = emptyList())
    }

    context(server: LSServer, handlerContext: LspHandlerContext)
    final override suspend fun resolveCompletion(completionItem: CompletionItem): CompletionItem? =
        injectionHelper.resolveCompletion(completionItem, fileForModificationProvider)
}
