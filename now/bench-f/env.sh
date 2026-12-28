J=@S@/now/bench-f
j() { ls $J/jars/$1/*.jar | tr '\n' ':'; }
COMPILER=$(j compiler); LIBS=$(j libs); CLIBS=$(j compose)$LIBS
SER=$(ls $J/jars/plugins/kotlin-serialization-*.jar); CPLUGIN=$(ls $J/jars/plugins/kotlin-compose-*.jar); AALL=$(ls $J/jars/android/*.jar)
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
OPTS="-no-stdlib -no-reflect -jvm-target 21 -opt-in=androidx.compose.ui.ExperimentalComposeUiApi -opt-in=androidx.compose.foundation.ExperimentalFoundationApi -opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi -opt-in=androidx.compose.animation.ExperimentalAnimationApi"
kca() { out=$1; shift; java -Xmx5g -cp "$COMPILER" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler $OPTS -Xplugin="$SER" -Xplugin="$CPLUGIN" -cp "$CLIBS:$AALL" -d "$out" "$@"; }
