// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.rename

import com.jetbrains.lsp.protocol.Range
import kotlinx.serialization.Serializable

/**
 * The answer of the `prepareInlineRename` command: what the client edits in the editor while the user types the new name.
 * The client then sends `textDocument/rename` with the chosen options in `RenameParams.intellij`.
 *
 * For example, the caret is on `count` in `int count = 0; return count;`. The [range] is the first `count`, and [occurrences] holds
 * the second one.
 *
 * @param range           the name at the caret
 * @param placeholder     the name that the client shows first
 * @param occurrences     the other ranges of the name in the same file, which change with [range]
 * @param commentOccurrences    the ranges of the name in the comments and strings of the same file. They change with [range] only while
 *                              the search in comments is on.
 * @param searchInComments      the start value of the search in comments and strings; null if the rename does not offer it
 * @param searchTextOccurrences the start value of the search for text occurrences; null if the rename does not offer it
 * @param askNewNameInForm      true if the inline rename is not possible and the client sends `textDocument/rename` with an empty name at
 *                              once, so that the server asks the new name in its form; [occurrences] is empty then. For example, the
 *                              caret is at `getCount()` of the Kotlin property `count`
 */
@Serializable
data class InlineRenameData(
    val range: Range,
    val placeholder: String,
    val occurrences: List<Range>,
    val searchInComments: Boolean?,
    val searchTextOccurrences: Boolean?,
    val askNewNameInForm: Boolean = false,
    val commentOccurrences: List<Range> = emptyList(),
)
