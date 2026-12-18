// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.extract

import com.jetbrains.lsp.protocol.CodeActionKind
import com.jetbrains.lsp.protocol.CodeActionParams

object ExtractActionKind {
    /**
     * Action kind to extract variable via a hot key
     */
    val RefactorExtractVariable: CodeActionKind = CodeActionKind("refactor.extract.variable")

    /**
     * Action kind to extract method via a hot key
     */
    val RefactorExtractFunction: CodeActionKind = CodeActionKind("refactor.extract.function")

    /**
     * Action kind to extract field via a hot key
     */
    val RefactorExtractField: CodeActionKind = CodeActionKind("refactor.extract.field")

    /**
     * Action kind to extract constant via a hot key
     */
    val RefactorExtractConstant: CodeActionKind = CodeActionKind("refactor.extract.constant")

    /**
     * Action kind to extract parameter via a hot key
     */
    val RefactorExtractParameter: CodeActionKind = CodeActionKind("refactor.extract.parameter")

    /**
     * Action kind of Introduce Functional Variable, apart from [RefactorExtractVariable] so that the hot key of a variable offers only the
     * variable
     */
    val RefactorExtractFunctionalVariable: CodeActionKind = CodeActionKind("refactor.extract.functionalVariable")

    /** Action kind of Introduce Functional Parameter and Introduce Lambda Parameter, apart from [RefactorExtractParameter] for the same reason */
    val RefactorExtractFunctionalParameter: CodeActionKind = CodeActionKind("refactor.extract.functionalParameter")

    /**
     * Whether actions of [kind] are offered for [params]. A functional action is offered only when the request names the kinds it wants, as
     * the "Refactor…" menu of a client does and the lightbulb does not: in the lightbulb it would stand beside the plain action on each selection.
     */
    fun isOffered(kind: CodeActionKind, params: CodeActionParams): Boolean =
        params.context.only != null || (kind != RefactorExtractFunctionalParameter && kind != RefactorExtractFunctionalVariable)
}