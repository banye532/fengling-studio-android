#!/bin/bash
# 构建风铃工作室 Android App（不需要 Gradle，直接用 Android SDK 命令行工具）
set -e
VERSION=1.6.0

ANDROID_HOME=${ANDROID_HOME:-$HOME/android-sdk}
BT=$(ls -d "$ANDROID_HOME"/build-tools/* 2>/dev/null | sort -V | tail -1)
[ -n "$BT" ] || { echo "未找到 build-tools，请先安装 Android SDK（platform-tools、build-tools、platforms）"; exit 1; }
AJ=$(ls -d "$ANDROID_HOME"/platforms/android-* 2>/dev/null | sort -V | tail -1)/android.jar
AAPT2=${AAPT2:-$BT/aapt2}

OUT=build
rm -rf "$OUT" dist
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex" dist

"$AAPT2" compile --dir res -o "$OUT/res.zip"
"$AAPT2" link -o "$OUT/unsigned.apk" -I "$AJ" --manifest AndroidManifest.xml \
  -R "$OUT/res.zip" --java "$OUT/gen" --auto-add-overlay

javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -classpath "$AJ" -d "$OUT/classes" \
  $(find "$OUT/gen" java -name '*.java')

jar cf "$OUT/classes.jar" -C "$OUT/classes" .
java -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --lib "$AJ" --min-api 24 \
  --output "$OUT/dex" "$OUT/classes.jar"

python3 - <<'PY'
import zipfile
with zipfile.ZipFile('build/unsigned.apk', 'a', zipfile.ZIP_DEFLATED) as z:
    z.write('build/dex/classes.dex', 'classes.dex')
PY

if [ ! -f keystore.jks ]; then
  keytool -genkeypair -keystore keystore.jks -alias fengling -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass fengling -keypass fengling -dname "CN=Fengling Studio, O=Fengling Studio, C=CN"
fi

java -jar "$BT/lib/apksigner.jar" sign --ks keystore.jks --ks-pass pass:fengling \
  --key-pass pass:fengling --min-sdk-24 --out "dist/fengling-studio-$VERSION.apk" "$OUT/unsigned.apk"
java -jar "$BT/lib/apksigner.jar" verify "dist/fengling-studio-$VERSION.apk"
echo "OK -> dist/fengling-studio-$VERSION.apk"
