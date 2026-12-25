package io.github.sirionero.myglass

import io.github.sirionero.myglass.theme.GlassJson
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertTrue
import java.io.File

/**
 * What the versions that were published saved: each file written by the code of its version (0.1.0 saved as 0.1.1), with
 * something of everything that it let people make and choose; and the Home that the release Preview had each of them make,
 * from 0.3.0 on ("0.4.0-home"). After a Release its own are added: .claude/compiti/saved.sh writes them, and those below.
 */
internal fun published(): Map<String, String> =
    File("src/test/resources/settings").listFiles().orEmpty().associate { it.nameWithoutExtension to it.readText() }.also { assertTrue(it.size > 1) }

/** The same settings in the copy that each version made of them, "Everything in one file": from 0.4.0 on. */
internal fun copies(): Map<String, ByteArray> =
    File("src/test/resources/copies").listFiles().orEmpty().associate { it.nameWithoutExtension to it.readBytes() }.also { assertTrue(it.isNotEmpty()) }

/**
 * What each version read where its file says nothing, from 0.4.0 on: one of each thing that is saved, with nothing chosen,
 * as it is "said" in a file and as it is "read" from there, with a value in every field.
 */
internal fun unsaid(): Map<String, JsonObject> =
    File("src/test/resources/unsaid").listFiles().orEmpty().associate { it.nameWithoutExtension to GlassJson.parseToJsonElement(it.readText()).jsonObject }.also { assertTrue(it.isNotEmpty()) }
