// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.kotlin.rename

import com.intellij.openapi.application.readAction
import com.intellij.openapi.vfs.findPsiDirectory
import com.intellij.psi.JavaDirectoryService
import com.intellij.psi.PsiDirectory
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiNameHelper
import com.intellij.psi.PsiPackage
import com.intellij.psi.search.GlobalSearchScope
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
     * not a package, or for the only directory of its package. It is the package itself if every directory of the package is in the
     * project, such as a package in `src/main` and `src/test`. Then every directory of the package gets the new name, as on the
     * "Rename package" answer of the IDE.
     *
     * The legacy move renames [directory] alone for a package with a directory in a library or with a package prefix. It also gets the
     * rename of a package to a name that is not an identifier, such as `a.b`, and gives no edits.
     */
    private fun findRenamedOnModPlan(directory: PsiDirectory, newName: String): PsiElement? {
        val project = directory.project
        val subject = findPackageOfProjectDirectories(directory) ?: directory
        val request = ModPlanRenameRefactoring.request(project, subject, newName, substitute = true, ModPlanOptionValues.EMPTY)
        if (!ModPlanRenameRefactoring.getInstance().isSupported(request)) return null
        val renamed = ModPlanRenameRefactoring.findRenamedElement(project, subject) ?: return null
        if (renamed is PsiPackage && !PsiNameHelper.getInstance(project).isIdentifier(newName)) return null
        return subject
    }

    /** The package of [directory] if the package has several directories, all of them in the project, and no package prefix. */
    private fun findPackageOfProjectDirectories(directory: PsiDirectory): PsiPackage? {
        val psiPackage = JavaDirectoryService.getInstance().getPackage(directory) ?: return null
        if (psiPackage.qualifiedName.isEmpty() || psiPackage.occursInPackagePrefixes().isNotEmpty()) return null
        val directories = psiPackage.directories
        if (directories.size < 2) return null
        if (directories.size > psiPackage.getDirectories(GlobalSearchScope.projectScope(directory.project)).size) return null
        return psiPackage
    }
}
