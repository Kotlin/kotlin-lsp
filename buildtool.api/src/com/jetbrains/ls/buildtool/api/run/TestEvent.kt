// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.buildtool.api.run

import com.intellij.openapi.util.NlsSafe

/**
 * A step of the tests of a [RunTask.Test], in the terms of the tool. [id] names a node of the tests: a test, or a
 * suite of tests. [parentId] names the suite of the node, and is `null` at the top level.
 */
sealed interface TestEvent {
    val id: String
    val parentId: String?
    val node: TestNode

    data class Started(override val id: String, override val parentId: String?, override val node: TestNode) : TestEvent

    data class Finished(
        override val id: String,
        override val parentId: String?,
        override val node: TestNode,
        val result: TestResult,
    ) : TestEvent

    /** The node printed [text]. */
    data class Output(
        override val id: String,
        override val parentId: String?,
        override val node: TestNode,
        val text: @NlsSafe String,
        val stdErr: Boolean,
    ) : TestEvent
}

/**
 * The node of a [TestEvent]. A method has [className] and [methodName], a class has [className] only, and a group
 * that the tool makes itself has neither.
 *
 * @property time when the event occurred, in milliseconds since the epoch.
 */
data class TestNode(
    val displayName: @NlsSafe String,
    val suiteName: String?,
    val className: String?,
    val methodName: String?,
    val time: Long,
)

/** How a node ended. The times are in milliseconds since the epoch. */
sealed interface TestResult {
    val startTime: Long
    val endTime: Long

    data class Passed(override val startTime: Long, override val endTime: Long) : TestResult
    data class Skipped(override val startTime: Long, override val endTime: Long) : TestResult
    data class Failed(override val startTime: Long, override val endTime: Long, val failures: List<TestFailure>) : TestResult
}

/**
 * One failure of a node.
 *
 * @property error whether the test broke, and no assertion of it failed.
 * @property comparison the values of a failed comparison, when the test framework reports them.
 */
data class TestFailure(
    val exceptionName: String?,
    val message: @NlsSafe String?,
    val stackTrace: @NlsSafe String?,
    val description: @NlsSafe String?,
    val causes: List<TestFailure>,
    val error: Boolean,
    val comparison: TestComparison? = null,
)

/** The expected and the actual value of a failed comparison, and the files that hold them, when they are files. */
data class TestComparison(
    val expected: @NlsSafe String,
    val actual: @NlsSafe String,
    val expectedFile: String? = null,
    val actualFile: String? = null,
)
