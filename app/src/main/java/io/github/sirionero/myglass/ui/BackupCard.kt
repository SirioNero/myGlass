package io.github.sirionero.myglass.ui

import android.content.Context
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.sirionero.myglass.Backup
import io.github.sirionero.myglass.BuildConfig
import io.github.sirionero.myglass.Here
import io.github.sirionero.myglass.MyGlass
import io.github.sirionero.myglass.NoBackup
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.missing
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.over
import io.github.sirionero.myglass.pinsLost
import io.github.sirionero.myglass.readBackup
import io.github.sirionero.myglass.search.Choices
import io.github.sirionero.myglass.search.Search
import io.github.sirionero.myglass.search.search
import io.github.sirionero.myglass.unpack
import io.github.sirionero.myglass.writeBackup
import io.github.sirionero.myglass.writeWhole
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.text.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.util.Date

/** A sentence of what is said here of the last thing done: its words, and the number in them where they have one. */
private class Said(val words: Int, val count: Int? = null)

/**
 * How much of a copy isn't here: of its [apps], and of what an app had put on its Home, a site or a contact, that only
 * that app can make again ([pins]); or that Android could not be [asked] for, when myGlass is not the Home of the phone.
 */
private data class Lost(val apps: Int, val pins: Int, val asked: Boolean)

/** Everything the user made and chose: out to one file, and back in from one, after asking. */
@Composable
fun BackupFold(dark: Boolean) {
    val app = LocalContext.current.myGlass
    val theme = LocalTheme.current
    val onScreen by rememberUpdatedState(theme.look)
    val scope = rememberCoroutineScope()
    // What came of the last thing done here, and a copy that was read and waits for a yes.
    var said by remember { mutableStateOf<List<Said>?>(null) }
    var copy by remember { mutableStateOf<Backup?>(null) }
    // What of it isn't here, known before anything is asked, and again when an app is installed meanwhile. In one count:
    // a row that came after the question would push its buttons under Android's bar.
    val installed by app.apps.all.collectAsState()
    val missing by produceState<Lost?>(null, copy, installed) {
        value = copy?.let { read ->
            val here = app.here()
            Lost(read.missing(here), read.pinsLost(here), app.asksAndroid())
        }
    }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ZIP)) { uri ->
        if (uri != null) scope.launch { said = listOf(Said(if (app.saveAll(uri)) R.string.backup_saved else R.string.backup_not_saved)) }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            app.readAll(uri).onSuccess { copy = it }.onFailure { said = listOf(Said(if ((it as? NoBackup)?.newer == true) R.string.backup_newer else R.string.backup_unreadable)) }
        }
    }

    Fold(stringResource(R.string.backup), news = copy.takeIf { missing != null } ?: said) {
        Say(stringResource(R.string.backup_detail), Type.Small, theme.soft)
        val read = copy
        val lost = missing
        if (read == null || lost == null) {
            Chips {
                Chip(stringResource(R.string.export_all), false, glyph = Glyph.Share) {
                    said = null
                    runCatching { save.launch("myGlass-${LocalDate.now()}.zip") }
                }
                Chip(stringResource(R.string.import_all), false, glyph = Glyph.Down) {
                    said = null
                    runCatching { open.launch(arrayOf(ZIP, "application/x-zip-compressed", "application/octet-stream")) }
                }
            }
        } else {
            val made = DateFormat.getDateTimeInstance(DateFormat.LONG, DateFormat.SHORT, LocalConfiguration.current.locales[0]).format(Date.from(read.made))
            Line(stringResource(R.string.backup_of, made), stringResource(R.string.backup_replaces))
            if (lost.apps > 0) Say(stringResource(R.string.backup_missing, lost.apps), Type.Small, theme.soft)
            if (lost.pins > 0) Say(stringResource(if (lost.asked) R.string.backup_pins else R.string.backup_pins_unasked, lost.pins), Type.Small, theme.soft)
            Chips {
                PillButton(stringResource(R.string.cancel)) {
                    copy = null
                    scope.launch(Dispatchers.IO) { read.folder.deleteRecursively() }
                }
                PillButton(stringResource(R.string.replace), main = true) {
                    copy = null
                    scope.launch {
                        val how = app.putBack(read)
                        // The theme of the copy comes on screen later, with its wallpaper, and adds rows to the cards above
                        // this one: said before, the answer would be pushed out of sight. In the end it is said anyway.
                        withTimeoutOrNull(10_000) {
                            snapshotFlow { onScreen }.first { look -> app.store.settings.value.let { it.shows(look, app.themes(it), dark) } }
                        }
                        said = how
                    }
                }
            }
        }
        said?.let { all ->
            val words = all.map { if (it.count != null) stringResource(it.words, it.count) else stringResource(it.words) }
            Say(words.joinToString(" "), Type.Small, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
    }
}

private const val ZIP = "application/zip"

/** What the search looks for, once it was read and after all that was asked of it: it takes one change at a time. */
private suspend fun Search.chosen(): Choices = CompletableDeferred<Choices>().also { now -> choices.change { it.also(now::complete) } }.await()

/**
 * False when the file couldn't be written, or not all of it. Then the one that Android made for it isn't left there,
 * where it would look like a good one: but never is one deleted that had something in it, a copy of another day.
 */
private suspend fun MyGlass.saveAll(to: Uri): Boolean = withContext(Dispatchers.IO) {
    val new = size(to) == 0L
    runCatching {
        val settings = store.settings.value
        val looked = search.chosen()
        // Also over a longer file, of which nothing must be left at the end.
        writeWhole(File(cacheDir, "copy.zip"), { checkNotNull(contentResolver.openOutputStream(to, "wt")) }) {
            writeBackup(it, settings, looked, BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME, Instant.now(), number(Process.myUserHandle()), ::photo)
        }
    }.onFailure {
        Log.w("myGlass", "The copy can't be saved: ${it.javaClass.simpleName}")
        if (new) runCatching { DocumentsContract.deleteDocument(contentResolver, to) }
    }.isSuccess
}

/** How much there is in a file, or null when whoever keeps it doesn't say. */
private fun Context.size(file: Uri): Long? = runCatching {
    contentResolver.query(file, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else null }
}.getOrNull()

/** The number of a profile, as the keys of the apps have it. */
private fun Context.number(profile: UserHandle): String = getSystemService(UserManager::class.java).getSerialNumberForUser(profile).toString()

/** What there is for the Home of a copy now, on this phone and for this user of it. */
private suspend fun MyGlass.here(): Here = withContext(Dispatchers.Default) {
    val own = number(Process.myUserHandle())
    // The closed ones too, such as a work profile that is paused.
    val profiles = runCatching { getSystemService(LauncherApps::class.java).profiles.map(::number) }.getOrDefault(emptyList())
    Here(own, profiles.toSet() + own, apps.all.value.orEmpty().mapTo(HashSet()) { it.key }, guests.offers().mapTo(HashSet()) { it.key }, apps.pins.here())
}

/**
 * Whether Android says which shortcuts it has for this Home: it does only when myGlass is the Home of the phone. When
 * it doesn't, those of a copy that are not kept here already can't be put back, and it is not known that they are gone.
 */
private suspend fun MyGlass.asksAndroid(): Boolean = withContext(Dispatchers.Default) { apps.pins.hosts() }

private suspend fun MyGlass.readAll(from: Uri): Result<Backup> = withContext(Dispatchers.IO) {
    // Of what went wrong the log has the kind alone: its own words come with a piece of the file, where there are names.
    runCatching {
        checkNotNull(contentResolver.openInputStream(from)).use { readBackup(it, File(cacheDir, "copy"), BuildConfig.VERSION_CODE) }
    }.onFailure { Log.w("myGlass", "The copy can't be read: ${it.javaClass.simpleName}") }
}

/**
 * Makes everything as it is in a copy, whatever the user does meanwhile, and gives what is to be said of it. When its
 * photos can't be kept, nothing has changed.
 */
private suspend fun MyGlass.putBack(copy: Backup): List<Said> = withContext(NonCancellable) {
    if (!withContext(Dispatchers.IO) { copy.unpack(::photo) }) return@withContext listOf(Said(R.string.backup_unreadable))
    val here = here()
    store.change { now -> copy.over(now, here) }
    copy.search?.let { new ->
        search.choices.change { new }
        // When this one is answered, that one is saved.
        search.chosen()
    }
    withContext(Dispatchers.IO) { store.flush() }
    // Android may not have the widgets of other apps that the copy names, or has them for a Home that is gone.
    withContext(Dispatchers.Main) { guests.check() }
    val waiting = store.settings.value.home.tiles.any { it.guest?.bound == false && it.guest.provider in here.widgets }
    val unbrought = copy.pinsLost(here)
    listOfNotNull(
        when {
            copy.missing(here) > 0 -> Said(R.string.backup_back_without)
            // Not all of it, when the next thing said is what of it didn't come.
            unbrought > 0 -> Said(R.string.backup_done)
            else -> Said(R.string.backup_back)
        },
        Said(R.string.backup_widgets).takeIf { waiting },
        Said(if (asksAndroid()) R.string.backup_pins_again else R.string.backup_pins_again_unasked, unbrought).takeIf { unbrought > 0 },
    )
}
