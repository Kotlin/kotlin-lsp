// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.move

import com.intellij.openapi.application.readAction
import com.intellij.openapi.application.writeAction
import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.openapi.vfs.findPsiDirectory
import com.intellij.openapi.vfs.findPsiFile
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.project
import com.jetbrains.ls.api.core.util.fileName
import com.jetbrains.ls.api.core.util.findVirtualFile
import com.jetbrains.ls.api.core.util.toPath
import com.jetbrains.ls.api.features.LspServerBundle
import com.jetbrains.ls.api.features.impl.common.processors.doRefactoring
import com.jetbrains.ls.api.features.impl.common.utils.createDestination
import com.jetbrains.ls.api.features.impl.common.utils.findDestination
import com.jetbrains.ls.api.features.impl.common.utils.findParentPath
import com.jetbrains.ls.api.features.move.LSMoveProvider
import com.jetbrains.ls.api.features.textEdits.TextEditsComputer
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.implementation.lspClient
import com.jetbrains.lsp.implementation.throwLspError
import com.jetbrains.lsp.protocol.ErrorCodes
import com.jetbrains.lsp.protocol.FileRename
import com.jetbrains.lsp.protocol.MessageType
import com.jetbrains.lsp.protocol.RenameRequestType
import com.jetbrains.lsp.protocol.ShowMessageNotificationType
import com.jetbrains.lsp.protocol.ShowMessageParams
import com.jetbrains.lsp.protocol.WorkspaceEdit
import org.jetbrains.annotations.Nls
import kotlin.io.path.exists

/**
 * Follows the logic of [com.intellij.refactoring.move.MoveHandler] but with the adaptation to the LSP.
 * @see MoveAnalysisResult
 */
internal object LSCommonMoveProvider : LSMoveProvider {
    context(server: LSServer, handlerContext: LspHandlerContext)
    override suspend fun moveFile(params: List<FileRename>): WorkspaceEdit = doMove(params, false)

    context(server: LSServer, handlerContext: LspHandlerContext)
    override suspend fun moveDirectory(params: List<FileRename>): WorkspaceEdit = doMove(params, true)

    context(server: LSServer, handlerContext: LspHandlerContext)
    private suspend fun doMove(
        params: List<FileRename>,
        isOnlyDirectories: Boolean
    ): WorkspaceEdit {
        val changes = server.withWriteAnalysisContext {
            val destinationPath = findParentPath(params)

            if (destinationPath == null) {
                failMove(LspServerBundle.message("error.move.destination.not.found"))
            }

            val targetDirectory =
                readAction { findDestination(project, destinationPath) } ?: writeAction { createDestination(project, destinationPath) }

            val existedFiles = readAction { params.mapNotNull { it.newUri.findVirtualFile() }.distinct() }
            writeAction { existedFiles.forEach { it.delete(this) } }

            val result = readAction {
                if (targetDirectory == null) return@readAction MoveAnalysisResult.Error(LspServerBundle.message("error.move.destination.not.found"))

                val delegates = if (isOnlyDirectories) LSMoveHandlerDelegate.forDirectories() else LSMoveHandlerDelegate.forFiles()
                val sources = params.map {
                    val vFile = it.oldUri.findVirtualFile() ?: return@readAction MoveAnalysisResult.Error(
                        // A file on disk that no imported module holds is not in the VFS of the server (LSP-2324).
                        if (it.oldUri.toPath()?.exists() == true) LspServerBundle.message("error.move.file.outside.model", it.oldUri.fileName)
                        else LspServerBundle.message("error.move.file.not.found", it.oldUri.fileName)
                    )

                    when {
                        vFile.isDirectory -> vFile.findPsiDirectory(project)
                        !isOnlyDirectories -> vFile.findPsiFile(project)
                        else -> null
                    } ?: return@readAction MoveAnalysisResult.Error(LspServerBundle.message("error.move.file.not.found", it.oldUri.fileName))
                }

                val classified = sources.groupBy { it.name }
                if (classified.size != sources.size) {
                    val duplicate = classified.firstNotNullOf { (_, value) ->
                        if (value.size > 1) value.first().name else null
                    }

                    return@readAction MoveAnalysisResult.Error(LspServerBundle.message("error.move.files.with.same.name", duplicate))
                }

                val candidates = sources.map { element ->
                    val modifiedElement = delegates.firstNotNullOfOrNull { it.prepareElementToMove(element) }
                    modifiedElement ?: element
                }.toTypedArray()

                var handler: LSMoveHandlerDelegate = LSGenericMoveHandlerDelegate
                var requiresSourceRoot = false
                for (delegate in delegates) {
                    when (delegate.analyze(candidates, targetDirectory)) {
                        MoveSupport.FULL -> {
                            handler = delegate
                            requiresSourceRoot = true
                            break
                        }
                        MoveSupport.PARTIAL -> requiresSourceRoot = true
                        MoveSupport.UNSUPPORTED -> Unit
                    }
                }

                if (requiresSourceRoot && ProjectFileIndex.getInstance(project).getSourceRootForFile(targetDirectory.virtualFile) == null) {
                    return@readAction MoveAnalysisResult.Error(
                        LspServerBundle.message("error.move.destination.directory.is.not.located.under.source.root")
                    )
                }

                handler.createProcessor(candidates, targetDirectory)
            }

            when (result) {
                is MoveAnalysisResult.Error -> failMove(result.message)
                is MoveAnalysisResult.Success -> doRefactoring(
                    processor = result.processor,
                    granularity = TextEditsComputer.DiffGranularity.WORD,
                    uriToSkip = params.map { it.oldUri },
                    true
                )
            }
        }

        return WorkspaceEdit(documentChanges = changes)
    }

    context(_: LspHandlerContext)
    private suspend fun failMove(message: @Nls String): Nothing {
        lspClient.notify(
            ShowMessageNotificationType,
            ShowMessageParams(
                MessageType.Error,
                message = message,
            )
        )
        throwLspError(RenameRequestType, message, Unit, ErrorCodes.InvalidParams)
    }
}
