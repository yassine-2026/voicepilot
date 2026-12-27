#!/usr/bin/env bash
# ==========================================================================
#  نشر المشروع على GitHub + إنشاء إصدار (Release) حقيقي مع رفع ملف APK
#
#  الاستخدام:
#      export GITHUB_TOKEN=ghp_xxxxxxxx      # توكن بصلاحية repo
#      ./publish.sh                          # ينشر على مستودع باسم voicepilot
#
#  خيارات:
#      REPO_NAME=my-app  TAG=v1.0.1  PRIVATE=true  ./publish.sh
# ==========================================================================
set -euo pipefail
cd "$(dirname "$0")"

REPO_NAME="${REPO_NAME:-voicepilot}"
TAG="${TAG:-v1.0.0}"
PRIVATE="${PRIVATE:-false}"
DESC="${DESC:-المساعد الصوتي — تطبيق أندرويد للتحكم الكامل بالجهاز بالصوت: فتح التطبيقات، النقر، الكتابة، التمرير، قراءة الشاشة، واتساب، مكالمات، ماكرو.}"
API="https://api.github.com"
APK="VoicePilot.apk"
NOTES="RELEASE_NOTES_${TAG}.md"
[ -f "$NOTES" ] || NOTES="RELEASE_NOTES_v1.0.0.md"

red() { printf '\033[31m%s\033[0m\n' "$*"; }
grn() { printf '\033[32m%s\033[0m\n' "$*"; }
ylw() { printf '\033[33m%s\033[0m\n' "$*"; }

# ---------------------------- أدوات ----------------------------

jesc() { # JSON escape
  if command -v python3 >/dev/null 2>&1; then
    python3 -c 'import json,sys; sys.stdout.write(json.dumps(sys.stdin.read()))'
  elif command -v jq >/dev/null 2>&1; then
    jq -Rs .
  else
    awk 'BEGIN{printf "\""} {gsub(/\\/,"\\\\"); gsub(/"/,"\\\""); printf "%s\\n", $0} END{printf "\""}'
  fi
}

jget() { # jget <json> <key>
  local out=""
  out=$(printf '%s' "$1" | grep -o "\"$2\"[[:space:]]*:[[:space:]]*\"[^\"]*\"" | head -1 \
        | sed 's/.*:[[:space:]]*"\(.*\)"$/\1/' || true)
  printf '%s' "$out"
}

jnum() { # jnum <json> <key>  (أول رقم)
  local out=""
  out=$(printf '%s' "$1" | grep -o "\"$2\"[[:space:]]*:[[:space:]]*[0-9]\+" | head -1 | grep -o '[0-9]\+' || true)
  printf '%s' "$out"
}

api() { # api METHOD PATH [JSON]
  local m="$1" p="$2" d="${3:-}"
  if [ -n "$d" ]; then
    curl -sS -X "$m" -H "Authorization: Bearer $GITHUB_TOKEN" \
      -H "Accept: application/vnd.github+json" -H "X-GitHub-Api-Version: 2022-11-28" \
      -H "Content-Type: application/json" --data "$d" "$API$p"
  else
    curl -sS -X "$m" -H "Authorization: Bearer $GITHUB_TOKEN" \
      -H "Accept: application/vnd.github+json" -H "X-GitHub-Api-Version: 2022-11-28" "$API$p"
  fi
}

asset_id_by_name() { # asset_id_by_name <release_id> <file_name>
  local rid="$1" name="$2" json=""
  json=$(api GET "/repos/$LOGIN/$REPO_NAME/releases/$rid/assets")
  if command -v python3 >/dev/null 2>&1; then
    printf '%s' "$json" | python3 -c '
import json,sys
try: data=json.load(sys.stdin)
except Exception: sys.exit(0)
for a in data:
    if a.get("name")==sys.argv[1]:
        print(a.get("id")); break
' "$name" 2>/dev/null || true
  else
    printf '%s' "$json" | grep -o "\"id\"[[:space:]]*:[[:space:]]*[0-9]\+" | head -1 | grep -o '[0-9]\+' || true
  fi
}

# ---------------------------- 0) تحقق ----------------------------
[ -n "${GITHUB_TOKEN:-}" ] || { red "✖ صدّر التوكن أولاً:  export GITHUB_TOKEN=ghp_xxx"; exit 1; }
[ -f "$APK" ] || { red "✖ الملف $APK غير موجود — شغّل ./build.sh أولاً"; exit 1; }
command -v git >/dev/null || { red "✖ git غير مثبّت"; exit 1; }
command -v curl >/dev/null || { red "✖ curl غير مثبّت"; exit 1; }

ylw "→ التحقق من التوكن…"
ME=$(api GET /user)
LOGIN=$(jget "$ME" login)
if [ -z "$LOGIN" ]; then
  red "✖ التوكن غير صالح أو منتهي الصلاحية."
  echo "  أنشئ توكن جديداً: GitHub → Settings → Developer settings → Personal access tokens → Generate new token"
  echo "  الصلاحية المطلوبة: repo (أو fine-grained: Contents=Read/Write + Administration=Read/Write)"
  exit 1
fi
grn "✔ مسجّل الدخول: $LOGIN"

# ---------------------------- 1) المستودع ----------------------------
ylw "→ إنشاء/فحص المستودع «$REPO_NAME»…"
CODE=$(curl -sS -o /tmp/vp_repo.json -w '%{http_code}' -X POST \
  -H "Authorization: Bearer $GITHUB_TOKEN" -H "Accept: application/vnd.github+json" \
  -H "Content-Type: application/json" \
  --data "{\"name\":\"$REPO_NAME\",\"description\":$(printf '%s' "$DESC" | jesc),\"private\":$PRIVATE,\"has_issues\":true,\"has_wiki\":false}" \
  "$API/user/repos" || true)

case "$CODE" in
  201) grn "✔ أُنشئ المستودع: https://github.com/$LOGIN/$REPO_NAME" ;;
  422) ylw "• المستودع موجود مسبقاً — سأستخدمه" ;;
  *)   red "✖ فشل إنشاء المستودع (HTTP $CODE):"; head -c 500 /tmp/vp_repo.json 2>/dev/null; echo; exit 1 ;;
esac

# ---------------------------- 2) دفع الكود ----------------------------
ylw "→ تجهيز git ودفع الملفات…"
[ -d .git ] || git init -q
git config user.name  >/dev/null 2>&1 || git config user.name  "VoicePilot"
git config user.email >/dev/null 2>&1 || git config user.email "voicepilot@users.noreply.github.com"
git add -A
if ! git diff --cached --quiet 2>/dev/null; then
  git commit -q -m "VoicePilot $TAG — تطبيق تحكم صوتي كامل بالجهاز (APK موقّع)"
fi
git branch -M main 2>/dev/null || true
git remote remove origin >/dev/null 2>&1 || true
git remote add origin "https://x-access-token:$GITHUB_TOKEN@github.com/$LOGIN/$REPO_NAME.git"
git push -q -u origin main --force
git tag -f "$TAG" >/dev/null 2>&1 || true
git push -q -f origin "$TAG"
git remote set-url origin "https://github.com/$LOGIN/$REPO_NAME.git"   # لا نحفظ التوكن
grn "✔ تم دفع الكود + الوسم $TAG"

# ---------------------------- 3) الإصدار ----------------------------
ylw "→ إنشاء الإصدار «$TAG»…"
BODY=$(cat "$NOTES" | jesc)
REL=$(api POST "/repos/$LOGIN/$REPO_NAME/releases" \
  "{\"tag_name\":\"$TAG\",\"name\":\"المساعد الصوتي — VoicePilot $TAG\",\"body\":$BODY,\"draft\":false,\"prerelease\":false}")

UPLOAD=$(printf '%s' "$REL" | grep -o '"upload_url"[[:space:]]*:[[:space:]]*"[^"]*"' | head -1 | cut -d'"' -f4 | sed 's/{.*//' || true)
REL_ID=$(jnum "$REL" id)

if [ -z "$UPLOAD" ]; then
  ylw "• الإصدار موجود مسبقاً — سأستخدمه وأستبدل الملفات"
  REL=$(api GET "/repos/$LOGIN/$REPO_NAME/releases/tags/$TAG")
  UPLOAD=$(printf '%s' "$REL" | grep -o '"upload_url"[[:space:]]*:[[:space:]]*"[^"]*"' | head -1 | cut -d'"' -f4 | sed 's/{.*//' || true)
  REL_ID=$(jnum "$REL" id)
fi
[ -n "$UPLOAD" ] || { red "✖ تعذر إنشاء/قراءة الإصدار:"; printf '%s\n' "$REL" | head -c 600; echo; exit 1; }

# حذف أي نسخة قديمة من نفس الملفات (GitHub يرفض الأسماء المكرّرة)
for f in "VoicePilot.apk" "SHA256.txt"; do
  if [ -n "$REL_ID" ]; then
    AID=$(asset_id_by_name "$REL_ID" "$f")
    if [ -n "$AID" ]; then
      curl -sS -X DELETE -H "Authorization: Bearer $GITHUB_TOKEN" \
        "$API/repos/$LOGIN/$REPO_NAME/releases/assets/$AID" >/dev/null || true
      ylw "• حُذف أصل قديم: $f"
    fi
  fi
done

# ---------------------------- 4) رفع الـ APK ----------------------------
ylw "→ رفع $APK (سيكون رابط تحميل مباشر)…"
UP=$(curl -sS -X POST \
  -H "Authorization: Bearer $GITHUB_TOKEN" \
  -H "Content-Type: application/vnd.android.package-archive" \
  --data-binary @"$APK" "$UPLOAD?name=VoicePilot.apk" || true)
if printf '%s' "$UP" | grep -q '"state"[[:space:]]*:[[:space:]]*"uploaded"'; then
  grn "✔ تم رفع الـ APK"
else
  red "✖ فشل رفع الـ APK:"; printf '%s\n' "$UP" | head -c 500; echo; exit 1
fi

# ---------------------------- 5) رفع البصمة ----------------------------
if command -v sha256sum >/dev/null 2>&1; then sha256sum "$APK" > SHA256.txt; else shasum -a 256 "$APK" > SHA256.txt; fi
curl -sS -X POST -H "Authorization: Bearer $GITHUB_TOKEN" -H "Content-Type: text/plain" \
  --data-binary @"SHA256.txt" "$UPLOAD?name=SHA256.txt" >/dev/null || true

# ---------------------------- 6) النتيجة ----------------------------
BASE="https://github.com/$LOGIN/$REPO_NAME"
echo
grn "════════════════════════════════════════════════════════════"
grn " المستودع  : $BASE"
grn " الإصدار   : $BASE/releases/tag/$TAG"
grn " تحميل APK : $BASE/releases/download/$TAG/VoicePilot.apk"
grn "════════════════════════════════════════════════════════════"
echo " افتح رابط التحميل الأخير من الهاتف مباشرة."
