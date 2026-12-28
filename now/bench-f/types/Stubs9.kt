@file:Suppress("unused", "UNUSED_PARAMETER")
package androidx.core.graphics

import android.graphics.Bitmap
import android.graphics.Canvas

fun createBitmap(width: Int, height: Int, config: Bitmap.Config = Bitmap.Config.ARGB_8888): Bitmap = Bitmap.createBitmap(width, height, config)!!
inline fun Canvas.withTranslation(x: Float = 0f, y: Float = 0f, block: Canvas.() -> Unit) = block()
