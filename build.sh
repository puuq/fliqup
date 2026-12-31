#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
bt=${BUILD_TOOLS:-$sdk/build-tools/35.0.0}
android=${ANDROID_JAR:-$sdk/platforms/android-35/android.jar}
export PATH="${JAVA_HOME:+$JAVA_HOME/bin:}$bt:$PATH"
mkdir -p build
work=$(mktemp -d build/run.XXXXXXXX)
trap 'rm -rf "$work"' EXIT
javac -d "$work/test" src/Deck.java src/PreviewSize.java tests/DeckTest.java
java -ea -cp "$work/test" com.quupstudios.fliqup.DeckTest
aapt2 compile --dir res -o "$work/res.zip"
aapt2 link --java "$work" -I "$android" --manifest AndroidManifest.xml -o "$work/app.apk" "$work/res.zip"
javac -encoding UTF-8 --release 8 -classpath "$android" -d "$work/classes" src/*.java "$work/com/quupstudios/fliqup/R.java"
jar cf "$work/app.jar" -C "$work/classes" .
d8 --lib "$android" --min-api 30 --output "$work" "$work/app.jar"
(cd "$work" && zip -q app.apk classes.dex)
zipalign -f 4 "$work/app.apk" "$work/aligned.apk"
if [[ -n "${FLIQUP_KEYSTORE:-}" ]]; then
    : "${FLIQUP_PASSWORD_FILE:?Set the path to your signing password file}"
    key=$FLIQUP_KEYSTORE
    password="file:$FLIQUP_PASSWORD_FILE"
    apk=build/Fliqup.apk
else
    key=build/debug.jks
    password=pass:android
    apk=build/Fliqup-debug.apk
    if [[ ! -f "$key" ]]; then
        keytool -genkeypair -keystore "$key" -storepass android -keypass android -alias debug -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Fliqup Debug"
    fi
fi
apksigner sign --ks "$key" --ks-pass "$password" --out "$apk" "$work/aligned.apk"
apksigner verify "$apk"
echo "Verified $apk"
