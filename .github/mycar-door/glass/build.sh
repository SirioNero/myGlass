#!/bin/bash
# The app that plays myGlass, without Gradle: two files and the tools of Android that the runner has.
#   build.sh <out.apk> <package> <keystore> <password file>
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
out=$1; package=$2; store=$3; pass=$4
tools=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)
jar=$(ls -d "$ANDROID_HOME"/platforms/android-3[5-9]* | sort -V | tail -1)/android.jar
work=$(mktemp -d)
"$tools/aapt2" link -o "$work/base.apk" --manifest "$here/AndroidManifest.xml" -I "$jar" --rename-manifest-package "$package" --min-sdk-version 31 --target-sdk-version 35
mkdir "$work/classes"
javac -nowarn -source 17 -target 17 -cp "$jar" -d "$work/classes" "$here"/src/glass/*.java
"$tools/d8" --release --min-api 31 --lib "$jar" --output "$work" $(find "$work/classes" -name '*.class')
(cd "$work" && zip -q -j base.apk classes.dex)
"$tools/zipalign" -f 4 "$work/base.apk" "$work/aligned.apk"
"$tools/apksigner" sign --ks "$store" --ks-pass "file:$pass" --key-pass "file:$pass" --out "$out" "$work/aligned.apk"
echo "$(basename "$out"): $package, $(stat -c %s "$out") bytes"
