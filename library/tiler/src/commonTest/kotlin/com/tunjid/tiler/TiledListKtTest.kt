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

import com.tunjid.tiler.utilities.toList
import com.tunjid.utilities.queries
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class TiledListKtTest {

    @Test
    fun equal_lists_have_equal_hash_codes() {
        val sparse = tiledListOf(1 to 1, 1 to 2, 1 to 3)
        val chunked = Tiler<Int, Int>(order = Tile.Order.Sorted(comparator = Int::compareTo))
            .process(Tile.Data(query = 1, items = listOf(1, 2, 3)))!!
        val plain = listOf(1, 2, 3)

        // Same items and queries across TiledList implementations
        assertEquals<List<Int>>(expected = sparse, actual = chunked)
        assertEquals(expected = sparse.hashCode(), actual = chunked.hashCode())

        // A TiledList and a List with the same items
        assertEquals<List<Int>>(expected = plain, actual = sparse)
        assertEquals<List<Int>>(expected = sparse, actual = plain)
        assertEquals(expected = plain.hashCode(), actual = sparse.hashCode())
        assertEquals(expected = plain.hashCode(), actual = chunked.hashCode())

        // Different queries are not equal, but may share a hash code
        val differentQueries = tiledListOf(2 to 1, 2 to 2, 2 to 3)
        assertNotEquals<List<Int>>(illegal = sparse, actual = differentQueries)
    }

    @Test
    fun tiled_list_builder_works() {
        val tiledList = buildTiledList {
            addAll(1, 1.testRange().toList())
            addAll(3, 3.testRange().toList())
        }
        assertEquals(
            expected = 1.tiledTestRange() + 3.tiledTestRange(),
            actual = tiledList,
        )
        assertEquals(
            expected = listOf(1, 3),
            actual = tiledList.queries(),
        )
    }

    @Test
    fun empty_tiled_list_works() {
        assertEquals(
            expected = tiledListOf<Int, Int>(),
            actual = emptyTiledList(),
        )
    }

    @Test
    fun empty_tiled_list_equals_empty_list() {
        val emptyTiledList = emptyTiledList<Int, Int>()
        val emptyList = emptyList<Int>()

        assertEquals<List<Int>>(
            expected = emptyList,
            actual = emptyTiledList,
        )
        assertEquals<List<Int>>(
            expected = emptyTiledList,
            actual = emptyList,
        )
        assertEquals(
            expected = emptyList.hashCode(),
            actual = emptyTiledList.hashCode(),
        )
    }

    @Test
    fun equals_fails_with_different_items() {
        assertNotEquals(
            illegal = tiledListOf(
                0 to 0,
                0 to 1,
                0 to 2,
            ),
            actual = tiledListOf(
                0 to 0,
                0 to 3,
                0 to 2,
            ),
        )
    }

    @Test
    fun equals_works_with_simple_list() {
        val tiledList = tiledListOf(
            0 to 0,
            0 to 1,
            0 to 2,
        )
        assertEquals(
            expected = listOf(
                0,
                1,
                2,
            ),
            actual = tiledList,
        )
        assertEquals(
            expected = listOf(0),
            actual = tiledList.queries(),
        )
    }
}
