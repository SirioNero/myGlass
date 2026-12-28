#!/bin/bash
exec 9>@S@/now/bench.lock; flock 9 # one compiler at a time: the machine has four cores for everybody
# full.sh <tree> [Test...]: the whole app compiled against the stubs, and its tests (all of them, or these)
J=@S@/now/bench-f; . $J/env.sh
R=$1; shift; S=$J/full/src; O=$J/full/out; rm -rf $S $O; mkdir -p $S $O
cp -r $R/app/src/main/java $S/main; cp -r $R/app/src/test/java $S/test; cp $J/types/Stubs*.kt $J/full/More*.kt $S/
python3 $J/types/gen_r.py $R $S/R.kt > /dev/null
M=$S/main/io/github/sirionero/myglass
sed -i 's/beyondViewportPageCount/beyondBoundsPageCount/' $M/home/HomeScreen.kt $M/ui/WelcomeScreen.kt
sed -i 's/interactionSource = null/interactionSource = androidx.compose.foundation.interaction.MutableInteractionSource()/; s/clickable(null, /clickable(androidx.compose.foundation.interaction.MutableInteractionSource(), /; s/toggleable(\(.*\), null, /toggleable(\1, androidx.compose.foundation.interaction.MutableInteractionSource(), /; s/selectable(\(.*\), null, /selectable(\1, androidx.compose.foundation.interaction.MutableInteractionSource(), /' $M/ui/WelcomeScreen.kt
sed -i 's/autoCorrectEnabled/autoCorrect/' $M/home/Library.kt $M/ui/*.kt $M/widget/Editor.kt
sed -i 's/override fun onUserConfigChanged/fun onUserConfigChanged/' $M/apps/Apps.kt
sed -i 's/getLauncherUserInfo(user)?.userConfig?.getBoolean(LauncherUserInfo.PRIVATE_SPACE_ENTRYPOINT_HIDDEN)/true/' $M/apps/PrivateSpace.kt
sed -i 's/ShaderBrush(now)/object : ShaderBrush() { override fun createShader(size: androidx.compose.ui.geometry.Size): androidx.compose.ui.graphics.Shader = error("") }/' $M/home/TileMenu.kt
sed -i 's/ShaderBrush(back.sharpShader)/object : ShaderBrush() { override fun createShader(size: androidx.compose.ui.geometry.Size): androidx.compose.ui.graphics.Shader = error("") }/' $M/home/HomeSketch.kt
sed -i 's/Build.VERSION_CODES.BAKLAVA) hasArrSupport()/36) false/' $M/ui/Rates.kt
sed -i 's/^interface PlatformTextInputMethodRequest/fun interface PlatformTextInputMethodRequest/' $S/Stubs*.kt
OPTS="$OPTS -Xnullability-annotations=@android.annotation:ignore -Xcontext-parameters -opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi"
kca $O $(find $S -name "*.kt" ! -path "*/test/*") > $J/full/main.log 2>&1
if grep -q "error:" $J/full/main.log; then grep "error:" $J/full/main.log | sed 's/.*myglass\///' | head -40; exit 1; fi
P=$O-test; rm -rf $P; mkdir -p $P
rm -f $S/test/io/github/sirionero/myglass/SheetTest.kt $S/test/io/github/sirionero/myglass/OpeningTest.kt; sed -i 's/ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE/4/' $S/test/io/github/sirionero/myglass/NoticesTest.kt
java -Xmx5g -cp "$COMPILER" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler $OPTS -Xplugin="$SER" -Xplugin="$CPLUGIN" -Xfriend-paths=$O -cp "$O:$CLIBS:$AALL" -d $P $(find $S/test -name "*.kt") > $J/full/test.log 2>&1
if grep -q "error:" $J/full/test.log; then grep "error:" $J/full/test.log | sed 's/.*myglass\///' | head -40; exit 1; fi
cd $R/app
T="$*"; [ -z "$T" ] && T=$(ls src/test/java/io/github/sirionero/myglass | sed 's/\.kt//')
# Two halves at once, one class each in turn: they don't depend on each other.
half() { java -Xmx2g -cp "$P:$O:$CLIBS:$AALL" org.junit.runner.JUnitCore $(n=0; for t in $T; do [ -f $P/io/github/sirionero/myglass/$t.class ] || continue; [ $((n % 2)) = $1 ] && echo io.github.sirionero.myglass.$t; n=$((n+1)); done) 2>&1 | grep -v "^Picked\|^\s*at \(org.junit\|java.base\|jdk\.\|sun\.\)" | head -${LINES_MOST:-150}; }
half 0 > $J/full/half-0.txt & half 1 > $J/full/half-1.txt; wait
cat $J/full/half-0.txt $J/full/half-1.txt
