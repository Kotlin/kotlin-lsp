// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.javaBase

import com.intellij.java.library.JavaLibraryHolder
import com.intellij.openapi.project.Project
import com.jetbrains.analyzer.api.AnalyzerContextKind
import com.jetbrains.analyzer.bootstrap.AnalyzerContainerBuilder
import com.jetbrains.analyzer.bootstrap.AnalyzerContext
import com.jetbrains.analyzer.bootstrap.WorkspaceModelSnapshot
import com.jetbrains.ls.snapshot.api.impl.core.LSConfigurationData
import com.jetbrains.ls.snapshot.api.impl.core.WorkspaceComponent

/**
 * Shares the libraries of [JavaLibraryHolder] across the analysis contexts of one workspace model.
 *
 * Each analyzer context has its own project services, so each context makes a new [JavaLibraryHolder].
 * Without this component, each context collects the libraries of all modules again.
 * The libraries depend only on the workspace model, so the state holds one [JavaLibraryHolder.SharedLibraries] for each model.
 *
 * Only an analysis context of the same model gets the shared holder.
 * A write, invalidation or indexing context can change the roots, so it keeps its own holder.
 * A model commit runs with the state of the previous model, so the check of the model keeps it out as well.
 */
internal object LSJavaLibrariesComponent : WorkspaceComponent<LSJavaLibrariesState> {
    override fun init(configData: LSConfigurationData): LSJavaLibrariesState = LSJavaLibrariesState(workspaceModel = null)

    override fun workspaceModelChanged(workspaceModel: WorkspaceModelSnapshot, state: LSJavaLibrariesState): LSJavaLibrariesState =
        LSJavaLibrariesState(workspaceModel)

    override suspend fun registerInProjectContainer(
        builder: AnalyzerContainerBuilder,
        project: Project,
        state: LSJavaLibrariesState,
        contextKind: AnalyzerContextKind,
    ) {
        if (contextKind != AnalyzerContextKind.Analysis) return
        if (AnalyzerContext.current.workspaceModel !== state.workspaceModel) return
        builder.service(
            JavaLibraryHolder::class.java,
            JavaLibraryHolder.withSharedLibraries(project, builder.coroutineScope, state.sharedLibraries),
        )
    }
}

/**
 * The shared libraries of one workspace model.
 *
 * @property workspaceModel the model that the libraries belong to, or `null` before the first model.
 */
internal class LSJavaLibrariesState(val workspaceModel: WorkspaceModelSnapshot?) {
    val sharedLibraries: JavaLibraryHolder.SharedLibraries = JavaLibraryHolder.SharedLibraries()

    override fun toString(): String = "LSJavaLibrariesState(hasModel=${workspaceModel != null})"
}
