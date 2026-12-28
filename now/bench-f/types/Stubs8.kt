@file:Suppress("unused", "UNUSED_PARAMETER")
package androidx.lifecycle.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.flow.StateFlow

val LocalLifecycleOwner = staticCompositionLocalOf<LifecycleOwner> { error("") }
interface LifecycleStopOrDisposeEffectResult
interface LifecyclePauseOrDisposeEffectResult
class LifecycleStartStopEffectScope(val lifecycle: Lifecycle) { fun onStopOrDispose(block: () -> Unit): LifecycleStopOrDisposeEffectResult = object : LifecycleStopOrDisposeEffectResult {} }
class LifecycleResumePauseEffectScope(val lifecycle: Lifecycle) { fun onPauseOrDispose(block: () -> Unit): LifecyclePauseOrDisposeEffectResult = object : LifecyclePauseOrDisposeEffectResult {} }
@Composable fun LifecycleStartEffect(key1: Any?, effects: LifecycleStartStopEffectScope.() -> LifecycleStopOrDisposeEffectResult) {}
@Composable fun LifecycleResumeEffect(key1: Any?, effects: LifecycleResumePauseEffectScope.() -> LifecyclePauseOrDisposeEffectResult) {}
@Composable fun LifecycleEventEffect(event: Lifecycle.Event, onEvent: () -> Unit) {}
@Composable fun <T> StateFlow<T>.collectAsStateWithLifecycle(): State<T> = error("")
