// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.definition

import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.features.LSDefinitionLocation
import com.jetbrains.ls.api.features.LSLanguageSpecificConfigurationEntry
import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.protocol.DefinitionParams
import kotlinx.coroutines.flow.Flow

/** Finds definitions for one or more languages. [LSDefinition] calls it. */
interface LSDefinitionProvider : LSLanguageSpecificConfigurationEntry {
    /** Returns the definitions of the symbol at the position of [params]. The flow is empty when this provider finds none. */
    context(server: LSServer, handlerContext: LspHandlerContext)
    fun provideDefinitions(params: DefinitionParams): Flow<LSDefinitionLocation>
}
