@file:Suppress("unused", "UNUSED_PARAMETER")
package androidx.activity.result.contract

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.result.ActivityResult
import androidx.activity.result.PickVisualMediaRequest

abstract class ActivityResultContract<I, O> {
    abstract fun createIntent(context: Context, input: I): Intent
    abstract fun parseResult(resultCode: Int, intent: Intent?): O
}
class ActivityResultContracts {
    open class Base<I, O> : ActivityResultContract<I, O>() {
        override fun createIntent(context: Context, input: I): Intent = Intent()
        override fun parseResult(resultCode: Int, intent: Intent?): O = error("")
    }
    open class PickVisualMedia : Base<PickVisualMediaRequest, Uri?>() { object ImageOnly }
    open class CreateDocument(type: String) : Base<String, Uri?>()
    open class OpenDocument : Base<Array<String>, Uri?>()
    open class GetContent : Base<String, Uri?>()
    open class RequestPermission : Base<String, Boolean>()
    open class StartActivityForResult : Base<Intent, ActivityResult>()
}
