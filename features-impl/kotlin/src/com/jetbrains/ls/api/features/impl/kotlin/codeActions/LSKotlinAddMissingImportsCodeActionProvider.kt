// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.kotlin.codeActions

import com.intellij.modcommand.ModUpdateFileText
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.findPsiFile
import com.jetbrains.ls.api.core.LSAnalysisContext
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.project
import com.jetbrains.ls.api.features.LspServerBundle
import com.jetbrains.ls.api.features.codeActions.LSSimpleCodeActionProvider
import com.jetbrains.ls.api.features.codeActions.LSSimpleCodeActionProvider.NoData
import com.jetbrains.ls.api.features.impl.kotlin.language.LSKotlinLanguage
import com.jetbrains.ls.api.features.language.LSLanguage
import com.jetbrains.ls.api.features.textEdits.TextEditsComputer
import com.jetbrains.lsp.protocol.CodeActionKind
import com.jetbrains.lsp.protocol.CodeActionParams
import com.jetbrains.lsp.protocol.TextEdit
import kotlinx.serialization.KSerializer
import org.jetbrains.annotations.Nls
import org.jetbrains.kotlin.idea.k2.codeinsight.fixes.imprt.addMissingImports
import org.jetbrains.kotlin.idea.k2.codeinsight.fixes.imprt.hasMissingNames
import org.jetbrains.kotlin.psi.KtFile

/**
 * Imports every name of the file that has exactly one candidate, as the `source.addMissingImports` code action.
 * A name with several candidates gets no import.
 */
internal object LSKotlinAddMissingImportsCodeActionProvider : LSSimpleCodeActionProvider<NoData>() {
    override val supportedLanguages: Set<LSLanguage> get() = setOf(LSKotlinLanguage)

    override val title: @Nls String get() = LspServerBundle.message("command.add.missing.imports")
    override val commandName: String get() = "kotlin.add.missing.imports"
    override val kind: CodeActionKind get() = CodeActionKind("source.addMissingImports")
    override val dataSerializer: KSerializer<NoData> get() = NoData.serializer()

    context(server: LSServer, analysisContext: LSAnalysisContext)
    override fun getData(file: VirtualFile, params: CodeActionParams): NoData? {
        val ktFile = file.findPsiFile(project) as? KtFile ?: return null
        if (!hasMissingNames(ktFile)) return null
        return NoData
    }

    context(server: LSServer, analysisContext: LSAnalysisContext)
    override fun execute(file: VirtualFile, data: NoData): List<TextEdit> {
        val ktFile = file.findPsiFile(project) as? KtFile ?: return emptyList()
        val command = addMissingImports(ktFile, takeBestCandidate = false, optimize = false).command
        val update = command.unpack().filterIsInstance<ModUpdateFileText>().firstOrNull() ?: return emptyList()
        return TextEditsComputer.computeTextEdits(update.oldText, update.newText)
    }
}
