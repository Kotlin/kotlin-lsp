// Copyright 2000-2026 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.codeActions

import com.jetbrains.lsp.protocol.CodeAction
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * [this] action with its [rank] in its [LSCodeActionGroup]. An action with a lower rank goes first. The default rank is 0.
 *
 * [LSCodeActions] sorts the actions of each group by the rank. The sort is stable, so the actions with the same rank keep
 * their order. [CodeAction.data] keeps the rank until [LSCodeActions] removes it from the response. An action that has
 * its own data keeps that data and gets the default rank.
 */
fun CodeAction.withRank(rank: Int): CodeAction {
    if (rank == 0 || data != null) return this
    return copy(data = JsonObject(mapOf(RANK_KEY to JsonPrimitive(rank))))
}

/** The rank that [withRank] gave to [this] action, or 0. */
internal val CodeAction.rank: Int
    get() = rankData()?.get(RANK_KEY)?.jsonPrimitive?.intOrNull ?: 0

/** [this] action without the rank of [withRank], as the client gets it. */
internal fun CodeAction.withoutRank(): CodeAction = if (rankData() == null) this else copy(data = null)

private fun CodeAction.rankData(): JsonObject? = (data as? JsonObject)?.takeIf { it.keys == setOf(RANK_KEY) }

private const val RANK_KEY = "intellijRank"
