@file:Suppress("unused", "UNUSED_PARAMETER")
package androidx.compose.ui.graphics.layer
import androidx.compose.ui.graphics.drawscope.DrawScope
class GraphicsLayer { fun record(size: androidx.compose.ui.unit.IntSize = androidx.compose.ui.unit.IntSize.Zero, block: DrawScope.() -> Unit) {} }
fun DrawScope.drawLayer(layer: GraphicsLayer) {}
