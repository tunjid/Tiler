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
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest

class TilerKtTest {

    @Test
    fun evicting_the_last_visible_query_emits_an_empty_list() {
        listOf<Tile.Order<Int, Int>>(
            Tile.Order.Sorted(comparator = Int::compareTo),
            Tile.Order.PivotSorted(query = 1, comparator = Int::compareTo),
        ).forEach { order ->
            val tiler = Tiler(order = order)
            assertEquals<List<Int>?>(
                expected = listOf(1, 2),
                actual = tiler.process(Tile.Data(query = 1, items = listOf(1, 2))),
                message = "$order",
            )
            // Evicting the last query emits the now empty output
            assertEquals<List<Int>?>(
                expected = emptyList(),
                actual = tiler.process(Tile.Request.Evict(query = 1)),
                message = "$order",
            )
            // The output was already empty, there is nothing new to emit
            assertEquals<List<Int>?>(
                expected = null,
                actual = tiler.process(Tile.Request.Evict(query = 1)),
                message = "$order",
            )
        }
    }

    @Test
    fun evicting_one_of_many_queries_in_sorted_order_emits_what_is_left() {
        val tiler = Tiler<Int, Int>(order = Tile.Order.Sorted(comparator = Int::compareTo))
        tiler.process(Tile.Data(query = 1, items = listOf(1, 2)))
        tiler.process(Tile.Data(query = 2, items = listOf(3, 4)))

        assertEquals<List<Int>?>(
            expected = listOf(1, 2),
            actual = tiler.process(Tile.Request.Evict(query = 2)),
        )
        assertEquals<List<Int>?>(
            expected = emptyList(),
            actual = tiler.process(Tile.Request.Evict(query = 1)),
        )
    }

    @Test
    fun raising_a_zero_limiter_emits_items() {
        val tiler = Tiler<Int, Int>(
            order = Tile.Order.Sorted(comparator = Int::compareTo),
            limiter = Tile.Limiter(maxQueries = 0),
        )
        tiler.process(Tile.Data(query = 1, items = listOf(1, 2, 3)))

        assertEquals<List<Int>?>(
            expected = listOf(1, 2, 3),
            actual = tiler.process(Tile.Limiter(maxQueries = 5)),
        )
    }

    @Test
    fun large_limiters_are_respected_without_preallocating() {
        listOf(100, Int.MAX_VALUE).forEach { maxQueries ->
            val tiler = Tiler<Int, Int>(
                order = Tile.Order.Sorted(comparator = Int::compareTo),
                limiter = Tile.Limiter(maxQueries = maxQueries),
            )
            // More queries than the initial capacity of the output indices
            val queries = 0 until 50
            val tiled = queries.map { query ->
                tiler.process(Tile.Data(query = query, items = listOf(query)))
            }.last()

            assertEquals<List<Int>?>(
                expected = queries.toList(),
                actual = tiled,
            )
        }
    }

    @Test
    fun small_limiters_are_respected() {
        val tiler = Tiler<Int, Int>(
            order = Tile.Order.Sorted(comparator = Int::compareTo),
            limiter = Tile.Limiter(maxQueries = 3),
        )
        val tiled = (0 until 50).map { query ->
            tiler.process(Tile.Data(query = query, items = listOf(query)))
        }.last()

        assertEquals<List<Int>?>(
            expected = listOf(0, 1, 2),
            actual = tiled,
        )
    }

    @Test
    fun maintains_all_items() = runTest {
        val tiler = Tiler<Int, Int>(
            limiter = Tile.Limiter(
                maxQueries = Int.MIN_VALUE,
                itemSizeHint = 10,
            ),
            order = Tile.Order.Sorted(comparator = Int::compareTo),
        )
        val tiled =
            (1..9)
                .map { int ->
                    Tile.Data(
                        query = int,
                        items = int.testRange().toList(),
                    )
                }
                .asFlow()
                .map(tiler::process)
                .last()

        assertEquals(
            (1..9)
                .map(Int::tiledTestRange)
                .fold(tiledListOf(), TiledList<Int, Int>::plus),
            tiled,
        )
    }

    @Test
    fun pivots_around_specific_query_when_limit_exists() = runTest {
        val tiler = Tiler<Int, Int>(
            limiter = Tile.Limiter(
                maxQueries = 5,
                itemSizeHint = 10,
            ),
            order = Tile.Order.PivotSorted(
                query = 4,
                comparator = Int::compareTo,
            ),
        )
        val tiles =
            (1..9).map { int ->
                listOf(
                    Tile.Data(
                        query = int,
                        items = int.testRange().toList(),
                    ),
                )
            }
                .flatten()
                .asFlow()
                .map(tiler::process)
                .toList()

        assertEquals(
            listOf(
                // 1 - 3, pivot hasn't been seen so null will be emitted
                null,
                null,
                null,
                // 4, Take as many items that can be be seen in the pivot range
                (1..4)
                    .map(Int::tiledTestRange)
                    .fold(tiledListOf(), TiledList<Int, Int>::plus),
                // 5, Take as many items that can be be seen in the pivot range
                (1..5)
                    .map(Int::tiledTestRange)
                    .fold(tiledListOf(), TiledList<Int, Int>::plus),
                // 6, Balanced pivot
                (2..6)
                    .map(Int::tiledTestRange)
                    .fold(tiledListOf(), TiledList<Int, Int>::plus),
                // 7 - 9, outside of visible limiter range so null will be emitted
                null,
                null,
                null,
            ),
            tiles,
        )
    }

    @Test
    fun insertingAQueryMaintainsOrder() {
        assertEquals(
            expected = listOf(1, 2, 3, 4),
            actual = mutableListOf(1, 2, 3, 4).apply {
                insertSorted(
                    query = 2,
                    comparator = Int::compareTo,
                )
            },
            message = "inserting ordered query fails at de-duplicating",
        )

        assertEquals(
            expected = listOf(1, 2, 3, 4),
            actual = mutableListOf(1, 2, 4).apply {
                insertSorted(
                    query = 3,
                    comparator = Int::compareTo,
                )
            },
            message = "inserting ordered query fails at inserting in the middle",
        )

        assertEquals(
            expected = listOf(0, 1, 2, 4),
            actual = mutableListOf(1, 2, 4).apply {
                insertSorted(
                    query = 0,
                    comparator = Int::compareTo,
                )
            },
            message = "inserting ordered query fails at inserting in the beginning",
        )

        assertEquals(
            expected = listOf(1, 2, 4, 5),
            actual = mutableListOf(1, 2, 4).apply {
                insertSorted(
                    query = 5,
                    comparator = Int::compareTo,
                )
            },
            message = "inserting ordered query fails at inserting at the end",
        )
    }

    @Test
    fun previously_seen_items_that_become_empty_are_reflected_in_output() = runTest {
        val tiler = Tiler<Int, Int>(
            limiter = Tile.Limiter(
                maxQueries = 3,
            ),
            order = Tile.Order.PivotSorted(
                query = 0,
                comparator = Int::compareTo,
            ),
        )
        val updates = (0..2)
            .map { page ->
                Tile.Data(
                    query = page,
                    items = page.testRange(itemsPerPage = 1).toList(),
                )
            } + Tile.Data(
            query = 2,
            items = emptyList(),
        )
        val tiled =
            updates
                .asFlow()
                .map(tiler::process)
                .toList()

        assertEquals(
            expected = listOf(
                tiledListOf(
                    0 to 0,
                ),
                tiledListOf(
                    0 to 0,
                    1 to 1,
                ),
                tiledListOf(
                    0 to 0,
                    1 to 1,
                    2 to 2,
                ),
                tiledListOf(
                    0 to 0,
                    1 to 1,
                ),
            ),
            actual = tiled,
        )
    }

    @Test
    fun items_that_are_out_of_range_that_become_empty_are_not_reflected_in_output() = runTest {
        val tiler = Tiler<Int, Int>(
            limiter = Tile.Limiter(
                maxQueries = 3,
            ),
            order = Tile.Order.PivotSorted(
                query = 0,
                comparator = Int::compareTo,
            ),
        )
        val updates = (0..3)
            .map { page ->
                Tile.Data(
                    query = page,
                    items = page.testRange(itemsPerPage = 1).toList(),
                )
            } + Tile.Data(
            query = 3,
            items = emptyList(),
        )
        val tiled =
            updates
                .asFlow()
                .map(tiler::process)
                .toList()

        assertEquals(
            expected = listOf(
                tiledListOf(
                    0 to 0,
                ),
                tiledListOf(
                    0 to 0,
                    1 to 1,
                ),
                tiledListOf(
                    0 to 0,
                    1 to 1,
                    2 to 2,
                ),
                null,
                null,
            ),
            actual = tiled,
        )
    }
}
