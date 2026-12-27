#!/usr/bin/env bash
# بناء APK بدون Gradle (aapt2 + javac + d8 + apksigner)
set -euo pipefail

SDK="${ANDROID_SDK_ROOT:-$HOME/.cache/android-sdk}"
# اكتشاف المكوّنات: نفضّل نسخة targetSdk المذكورة في المانيفست (34) على أي نسخة تجريبية
SELF="$(cd "$(dirname "$0")" && pwd)"
MANIFEST="$SELF/app/src/main/AndroidManifest.xml"
TARGET=$(grep -o 'android:targetSdkVersion="[0-9]*"' "$MANIFEST" | grep -o '[0-9]*' | head -1)
TARGET=${TARGET:-34}

# نفضّل build-tools المطابقة لنسخة targetSdk (34.0.0) لتوافق بيانات APK
if [ -n "${ANDROID_BUILD_TOOLS:-}" ] && [ -x "${ANDROID_BUILD_TOOLS}/aapt2" ]; then
  BT="$ANDROID_BUILD_TOOLS"
elif [ -x "$SDK/build-tools/$TARGET.0.0/aapt2" ]; then
  BT="$SDK/build-tools/$TARGET.0.0"
else
  BT=$(ls -d "$SDK"/build-tools/* 2>/dev/null | grep -E '/[0-9]+\.[0-9]+\.[0-9]+$' | sort -V | tail -1)
fi

if [ -n "${ANDROID_PLATFORM:-}" ] && [ -f "${ANDROID_PLATFORM}" ]; then
  PLATFORM="$ANDROID_PLATFORM"
elif [ -f "$SDK/platforms/android-$TARGET/android.jar" ]; then
  PLATFORM="$SDK/platforms/android-$TARGET/android.jar"
else
  PLATFORM=$(ls "$SDK"/platforms/android-*/android.jar 2>/dev/null | grep -E '/android-[0-9]+/android\.jar$' | sort -V | tail -1)
fi
echo "build-tools: $BT"
echo "platform   : $PLATFORM"
ROOT="$(cd "$(dirname "$0")" && pwd)"
SRC="$ROOT/app/src/main"
OUT="$ROOT/build"
NAME="VoicePilot"

[ -x "$BT/aapt2" ] || { echo "Android SDK غير موجود في $SDK (نزّل build-tools و platform)"; exit 1; }

rm -rf "$OUT"
mkdir -p "$OUT/res" "$OUT/gen" "$OUT/classes" "$OUT/dex"

VCODE=$(sed -n 's/.*android:versionCode="\([0-9]*\)".*/\1/p' "$SRC/AndroidManifest.xml" | head -1)
VNAME=$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' "$SRC/AndroidManifest.xml" | head -1)
echo "version: $VNAME ($VCODE)"

echo "[1/6] تجميع الموارد..."
"$BT/aapt2" compile --dir "$SRC/res" -o "$OUT/res/res.zip"

echo "[2/6] ربط الموارد وتوليد R.java..."
"$BT/aapt2" link \
  -o "$OUT/base.apk" \
  -I "$PLATFORM" \
  --manifest "$SRC/AndroidManifest.xml" \
  --java "$OUT/gen" \
  --min-sdk-version 24 \
  --target-sdk-version 34 \
  --version-code "${VCODE:-1}" \
  --version-name "${VNAME:-1.0.0}" \
  --auto-add-overlay \
  -R "$OUT/res/res.zip"

echo "[3/6] تجميع كود Java..."
find "$SRC/java" "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
set +e
javac -nowarn -source 8 -target 8 \
  -bootclasspath "$PLATFORM" -classpath "$PLATFORM" \
  -encoding UTF-8 -d "$OUT/classes" @"$OUT/sources.txt" > "$OUT/javac.log" 2>&1
JRC=$?
set -e
grep -v 'bootstrap class path' "$OUT/javac.log" || true
if [ "$JRC" -ne 0 ]; then
  echo "✖ فشل تجميع Java — راجع الأخطاء أعلاه"
  exit 1
fi

echo "[4/6] توليد classes.dex..."
"$BT/d8" --release --min-api 24 --lib "$PLATFORM" \
  --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')

echo "[5/6] تجميع APK..."
cp "$OUT/base.apk" "$OUT/unsigned.apk"
(cd "$OUT/dex" && zip -q -X "$OUT/unsigned.apk" classes.dex)
"$BT/zipalign" -f -p 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"

echo "[6/6] التوقيع..."
KS="$ROOT/keystore/voicepilot.jks"
if [ ! -f "$KS" ]; then
  mkdir -p "$ROOT/keystore"
  keytool -genkeypair -v -keystore "$KS" -alias voicepilot \
    -keyalg RSA -keysize 2048 -validity 10950 \
    -storepass voicepilot -keypass voicepilot \
    -dname "CN=VoicePilot, OU=App, O=VoicePilot, L=Algiers, C=DZ" >/dev/null 2>&1
fi

"$BT/apksigner" sign --ks "$KS" --ks-pass pass:voicepilot --key-pass pass:voicepilot \
  --v1-signing-enabled true --v2-signing-enabled true \
  --out "$ROOT/$NAME.apk" "$OUT/aligned.apk"

"$BT/apksigner" verify --print-certs "$ROOT/$NAME.apk" | head -3
echo "✔ تم إنشاء: $ROOT/$NAME.apk"
ls -lh "$ROOT/$NAME.apk"
