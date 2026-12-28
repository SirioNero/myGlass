@file:Suppress("unused", "UNUSED_PARAMETER")
package io.github.sirionero.myglass.home
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
fun LazyListState.requestScrollToItem(index: Int, by: Int = 0) {}
fun LazyGridState.requestScrollToItem(index: Int, by: Int = 0) {}
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun androidx.compose.foundation.pager.PagerState.requestScrollToPage(page: Int, by: Float = 0f) {}
val androidx.compose.ui.input.nestedscroll.NestedScrollSource.Companion.UserInput get() = Drag
