@file:Suppress("unused", "UNUSED_PARAMETER")
package androidx.compose.ui.platform

import android.content.Context
import android.content.res.Configuration
import android.view.View
import android.view.inputmethod.InputConnection
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

val LocalContext = staticCompositionLocalOf<Context> { error("") }
val LocalConfiguration = staticCompositionLocalOf<Configuration> { error("") }
val LocalView = staticCompositionLocalOf<View> { error("") }
interface PlatformTextInputMethodRequest { fun createInputConnection(outAttributes: android.view.inputmethod.EditorInfo): InputConnection }
interface PlatformTextInputSession { suspend fun startInputMethod(request: PlatformTextInputMethodRequest): Nothing }
fun interface PlatformTextInputInterceptor { suspend fun interceptStartInputMethod(request: PlatformTextInputMethodRequest, nextHandler: PlatformTextInputSession): Nothing }
@Composable fun InterceptPlatformTextInput(interceptor: PlatformTextInputInterceptor, content: @Composable () -> Unit) = content()
