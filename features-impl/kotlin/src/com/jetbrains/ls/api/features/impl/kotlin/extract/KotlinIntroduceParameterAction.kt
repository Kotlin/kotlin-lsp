// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.kotlin.extract

import com.intellij.modcommand.ActionContext
import com.intellij.modcommand.ModCommandAction
import com.intellij.refactoring.modplan.ModPlanCommandAction
import org.jetbrains.kotlin.idea.k2.refactoring.introduceParameter.ModPlanKotlinIntroduceParameterRefactoring
import org.jetbrains.kotlin.idea.k2.refactoring.introduceParameter.createIntroduceParameterRequest
import org.jetbrains.kotlin.idea.refactoring.introduce.introduceParameter.INTRODUCE_PARAMETER
import org.jetbrains.kotlin.psi.KtFile

/**
 * The Introduce Parameter of the expression of the selection of [context], or of the caret without a selection, see
 * [createIntroduceParameterRequest]: the refactoring asks the expression around the caret and the declaration to add the parameter to, as
 * the popups of the handler, then the occurrences and the name.
 *
 * @return null if the handler does not accept the selection or the only expression at the caret
 */
internal fun createKotlinIntroduceParameterAction(context: ActionContext): ModCommandAction? {
    val file = context.file as? KtFile ?: return null
    val request = createIntroduceParameterRequest(file, context.selection, context.offset) ?: return null
    val anchor = request.subjects().first().element() ?: return null
    return ModPlanCommandAction(ModPlanKotlinIntroduceParameterRefactoring(), request, anchor, INTRODUCE_PARAMETER, true)
}
