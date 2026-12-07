// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.kotlin.rename

import com.intellij.openapi.application.readAction
import com.intellij.openapi.vfs.findPsiDirectory
import com.intellij.psi.PsiDirectory
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiNameHelper
import com.intellij.psi.PsiPackage
import com.intellij.refactoring.modplan.ModPlanOptionValues
import com.intellij.refactoring.modplan.rename.ModPlanRenameRefactoring
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.processors.LSRenameProcessor
import com.jetbrains.ls.api.core.processors.RenameContext
import com.jetbrains.ls.api.core.processors.RenameSingleDirectoryContext
import com.jetbrains.ls.api.core.processors.createProcessor
import com.jetbrains.ls.api.core.project
import com.jetbrains.ls.api.core.util.findVirtualFile
import com.jetbrains.ls.api.features.impl.common.processors.doRefactoring
import com.jetbrains.ls.api.features.impl.common.processors.failRenameIfRefused
import com.jetbrains.ls.api.features.impl.common.rename.computeNameChange
import com.jetbrains.ls.api.features.impl.kotlin.rename.LSJvmRenameDirectoryProvider.findRenamedOnModPlan
import com.jetbrains.ls.api.features.rename.LSRenameDirectoryProvider
import com.jetbrains.ls.api.features.textEdits.TextEditsComputer.DiffGranularity
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.FileRename
import com.jetbrains.lsp.protocol.WorkspaceEdit

/**
 * Renames a directory that the client renames itself. The ModPlan rename renames the directory where it can, see [findRenamedOnModPlan].
 * The other directories move to the new name with their classes, as the IDE does on "Rename directory".
 */
internal object LSJvmRenameDirectoryProvider : LSRenameDirectoryProvider {
    context(server: LSServer, handlerContext: LspHandlerContext)
    override suspend fun renameDirectory(params: FileRename): WorkspaceEdit? {
        return server.withWriteAnalysisContext {
            val renamer = readAction {
                if (params.newUri.findVirtualFile() != null) return@readAction null

                val nameChange = computeNameChange(params.oldUri, params.newUri, true) ?: return@readAction null
                val virtualFile = params.oldUri.findVirtualFile() ?: return@readAction null
                val directory = virtualFile.findPsiDirectory(project) ?: return@readAction null
                val newName = nameChange.newName.fileName
                val renamed = findRenamedOnModPlan(directory, newName)
                if (renamed != null) {
                    LSRenameProcessor.create(RenameContext(renamed, newName))
                }
                else {
                    createProcessor(RenameSingleDirectoryContext(directory, newName))
                }
            } ?: return@withWriteAnalysisContext null

            doRefactoring(renamer, DiffGranularity.WORD, params.oldUri, true)
                .also { (renamer as? LSRenameProcessor)?.let { failRenameIfRefused(it, showNotificationWithError = true) } }
        }?.let { return WorkspaceEdit(documentChanges = it) }
    }

    /**
     * The element that the ModPlan rename renames for [directory], or null for the legacy move. It is [directory] for a directory that is
     * not a package, or for the only directory of its package.
     *
     * The legacy move renames [directory] alone for a package with several directories, such as `src/main` and `src/test`: with no
     * question to the user, only the directory that the client renames changes. It also gets a package with a package prefix, and the
     * rename of a package to a name that is not an identifier, such as `a.b`, and gives no edits.
     */
    private fun findRenamedOnModPlan(directory: PsiDirectory, newName: String): PsiElement? {
        val project = directory.project
        val request = ModPlanRenameRefactoring.request(project, directory, newName, substitute = true, ModPlanOptionValues.EMPTY)
        if (!ModPlanRenameRefactoring.getInstance().isSupported(request)) return null
        val renamed = ModPlanRenameRefactoring.findRenamedElement(project, directory) ?: return null
        if (renamed is PsiPackage && !PsiNameHelper.getInstance(project).isIdentifier(newName)) return null
        return directory
    }
}
