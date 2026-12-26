package io.github.sirionero.myglass.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.widget.Taps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val SOURCE = "https://github.com/SirioNero/myGlass"

/** A license, whose whole text is in assets/licenses, and what comes under it. */
private enum class License(val label: String, val covers: Int) {
    App("AGPL-3.0", R.string.license_app),
    Typeface("OFL-1.1", R.string.license_typeface),
    Libraries("Apache-2.0", R.string.license_libraries),
}

/** Where the source is, and the licenses that must travel with the app. A page like the others, but for what scrolls in it. */
@Composable
fun LicensesScreen(close: () -> Unit) = CompositionLocalProvider(LocalUnder provides PageGround) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        BackHandler(onBack = close)
        val context = LocalContext.current
        var license by remember { mutableStateOf(License.App) }
        PageTop(stringResource(R.string.licenses), close)
        Block(modifier = Modifier.weight(1f).padding(horizontal = pageSide(PageGround)).padding(top = 14.dp, bottom = 16.dp)) {
            Line(stringResource(R.string.source_code), SOURCE) {
                Chip(stringResource(R.string.open), false) { Taps.run(context, "url:$SOURCE", emptyList()) { } }
            }
            // Of their apps, each under a license of its own: not one of those here.
            Say(stringResource(R.string.license_icons), Type.Small, LocalTheme.current.soft)
            Chips { for (one in License.entries) Chip(one.label, one == license, choice = true) { license = one } }
            Say(stringResource(license.covers), Type.Small, LocalTheme.current.soft)
            // Another text starts from its top.
            key(license) { LicenseText(license.label, Modifier.weight(1f)) }
        }
    }
}

/** Some of these texts are very long: a paragraph is laid out when it comes into sight. */
@Composable
private fun LicenseText(name: String, modifier: Modifier) {
    val assets = LocalContext.current.assets
    val text by produceState(emptyList<String>()) {
        value = withContext(Dispatchers.IO) { paragraphs(assets.open("licenses/$name.txt").bufferedReader().use { it.readText() }) }
    }
    LazyColumn(
        modifier.fillMaxWidth().fadeTop(12.dp, bottom = 24.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { items(text) { Say(it, Type.Small) } }
}
