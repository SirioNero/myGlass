#!/bin/bash
# saved.sh v0.5.0 [folder]: what a published version saves, written by its own code, for the tests of the versions after it.
# After each Release, on a branch of its own. It writes in app/src/test/resources, or in the folder:
#   settings/0.5.0.json       everything that the version saves, each thing with a value that isn't the one it starts with
#   copies/0.5.0.zip          the same settings, in the copy that the version makes of them ("Everything in one file")
#   unsaid/0.5.0.json         what the version reads where a file says nothing
#   settings/0.5.0-home.json  the Home that the release Preview had the version make: first, once the Release is out, the
#                             group "published" is run on main (.claude/note/prove.md, "Quando esce una Release")
# When the version saves something that the one before it didn't, it writes nothing and says what: each of those gets its
# value in Saved.kt, here beside, and it is run again. The tests read whatever is in those folders.
# It takes the plain Kotlin of the version with a few stand-ins, as the Maven of Google can't be reached from a session of
# Claude: nothing of Android is compiled. A minute or two, with Java 21 and Gradle.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=$(git -C "$here" rev-parse --show-toplevel)
tag=$1
version=${tag#v}
to=$(realpath -m "${2:-$root/app/src/test/resources}")
dir=$(mktemp -d)
trap 'rm -rf "$dir"' EXIT

mkdir -p "$dir/tag" "$dir/src/main/kotlin"
git -C "$root" archive "$tag" app/src/main gradle | tar -x -C "$dir/tag"
code=$dir/tag/app/src/main/java/io/github/sirionero/myglass
cp "$here/Saved.kt" "$dir/src/main/kotlin/"
# What is saved, and what that calls. When the compiler doesn't know a name, the file that has it goes here, or its stand-in below.
(cd "$code" && cp --parents -t "$dir/src/main/kotlin" Settings.kt ReadSettings.kt Backup.kt apps/{Follow,Pin}.kt glass/{Cover,Lay}.kt guest/Guest.kt \
    home/{Fit,Folder,HomeLayout,Shape}.kt search/{AppKind,Choices,Groups,Meanings,Names}.kt theme/*.kt widget/WidgetSpec.kt)

stand_in() { { echo "package $1"; cat; } > "$dir/src/main/kotlin/$1.kt"; }
stand_in android.content <<'KT'
abstract class Context { abstract val filesDir: java.io.File }
KT
stand_in android.util <<'KT'
class AtomicFile(val baseFile: java.io.File) {
    fun readFully() = baseFile.readBytes()
    fun startWrite() = baseFile.outputStream()
    fun finishWrite(out: java.io.FileOutputStream) = out.close()
    fun failWrite(out: java.io.FileOutputStream) = out.close()
}
object Log { fun w(tag: String, text: String) = 0 }
KT
stand_in androidx.compose.runtime <<'KT'
import kotlin.reflect.KProperty
class State<T>(var value: T)
fun <T> mutableStateOf(value: T) = State(value)
operator fun <T> State<T>.getValue(of: Any?, property: KProperty<*>): T = value
operator fun <T> State<T>.setValue(of: Any?, property: KProperty<*>, to: T) { value = to }
KT
stand_in androidx.compose.ui.geometry <<'KT'
data class Offset(val x: Float, val y: Float) {
    operator fun plus(other: Offset) = Offset(x + other.x, y + other.y)
    operator fun minus(other: Offset) = Offset(x - other.x, y - other.y)
    operator fun div(by: Float) = Offset(x / by, y / by)
}
data class Size(val width: Float, val height: Float)
data class Rect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    constructor(at: Offset, size: Size) : this(at.x, at.y, at.x + size.width, at.y + size.height)
    val width get() = right - left
    val height get() = bottom - top
    val topLeft get() = Offset(left, top)
    val center get() = Offset(left + width / 2, top + height / 2)
}
KT
# home/Landing.kt measures with Compose: here only what it calls things.
stand_in io.github.sirionero.myglass.home <<'KT'
sealed interface Origin { data object Page : Origin; data object Dock : Origin; data object Menu : Origin; data class In(val folder: String) : Origin }
sealed interface Landing { data class On(val spot: Spot) : Landing; data class InDock(val at: Int) : Landing; data class Into(val id: String) : Landing }
KT
# search/Days.kt reads the events too: here nobody types a day. Of what the search keeps and of the notes (0.9.0) only what is chosen at first,
# and how words are counted.
stand_in io.github.sirionero.myglass.search < <(
    echo 'fun whenIn(typed: String): Any? = null'
    grep -hs '^internal const val \(KEEP_FIRST\|RECENT_FIRST\) =\|^internal fun threeWords(' "$code"/search/{Recall,Jot}.kt
)
# And the shapes of the icons, without what draws them; and what a dot can say, without where it is on each of them.
stand_in io.github.sirionero.myglass.apps < <(
    printf 'import kotlinx.serialization.*\n@Serializable enum class IconShape {\n'
    sed -n '/^enum class IconShape/,/^}/s/^ *\(@SerialName("[^"]*") [A-Za-z]*\).*/    \1,/p' "$code/apps/IconArt.kt"
    printf '}\n@Serializable '
    sed -n '/^enum class Dots/,/^}/p' "$code/apps/Dot.kt"
)

of() { sed -n "s/^$1 = \"\(.*\)\"/\1/p" "$dir/tag/gradle/libs.versions.toml"; }
cat > "$dir/settings.gradle.kts" <<'KT'
// Google's copy of Maven Central first, as in .github/build.sh.
pluginManagement { repositories { maven("https://maven-central.storage-download.googleapis.com/maven2/"); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { maven("https://maven-central.storage-download.googleapis.com/maven2/"); mavenCentral() } }
rootProject.name = "saved"
KT
cat > "$dir/build.gradle.kts" <<KT
plugins { kotlin("jvm") version "$(of kotlin)"; kotlin("plugin.serialization") version "$(of kotlin)"; application }
dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:$(of serialization)")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.0")
}
kotlin { compilerOptions { suppressWarnings = true } }
application { mainClass = "io.github.sirionero.myglass.SavedKt" }
KT
gradle=$(command -v gradle || echo "$root/gradlew")
"$gradle" -q --no-daemon -Pkotlin.compiler.execution.strategy=in-process -p "$dir" installDist
"$dir/build/install/saved/bin/saved" "$version" "$dir/tag/app/src/main/assets/widgets" "$to"

git -C "$root" fetch -q origin ci/preview-main
home=FETCH_HEAD:published-settings-before.json
# The group "published-photo" begins from that version too, and without the other one there is not this file.
if git -C "$root" cat-file -e "$home" 2> /dev/null && [[ $(git -C "$root" show FETCH_HEAD:checks.txt) == *"From $tag "* ]]; then
    git -C "$root" show "$home" > "$to/settings/$version-home.json"
    echo "$to/settings/$version-home.json: as the Preview left it"
else
    echo "No $version-home.json: the last Preview of main has no Home made with $tag. Its group \"published\" first, then this again."
fi
