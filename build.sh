#!/bin/sh
set -eu
cd "$(dirname "$0")"

sdk=${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}
platform=${HK_MAP_PLATFORM_JAR:-$sdk/platforms/android-35/android.jar}
tools=${HK_MAP_BUILD_TOOLS:-$sdk/build-tools/35.0.0}
if [ ! -f "$platform" ] || [ ! -x "$tools/aapt2" ]; then
    echo 'Set ANDROID_SDK_ROOT to an SDK with platform 35 and build tools 35.0.0.' >&2
    exit 1
fi

mkdir -p build/classes build/dex build/tests
find build/classes -type f -name '*.class' -delete
javac --release 17 -cp "$platform" -d build/classes src/dev/hkmap/companion/*.java
javac --release 17 -cp "build/classes:$platform" -d build/tests tests/*Test.java
for test in tests/*Test.java; do
    java -cp "build/classes:build/tests:$platform" "dev.hkmap.companion.$(basename "$test" .java)"
done

"$tools/aapt2" compile --dir res -o build/resources.zip
"$tools/aapt2" link -I "$platform" -A assets --manifest AndroidManifest.xml \
    --min-sdk-version 33 --target-sdk-version 35 --version-code 18 --version-name 0.7.0 \
    --rename-manifest-package "${HK_MAP_PACKAGE:-dev.hkmap.companion}" \
    -o build/resources.apk build/resources.zip
jar --create --file build/classes.jar -C build/classes .
"$tools/d8" --lib "$platform" --min-api 33 --output build/dex build/classes.jar
cp build/resources.apk build/unaligned.apk
zip -qj build/unaligned.apk build/dex/classes.dex
"$tools/zipalign" -f 4 build/unaligned.apk build/aligned.apk

keystore=${XDG_CACHE_HOME:-$HOME/.cache}/hk-map/debug.keystore
if [ ! -f "$keystore" ]; then
    mkdir -p "$(dirname "$keystore")"
    (umask 077 && keytool -genkeypair -keystore "$keystore" -alias androiddebugkey \
        -dname 'CN=HK Map Development' -keyalg RSA -keysize 2048 -validity 10000 \
        -storepass android -keypass android)
fi
"$tools/apksigner" sign --ks "$keystore" --ks-key-alias androiddebugkey --ks-pass pass:android \
    --out build/hk-map-debug.apk build/aligned.apk
"$tools/apksigner" verify build/hk-map-debug.apk
echo 'Built build/hk-map-debug.apk'
