// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.organizeImports

import com.intellij.lang.ImportOptimizer
import com.intellij.lang.LanguageImportStatements
import com.intellij.modcommand.ModCommand
import com.intellij.modcommand.ModUpdateFileText
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.findPsiFile
import com.intellij.psi.PsiFile
import com.jetbrains.ls.api.core.LSAnalysisContext
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.project
import com.jetbrains.ls.api.features.LspServerBundle
import com.jetbrains.ls.api.features.codeActions.LSSimpleCodeActionProvider
import com.jetbrains.ls.api.features.codeActions.LSSimpleCodeActionProvider.NoData
import com.jetbrains.ls.api.features.language.LSLanguage
import com.jetbrains.ls.api.features.textEdits.TextEditsComputer
import com.jetbrains.lsp.protocol.CodeActionKind
import com.jetbrains.lsp.protocol.CodeActionParams
import com.jetbrains.lsp.protocol.TextEdit
import kotlinx.serialization.KSerializer
import org.jetbrains.annotations.Nls

/**
 * The "Optimize Imports" action of the IDE as the `source.organizeImports` code action: the import optimizers of the file
 * (the `lang.importOptimizer` extensions) run on a copy of the file, and the difference goes to the client as text edits.
 *
 * @property commandName the name of the command of the action. It must be unique in the configuration.
 */
class LSCommonOrganizeImportsCodeActionProvider(
    override val supportedLanguages: Set<LSLanguage>,
    override val commandName: String,
) : LSSimpleCodeActionProvider<NoData>() {
    override val title: @Nls String get() = LspServerBundle.message("command.organize.imports")
    override val kind: CodeActionKind get() = CodeActionKind.SourceOrganizeImports
    override val dataSerializer: KSerializer<NoData> get() = NoData.serializer()

    context(server: LSServer, analysisContext: LSAnalysisContext)
    override fun getData(file: VirtualFile, params: CodeActionParams): NoData? {
        val psiFile = file.findPsiFile(project) ?: return null
        return NoData.takeIf { optimizers(psiFile).isNotEmpty() }
    }

    context(server: LSServer, analysisContext: LSAnalysisContext)
    override fun execute(file: VirtualFile, data: NoData): List<TextEdit> {
        val psiFile = file.findPsiFile(project) ?: return emptyList()
        val command = ModCommand.psiUpdate(psiFile) { fileCopy, _ ->
            for (optimizer in optimizers(fileCopy)) {
                optimizer.processFile(fileCopy).run()
            }
        }
        val update = command.unpack().filterIsInstance<ModUpdateFileText>().singleOrNull() ?: return emptyList()
        return TextEditsComputer.computeTextEdits(update.oldText, update.newText)
    }

    /** The optimizers that the IDE runs for [psiFile], as `OptimizeImportsProcessor` finds them. */
    private fun optimizers(psiFile: PsiFile): Set<ImportOptimizer> = LanguageImportStatements.INSTANCE.forFile(psiFile)
}
