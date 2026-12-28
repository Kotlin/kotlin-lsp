// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features

import com.jetbrains.ls.api.features.language.LSConfigurationPiece

/**
 * The entry point of a language or a tool into the language server.
 *
 * The server loads each implementation with `ServiceLoader` from the class loader of each bundled plugin at startup.
 * So a module registers its implementation in `META-INF/services/com.jetbrains.ls.api.features.LanguageServerExtension`.
 */
interface LanguageServerExtension {
    /** What this extension adds to the [LSConfiguration] of the server. */
    val configuration: LSConfigurationPiece
}