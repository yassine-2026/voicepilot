#!/usr/bin/env bash
# اختبار محلّل الأوامر على الحاسب (بدون أندرويد) — 67 حالة
set -e
cd "$(dirname "$0")"
OUT=build/test
rm -rf "$OUT" && mkdir -p "$OUT"
javac -nowarn -encoding UTF-8 -d "$OUT" \
  app/src/main/java/com/voicepilot/app/Ar.java \
  app/src/main/java/com/voicepilot/app/A.java \
  app/src/main/java/com/voicepilot/app/Cmd.java \
  app/src/main/java/com/voicepilot/app/Parser.java \
  tests/ParserTest.java
java -Dfile.encoding=UTF-8 -cp "$OUT" ParserTest
