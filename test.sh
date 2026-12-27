#!/usr/bin/env bash
# اختبارات على الحاسب (بدون أندرويد): محلّل الأوامر + مطابقة أسماء التطبيقات
set -e
cd "$(dirname "$0")"
OUT=build/test
rm -rf "$OUT" && mkdir -p "$OUT" build/atest

javac -nowarn -encoding UTF-8 -d "$OUT" \
  app/src/main/java/com/voicepilot/app/Ar.java \
  app/src/main/java/com/voicepilot/app/A.java \
  app/src/main/java/com/voicepilot/app/Cmd.java \
  app/src/main/java/com/voicepilot/app/Parser.java \
  tests/ParserTest.java
java -Dfile.encoding=UTF-8 -cp "$OUT" ParserTest

# اختبار أسماء التطبيقات (يمنع فتح التطبيق الخطأ) — يحتاج android.jar للتصريف فقط
SDK="${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}"
JAR="$SDK/platforms/android-34/android.jar"
if [ -f "$JAR" ]; then
  javac -nowarn -encoding UTF-8 -cp "$JAR" -d build/atest \
    app/src/main/java/com/voicepilot/app/Ar.java \
    app/src/main/java/com/voicepilot/app/Apps.java \
    app/src/main/java/com/voicepilot/app/Tracker.java \
    app/src/main/java/com/voicepilot/app/App.java \
    app/src/main/java/com/voicepilot/app/Ui.java \
    app/src/main/java/com/voicepilot/app/Prefs.java \
    tests/AppsTest.java
  java -Dfile.encoding=UTF-8 -cp "build/atest:$JAR" AppsTest
else
  echo "تجاوزت اختبار أسماء التطبيقات: لم أجد android.jar (اضبط ANDROID_SDK_ROOT)"
fi
