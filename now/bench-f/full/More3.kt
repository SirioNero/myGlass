@file:Suppress("unused", "UNUSED_PARAMETER")
package androidx.compose.ui
class FrameRateCategory { companion object { val High = FrameRateCategory(); val Normal = FrameRateCategory(); val Default = FrameRateCategory() } }
fun Modifier.preferredFrameRate(rate: Float): Modifier = this
fun Modifier.preferredFrameRate(rate: FrameRateCategory): Modifier = this
fun Modifier.sensitiveContent(is_: Boolean = true): Modifier = this
