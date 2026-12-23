// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.diagnostics

import com.intellij.codeInspection.InspectionManager
import com.intellij.codeInspection.InspectionProfileEntry
import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.SuppressIntentionActionFromFix
import com.intellij.codeInspection.SuppressQuickFix
import com.intellij.codeInspection.ex.DisableInspectionToolModCommandAction
import com.intellij.codeInspection.ex.EditInspectionOptionsModCommandAction
import com.intellij.codeInspection.ex.ProfileFile
import com.intellij.modcommand.ActionContext
import com.intellij.modcommand.ModChooseAction
import com.intellij.modcommand.ModCommand
import com.intellij.modcommand.ModCommandAction
import com.intellij.modcommand.Presentation
import com.intellij.openapi.application.readAction
import com.intellij.openapi.diagnostic.getOrHandleException
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.vfs.findDocument
import com.intellij.openapi.vfs.findPsiFile
import com.intellij.profile.codeInspection.InspectionProjectProfileManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.features.InspectionProfilePatcher
import com.jetbrains.ls.api.core.features.LSConfiguredInspection
import com.jetbrains.ls.api.core.features.LSInspections
import com.jetbrains.ls.api.core.project
import com.jetbrains.ls.api.core.util.findVirtualFile
import com.jetbrains.ls.api.core.util.isSource
import com.jetbrains.ls.api.core.util.offsetByPosition
import com.jetbrains.ls.api.core.withAnalysisContextAndFileSettings
import com.jetbrains.ls.api.features.LspServerBundle
import com.jetbrains.ls.api.features.codeActions.LSCodeActionGroup
import com.jetbrains.ls.api.features.codeActions.LSCodeActionProvider
import com.jetbrains.ls.api.features.impl.common.configuration.inspectionProfileFile
import com.jetbrains.ls.api.features.impl.common.modcommands.ModCommandActionWithKind
import com.jetbrains.ls.api.features.impl.common.modcommands.applyFixCodeAction
import com.jetbrains.ls.api.features.impl.common.modcommands.hasEditOptionsForm
import com.jetbrains.ls.api.features.impl.common.modcommands.stamps
import com.jetbrains.ls.api.features.impl.common.modcommands.toModCommandFixes
import com.jetbrains.ls.api.features.language.LSLanguage
import com.jetbrains.ls.api.features.withFileAnalysisWrappers
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.CodeAction
import com.jetbrains.lsp.protocol.CodeActionKind
import com.jetbrains.lsp.protocol.CodeActionParams
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

private val LOG = logger<LSCommonInspectionOptionsCodeActionProvider>()

/**
 * Offers the `Inspection 'name'...` action of an inspection diagnostic. The action shows a chooser of the inspection
 * options: the "Suppress for statement / method / class / file" actions, the action that edits the options of the
 * inspection, and the action that disables the inspection in the inspection profile. The IDE shows the same options
 * after the fixes of the warning (see `HighlightInfo.IntentionActionDescriptor.getOptions`). Each chooser entry has
 * a machine-readable kind: [SUPPRESS_ENTRY_KIND], [EDIT_OPTIONS_ENTRY_KIND] or [DISABLE_ENTRY_KIND].
 *
 * A client that declares the `inspectionOptionsSubmenu` capability shows the options in a submenu of the fixes of the
 * diagnostic, as the IDE does. For such a client, the server sends each available option as a separate action, and no
 * chooser. Each action has the [inspectionOptionsKind] and the diagnostic. The [CodeAction.data] of each action holds the
 * inspection name (see [inspectionName]) and the option kind (see [optionKind]). The client shows the inspection name
 * when the diagnostic has no fix.
 *
 * The action is offered for every inspection diagnostic, also for one without fixes. The options are found when the
 * client asks for the code actions of a diagnostic, not when the diagnostic is reported: the client asks for the
 * actions of a few warnings only.
 *
 * The edit and disable options are offered only when the server imports the inspection profile of the project. They change
 * the profile file, and the server reloads the profile when the client reports the changed document or file. The edit
 * option also needs a client that shows the `intellij/editOptions` form.
 */
class LSCommonInspectionOptionsCodeActionProvider(
    override val supportedLanguages: Set<LSLanguage>,
    private val inspectionProfilePatcher: InspectionProfilePatcher = InspectionProfilePatcher(),
) : LSCodeActionProvider {

    companion object {
        /** The kind of the `Inspection 'name'...` actions, which a client can tell from the fixes of a diagnostic. */
        val inspectionOptionsKind: CodeActionKind = CodeActionKind("${CodeActionKind.QuickFix.value}.inspection")

        fun isInspectionOptions(codeAction: CodeAction): Boolean = codeAction.kind == inspectionOptionsKind

        /** The key of the inspection name in the [CodeAction.data] of an [inspectionOptionsKind] action. */
        const val INSPECTION_NAME_DATA_KEY: String = "inspectionName"

        /**
         * The key of the option kind in the [CodeAction.data] of an [inspectionOptionsKind] action that holds one option:
         * [SUPPRESS_ENTRY_KIND], [EDIT_OPTIONS_ENTRY_KIND] or [DISABLE_ENTRY_KIND].
         */
        const val OPTION_KIND_DATA_KEY: String = "optionKind"

        /** The inspection name in the [CodeAction.data] of an [inspectionOptionsKind] action, or `null`. */
        fun inspectionName(codeAction: CodeAction): String? = dataValue(codeAction, INSPECTION_NAME_DATA_KEY)

        /** The option kind in the [CodeAction.data] of an [inspectionOptionsKind] action, or `null` for a chooser. */
        fun optionKind(codeAction: CodeAction): String? = dataValue(codeAction, OPTION_KIND_DATA_KEY)

        private fun dataValue(codeAction: CodeAction, key: String): String? =
            ((codeAction.data as? JsonObject)?.get(key) as? JsonPrimitive)?.contentOrNull

        private fun inspectionOptionsData(inspectionName: String, optionKind: String?): JsonObject =
            JsonObject(buildMap {
                put(INSPECTION_NAME_DATA_KEY, JsonPrimitive(inspectionName))
                if (optionKind != null) put(OPTION_KIND_DATA_KEY, JsonPrimitive(optionKind))
            })

        /** The chooser entry kind of a "Suppress for ..." option. */
        const val SUPPRESS_ENTRY_KIND: String = "inspection.suppress"

        /** The chooser entry kind of the option that edits the inspection options in the profile. */
        const val EDIT_OPTIONS_ENTRY_KIND: String = "inspection.editOptions"

        /** The chooser entry kind of the option that disables the inspection in the profile. */
        const val DISABLE_ENTRY_KIND: String = "inspection.disable"
    }

    override val providesOnlyKinds: Set<CodeActionKind> = setOf(inspectionOptionsKind)

    override val group: LSCodeActionGroup get() = LSCodeActionGroup.InspectionOptions

    context(server: LSServer, handlerContext: LspHandlerContext)
    override fun getCodeActions(params: CodeActionParams): Flow<CodeAction> = flow {
        if (!params.textDocument.isSource()) return@flow
        val clientShowsSubmenu = server.config.clientSupportsInspectionOptionsSubmenu
        val allWithData = params.diagnosticData<SimpleDiagnosticData>()
            .filter { LSCommonInspectionDiagnosticProvider.isInspectionSource(it.data.diagnosticSource) }
        // A chooser of an inner diagnostic has the same title as the chooser of the outer one.
        // The IDE shows it once, so the server offers only the chooser of the outer diagnostic.
        // A submenu client shows the options with the fixes of each diagnostic, so it gets the options of all diagnostics.
        val withData = if (clientShowsSubmenu) allWithData
        else allWithData.filterIndexed { index, _ -> allWithData.outerDiagnosticsOf(index) { it.diagnostic }.isEmpty() }
        if (withData.isEmpty()) return@flow
        val diagnostics = withData.map { it.diagnostic }
        // A batch run may run a tool that is not enabled by default (Run Inspection by Name), so its tools are found by name.
        val (batch, live) = withData.partition { it.data.diagnosticSource == LSCommonInspectionDiagnosticProvider.batchDiagnosticSource }
        val batchIds = batch.mapNotNullTo(mutableSetOf()) { it.diagnostic.code?.value?.content }
        val importInspectionProfile = server.config.importInspectionProfile
        val clientSupportsEditOptions = server.config.clientSupportsEditOptions
        server.withAnalysisContextAndFileSettings(params.textDocument.uri.uri) {
            withFileAnalysisWrappers(params.textDocument, project) {
                readAction {
                    val profileFile = if (importInspectionProfile) inspectionProfileFile() else null
                    val virtualFile = params.textDocument.findVirtualFile() ?: return@readAction emptyList()
                    val document = virtualFile.findDocument() ?: return@readAction emptyList()
                    val psiFile = virtualFile.findPsiFile(project) ?: return@readAction emptyList()
                    // The same tools the diagnostic provider runs, by the id it reports as the diagnostic code.
                    val liveTools = if (live.isEmpty()) emptyList() else
                        LSInspections.getLocalInspections(
                            psiFile, inspectionProfilePatcher, importInspectionProfile = importInspectionProfile,
                        ) +
                        LSInspections.getSharedLocalInspectionsFromGlobalTools(
                            psiFile, psiFile.language, inspectionProfilePatcher, importInspectionProfile = importInspectionProfile,
                        )
                    val tools = (liveTools + batchTools(psiFile, batchIds, importInspectionProfile)).associateBy { it.tool.id }
                    diagnostics.flatMap { diagnostic ->
                        val tool = tools[diagnostic.code?.value?.content] ?: return@flatMap emptyList()
                        val offset = document.offsetByPosition(diagnostic.range.start)
                        val element = psiFile.findElementAt(offset) ?: return@flatMap emptyList()
                        val context = ActionContext(psiFile.project, psiFile, offset, TextRange(offset, offset), element)
                        val options = suppressionActions(tool.tool, element) +
                                      editOptionsAction(tool, psiFile, profileFile, clientSupportsEditOptions) +
                                      disableAction(tool, profileFile)
                        val actions = if (clientShowsSubmenu) options else listOf(InspectionOptionsAction(tool.displayName, options))
                        actions.flatMap { action ->
                            val data = inspectionOptionsData(tool.displayName, (action as? ModCommandActionWithKind)?.kind)
                            action.toModCommandFixes(context).map { fix ->
                                applyFixCodeAction(fix.name, inspectionOptionsKind, fix.data, fix.data.stamps(virtualFile.url), diagnostic)
                                    .copy(data = data)
                            }
                        }
                    }
                }
            }
        }.forEach { codeAction -> emit(codeAction) }
    }

    /** The tools named by [inspectionIds], the codes of batch diagnostics; none without codes. */
    private fun batchTools(
        psiFile: PsiFile,
        inspectionIds: Set<String>,
        importInspectionProfile: Boolean,
    ): List<LSConfiguredInspection<LocalInspectionTool>> {
        if (inspectionIds.isEmpty()) return emptyList()
        return LSInspections.getLocalInspections(
                   psiFile, inspectionProfilePatcher, inspectionIds = inspectionIds, importInspectionProfile = importInspectionProfile,
               ) +
               LSInspections.getSharedLocalInspectionsFromGlobalTools(
                   psiFile, psiFile.language, inspectionProfilePatcher, inspectionIds = inspectionIds,
                   importInspectionProfile = importInspectionProfile,
               )
    }

    /** The suppression actions of [tool] at [element], in the order the IDE shows them. */
    private fun suppressionActions(tool: InspectionProfileEntry, element: PsiElement): List<ModCommandAction> {
        val suppressFixes = runCatching {
            tool.getBatchSuppressActions(element)
        }.getOrHandleException {
            LOG.warn("Failed to get suppression actions of ${tool.shortName}", it)
        } ?: return emptyList()
        return suppressFixes
            .map { fix -> fix to SuppressIntentionActionFromFix.convertBatchToSuppressIntentionAction(fix) as SuppressIntentionActionFromFix }
            .sortedWith { (_, a), (_, b) -> a.compareTo(b) }
            .map { (fix, intention) -> intention.asModCommandAction() ?: SuppressOnCopyAction(tool, fix.name, fix.familyName) }
            .map { action -> ModCommandActionWithKind(SUPPRESS_ENTRY_KIND, action) }
    }

    /**
     * The action that edits the options of [tool] in the profile of [profileFile], by the short name the profile knows it by.
     * None when the server reads no profile file, or when the client cannot show the options of the tool as a form.
     */
    private fun editOptionsAction(
        tool: LSConfiguredInspection<LocalInspectionTool>,
        psiFile: PsiFile,
        profileFile: ProfileFile?,
        clientSupportsEditOptions: Boolean,
    ): List<ModCommandAction> {
        if (profileFile == null || !clientSupportsEditOptions) return emptyList()
        val profileTool = InspectionProjectProfileManager.getInstance(psiFile.project).currentProfile
            .getInspectionTool(tool.profileShortName, psiFile)?.tool ?: return emptyList()
        // A pane can need an IDE service that the server does not have, such as the Java inspection buttons.
        val hasForm = runCatching { profileTool.hasEditOptionsForm() }.getOrHandleException {
            LOG.debug("Failed to read the options pane of ${profileTool.shortName}", it)
        } ?: false
        if (!hasForm) return emptyList()
        return listOf(ModCommandActionWithKind(EDIT_OPTIONS_ENTRY_KIND, EditInspectionOptionsModCommandAction(tool.profileShortName)))
    }

    /**
     * The action that disables [tool] in the profile of [profileFile], by the short name the profile knows it by.
     * None when the server reads no profile file.
     */
    private fun disableAction(
        tool: LSConfiguredInspection<LocalInspectionTool>,
        profileFile: ProfileFile?,
    ): List<ModCommandAction> {
        if (profileFile == null) return emptyList()
        val action = DisableInspectionToolModCommandAction(tool.profileShortName) { _, _ -> profileFile }
        return listOf(ModCommandActionWithKind(DISABLE_ENTRY_KIND, action))
    }
}

/**
 * The `Inspection 'name'...` action: a chooser of the [options] of the inspection named [inspectionName].
 * It is available when one of the options is available.
 *
 * With one available option, a chooser has no menu to show, and the option runs at once.
 * The action then shows the name of that option, so the user knows what it does.
 */
private class InspectionOptionsAction(
    private val inspectionName: String,
    private val options: List<ModCommandAction>,
) : ModCommandAction {
    override fun getFamilyName(): String = LspServerBundle.message("inspection.options.action.name", inspectionName)

    override fun getPresentation(context: ActionContext): Presentation? {
        val available = availableOptions(context)
        return when (available.size) {
            0 -> null
            1 -> Presentation.of(
                LspServerBundle.message("inspection.options.single.option.name", inspectionName, available.single().second.name)
            )
            else -> Presentation.of(familyName)
        }
    }

    override fun perform(context: ActionContext): ModCommand {
        val single = availableOptions(context).singleOrNull()
        if (single != null) return single.first.perform(context)
        return ModChooseAction(LspServerBundle.message("inspection.options.chooser.title", inspectionName), options)
    }

    /** The [options] that are available in [context], with their presentations. */
    private fun availableOptions(context: ActionContext): List<Pair<ModCommandAction, Presentation>> =
        options.mapNotNull { option ->
            val presentation = runCatching { option.getPresentation(context) }.getOrHandleException {
                LOG.warn("Failed to get presentation from mod command action $option", it)
            }
            presentation?.let { option to it }
        }
}

/**
 * A [SuppressQuickFix] which is not a [com.intellij.modcommand.ModCommandQuickFix], such as the Kotlin `@Suppress`
 * one, run on a copy of the file.
 *
 * Such a fix changes the PSI it was created for, so it is created again for the copy: the fix of the same [name]
 * that [tool] offers for the element in the copy.
 */
private class SuppressOnCopyAction(
    private val tool: InspectionProfileEntry,
    private val name: String,
    private val familyName: String,
) : ModCommandAction {
    override fun getFamilyName(): String = familyName

    override fun getPresentation(context: ActionContext): Presentation? {
        val element = context.findLeaf() ?: return null
        val fix = findFix(element) ?: return null
        if (!fix.isAvailable(context.project(), element)) return null
        return Presentation.of(name)
    }

    override fun perform(context: ActionContext): ModCommand {
        val element = context.findLeaf() ?: return ModCommand.nop()
        return ModCommand.psiUpdate(context) { updater ->
            val copy = updater.getWritable(element)
            val fix = findFix(copy) ?: return@psiUpdate
            val descriptor = InspectionManager.getInstance(context.project())
                .createProblemDescriptor(copy, copy, "", ProblemHighlightType.GENERIC_ERROR_OR_WARNING, false)
            fix.applyFix(context.project(), descriptor)
        }
    }

    private fun findFix(element: PsiElement): SuppressQuickFix? =
        tool.getBatchSuppressActions(element).firstOrNull { it.name == name }
}
