@file:Suppress("unused", "UNUSED_PARAMETER")
package io.github.sirionero.myglass.search
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
fun LazyListState.requestScrollToItem(index: Int, by: Int = 0) {}
context(it: LazyItemScope)
fun Modifier.animateItem(a: FiniteAnimationSpec<Float>?, b: FiniteAnimationSpec<IntOffset>?, c: FiniteAnimationSpec<Float>?): Modifier = this
