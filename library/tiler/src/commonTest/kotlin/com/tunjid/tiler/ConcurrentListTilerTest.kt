/*
 * Copyright 2021 Google LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.tunjid.tiler

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

class ConcurrentListTilerTest {

    @Test
    fun evicting_an_active_query_cancels_its_fetch() = runTest(UnconfinedTestDispatcher()) {
        val sources = mapOf(
            1 to MutableStateFlow(listOf(10, 11)),
            2 to MutableStateFlow(listOf(20, 21)),
        )
        val inputs = Channel<Tile.Input<Int, Int>>(Channel.UNLIMITED)
        val emissions = mutableListOf<TiledList<Int, Int>>()
        val tiler = listTiler<Int, Int>(
            order = Tile.Order.Sorted(comparator = Int::compareTo),
            fetcher = { query -> sources.getValue(query) },
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            tiler(inputs.receiveAsFlow()).collect(emissions::add)
        }

        inputs.send(Tile.Request.On(query = 1))
        inputs.send(Tile.Request.On(query = 2))
        assertEquals(
            expected = listOf(10, 11, 20, 21),
            actual = emissions.last(),
        )

        // Query 1 is still on when it is evicted
        inputs.send(Tile.Request.Evict(query = 1))
        assertEquals(
            expected = listOf(20, 21),
            actual = emissions.last(),
        )
        assertEquals(
            expected = 0,
            actual = sources.getValue(1).subscriptionCount.value,
        )

        // Changes to the evicted query's source must not bring it back
        val emissionCount = emissions.size
        sources.getValue(1).value = listOf(99)
        assertEquals(
            expected = emissionCount,
            actual = emissions.size,
        )
        assertEquals(
            expected = listOf(20, 21),
            actual = emissions.last(),
        )
    }

    @Test
    fun pivot_jumps_cancel_fetches_for_evicted_queries() = runTest(UnconfinedTestDispatcher()) {
        val sources = mutableMapOf<Int, MutableStateFlow<List<Int>>>()
        fun source(query: Int) = sources.getOrPut(query) { MutableStateFlow(listOf(query)) }

        val pivotQueries = MutableStateFlow(10)
        val emissions = mutableListOf<TiledList<Int, Int>>()
        val tiler = listTiler<Int, Int>(
            order = Tile.Order.PivotSorted(query = 10, comparator = Int::compareTo),
            fetcher = { query -> source(query) },
        )
        val pivotRequest = PivotRequest<Int, Int>(
            onCount = 3,
            offCount = 2,
            comparator = Int::compareTo,
            nextQuery = { this + 1 },
            previousQuery = { this - 1 },
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            tiler(pivotQueries.toPivotedTileInputs(pivotRequest)).collect(emissions::add)
        }
        assertEquals(
            expected = listOf(9, 10, 11),
            actual = emissions.last(),
        )

        // Jump further than the off window, 9, 10 and 11 are evicted while still on
        pivotQueries.value = 50
        assertEquals(
            expected = listOf(49, 50, 51),
            actual = emissions.last(),
        )
        (9..11).forEach { query ->
            assertEquals(
                expected = 0,
                actual = source(query).subscriptionCount.value,
                message = "Query $query is still being fetched after its eviction",
            )
        }
    }
}
