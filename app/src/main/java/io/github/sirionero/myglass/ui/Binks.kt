package io.github.sirionero.myglass.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import io.github.sirionero.myglass.R

/**
 * Where a sake for Binks goes: the same as in the README, and in the other apps of the same author (myCar, Xonos and
 * Plancia). BinksTest checks both, and that the README has them as they are here.
 */
object Binks {
    /** A Bitcoin address, native SegWit. */
    const val BITCOIN = "bc1qu8q2sc5kuccjj3zpzzfpj85xn7szp73nae9xlx"

    /** A Lightning offer (BOLT12): it takes any amount, as many times as anybody likes. */
    const val LIGHTNING = "lno1pgqppmsrse80qf0aara4slvcjxrvu6j2rp5ftmjy4yntlsmsutpkvkt6878s8qcdajhkvvql4u7uzy3kprze6scetxlelt6zsez7cvr9gu8r5hv8qgp5lxfp2qmwy5p2373s6v2uk3qhf37j7jswy4attxwv4guvjpwwlygqx0zjdyg56psvp2dp85030cva49xwpu2kzy42jv4qemts386yhdfe8673xfvhmv20c9pqq96lxfjht0gmjwrsx6lesqazfguy0w8d4py64upykyrhc9tp950tqlhmvej3xqcnet5pqqedmqpphys3at8e8tsj4sm6p0ejgm0q6h3sn8ha7gl6vqhxcp6e2n2ehz3qq2afrj9kmuych7gdjwkr4uvq"

    /** The two ways, each with its sign, and what a wallet is asked to open: BIP 21 for Bitcoin, the scheme that Lightning wallets know for an offer. */
    enum class Way(val label: String, val glyph: Glyph, val value: String, val scheme: String, @StringRes val words: Int, @StringRes val noWallet: Int) {
        Bitcoin("Bitcoin", Glyph.Bottle, BITCOIN, "bitcoin", R.string.binks_bitcoin, R.string.binks_no_wallet_bitcoin),
        Lightning("Lightning", Glyph.Bolt, LIGHTNING, "lightning", R.string.binks_lightning, R.string.binks_no_wallet_lightning),
        ;

        val link: String get() = "$scheme:$value"
    }
}

/**
 * The last row of "More": why, then Bitcoin or Lightning, and the one chosen written out whole, to be selected, opened in a
 * wallet or copied. Where no app opens it, it is copied, and that is said. Of what is copied Android itself shows a
 * preview, as of what the search copies.
 */
@Composable
fun BinksFold() {
    val context = LocalContext.current
    val theme = LocalTheme.current
    var way by rememberSaveable { mutableStateOf(Binks.Way.Bitcoin) }
    // The way for which no wallet was found: said under it, and not under the other.
    var walletless by rememberSaveable { mutableStateOf<Binks.Way?>(null) }
    // How many times a touch has made it longer, the offer chosen or no wallet found: each time it comes whole into sight.
    // Not kept: the page that comes back isn't scrolled to it.
    var grown by remember { mutableIntStateOf(0) }
    Fold(stringResource(R.string.binks), news = grown.takeIf { it > 0 }) {
        Say(stringResource(R.string.binks_detail), Type.Small, theme.soft)
        Chips {
            for (one in Binks.Way.entries) Chip(one.label, one == way, glyph = one.glyph, choice = true) {
                way = one
                grown++
            }
        }
        Say(stringResource(way.words), Type.Small, theme.soft)
        // As long as it is: the offer has nearly four hundred letters, and they all count.
        SelectionContainer { Say(way.value, Type.Small.copy(fontFamily = FontFamily.Monospace)) }
        Chips {
            PillButton(stringResource(R.string.binks_open), main = true) {
                if (context.openWallet(way)) {
                    walletless = null
                } else {
                    context.copy(way.value)
                    walletless = way
                    grown++
                }
            }
            Chip(stringResource(R.string.binks_copy), false, glyph = Glyph.Copy) { context.copy(way.value) }
        }
        if (walletless == way) Say(stringResource(way.noWallet), Type.Small, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

/** False when no app on the phone opens it, or Android doesn't let it be opened. */
private fun Context.openWallet(way: Binks.Way): Boolean =
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(way.link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

private fun Context.copy(text: String) = getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(null, text))
