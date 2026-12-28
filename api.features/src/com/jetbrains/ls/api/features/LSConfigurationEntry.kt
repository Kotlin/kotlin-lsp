// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features

import com.intellij.ide.plugins.PluginMainDescriptor
import com.intellij.openapi.project.Project
import com.jetbrains.ls.api.core.LSServer
import com.jetbrains.ls.api.core.launch.RunTestReports
import com.jetbrains.ls.api.features.language.LSLanguage
import com.jetbrains.ls.imports.api.BuildToolDriver
import com.jetbrains.ls.snapshot.api.impl.core.InitConfigurationKey
import com.jetbrains.ls.snapshot.api.impl.core.KotlinFirCache
import com.jetbrains.ls.snapshot.api.impl.core.LSConfigurationData
import com.jetbrains.ls.snapshot.api.impl.core.SessionComponent
import com.jetbrains.ls.snapshot.api.impl.core.WorkspaceComponent
import com.jetbrains.ls.snapshot.api.impl.core.rocks.IndexingFileSystemProvider
import com.jetbrains.lsp.protocol.TextDocumentIdentifier
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.serialization.KSerializer

/** One feature or setting that an extension adds to the server. [LSConfiguration.entries] finds it by its type. */
interface LSConfigurationEntry

/** An entry for the documents of [supportedLanguages] only. [LSConfiguration.entriesFor] finds it by the language of a document. */
interface LSLanguageSpecificConfigurationEntry : LSConfigurationEntry {
    val supportedLanguages: Set<LSLanguage>
}

/**
 * Registers a build tool. Its id is [BuildToolDriver.type]; [order] is a `LoadingOrder` string
 * (`first`, `last`, `after <id>`, ...).
 */
class BuildToolDriverEntry(
    val driver: BuildToolDriver,
    val order: String = "",
) : LSConfigurationEntry

/**
 * Registers the feature that turns the test events of a run into service messages. The DAP adapter reads it from the
 * project, see `Project.runTestReports`, so it needs no dependency on that feature. A server takes the first entry.
 */
class RunTestReportsEntry(val reports: RunTestReports) : LSConfigurationEntry

/** Registers a [WorkspaceComponent]: state shared by every session of the workspace. */
fun interface WorkspaceComponentEntry : LSConfigurationEntry {
    fun component(): WorkspaceComponent<*>
}

/** Registers a [SessionComponent]: state local to one client session. */
fun interface SessionComponentEntry : LSConfigurationEntry {
    fun component(): SessionComponent<*>
}

/**
 * Provides the Kotlin FIR cache of a session (see [KotlinFirCache]); [create] is called once per
 * session. At most one configuration entry may exist.
 */
fun interface KotlinFirCacheEntry : LSConfigurationEntry {
    fun create(): KotlinFirCache
}

/** Declares an option of the `initializationOptions` of the client: [serializer] decodes the value, and [key] reads it from the [LSConfigurationData]. */
class InitConfigurationEntry<T : Any>(
    val key: InitConfigurationKey<T>,
    val serializer: KSerializer<T>,
) : LSConfigurationEntry

/**
 * Replaces the filesystem the indexing pipeline reads from and receives change events through
 * (the local OS filesystem by default).
 *
 * [configData] carries the values decoded from the client's `initializationOptions` — register an
 * [InitConfigurationEntry] alongside this one to parameterize the provider (e.g. a mount point).
 * Return `null` when the entry is not applicable to this session (e.g. its options are absent);
 * at most one registered entry may return a provider.
 */
fun interface IndexingFileSystemProviderEntry : LSConfigurationEntry {
    fun provider(configData: LSConfigurationData): IndexingFileSystemProvider?
}

/**
 * Plugins the piece loads in its own analyzer context.
 * The analysis plugin set counts them as consumed and does not load their packaging.
 */
class ExtraPluginsProvider(
    val plugins: List<PluginMainDescriptor> = emptyList(),
) : LSConfigurationEntry

/**
 * Wraps the analysis of a file of [supportedLanguages] in a common provider: the run of the inspections, of the
 * annotators or of the intentions on the file. A language gives it when the whole analysis must run in a scope of the
 * language, such as the TSKotlin request of JavaScript. For a language without this entry, the providers run the
 * analysis as it is. A reference search reads the files of all languages, so it runs in each wrapper of the
 * configuration, see [withAllFileAnalysisWrappers].
 */
interface LSFileAnalysisWrapper : LSLanguageSpecificConfigurationEntry {
    /** Runs [body], the analysis of a file in [project]. The caller is in an analysis context and not in a read action. */
    suspend fun <T> wrapAnalysis(project: Project, body: suspend () -> T): T
}

/**
 * Runs [body], the analysis of the file of [document] in [project], in each [LSFileAnalysisWrapper] of the language of
 * the file. The [LSConfiguration] of the coroutine context gives the wrappers. With no wrapper, it only runs [body].
 */
context(server: LSServer)
suspend fun <T> withFileAnalysisWrappers(document: TextDocumentIdentifier, project: Project, body: suspend () -> T): T {
    val wrappers = currentCoroutineContext()[LSConfiguration]?.entriesFor<LSFileAnalysisWrapper>(document).orEmpty()
    return withWrappers(wrappers, project, body)
}

/**
 * Runs [body], an analysis that reads the files of any language in [project], in each [LSFileAnalysisWrapper] of the
 * [LSConfiguration] of the coroutine context. A reference search is such an analysis: the usages of a CSS class are
 * in the TypeScript files too. With no wrapper, it only runs [body].
 */
suspend fun <T> withAllFileAnalysisWrappers(project: Project, body: suspend () -> T): T {
    val wrappers = currentCoroutineContext()[LSConfiguration]?.entries<LSFileAnalysisWrapper>().orEmpty()
    return withWrappers(wrappers, project, body)
}

/**
 * Runs [body], the analysis of the files of [languages] in [project], in each [LSFileAnalysisWrapper] of these languages.
 * An injected fragment is such a file: its language can differ from the language of the host document. The
 * [LSConfiguration] of the coroutine context gives the wrappers. With no wrapper, it only runs [body].
 */
suspend fun <T> withLanguageAnalysisWrappers(languages: Collection<LSLanguage>, project: Project, body: suspend () -> T): T {
    val configuration = currentCoroutineContext()[LSConfiguration]
    val wrappers = configuration?.let { languages.flatMap { language -> it.entriesFor<LSFileAnalysisWrapper>(language) }.distinct() }.orEmpty()
    return withWrappers(wrappers, project, body)
}

private suspend fun <T> withWrappers(wrappers: List<LSFileAnalysisWrapper>, project: Project, body: suspend () -> T): T {
    val wrapped = wrappers.foldRight(body) { wrapper, inner -> { wrapper.wrapAnalysis(project, inner) } }
    return wrapped()
}
