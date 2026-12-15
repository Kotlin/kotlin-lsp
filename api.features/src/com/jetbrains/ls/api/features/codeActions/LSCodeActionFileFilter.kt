// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.codeActions

import com.intellij.psi.PsiFile
import com.jetbrains.ls.api.features.LSLanguageSpecificConfigurationEntry
import com.jetbrains.ls.api.features.language.LSLanguage

/**
 * Selects the files of [supportedLanguages] that get code actions.
 * [LSCodeActions] asks each filter of the language of a document before it runs the providers.
 * A file that a filter rejects gets no code action from any provider.
 * A language gives a filter when no provider can analyze some of its files, such as a Kotlin script without a script entity.
 *
 * @param acceptsFile false for a file that gets no code actions. It runs in a read action, in the analysis context.
 */
class LSCodeActionFileFilter(
    override val supportedLanguages: Set<LSLanguage>,
    val acceptsFile: (PsiFile) -> Boolean,
) : LSLanguageSpecificConfigurationEntry
