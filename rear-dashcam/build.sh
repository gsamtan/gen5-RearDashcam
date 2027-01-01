#!/bin/sh
# HMG-API's build-mod.sh runs this: build.sh <out dir>, with ANDROID_JAR, D8, BT and NDK set.
# Makes dashcam.jar, libdashcam.so, dashcam-overlay and app/Dashcam.apk, as the original's build does.
set -eu
OUT=$1
S=$(cd "$(dirname "$0")/tools/recorder" && pwd)
NDK=${NDK:-${ANDROID_NDK_HOME:?needs an Android NDK r25}}
CC=$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/armv7a-linux-androideabi19-clang
[ -x "$CC" ] || { echo "no $CC (NDK r25: 25.2.9519653)"; exit 1; }
W=$(mktemp -d); trap 'rm -rf "$W"' EXIT
javac -source 8 -target 8 -Xlint:-options -bootclasspath "$ANDROID_JAR" -d "$W/stubs" $(find "$S/stubs" -name '*.java')
javac -source 8 -target 8 -Xlint:-options -bootclasspath "$ANDROID_JAR" -cp "$W/stubs" -d "$W/classes" $(find "$S/src" -name '*.java')
"$D8" --min-api 19 --lib "$ANDROID_JAR" --classpath "$W/stubs" --output "$OUT/dashcam.jar" $(find "$W/classes" -name '*.class')
"$CC" -O3 -mfpu=neon -mfloat-abi=softfp -fPIC -shared -Wall -Wextra -Werror -Wl,--hash-style=both -s -o "$OUT/libdashcam.so" "$S/native/dashcam.c"
"$CC" -O2 -Wall -Wextra -Werror -Wl,--hash-style=both -s -o "$OUT/dashcam-overlay" "$S/native/overlay.c"
# The Dashcam app. Gradle fetches itself, the Android plugin and Media3. Signed with
# DASHCAM_APP_KEY (a PKCS12 keystore, password "dashcam"), or a new key each build.
VER=$(python3 -c 'import json,sys; print(json.load(open(sys.argv[1]))["version"])' "$OUT/mod.json")
cp -R "$S/../player" "$W/player"
(cd "$W/player" && sh ./gradlew -q --no-daemon :app:assembleRelease -PdashcamVersion="${VER%%-*}")
K=${DASHCAM_APP_KEY:-$W/app.p12}
[ -f "$K" ] || keytool -genkeypair -keystore "$K" -storetype pkcs12 -storepass dashcam -keypass dashcam \
    -alias dashcam -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Rear Dashcam HMG-API port" > /dev/null 2>&1
mkdir -p "$OUT/app"
"$BT/apksigner" sign --ks "$K" --ks-pass pass:dashcam --min-sdk-version 9 --v2-signing-enabled false \
    --v3-signing-enabled false --out "$OUT/app/Dashcam.apk" "$W/player/app/build/outputs/apk/release/app-release-unsigned.apk"
