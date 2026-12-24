package io.github.sirionero.myglass

import org.junit.Assert.assertTrue
import java.io.File

/**
 * What the versions that were published saved: each file written by the code of its version (0.1.0 saved as 0.1.1), with
 * something of everything that it let people make and choose.
 */
internal fun published(): Map<String, String> =
    File("src/test/resources/settings").listFiles().orEmpty().associate { it.nameWithoutExtension to it.readText() }.also { assertTrue(it.size > 1) }
