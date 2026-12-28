@file:Suppress("unused", "UNUSED_PARAMETER")
package androidx.lifecycle

abstract class Lifecycle {
    enum class State { DESTROYED, INITIALIZED, CREATED, STARTED, RESUMED; fun isAtLeast(state: State) = this >= state }
    enum class Event { ON_CREATE, ON_START, ON_RESUME, ON_PAUSE, ON_STOP, ON_DESTROY, ON_ANY }
    val currentState: State get() = State.CREATED
    fun addObserver(observer: LifecycleObserver) {}
    fun removeObserver(observer: LifecycleObserver) {}
}
interface LifecycleObserver
interface LifecycleOwner { val lifecycle: Lifecycle }
fun interface LifecycleEventObserver : LifecycleObserver { fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) }
suspend fun Lifecycle.repeatOnLifecycle(state: Lifecycle.State, block: suspend kotlinx.coroutines.CoroutineScope.() -> Unit) {}
suspend fun LifecycleOwner.repeatOnLifecycle(state: Lifecycle.State, block: suspend kotlinx.coroutines.CoroutineScope.() -> Unit) {}
suspend fun <R> Lifecycle.withResumed(block: () -> R): R = block()
suspend fun <R> LifecycleOwner.withResumed(block: () -> R): R = block()
