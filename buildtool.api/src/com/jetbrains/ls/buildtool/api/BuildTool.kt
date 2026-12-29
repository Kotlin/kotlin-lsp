// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.buildtool.api

import com.intellij.platform.workspace.storage.url.VirtualFileUrlManager
import com.jetbrains.ls.buildtool.api.run.RunHandle
import com.jetbrains.ls.buildtool.api.run.RunRequest
import com.jetbrains.ls.buildtool.api.run.UnsupportedRunException
import com.jetbrains.ls.buildtool.api.run.failedRunHandle
import fleet.util.async.Resource
import fleet.util.async.resourceOf
import kotlinx.coroutines.flow.Flow

/**
 * Inputs of one [BuildTool.sync]: the [virtualFileUrlManager] the cycle commits its models with. Passed per sync
 * because it lives for one cycle, while the tool lives for the workspace.
 *
 * The caller of [BuildTool.sync] runs the sync in an analyzer context already, so a tool asks for no context of
 * its own; one that still needs a project reads `AnalyzerContext.current.project`.
 */
data class BuildToolContext(
    val virtualFileUrlManager: VirtualFileUrlManager,
)

/** Why a sync runs; the platform hands it back as [SyncRequest.toolRequest]. */
interface ImportRequest

/**
 * What one sync must cover and why it runs. Built by the platform, one per [BuildTool.sync].
 */
data class SyncRequest(
    /**
     * The sync's answer covers every file-system change at or below this watermark: a
     * platform-issued monotonic number, the last indexing batch with a file change when the cycle
     * started. Every target of one cycle receives the same value.
     */
    val targetWatermark: Long,
    /**
     * Which kind of reload this is: the initial import and an explicit client reload are forced, a
     * reload the platform asked for itself because a build script changed is not. Either way the
     * sync imports; the platform decides when a target syncs.
     */
    val force: Boolean,
    /** The request this sync serves, when it serves one. */
    val toolRequest: ImportRequest?,
)

/**
 * A live build tool for one import target, such as a Gradle or a Maven project. It imports the target and can run its programs.
 *
 * The driver of the build tool starts it. It stays alive between import cycles, so it can keep a connection to a build daemon.
 * It closes when the import targets of the workspace or their parameters change, or when the workspace closes.
 * A change of one target restarts the tools of all targets.
 */
interface BuildTool {
    /**
     * One import of the folder the driver started in, covering what [request] names. The flow
     * never throws except on cancellation; a failure arrives as [ImportEvent.Failed]. Cancelling
     * the collection cancels that import only; the tool stays alive for the next [sync].
     */
    fun sync(context: BuildToolContext, request: SyncRequest): Flow<ImportEvent>

    /**
     * Launches [request] and keeps the program alive while the handle is in use. The tool spawns the
     * process itself. Cancellation of the handle scope kills the program; the tool stays alive.
     * A request the tool cannot run arrives as [com.jetbrains.ls.buildtool.api.run.RunTaskEvent.Failed] with an
     * [com.jetbrains.ls.buildtool.api.run.UnsupportedRunException]. The tool does not see a workspace module;
     * the caller maps the module to this tool and to a [com.jetbrains.ls.buildtool.api.run.BuildUnit].
     *
     * The default runs nothing: the tool imports only.
     */
    fun run(request: RunRequest): Resource<RunHandle> =
        resourceOf(failedRunHandle(UnsupportedRunException("This build tool does not run a program")))
}
