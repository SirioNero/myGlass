#!/bin/bash
# get.sh: the jars that the bench wants, from Google's copy of Maven Central, or from Maven Central itself. Once: what is there is not asked again.
B=$(cd "$(dirname "$0")" && pwd)
take() { # take <folder> <group path> <version> <artifact>...
  d=$B/jars/$1; g=$2; v=$3; shift 3; mkdir -p "$d"
  for a in "$@"; do
    f=$d/$a-$v.jar; [ -s "$f" ] && continue
    for try in 1 2 3 4; do
      for m in https://maven-central.storage-download.googleapis.com/maven2 https://repo1.maven.org/maven2; do
        curl -sSf -o "$f.part" "$m/$g/$a/$v/$a-$v.jar" 2> /dev/null && mv "$f.part" "$f" && break 2
      done
      sleep $((try * 5))
    done
    [ -s "$f" ] || { rm -f "$f.part"; echo "NOT THERE: $g/$a/$v"; }
  done
}
K=org/jetbrains/kotlin; X=org/jetbrains/kotlinx; C=org/jetbrains/compose
take compiler $K 2.4.0 kotlin-compiler-embeddable kotlin-stdlib kotlin-script-runtime kotlin-daemon-embeddable
take compiler $K 1.6.10 kotlin-reflect
take compiler org/jetbrains 13.0 annotations
take compiler $X 1.8.0 kotlinx-coroutines-core-jvm
take plugins $K 2.4.0 kotlin-serialization-compiler-plugin-embeddable kotlin-compose-compiler-plugin-embeddable
take libs $K 2.4.0 kotlin-stdlib
take libs $X 1.11.0 kotlinx-serialization-core-jvm kotlinx-serialization-json-jvm
take libs $X 1.8.0 kotlinx-coroutines-core-jvm
take libs junit 4.13.2 junit
take libs org/hamcrest 1.3 hamcrest-core
take libs org/jetbrains 13.0 annotations
take compose $C/animation 1.6.2 animation-core-desktop animation-desktop
take compose $C/annotation-internal 1.8.0-alpha01 annotation-desktop
take compose $C/collection-internal 1.6.0-beta02 collection-desktop
take compose $C/foundation 1.6.2 foundation-desktop foundation-layout-desktop
take compose $C/runtime 1.6.2 runtime-desktop runtime-saveable-desktop
take compose $C/ui 1.6.2 ui-desktop ui-geometry-desktop ui-graphics-desktop ui-test-desktop ui-test-junit4-desktop ui-text-desktop ui-unit-desktop ui-util-desktop
take compose org/jetbrains/skiko 0.7.97 skiko-awt skiko-awt-runtime-linux-x64
take compose $X 0.23.2 atomicfu-jvm
take compose $X 1.8.0 kotlinx-coroutines-swing kotlinx-coroutines-test-jvm
take android org/robolectric 15-robolectric-12650502 android-all
ls "$B"/jars/*/*.jar | wc -l
