package io.github.sirionero.myglass.search

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type

/**
 * Two letters on a colour of the theme of its own, for who has no photo: always the same for the same [key], as a photo is.
 * The disc is that colour, light; the letters are of it, as dark or as light as it takes for them to be read there. Where the
 * name has no letters, the [mark] of what it is.
 */
@Composable
internal fun TintedInitials(name: String, key: String, mark: Mark) {
    val theme = LocalTheme.current
    val letters = remember(name) { initials(name) }
    val tint = remember(key, theme.look) { tintOf(colourFor(key, theme.palette.map { it.toArgb() }), theme.look.floating) }
    // As the circle, and as the marks, they are as large whatever the letters of the phone are: two wide ones would be cut.
    val size = with(LocalDensity.current) { Type.Body.fontSize.value.dp.toSp() }
    Box(Modifier.size(MARK).background(Color(tint.disc), CircleShape), Alignment.Center) {
        if (letters.isEmpty()) MarkIcon(mark, Color(tint.letters)) else Say(letters, Type.Body.copy(fontSize = size), Color(tint.letters), lines = 1)
    }
}

/** The photo of somebody of the address book, with its thin ring, as soon as it is there; until then, and without one, their letters. */
@Composable
internal fun ContactFace(people: People, person: Person) {
    val face by produceState(people.faceNow(person)?.asImageBitmap(), person) { if (value == null) value = people.face(person)?.asImageBitmap() }
    val image = face
    if (image == null) {
        TintedInitials(person.name, person.key, Mark.Person)
    } else {
        Image(
            image, null,
            Modifier.size(MARK).clip(CircleShape).border(1.dp, LocalTheme.current.ink.copy(alpha = 0.12f), CircleShape),
            contentScale = ContentScale.Crop,
        )
    }
}
