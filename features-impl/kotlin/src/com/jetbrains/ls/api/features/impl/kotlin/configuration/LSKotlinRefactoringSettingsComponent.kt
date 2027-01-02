// Copyright 2000-2027 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.kotlin.configuration

import com.intellij.openapi.application.Application
import com.jetbrains.analyzer.api.AnalyzerContextKind
import com.jetbrains.analyzer.bootstrap.AnalyzerContainerBuilder
import com.jetbrains.analyzer.kotlin.AnalyzerKotlinCommonRefactoringSettings
import com.jetbrains.ls.snapshot.api.impl.core.LSConfigurationData
import com.jetbrains.ls.snapshot.api.impl.core.WorkspaceComponent
import org.jetbrains.kotlin.idea.refactoring.KotlinCommonRefactoringSettings

/**
 * Keeps one [KotlinCommonRefactoringSettings] for the workspace, so that the Kotlin refactorings remember the options that the user chose. The server
 * creates a new application container after each change of a file, and a service of the container loses its values with it.
 */
internal object LSKotlinRefactoringSettingsComponent : WorkspaceComponent<KotlinCommonRefactoringSettings> {
    override fun init(configData: LSConfigurationData): KotlinCommonRefactoringSettings = AnalyzerKotlinCommonRefactoringSettings()

    override suspend fun registerInApplicationContainer(
        builder: AnalyzerContainerBuilder,
        application: Application,
        state: KotlinCommonRefactoringSettings,
        contextKind: AnalyzerContextKind,
    ) {
        builder.serviceDoNotDispose(KotlinCommonRefactoringSettings::class.java, state)
    }
}
