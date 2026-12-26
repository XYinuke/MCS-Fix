#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"

: "${JAVA_HOME:?请设置 JAVA_HOME（JDK 17）}"
: "${BUILD_TOOLS:?请设置 BUILD_TOOLS（Android build-tools 目录）}"
: "${ANDROID_JAR:?请设置 ANDROID_JAR（android.jar 路径）}"
: "${LIBXPOSED_API_JAR:?请设置 LIBXPOSED_API_JAR（libxposed api classes.jar，仅 compileOnly）}"

export PATH="$JAVA_HOME/bin:$PATH"
OUT=build
rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/dex"

echo "== javac =="
javac -encoding UTF-8 -source 8 -target 8 -cp "$ANDROID_JAR:$LIBXPOSED_API_JAR" \
    -d "$OUT/classes" $(find src -name '*.java')

echo "== d8 =="
"$BUILD_TOOLS/d8" --lib "$ANDROID_JAR" --min-api 26 --output "$OUT/dex" \
    $(find "$OUT/classes" -name '*.class')

echo "== aapt2 =="
"$BUILD_TOOLS/aapt2" compile --dir res -o "$OUT/res.zip"
"$BUILD_TOOLS/aapt2" link -o "$OUT/unsigned.apk" -I "$ANDROID_JAR" \
    --manifest AndroidManifest.xml "$OUT/res.zip"

echo "== add dex + META-INF/xposed =="
cp "$OUT/dex/classes.dex" "$OUT/classes.dex"
(cd "$OUT" && zip -q unsigned.apk classes.dex)
zip -q -r "$OUT/unsigned.apk" META-INF

echo "== zipalign + sign =="
"$BUILD_TOOLS/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
if [ ! -f "debug.keystore" ]; then
    keytool -genkeypair -keystore "debug.keystore" -storepass android -keypass android \
        -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
        -dname "CN=Android Debug, O=Android, C=CN" >/dev/null 2>&1
fi
"$BUILD_TOOLS/apksigner" sign --ks "debug.keystore" --ks-pass pass:android \
    --key-pass pass:android --out MCSFix_v1.apk "$OUT/aligned.apk"
"$BUILD_TOOLS/apksigner" verify --verbose MCSFix_v1.apk
ls -lh MCSFix_v1.apk
