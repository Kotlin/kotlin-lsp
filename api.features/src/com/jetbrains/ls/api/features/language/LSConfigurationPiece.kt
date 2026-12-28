// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.language

import com.intellij.ide.plugins.PluginMainDescriptor
import com.jetbrains.ls.api.features.LSConfigurationEntry

/**
 * The part of the [com.jetbrains.ls.api.features.LSConfiguration] that one extension gives.
 *
 * @property entries The features: the providers of the LSP requests, the commands, the components and the build tools.
 * @property plugins The IntelliJ plugins that each analysis context loads for these features.
 * @property languages The languages that the extension adds to the server.
 */
class LSConfigurationPiece(
    val entries: List<LSConfigurationEntry> = emptyList(),
    val plugins: List<PluginMainDescriptor> = emptyList(),
    val languages: List<LSLanguage> = emptyList(),
)