#!/bin/sh
# Keep signing credentials out of traces, tool arguments and the Java tests.
set +x
set -eu

if [ "$#" -gt 1 ] || { [ "$#" -eq 1 ] && [ "$1" != --release ]; }; then
    echo 'Usage: sh build.sh [--release]' >&2
    exit 1
fi
if [ "$#" -eq 1 ]; then
    apk=build/hk-map-release.apk
    keystore=${HK_MAP_KEYSTORE:?Set HK_MAP_KEYSTORE to your release keystore}
    key_alias=${HK_MAP_KEY_ALIAS:?Set HK_MAP_KEY_ALIAS}
    store_password=${HK_MAP_STORE_PASSWORD:?Set HK_MAP_STORE_PASSWORD}
    key_password=${HK_MAP_KEY_PASSWORD:-$store_password}
    case "$keystore" in /*) ;; *) keystore=$PWD/$keystore ;; esac
    if [ ! -f "$keystore" ]; then
        echo 'Release keystore not found.' >&2
        exit 1
    fi
else
    apk=build/hk-map-debug.apk
    keystore=${XDG_CACHE_HOME:-$HOME/.cache}/hk-map/debug.keystore
    key_alias=androiddebugkey
    store_password=android
    key_password=android
fi
unset HK_MAP_KEYSTORE HK_MAP_KEY_ALIAS HK_MAP_STORE_PASSWORD HK_MAP_KEY_PASSWORD
cd "$(dirname "$0")"

sdk=${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}
platform=${HK_MAP_PLATFORM_JAR:-$sdk/platforms/android-35/android.jar}
tools=${HK_MAP_BUILD_TOOLS:-$sdk/build-tools/35.0.0}
if [ ! -f "$platform" ] || [ ! -x "$tools/aapt2" ]; then
    echo 'Set ANDROID_SDK_ROOT to an SDK with platform 35 and build tools 35.0.0.' >&2
    exit 1
fi

mkdir -p build/classes build/dex build/tests
find build/classes build/tests -type f -name '*.class' -delete
javac -encoding UTF-8 --release 17 -cp "$platform" -d build/classes src/dev/hkmap/companion/*.java
javac -encoding UTF-8 --release 17 -cp "build/classes:$platform" -d build/tests tests/*Test.java
for test in tests/*Test.java; do
    java -cp "build/classes:build/tests:$platform" "dev.hkmap.companion.$(basename "$test" .java)"
done

# Only bundle the offline room table and license texts from this checkout.
assets=$(mktemp -d build/apk-assets.XXXXXXXX)
trap 'rm -rf "$assets"' EXIT
cp assets/passages.txt assets/LICENSE-RandomizerMod.txt LICENSE "$assets/"
"$tools/aapt2" compile --dir res -o build/resources.zip
"$tools/aapt2" link -I "$platform" -A "$assets" --manifest AndroidManifest.xml \
    --min-sdk-version 33 --target-sdk-version 35 --version-code 20 --version-name 0.8.0 \
    --rename-manifest-package "${HK_MAP_PACKAGE:-dev.hkmap.atlas}" \
    -o build/resources.apk build/resources.zip
jar --create --file build/classes.jar -C build/classes .
"$tools/d8" --lib "$platform" --min-api 33 --output build/dex build/classes.jar
cp build/resources.apk build/unaligned.apk
zip -Xqj build/unaligned.apk build/dex/classes.dex
"$tools/zipalign" -f 4 build/unaligned.apk build/aligned.apk

if [ "$#" -eq 0 ] && [ ! -f "$keystore" ]; then
    mkdir -p "$(dirname "$keystore")"
    (umask 077 && keytool -genkeypair -keystore "$keystore" -alias androiddebugkey \
        -dname 'CN=HK Map Development' -keyalg RSA -keysize 2048 -validity 10000 \
        -storepass android -keypass android)
fi
HK_MAP_STORE_PASSWORD="$store_password" HK_MAP_KEY_PASSWORD="$key_password" \
    "$tools/apksigner" sign --ks "$keystore" --ks-key-alias "$key_alias" --v1-signer-name ATLAS \
    --ks-pass env:HK_MAP_STORE_PASSWORD --key-pass env:HK_MAP_KEY_PASSWORD \
    --out "$apk" build/aligned.apk
"$tools/apksigner" verify "$apk"
echo "Built $apk"
