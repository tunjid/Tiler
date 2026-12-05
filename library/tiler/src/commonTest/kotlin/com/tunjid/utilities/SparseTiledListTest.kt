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

package com.tunjid.utilities

import com.tunjid.tiler.TiledList
import com.tunjid.tiler.utilities.SparseTiledList
import kotlin.test.Test
import kotlin.test.assertEquals

class SparseTiledListTest {

    @Test
    fun can_insert_at_end_index() {
        val sparseTiledList = SparseTiledList<Int, String>()
        sparseTiledList.add(query = 1, item = "a")
        // A different query starts a new tile
        sparseTiledList.add(index = 1, query = 2, item = "b")
        // The same query as the last tile extends it
        sparseTiledList.addAll(index = 2, query = 2, items = listOf("c", "d"))
        sparseTiledList.addAll(index = 4, query = 3, items = listOf("e"))

        assertEquals(
            expected = listOf(1 to "a", 2 to "b", 2 to "c", 2 to "d", 3 to "e"),
            actual = sparseTiledList.toPairedList(),
        )
        assertEquals(
            expected = listOf(1, 3, 1),
            actual = sparseTiledList.sizes(),
        )
        assertEquals(
            expected = listOf(1, 2, 3),
            actual = sparseTiledList.queries(),
        )
    }

    @Test
    fun can_insert_at_index_zero_when_empty() {
        val added = SparseTiledList<Int, String>()
        added.add(index = 0, query = 1, item = "a")
        assertEquals(
            expected = listOf(1 to "a"),
            actual = added.toPairedList(),
        )
        assertEquals(
            expected = listOf(1),
            actual = added.sizes(),
        )

        val addedAll = SparseTiledList<Int, String>()
        addedAll.addAll(index = 0, query = 1, items = listOf("a", "b"))
        assertEquals(
            expected = listOf(1 to "a", 1 to "b"),
            actual = addedAll.toPairedList(),
        )
        assertEquals(
            expected = listOf(2),
            actual = addedAll.sizes(),
        )
    }

    @Test
    fun can_delete_from_multi_item_tile_preceded_by_another_tile() {
        val sparseTiledList = SparseTiledList<Int, String>()
        sparseTiledList.addAll(query = 1, items = listOf("a"))
        sparseTiledList.addAll(query = 2, items = listOf("b", "c"))
        sparseTiledList.addAll(query = 3, items = listOf("d"))

        sparseTiledList.remove(1)

        assertEquals(
            expected = listOf(1 to "a", 2 to "c", 3 to "d"),
            actual = sparseTiledList.toPairedList(),
        )
        assertEquals(
            expected = listOf(1, 1, 1),
            actual = sparseTiledList.sizes(),
        )
        assertEquals(
            expected = listOf(1, 2, 3),
            actual = sparseTiledList.queries(),
        )
    }

    @Test
    fun inserting_a_different_query_inside_a_tile_splits_the_tile() {
        val sparseTiledList = SparseTiledList<Int, String>()
        sparseTiledList.addAll(query = 1, items = listOf("a", "b", "c"))
        sparseTiledList.addAll(index = 1, query = 2, items = listOf("x", "y"))

        assertEquals(
            expected = listOf(1 to "a", 2 to "x", 2 to "y", 1 to "b", 1 to "c"),
            actual = sparseTiledList.toPairedList(),
        )
        assertEquals(
            expected = listOf(1, 2, 2),
            actual = sparseTiledList.sizes(),
        )
        assertEquals(
            expected = listOf(1, 2, 1),
            actual = sparseTiledList.queries(),
        )
    }

    @Test
    fun inserting_when_backing_arrays_are_full_keeps_all_tiles() {
        // The backing arrays start at a capacity of 8 tiles. Fill them exactly.
        val sparseTiledList = SparseTiledList<Int, Int>()
        (1..8).forEach { sparseTiledList.add(query = it, item = it) }

        sparseTiledList.add(index = 0, query = 100, item = 100)

        assertEquals(
            expected = listOf(100) + (1..8),
            actual = sparseTiledList.queries(),
        )
        assertEquals(
            expected = List(9) { 1 },
            actual = sparseTiledList.sizes(),
        )
        assertEquals(
            expected = listOf(100 to 100) + (1..8).map { it to it },
            actual = sparseTiledList.toPairedList(),
        )
    }

    @Test
    fun can_append_for_same_query() {
        val sparseTiledList = SparseTiledList<Int, Int>()
        sparseTiledList.add(
            query = 1,
            item = 1,
        )
        sparseTiledList.add(
            query = 1,
            item = 2,
        )
        sparseTiledList.add(
            query = 1,
            item = 5,
        )
        sparseTiledList.add(
            query = 1,
            item = 10,
        )
        assertEquals(
            expected = listOf(
                1 to 1,
                1 to 2,
                1 to 5,
                1 to 10,
            ),
            actual = sparseTiledList.toPairedList(),
        )
        assertEquals(
            expected = listOf(
                4,
            ),
            actual = sparseTiledList.sizes(),
        )
        assertEquals(
            expected = listOf(1),
            actual = sparseTiledList.queries(),
        )
    }

    @Test
    fun can_append_in_bulk_for_same_query() {
        val sparseTiledList = SparseTiledList<Int, Int>()
        sparseTiledList.addAll(
            query = 1,
            items = listOf(1, 2, 3),
        )
        sparseTiledList.addAll(
            query = 1,
            items = listOf(5, 8, 9),
        )
        sparseTiledList.add(
            query = 1,
            item = 5,
        )
        sparseTiledList.add(
            query = 1,
            item = 10,
        )
        assertEquals(
            expected = listOf(
                1 to 1,
                1 to 2,
                1 to 3,
                1 to 5,
                1 to 8,
                1 to 9,
                1 to 5,
                1 to 10,
            ),
            actual = sparseTiledList.toPairedList(),
        )
        assertEquals(
            expected = listOf(
                8,
            ),
            actual = sparseTiledList.sizes(),
        )
        assertEquals(
            expected = listOf(1),
            actual = sparseTiledList.queries(),
        )
    }

    @Test
    fun can_insert_at_index_for_same_query() {
        val sparseTiledList = SparseTiledList<Int, Int>()
        sparseTiledList.add(
            query = 1,
            item = 1,
        )
        sparseTiledList.add(
            query = 1,
            item = 3,
        )
        sparseTiledList.add(
            query = 1,
            item = 5,
        )
        sparseTiledList.add(
            query = 1,
            item = 6,
        )
        sparseTiledList.add(
            index = 2,
            query = 1,
            item = 4,
        )
        assertEquals(
            expected = listOf(
                1 to 1,
                1 to 3,
                1 to 4,
                1 to 5,
                1 to 6,
            ),
            actual = sparseTiledList.toPairedList(),
        )
        assertEquals(
            expected = listOf(
                5,
            ),
            actual = sparseTiledList.sizes(),
        )
        assertEquals(
            expected = listOf(1),
            actual = sparseTiledList.queries(),
        )
    }

    @Test
    fun can_append_for_different_query() {
        val sparseTiledList = SparseTiledList<Int, Int>()
        sparseTiledList.add(
            query = 1,
            item = 1,
        )
        sparseTiledList.add(
            query = 1,
            item = 2,
        )
        sparseTiledList.add(
            query = 3,
            item = 5,
        )
        sparseTiledList.add(
            query = 7,
            item = 10,
        )
        sparseTiledList.add(
            query = 1,
            item = 18,
        )

        assertEquals(
            expected = listOf(
                1 to 1,
                1 to 2,
                3 to 5,
                7 to 10,
                1 to 18,
            ),
            actual = sparseTiledList.toPairedList(),
        )
        assertEquals(
            expected = listOf(
                2,
                1,
                1,
                1,
            ),
            actual = sparseTiledList.sizes(),
        )
        assertEquals(
            expected = listOf(
                1,
                3,
                7,
                1,
            ),
            actual = sparseTiledList.queries(),
        )
    }

    @Test
    fun can_insert_at_index_for_different_query() {
        val sparseTiledList = SparseTiledList<Int, Int>()
        sparseTiledList.add(
            query = 1,
            item = 1,
        )
        sparseTiledList.add(
            query = 1,
            item = 2,
        )
        sparseTiledList.add(
            query = 3,
            item = 5,
        )
        sparseTiledList.add(
            query = 7,
            item = 10,
        )
        sparseTiledList.add(
            index = 2,
            query = 9,
            item = 4,
        )
        sparseTiledList.add(
            index = 3,
            query = 17,
            item = 27,
        )
        assertEquals(
            expected = listOf(
                1 to 1,
                1 to 2,
                9 to 4,
                17 to 27,
                3 to 5,
                7 to 10,
            ),
            actual = sparseTiledList.toPairedList(),
        )
        assertEquals(
            expected = listOf(
                2,
                1,
                1,
                1,
                1,
            ),
            actual = sparseTiledList.sizes(),
        )
        assertEquals(
            expected = listOf(
                1,
                9,
                17,
                3,
                7,
            ),
            actual = sparseTiledList.queries(),
        )
    }

    @Test
    fun can_delete_at_index() {
        val sparseTiledList = SparseTiledList<Int, Int>()
        sparseTiledList.add(
            query = 1,
            item = 1,
        )
        sparseTiledList.add(
            query = 1,
            item = 2,
        )
        sparseTiledList.add(
            query = 3,
            item = 5,
        )
        sparseTiledList.add(
            query = 7,
            item = 10,
        )
        sparseTiledList.add(
            query = 1,
            item = 18,
        )
        assertEquals(
            expected = listOf(
                1 to 1,
                1 to 2,
                3 to 5,
                7 to 10,
                1 to 18,
            ),
            actual = sparseTiledList.toPairedList(),
        )
        assertEquals(
            expected = listOf(
                2,
                1,
                1,
                1,
            ),
            actual = sparseTiledList.sizes(),
        )
        assertEquals(
            expected = listOf(
                1,
                3,
                7,
                1,
            ),
            actual = sparseTiledList.queries(),
        )

        sparseTiledList.remove(2)
        assertEquals(
            expected = listOf(
                1 to 1,
                1 to 2,
                7 to 10,
                1 to 18,
            ),
            actual = sparseTiledList.toPairedList(),
        )
        assertEquals(
            expected = listOf(
                2,
                1,
                1,
            ),
            actual = sparseTiledList.sizes(),
        )
        assertEquals(
            expected = listOf(
                1,
                7,
                1,
            ),
            actual = sparseTiledList.queries(),
        )

        sparseTiledList.remove(1)
        assertEquals(
            expected = listOf(
                1 to 1,
                7 to 10,
                1 to 18,
            ),
            actual = sparseTiledList.toPairedList(),
        )
        assertEquals(
            expected = listOf(
                1,
                1,
                1,
            ),
            actual = sparseTiledList.sizes(),
        )
        assertEquals(
            expected = listOf(
                1,
                7,
                1,
            ),
            actual = sparseTiledList.queries(),
        )

        sparseTiledList.remove(2)
        assertEquals(
            expected = listOf(
                1 to 1,
                7 to 10,
            ),
            actual = sparseTiledList.toPairedList(),
        )
        assertEquals(
            expected = listOf(
                1,
                1,
            ),
            actual = sparseTiledList.sizes(),
        )
        assertEquals(
            expected = listOf(
                1,
                7,
            ),
            actual = sparseTiledList.queries(),
        )
    }
}

private fun <Query, Item> SparseTiledList<Query, Item>.toPairedList() =
    mapIndexed { index, item ->
        queryAt(index) to item
    }

fun <Query, Item> TiledList<Query, Item>.queries() =
    (0 until tileCount).map(::queryAtTile)

fun <Query, Item> TiledList<Query, Item>.sizes() =
    (0 until tileCount).map(::tileAt).map { it.end - it.start }
