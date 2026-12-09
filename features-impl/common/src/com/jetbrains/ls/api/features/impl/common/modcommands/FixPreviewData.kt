// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.impl.common.modcommands

import com.intellij.codeInsight.intention.preview.IntentionPreviewInfo
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The preview of a fix, in the form that [LSApplyFixCommandDescriptorProvider.previewCommandDescriptor] sends to the client.
 *
 * Each type mirrors an [IntentionPreviewInfo] kind that has a wire form. The client shows it in the Intention popup.
 */
@Serializable
sealed interface FixPreviewData {
    /** An [IntentionPreviewInfo.CustomDiff] or an [IntentionPreviewInfo.MultiFileDiff]: the text changes of the fix. */
    @Serializable
    @SerialName("diff")
    data class Diff(val files: List<FileDiff>) : FixPreviewData

    /**
     * An [IntentionPreviewInfo.Html]. [error] is set for [IntentionPreviewInfo.InfoKind.ERROR].
     * The client renders [html] as it is, so it must come from the server only.
     */
    @Serializable
    @SerialName("html")
    data class Html(val html: String, val error: Boolean = false) : FixPreviewData

    /**
     * The change of one file. [fileName] is `null` for the file of the fix, else the client shows it above the diff.
     * [lineNumbers] tells the client to show the line numbers.
     */
    @Serializable
    data class FileDiff(
        val fileName: String? = null,
        val originalText: String,
        val modifiedText: String,
        val lineNumbers: Boolean = false,
    )
}

/**
 * [this] preview in its wire form, or `null` for a kind without one. [IntentionPreviewInfo.EMPTY] has no wire form.
 * [IntentionPreviewInfo.DIFF] has none either, because it refers to a file copy that only the server has.
 */
fun IntentionPreviewInfo.toFixPreviewData(): FixPreviewData? = when (this) {
    is IntentionPreviewInfo.CustomDiff -> FixPreviewData.Diff(listOf(toFileDiff()))
    is IntentionPreviewInfo.MultiFileDiff -> FixPreviewData.Diff(diffs.map { it.toFileDiff() })
    is IntentionPreviewInfo.Html -> FixPreviewData.Html(content().toString(), infoKind() == IntentionPreviewInfo.InfoKind.ERROR)
    else -> null
}

private fun IntentionPreviewInfo.CustomDiff.toFileDiff(): FixPreviewData.FileDiff =
    FixPreviewData.FileDiff(fileName(), originalText(), modifiedText(), showLineNumbers())
