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

package com.tunjid.tiler.compose

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.tunjid.tiler.buildTiledList
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class PivotedTilingEffectTest {

    @Test
    fun latest_onQueryChanged_receives_query_changes() = runComposeUiTest {
        // 10 queries of 10 items each
        val items = buildTiledList<Int, Int> {
            (0 until 10).forEach { query ->
                addAll(query = query, items = (0 until 10).map { query * 10 + it })
            }
        }
        val lazyListState = LazyListState()
        val firstQueries = mutableListOf<Int?>()
        val secondQueries = mutableListOf<Int?>()
        var onQueryChanged by mutableStateOf<(Int?) -> Unit>({ firstQueries.add(it) })

        setContent {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier.height(100.dp),
            ) {
                items(items.size) { index ->
                    BasicText(
                        text = items[index].toString(),
                        modifier = Modifier.height(20.dp),
                    )
                }
            }
            lazyListState.PivotedTilingEffect(
                items = items,
                onQueryChanged = onQueryChanged,
            )
        }
        waitForIdle()
        assertEquals(0, firstQueries.last())
        val firstQueriesBeforeSwap = firstQueries.toList()

        // Recompose with a new callback, then scroll into another query
        onQueryChanged = { secondQueries.add(it) }
        waitForIdle()
        runOnIdle { lazyListState.requestScrollToItem(index = 50) }
        waitForIdle()

        // Only the latest callback sees the change, after first receiving the current query
        assertEquals(firstQueriesBeforeSwap, firstQueries)
        assertEquals(listOf<Int?>(0, 5), secondQueries)
    }

    @Test
    fun new_items_do_not_restart_the_effect() = runComposeUiTest {
        val lazyListState = LazyListState()
        val queries = mutableListOf<Int?>()
        val onQueryChanged: (Int?) -> Unit = { queries.add(it) }
        var items by mutableStateOf(tiledItems(queryCount = 10))

        setContent {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier.height(100.dp),
            ) {
                items(items.size) { index ->
                    BasicText(
                        text = items[index].toString(),
                        modifier = Modifier.height(20.dp),
                    )
                }
            }
            lazyListState.PivotedTilingEffect(
                items = items,
                onQueryChanged = onQueryChanged,
            )
        }
        waitForIdle()
        val queriesBeforeNewItems = queries.toList()

        // New items re-run the effect's composable, but the query in view is unchanged
        items = tiledItems(queryCount = 11)
        waitForIdle()

        assertEquals(queriesBeforeNewItems, queries)
    }
}

private fun tiledItems(queryCount: Int) = buildTiledList<Int, Int> {
    (0 until queryCount).forEach { query ->
        addAll(query = query, items = (0 until 10).map { query * 10 + it })
    }
}
