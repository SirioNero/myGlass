package io.github.sirionero.myglass.ui

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.widget.WidgetSpec

/** Themes and widgets travel as text: a file, a message, the clipboard. Nothing goes over the network. */
object Exchange {
    private const val LONGEST = 200_000

    fun share(context: Context, title: String, text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text).putExtra(Intent.EXTRA_TITLE, title)
        runCatching { context.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun clipboard(context: Context): String? =
        context.getSystemService(ClipboardManager::class.java).primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()

    fun read(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.openInputStream(uri)?.use { it.readNBytes(LONGEST + 1).decodeToString() }
    }.getOrNull()

    /** Null when the text is not a widget. */
    fun widget(text: String?): WidgetSpec? = json(text)?.let { runCatching { GlassJson.decodeFromString<WidgetSpec>(it) }.getOrNull() }?.takeIf { it.parts.isNotEmpty() }?.safe()

    /** Null when the text is not a theme that can be used. */
    fun theme(text: String?): GlassTheme? = json(text)?.let { runCatching { GlassJson.decodeFromString<GlassTheme>(it) }.getOrNull() }?.takeIf { it.problem() == null }

    /** What is between the first and the last brace: a message may have words around the file. */
    private fun json(text: String?): String? {
        if (text == null || text.length > LONGEST) return null
        val from = text.indexOf('{')
        val to = text.lastIndexOf('}')
        return if (from < 0 || to <= from) null else text.substring(from, to + 1)
    }
}

@Composable
fun rememberFilePicker(read: (String?) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) read(Exchange.read(context, uri)) }
    return { runCatching { launcher.launch(arrayOf("application/json", "text/*", "application/octet-stream")) } }
}
