// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.rename

import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.util.fileExtension
import com.jetbrains.ls.api.core.util.fileName
import com.jetbrains.ls.api.core.util.isSource
import com.jetbrains.ls.api.core.util.toPath
import com.jetbrains.ls.api.features.LSConfiguration
import com.jetbrains.ls.api.features.move.LSMoveProvider
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.FileRename
import com.jetbrains.lsp.protocol.PrepareRenameParams
import com.jetbrains.lsp.protocol.PrepareRenameResult
import com.jetbrains.lsp.protocol.RenameFilesParams
import com.jetbrains.lsp.protocol.RenameParams
import com.jetbrains.lsp.protocol.WorkspaceEdit
import kotlinx.coroutines.withContext

object LSRename {
    context(server: LSServer, configuration: LSConfiguration, handlerContext: LspHandlerContext)
    suspend fun rename(params: RenameParams): WorkspaceEdit? {
        // A library or light document is read-only: a rename cannot start there, as in the IDE
        if (!params.textDocument.isSource()) return null
        val trimmedParams = params.copy(newName = params.newName.trim())
        return configuration.entriesFor<LSRenameProvider>(params.textDocument).firstNotNullOfOrNull { it.rename(trimmedParams) }
    }

    context(server: LSServer, configuration: LSConfiguration, handlerContext: LspHandlerContext)
    suspend fun prepareRename(params: PrepareRenameParams): PrepareRenameResult? {
        if (!params.textDocument.isSource()) return null
        // The configuration in the coroutine context gives the providers their LSFileAnalysisWrapper entries.
        return withContext(configuration) {
            configuration.entriesFor<LSRenameProvider>(params.textDocument).firstNotNullOfOrNull { it.prepareRename(params) }
        }
    }

    context(server: LSServer, configuration: LSConfiguration, handlerContext: LspHandlerContext)
    suspend fun prepareInlineRename(params: PrepareRenameParams): InlineRenameData? {
        if (!params.textDocument.isSource()) return null
        return withContext(configuration) {
            configuration.entriesFor<LSRenameProvider>(params.textDocument).firstNotNullOfOrNull { it.prepareInlineRename(params) }
        }
    }

    context(server: LSServer, configuration: LSConfiguration, handlerContext: LspHandlerContext)
    suspend fun renameFile(params: RenameFilesParams): WorkspaceEdit? {
        if (params.files.isEmpty()) return null

        val files = params.files
        // One file with the same new URI asks the new name, see LSRenameProvider.renameFile. Else it looks like a move to the same place.
        files.singleOrNull()?.takeIf { it.oldUri == it.newUri }?.let { file ->
            return configuration.entriesFor<LSRenameProvider>(file.oldUri).firstNotNullOfOrNull { it.renameFile(file) }
        }

        return when (files.toOperationKind()) {
            OperationKind.MOVE_DIRECTORIES -> {
                configuration.entries<LSMoveProvider>().firstNotNullOfOrNull { it.moveDirectory(files) }
            }
            OperationKind.MOVE_FILES_AND_DIRECTORIES -> {
                configuration.entries<LSMoveProvider>().firstNotNullOfOrNull { it.moveFile(files) }
            }
            OperationKind.RENAME_DIRECTORY -> {
                // Since it is unclear what language directory is renamed, it is up to callee to decide whether he should rename the directory or not.
                val directory = files.single()
                configuration.entries<LSRenameDirectoryProvider>().firstNotNullOfOrNull { it.renameDirectory(directory) }
            }
            OperationKind.RENAME_FILE -> {
                val file = files.single()
                configuration.entriesFor<LSRenameProvider>(file.oldUri).firstNotNullOfOrNull { it.renameFile(file) }
            }
            OperationKind.UNKNOWN -> null
        }
    }

    private fun isDirectoryOperation(directory: FileRename): Boolean {

        val oldUri = directory.oldUri
        val newUri = directory.newUri
        return oldUri.fileExtension == null && newUri.fileExtension == null
    }

    /**
     * Calculates the [OperationKind] based on the difference in [FileRename]
     */
    private fun List<FileRename>.toOperationKind(): OperationKind {
        return if (isRename(this)) {
            if (isDirectoryOperation(this.single())) OperationKind.RENAME_DIRECTORY else OperationKind.RENAME_FILE
        } else if (isMove(this)) {
            if (all { isDirectoryOperation(it) }) OperationKind.MOVE_DIRECTORIES else OperationKind.MOVE_FILES_AND_DIRECTORIES
        } else {
            OperationKind.UNKNOWN
        }
    }

    private fun isRename(operations: List<FileRename>): Boolean {
        val operation = operations.singleOrNull() ?: return false
        val oldUri = operation.oldUri
        val newUri = operation.newUri

        val oldParent = oldUri.toPath()?.parent ?: return false
        val newParent = newUri.toPath()?.parent ?: return false
        return oldUri.fileName != newUri.fileName && oldParent == newParent
    }

    private fun isMove(operations: List<FileRename>): Boolean {
        val isSameDestination = operations.map { it.newUri.toPath()?.parent ?: return false }.distinct().size == 1
        if (!isSameDestination) return false

        val isFilenamePreserved =
            operations.all { operation ->
                val oldUri = operation.oldUri
                val newUri = operation.newUri
                oldUri.fileName == newUri.fileName
            }

        return isFilenamePreserved
    }

    private enum class OperationKind {
        /**
         * Represents a request in which asked to move at least one directory and all elements are directories.
         */
        MOVE_DIRECTORIES,
        /**
         * Represents a request to move at least one file. The request can also contain directories.
         */
        MOVE_FILES_AND_DIRECTORIES,

        /**
         * Represents a request in which asked to rename a single directory.
         */
        RENAME_DIRECTORY,

        /**
         * Represents a request in which asked to rename a single file.
         */
        RENAME_FILE,

        /**
         * Represents an operation not supported yet
         */
        UNKNOWN,
    }
}
