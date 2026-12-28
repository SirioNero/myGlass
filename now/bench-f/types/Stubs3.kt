@file:Suppress("unused", "UNUSED_PARAMETER")
package androidx.activity

import android.app.Activity
import android.content.Intent
import androidx.core.app.OnNewIntentProvider
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner

open class ComponentActivity : Activity(), LifecycleOwner, OnNewIntentProvider {
    override val lifecycle: Lifecycle = object : Lifecycle() {}
    public override fun onCreate(savedInstanceState: android.os.Bundle?) {}
    public override fun onNewIntent(intent: Intent) {}
    public override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {}
    override fun addOnNewIntentListener(listener: Consumer<Intent>) {}
    override fun removeOnNewIntentListener(listener: Consumer<Intent>) {}
}
class SystemBarStyle { companion object { fun auto(a: Int, b: Int, c: Any = 0) = SystemBarStyle(); fun dark(a: Int) = SystemBarStyle(); fun light(a: Int, b: Int) = SystemBarStyle() } }
fun ComponentActivity.enableEdgeToEdge(statusBarStyle: SystemBarStyle = SystemBarStyle(), navigationBarStyle: SystemBarStyle = SystemBarStyle()) {}
