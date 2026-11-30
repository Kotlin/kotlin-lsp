// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.diagnostics

import com.intellij.codeInsight.daemon.impl.HighlightInfo
import com.intellij.codeInsight.intention.IntentionAction
import com.intellij.codeInsight.intention.IntentionActionWithModCommandFallback
import com.intellij.codeInspection.LocalQuickFix
import com.intellij.modcommand.ActionContext
import com.intellij.modcommand.LocalQuickFixWithModCommandFallback
import com.intellij.modcommand.ModCommandAction
import com.intellij.openapi.diagnostic.ReportingClassSubstitutor
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiFile
import com.jetbrains.ls.api.core.LSAnalysisContext
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.features.impl.common.modcommands.sortedByPriority
import com.jetbrains.ls.api.features.impl.common.modcommands.toModCommandFixes
import org.jetbrains.annotations.ApiStatus

private val LOG = logger<Blacklist>()

/**
 * The ModCommand form of [this] fix, or `null` when [quickFixBlacklist] holds the class of the fix or the fix has no
 * ModCommand form. A fix without its own ModCommand form gives its fallback action, if it has one
 * ([IntentionActionWithModCommandFallback], [LocalQuickFixWithModCommandFallback]).
 *
 * The inspection fixes and the fixes of the highlighting infos of a language service use this conversion.
 */
@ApiStatus.Internal
fun IntentionAction.toModCommandAction(quickFixBlacklist: Blacklist): ModCommandAction? {
    val fixClass = ReportingClassSubstitutor.getClassToReport(this).name
    val blacklistEntry = quickFixBlacklist.getImplementationBlacklistEntry(fixClass)
    if (blacklistEntry != null) {
        LOG.trace("Quick fix $fixClass is an IntentionAction, but it is blacklisted because of ${blacklistEntry.reason}")
        return null
    }
    return asModCommandAction()
           ?: IntentionActionWithModCommandFallback.getFallbackModCommandActionFor(this)
           ?: (this as? LocalQuickFix)?.let(LocalQuickFixWithModCommandFallback::getFallbackModCommandActionFor)
}

/**
 * The fixes of [this] info in [psiFile] as diagnostic fix data, without the fixes that [quickFixBlacklist] holds or that
 * have no ModCommand form. The action context has the start offset of the info and an empty selection. Must run in the
 * read action that made the info. The fixes are in the order of their priority (see [sortedByPriority]).
 */
@ApiStatus.Internal
context(server: LSServer, _: LSAnalysisContext)
fun HighlightInfo.toDiagnosticQuickfixData(psiFile: PsiFile, quickFixBlacklist: Blacklist): List<SimpleDiagnosticQuickfixData> {
    val diagnosedFileUrl = psiFile.virtualFile?.url
    val actions = buildList {
        findRegisteredQuickFix { descriptor, _ -> add(descriptor.action); null }
    }
    val offset = startOffset
    val actionContext = ActionContext(psiFile.project, psiFile, offset, TextRange(offset, offset), null)
    return actions
        .mapNotNull { action -> action.toModCommandAction(quickFixBlacklist) }
        .flatMap { action -> action.toModCommandFixes(actionContext) }
        .sortedByPriority()
        .map { fix -> fix.toDiagnosticQuickfixData(diagnosedFileUrl) }
}
