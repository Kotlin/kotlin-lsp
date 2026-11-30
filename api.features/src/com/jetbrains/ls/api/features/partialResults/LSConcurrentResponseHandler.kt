// Copyright 2000-2025 JetBrains s.r.o. and contributors. Use of this source code is governed by the Apache 2.0 license.
package com.jetbrains.ls.api.features.partialResults

import com.jetbrains.lsp.implementation.LspHandlerContext
import com.jetbrains.lsp.implementation.lspClient
import com.jetbrains.lsp.implementation.streamResultsIfPossibleOrRespondDirectly
import com.jetbrains.lsp.protocol.ProgressToken
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flattenMerge
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.serialization.KSerializer

internal object LSConcurrentResponseHandler {
    suspend fun <H, R> respondDirectlyWithResultsCollectedConcurrently(
        providers: List<H>,
        getResults: (H) -> Flow<R>
    ): List<R> {
        if (providers.isEmpty()) return emptyList()
        return providers.map { getResults(it) }.concurrentMerge().toList()
    }


    /**
     * @param listingOrder groups the providers: the results of a group with a lower order go first. The providers of one
     *   group give their results concurrently, in any order.
     * @param arrangeGroup sorts or maps the results of one group of [listingOrder] before any of them is sent. It gets the
     *   results in the order of the providers of the group. A group then streams in one part when all its providers finish.
     *   The providers of a group and the later groups are still collected concurrently.
     * @param arrange sorts or trims all the results before any is sent, so nothing streams before the providers finish.
     */
    context(handlerContext: LspHandlerContext)
    suspend fun <H, R> streamResultsIfPossibleOrRespondDirectly(
        partialResultToken: ProgressToken?,
        resultSerializer: KSerializer<R>,
        providers: List<H>,
        listingOrder: (H) -> Int = { 0 },
        arrangeGroup: ((List<R>) -> List<R>)? = null,
        arrange: ((List<R>) -> List<R>)? = null,
        getResults: (H) -> Flow<R>
    ): List<R> {
        if (providers.isEmpty()) return emptyList()
        val merged = providers.groupBy(listingOrder).toSortedMap().values
            .map { group ->
                if (arrangeGroup == null) group.map { getResults(it) }.concurrentMerge()
                else flow { emitAll(arrangeGroup(group.collectConcurrentlyInOrder(getResults)).asFlow()) }
            }
            .reduce { results, laterResults -> results.followedBy(laterResults) }
        val arranged = if (arrange == null) merged else flow { emitAll(arrange(merged.toList()).asFlow()) }
        return arranged.streamResultsIfPossibleOrRespondDirectly(lspClient, partialResultToken, resultSerializer)

    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <R> List<Flow<R>>.concurrentMerge(): Flow<R> = asFlow().flattenMerge()

    /** The results of all [this] providers, collected concurrently, in the order of the providers. */
    private suspend fun <H, R> List<H>.collectConcurrentlyInOrder(getResults: (H) -> Flow<R>): List<R> = coroutineScope {
        map { async { getResults(it).toList() } }.awaitAll().flatten()
    }

    /** The results of [this], then those of [last]. Both are collected concurrently, [last] is held back until [this] completes. */
    private fun <R> Flow<R>.followedBy(last: Flow<R>): Flow<R> = channelFlow {
        val lastResults = last.buffer(Channel.UNLIMITED).produceIn(this)
        collect { send(it) }
        lastResults.consumeEach { send(it) }
    }
}