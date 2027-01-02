// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.kotlin.configuration

import com.intellij.codeInsight.daemon.ProblemHighlightFilter
import com.intellij.openapi.application.Application
import com.intellij.openapi.project.Project
import com.intellij.psi.ElementDescriptionUtil
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiFile
import com.intellij.usageView.UsageViewTypeLocation
import com.jetbrains.analyzer.api.AnalyzerContextKind
import com.jetbrains.analyzer.api.AnalyzerFileSystems
import com.jetbrains.analyzer.bootstrap.AnalyzerContainerBuilder
import com.jetbrains.analyzer.bootstrap.AnalyzerContext
import com.jetbrains.analyzer.bootstrap.WorkspaceModelSnapshot
import com.jetbrains.analyzer.kotlin.KotlinWorkspaceModelCaches
import com.jetbrains.analyzer.kotlin.createKotlinWorkspaceModelCaches
import com.jetbrains.analyzer.kotlin.initKotlinIndexingContainer
import com.jetbrains.analyzer.kotlin.initKotlinWorkspaceModelCaches
import com.jetbrains.analyzer.kotlin.kotlinPlugin
import com.jetbrains.ls.api.core.util.TargetKind
import com.jetbrains.ls.api.features.KotlinFirCacheEntry
import com.jetbrains.ls.api.features.WorkspaceComponentEntry
import com.jetbrains.ls.api.features.codeActions.LSCodeActionFileFilter
import com.jetbrains.ls.api.features.impl.common.codeLens.LSRelatedItemsCodeLensProvider
import com.jetbrains.ls.api.features.impl.common.copy.LSCommonCopyProvider
import com.jetbrains.ls.api.features.impl.common.definitions.LSCommonDefinitionProvider
import com.jetbrains.ls.api.features.impl.common.diagnostics.LSCommonInjectionInspectionDiagnosticProvider
import com.jetbrains.ls.api.features.impl.common.diagnostics.LSCommonInjectionSyntaxErrorDiagnosticProvider
import com.jetbrains.ls.api.features.impl.common.diagnostics.LSCommonInspectionDiagnosticProvider
import com.jetbrains.ls.api.features.impl.common.diagnostics.LSCommonInspectionFixesCodeActionProvider
import com.jetbrains.ls.api.features.impl.common.diagnostics.LSCommonInspectionOptionsCodeActionProvider
import com.jetbrains.ls.api.features.impl.common.diagnostics.LSCommonIntentionFixesCodeActionProvider
import com.jetbrains.ls.api.features.impl.common.diagnostics.LSCommonSyntaxErrorDiagnosticProvider
import com.jetbrains.ls.api.features.impl.common.documentHighlight.LSCommonDocumentHighlightProvider
import com.jetbrains.ls.api.features.impl.common.extract.ExtractActionKind
import com.jetbrains.ls.api.features.impl.common.extract.LSCommonIntroduceParameterProvider
import com.jetbrains.ls.api.features.impl.common.foldingRange.LSCommonFoldingRangeProvider
import com.jetbrains.ls.api.features.impl.common.formatting.LSCommonFormattingProvider
import com.jetbrains.ls.api.features.impl.common.implementation.LSCommonImplementationProvider
import com.jetbrains.ls.api.features.impl.common.inspectCode.LSCommonBatchInspectionProvider
import com.jetbrains.ls.api.features.impl.common.references.LSCommonReferencesProvider
import com.jetbrains.ls.api.features.impl.common.relatedTests.LSCommonRelatedTestsProvider
import com.jetbrains.ls.api.features.impl.common.rename.LSCommonRenameWithOptionsProvider
import com.jetbrains.ls.api.features.impl.common.safeDelete.LSCommonSafeDeleteProvider
import com.jetbrains.ls.api.features.impl.common.selectionRange.LSCommonSelectionRangeProvider
import com.jetbrains.ls.api.features.impl.common.surroundWith.LSSurroundWithCodeActionProvider
import com.jetbrains.ls.api.features.impl.common.typeDefinition.LSCommonTypeDefinitionProvider
import com.jetbrains.ls.api.features.impl.javaBase.LSJavaPackageDefinitionProvider
import com.jetbrains.ls.api.features.impl.kotlin.apiImpl.KotlinFirCacheImpl
import com.jetbrains.ls.api.features.impl.kotlin.callHierarchy.LSKotlinCallHierarchyProvider
import com.jetbrains.ls.api.features.impl.kotlin.callHierarchy.LSKotlinCallHierarchyRenderer
import com.jetbrains.ls.api.features.impl.kotlin.codeActions.LSKotlinAddMissingImportsCodeActionProvider
import com.jetbrains.ls.api.features.impl.kotlin.codeActions.LSKotlinOrganizeImportsCodeActionProvider
import com.jetbrains.ls.api.features.impl.kotlin.completion.LSKotlinCompletionProvider
import com.jetbrains.ls.api.features.impl.kotlin.definitions.LSKotlinPackageDefinitionProvider
import com.jetbrains.ls.api.features.impl.kotlin.diagnostics.compiler.LSKotlinCompilerDiagnosticsFixesCodeActionProvider
import com.jetbrains.ls.api.features.impl.kotlin.diagnostics.compiler.LSKotlinCompilerDiagnosticsProvider
import com.jetbrains.ls.api.features.impl.kotlin.diagnostics.intentions.kotlinIntentionConverter
import com.jetbrains.ls.api.features.impl.kotlin.diagnostics.kotlinIntentionBlacklist
import com.jetbrains.ls.api.features.impl.kotlin.diagnostics.kotlinQuickFixBlacklist
import com.jetbrains.ls.api.features.impl.kotlin.extract.LSKotlinExtractFunctionProvider
import com.jetbrains.ls.api.features.impl.kotlin.extract.LSKotlinExtractVariableProvider
import com.jetbrains.ls.api.features.impl.kotlin.extract.createKotlinIntroduceLambdaParameterAction
import com.jetbrains.ls.api.features.impl.kotlin.extract.createKotlinIntroduceParameterAction
import com.jetbrains.ls.api.features.impl.kotlin.hover.LSKotlinHoverProvider
import com.jetbrains.ls.api.features.impl.kotlin.inheritedMembers.LSKotlinInheritedMembersProvider
import com.jetbrains.ls.api.features.impl.kotlin.inlayHints.LSKotlinInlayHintsProvider
import com.jetbrains.ls.api.features.impl.kotlin.inline.LSKotlinInlineFunctionProvider
import com.jetbrains.ls.api.features.impl.kotlin.inline.LSKotlinInlineVariableProvider
import com.jetbrains.ls.api.features.impl.kotlin.language.LSKotlinLanguage
import com.jetbrains.ls.api.features.impl.kotlin.psi.kotlinInspectionPatcher
import com.jetbrains.ls.api.features.impl.kotlin.pullUp.LSKotlinPullUpProvider
import com.jetbrains.ls.api.features.impl.kotlin.rename.LSJvmRenameDirectoryProvider
import com.jetbrains.ls.api.features.impl.kotlin.rename.LSKotlinRenameProvider
import com.jetbrains.ls.api.features.impl.kotlin.semanticTokens.LSKotlinSemanticTokensProvider
import com.jetbrains.ls.api.features.impl.kotlin.signatureHelp.LSKotlinSignatureHelpProvider
import com.jetbrains.ls.api.features.impl.kotlin.superDeclarations.LSKotlinSuperDeclarationsProvider
import com.jetbrains.ls.api.features.impl.kotlin.symbols.LSKotlinDocumentSymbolProvider
import com.jetbrains.ls.api.features.impl.kotlin.symbols.LSKotlinWorkspaceSymbolProvider
import com.jetbrains.ls.api.features.impl.kotlin.typeHierarchy.LSKotlinTypeHierarchyProvider
import com.jetbrains.ls.api.features.language.LSConfigurationPiece
import com.jetbrains.ls.snapshot.api.impl.core.LSConfigurationData
import com.jetbrains.ls.snapshot.api.impl.core.WorkspaceComponent
import com.jetbrains.lsp.protocol.FoldingRangeKind
import org.jetbrains.kotlin.idea.base.resources.KotlinBundle
import org.jetbrains.kotlin.idea.refactoring.copy.getCopyableElement
import org.jetbrains.kotlin.psi.KtImportList
import org.jetbrains.kotlin.psi.KtNamedDeclaration

/** The file extension of a Kotlin script, such as `build.gradle.kts`. */
private const val KOTLIN_SCRIPT_EXTENSION: String = "kts"

/**
 * False for a Kotlin script that gets no diagnostics, such as a script without a script entity.
 * The analysis of such a script overflows the stack (LSP-2680), so the script gets no code actions.
 */
private fun isAnalyzedKotlinFile(psiFile: PsiFile): Boolean =
    !psiFile.name.endsWith(".$KOTLIN_SCRIPT_EXTENSION") || ProblemHighlightFilter.shouldHighlightFile(psiFile)

val LSKotlinLanguageConfiguration: LSConfigurationPiece = LSConfigurationPiece(
    entries = listOf(
        WorkspaceComponentEntry { KotlinWorkspaceComponent },
        WorkspaceComponentEntry { LSKotlinRefactoringSettingsComponent },
        KotlinFirCacheEntry { KotlinFirCacheImpl.new() },
        LSCodeActionFileFilter(setOf(LSKotlinLanguage), ::isAnalyzedKotlinFile),
        LSKotlinOrganizeImportsCodeActionProvider,
        LSKotlinAddMissingImportsCodeActionProvider,
        LSKotlinCompletionProvider,
        LSCommonDefinitionProvider(setOf(LSKotlinLanguage), TargetKind.ALL),
        LSJavaPackageDefinitionProvider(setOf(LSKotlinLanguage), setOf(TargetKind.REFERENCE)),
        LSKotlinHoverProvider,
        LSKotlinPackageDefinitionProvider,
        LSKotlinSemanticTokensProvider,
        LSCommonReferencesProvider(setOf(LSKotlinLanguage), TargetKind.ALL),
        LSCommonDocumentHighlightProvider(setOf(LSKotlinLanguage), TargetKind.ALL),
        LSCommonInspectionDiagnosticProvider(
            supportedLanguages = setOf(LSKotlinLanguage),
            inspectionProfilePatcher = kotlinInspectionPatcher,
            quickFixBlacklist = kotlinQuickFixBlacklist,
        ),
        LSCommonInjectionInspectionDiagnosticProvider(
            supportedLanguages = setOf(LSKotlinLanguage),
            inspectionProfilePatcher = kotlinInspectionPatcher,
        ),
        LSCommonInspectionFixesCodeActionProvider(setOf(LSKotlinLanguage), kotlinInspectionPatcher, kotlinQuickFixBlacklist),
        LSCommonBatchInspectionProvider(setOf(LSKotlinLanguage), kotlinInspectionPatcher),
        LSCommonInspectionOptionsCodeActionProvider(setOf(LSKotlinLanguage), kotlinInspectionPatcher),
        LSCommonIntentionFixesCodeActionProvider(
            supportedLanguages = setOf(LSKotlinLanguage),
            inspectionProfilePatcher = kotlinInspectionPatcher,
            intentionBlacklist = kotlinIntentionBlacklist,
            quickFixBlacklist = kotlinQuickFixBlacklist,
            converter = kotlinIntentionConverter()
        ),
        LSCommonSyntaxErrorDiagnosticProvider(setOf(LSKotlinLanguage)),
        LSCommonInjectionSyntaxErrorDiagnosticProvider(setOf(LSKotlinLanguage)),
        LSKotlinCompilerDiagnosticsProvider,
        LSKotlinCompilerDiagnosticsFixesCodeActionProvider,
        LSKotlinWorkspaceSymbolProvider,
        LSKotlinDocumentSymbolProvider,
        LSKotlinSignatureHelpProvider,
        LSKotlinRenameProvider,
        LSKotlinInlineVariableProvider,
        LSKotlinInlineFunctionProvider,
        LSKotlinExtractVariableProvider,
        LSKotlinExtractFunctionProvider,
        LSCommonIntroduceParameterProvider(setOf(LSKotlinLanguage), ExtractActionKind.RefactorExtractParameter, ::createKotlinIntroduceParameterAction),
        LSCommonIntroduceParameterProvider(
            setOf(LSKotlinLanguage), ExtractActionKind.RefactorExtractFunctionalParameter, ::createKotlinIntroduceLambdaParameterAction,
        ),
        LSSurroundWithCodeActionProvider(setOf(LSKotlinLanguage)),
        LSCommonSafeDeleteProvider(setOf(LSKotlinLanguage)),
        LSCommonRenameWithOptionsProvider(LSKotlinRenameProvider),
        LSKotlinPullUpProvider,
        LSCommonCopyProvider(setOf(LSKotlinLanguage), { declaration ->
            val type = ElementDescriptionUtil.getElementDescription(declaration, UsageViewTypeLocation.INSTANCE)
            KotlinBundle.message("copy.declaration.0.1", type, (declaration as KtNamedDeclaration).name.orEmpty())
        }) { leaf ->
            leaf.getCopyableElement() as? KtNamedDeclaration
        },
        LSJvmRenameDirectoryProvider,
        LSCommonFormattingProvider(setOf(LSKotlinLanguage)),
        LSCommonImplementationProvider(setOf(LSKotlinLanguage)),
        LSCommonTypeDefinitionProvider(setOf(LSKotlinLanguage)),
        LSRelatedItemsCodeLensProvider(setOf(LSKotlinLanguage)),
        LSKotlinInlayHintsProvider,
        LSCommonFoldingRangeProvider(setOf(LSKotlinLanguage)) {
            when (it) {
                is PsiComment -> FoldingRangeKind.Comment
                is KtImportList -> FoldingRangeKind.Imports
                else -> FoldingRangeKind.Region
            }
        },
        LSCommonSelectionRangeProvider(setOf(LSKotlinLanguage)),
        LSKotlinTypeHierarchyProvider,
        LSKotlinSuperDeclarationsProvider,
        LSKotlinInheritedMembersProvider,
        LSCommonRelatedTestsProvider(setOf(LSKotlinLanguage)),
        LSKotlinCallHierarchyProvider,
        LSKotlinCallHierarchyRenderer
    ),
    plugins = listOf(
        kotlinPlugin,
        kotlinFeature,
    ),
    languages = listOf(
        LSKotlinLanguage,
    ),
)

private data class KotlinWorkspaceState(
    val caches: KotlinWorkspaceModelCaches? = null,
)

private object KotlinWorkspaceComponent : WorkspaceComponent<KotlinWorkspaceState> {
    override fun init(configData: LSConfigurationData): KotlinWorkspaceState =
        KotlinWorkspaceState()

    override fun workspaceModelChanged(workspaceModel: WorkspaceModelSnapshot, state: KotlinWorkspaceState): KotlinWorkspaceState =
        KotlinWorkspaceState(createKotlinWorkspaceModelCaches(AnalyzerContext.current.project))

    override suspend fun registerInApplicationContainer(
        builder: AnalyzerContainerBuilder,
        application: Application,
        state: KotlinWorkspaceState,
        contextKind: AnalyzerContextKind,
    ) {
        if (contextKind is AnalyzerContextKind.Indexing) {
            builder.initKotlinIndexingContainer(contextKind.fileSystems ?: AnalyzerFileSystems.new())
        }
    }

    override suspend fun registerInProjectContainer(
        builder: AnalyzerContainerBuilder,
        project: Project,
        state: KotlinWorkspaceState,
        contextKind: AnalyzerContextKind,
    ) {
        state.caches?.let { caches ->
            builder.initKotlinWorkspaceModelCaches(project, caches)
        }
    }
}
