@file:Suppress("unused", "UNUSED_PARAMETER")
package androidx.core.view
class WindowInsetsControllerCompat { var isAppearanceLightStatusBars = false; var isAppearanceLightNavigationBars = false }
object WindowCompat { fun getInsetsController(window: android.view.Window, view: android.view.View) = WindowInsetsControllerCompat() }
