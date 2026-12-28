#!/usr/bin/env bash
# build_apks.sh <out>: the three small test apps, made without Gradle with the SDK of the runner (javac, d8, aapt2,
# apksigner), signed with a key made here and thrown away.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
out=$1
sdk=${ANDROID_HOME:-$ANDROID_SDK_ROOT}
# The newest that is not a preview: "android-37.2-beta3" is one.
platform=$(ls -d "$sdk"/platforms/android-[0-9]* | grep -E '/android-[0-9]+(\.[0-9]+)?$' | sort -V | tail -1)
tools=$(ls -d "$sdk"/build-tools/[0-9]* | grep -E '/[0-9.]+$' | sort -V | tail -1)
target=$(basename "$platform" | sed 's/^android-\([0-9]*\).*/\1/')
jar=$platform/android.jar
echo "platform $platform (target $target), build-tools $tools"
work=$(mktemp -d)
mkdir -p "$work/classes" "$out"
javac --release 11 -cp "$jar" -d "$work/classes" "$here"/apps/src/voicetry/*.java
"$tools/d8" --min-api 33 --lib "$jar" --output "$work" $(find "$work/classes" -name '*.class')
keytool -genkeypair -keystore "$work/key.jks" -storepass voicetry -keypass voicetry -alias key -keyalg RSA -keysize 2048 \
    -validity 3 -dname CN=voicetry -noprompt 2> /dev/null
for app in client bare ears; do
    "$tools/aapt2" link -o "$work/$app.apk" -I "$jar" --manifest "$here/apps/$app/AndroidManifest.xml" \
        --min-sdk-version 33 --target-sdk-version "$target"
    (cd "$work" && zip -q -j "$app.apk" classes.dex)
    "$tools/zipalign" -f 4 "$work/$app.apk" "$work/$app.aligned.apk"
    "$tools/apksigner" sign --ks "$work/key.jks" --ks-pass pass:voicetry --out "$out/voicetry-$app.apk" "$work/$app.aligned.apk"
    echo "voicetry-$app.apk: $(stat -c %s "$out/voicetry-$app.apk") bytes"
    "$tools/aapt2" dump badging "$out/voicetry-$app.apk" | grep -E "^(package|uses-permission|sdkVersion|targetSdkVersion)"
done
