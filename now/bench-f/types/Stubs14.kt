@file:Suppress("unused", "UNUSED_PARAMETER")
package androidx.compose.ui.graphics
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.geometry.Rect
fun android.graphics.Bitmap.asImageBitmap(): ImageBitmap = error("")
val Canvas.nativeCanvas: android.graphics.Canvas get() = error("")
fun Rect.toAndroidRectF(): android.graphics.RectF = error("")
@Composable fun rememberGraphicsLayer(): GraphicsLayer = error("")
