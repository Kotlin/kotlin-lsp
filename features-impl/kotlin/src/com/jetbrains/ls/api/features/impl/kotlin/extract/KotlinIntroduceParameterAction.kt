// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.kotlin.extract

import com.intellij.modcommand.ActionContext
import com.intellij.modcommand.ModCommandAction
import com.intellij.refactoring.modplan.ModPlanChain
import com.intellij.refactoring.modplan.ModPlanCommandAction
import org.jetbrains.kotlin.idea.k2.refactoring.introduceParameter.ModPlanKotlinIntroduceParameterOptions
import org.jetbrains.kotlin.idea.k2.refactoring.introduceParameter.ModPlanKotlinIntroduceParameterRefactoring
import org.jetbrains.kotlin.idea.k2.refactoring.introduceParameter.createIntroduceParameterRequest
import org.jetbrains.kotlin.idea.refactoring.introduce.introduceParameter.INTRODUCE_LAMBDA_PARAMETER
import org.jetbrains.kotlin.idea.refactoring.introduce.introduceParameter.INTRODUCE_PARAMETER
import org.jetbrains.kotlin.psi.KtFile

/**
 * The Introduce Parameter of the expression of the selection of [context], or of the caret without a selection, see
 * [createIntroduceParameterRequest]: the refactoring asks the expression around the caret and the declaration to add the parameter to, as
 * the popups of the handler, then the occurrences and the name.
 *
 * @return null if the handler does not accept the selection or the only expression at the caret
 */
internal fun createKotlinIntroduceParameterAction(context: ActionContext): ModCommandAction? = createAction(context, false)

/**
 * The Introduce Lambda Parameter of the expression of the selection of [context], as `KotlinFirIntroduceLambdaParameterHandler` takes it:
 * the same selection and questions as [createKotlinIntroduceParameterAction], whose handler it extends.
 *
 * @return null if the handler does not accept the selection or the only expression at the caret, or the declaration has no body
 */
internal fun createKotlinIntroduceLambdaParameterAction(context: ActionContext): ModCommandAction? = createAction(context, true)

/** @param isLambda whether the parameter is a lambda, see [createKotlinIntroduceLambdaParameterAction] */
private fun createAction(context: ActionContext, isLambda: Boolean): ModCommandAction? {
    val file = context.file as? KtFile ?: return null
    val request = createIntroduceParameterRequest(file, context.selection, context.offset, isLambda) ?: return null
    val anchor = request.subjects().first().element() ?: return null
    // The duplicates of a lambda parameter are not asked, as the Java action does: LSP shows one form, the name.
    val requestWithoutDuplicates =
        ModPlanChain.withOptionValues(request, request.optionValues().with(ModPlanKotlinIntroduceParameterOptions.DUPLICATES, ""))
    val title = if (isLambda) { INTRODUCE_LAMBDA_PARAMETER } else { INTRODUCE_PARAMETER }
    return ModPlanCommandAction(ModPlanKotlinIntroduceParameterRefactoring(), requestWithoutDuplicates, anchor, title, true)
}
