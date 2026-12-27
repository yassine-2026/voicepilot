#!/usr/bin/env bash
# ==========================================================================
#  نشر المشروع على GitHub + إنشاء إصدار (Release) مع رفع ملف APK
#  الاستخدام:
#      export GITHUB_TOKEN=ghp_xxxxxxxx      # توكن بصلاحية repo
#      ./publish.sh                          # ينشر على مستودع باسم voicepilot
#      REPO_NAME=my-app TAG=v1.0.1 PRIVATE=true ./publish.sh
# ==========================================================================
set -euo pipefail
cd "$(dirname "$0")"

REPO_NAME="${REPO_NAME:-voicepilot}"
TAG="${TAG:-v1.0.0}"
PRIVATE="${PRIVATE:-false}"
DESC="${DESC:-المساعد الصوتي — تطبيق أندرويد للتحكم الكامل بالجهاز بالصوت (فتح التطبيقات، النقر، الكتابة، التمرير، قراءة الشاشة)}"
API="https://api.github.com"
APK="VoicePilot.apk"
NOTES="RELEASE_NOTES_${TAG}.md"
[ -f "$NOTES" ] || NOTES="RELEASE_NOTES_v1.0.0.md"

red()  { printf '\033[31m%s\033[0m\n' "$*"; }
grn()  { printf '\033[32m%s\033[0m\n' "$*"; }
ylw()  { printf '\033[33m%s\033[0m\n' "$*"; }

# ---------- أدوات ----------
jesc() { # JSON escape لنصّ
  if command -v python3 >/dev/null 2>&1; then
    python3 -c 'import json,sys; sys.stdout.write(json.dumps(sys.stdin.read()))'
  elif command -v jq >/dev/null 2>&1; then
    jq -Rs .
  else
    sed 's/\\/\\\\/g; s/"/\\"/g' | awk '{printf "%s\\n", $0}' | sed 's/\\n$//' | sed 's/^/"/; s/$/"/'
  fi
}
jget() { # jget <json> <key>   (قيمة نصية بسيطة)
  printf '%s' "$1" | grep -o "\"$2\"[[:space:]]*:[[:space:]]*\"[^\"]*\"" | head -1 | sed 's/.*:[[:space:]]*"\(.*\)"$/\1/'
}
api() { # api METHOD PATH [JSON]
  local m="$1" p="$2" d="${3:-}"
  local h=(-H "Authorization: Bearer $GITHUB_TOKEN"
           -H "Accept: application/vnd.github+json"
           -H "X-GitHub-Api-Version: 2022-11-28")
  if [ -n "$d" ]; then
    curl -sS -X "$m" "${h[@]}" -H "Content-Type: application/json" --data "$d" "$API$p"
  else
    curl -sS -X "$m" "${h[@]}" "$API$p"
  fi
}

# ---------- 0) المتطلبات ----------
[ -n "${GITHUB_TOKEN:-}" ] || { red "✖ صدّر التوكن أولاً:  export GITHUB_TOKEN=ghp_xxx"; exit 1; }
[ -f "$APK" ] || { red "✖ الملف $APK غير موجود — شغّل ./build.sh أولاً"; exit 1; }
command -v git >/dev/null || { red "✖ git غير مثبّت"; exit 1; }

ylw "→ التحقق من التوكن…"
ME=$(api GET /user)
LOGIN=$(jget "$ME" login)
if [ -z "$LOGIN" ]; then
  red "✖ التوكن غير صالح أو منتهي. أعد إنشاءه من: GitHub → Settings → Developer settings → Personal access tokens"
  exit 1
fi
grn "✔ مسجّل الدخول: $LOGIN"

# ---------- 1) إنشاء المستودع ----------
ylw "→ إنشاء/فحص المستودع $REPO_NAME …"
CODE=$(curl -sS -o /tmp/vp_repo.json -w '%{http_code}' -X POST \
  -H "Authorization: Bearer $GITHUB_TOKEN" -H "Accept: application/vnd.github+json" \
  -H "Content-Type: application/json" \
  --data "{\"name\":\"$REPO_NAME\",\"description\":$(printf '%s' "$DESC" | jesc),\"private\":$PRIVATE,\"has_issues\":true,\"has_wiki\":false}" \
  "$API/user/repos")

if [ "$CODE" = "201" ]; then
  grn "✔ أُنشئ المستودع: https://github.com/$LOGIN/$REPO_NAME"
elif [ "$CODE" = "422" ]; then
  ylw "• المستودع موجود مسبقاً — سأستخدمه"
else
  red "✖ فشل إنشاء المستودع (HTTP $CODE):"; cat /tmp/vp_repo.json; echo; exit 1
fi

# ---------- 2) دفع الكود ----------
ylw "→ تجهيز git ودفع الملفات…"
if [ ! -d .git ]; then git init -q; fi
git config user.name  >/dev/null 2>&1 || git config user.name  "VoicePilot"
git config user.email >/dev/null 2>&1 || git config user.email "voicepilot@users.noreply.github.com"
git add -A
if ! git diff --cached --quiet; then
  git commit -q -m "VoicePilot v1.0.0 — تطبيق تحكم صوتي كامل بالجهاز (APK موقّع)"
fi
git branch -M main 2>/dev/null || true
git remote remove origin >/dev/null 2>&1 || true
git remote add origin "https://x-access-token:$GITHUB_TOKEN@github.com/$LOGIN/$REPO_NAME.git"
git push -q -u origin main --force
git tag -f "$TAG" >/dev/null 2>&1 || true
git push -q -f origin "$TAG"
# إزالة التوكن من رابط الريموت لأمان أكبر
git remote set-url origin "https://github.com/$LOGIN/$REPO_NAME.git"
grn "✔ تم دفع الكود والوسم $TAG"

# ---------- 3) إنشاء الإصدار ----------
ylw "→ إنشاء الإصدار $TAG …"
BODY=$(cat "$NOTES" | jesc)
REL=$(api POST "/repos/$LOGIN/$REPO_NAME/releases" \
  "{\"tag_name\":\"$TAG\",\"name\":\"المساعد الصوتي — VoicePilot $TAG\",\"body\":$BODY,\"draft\":false,\"prerelease\":false}")

UPLOAD=$(printf '%s' "$REL" | grep -o '"upload_url"[[:space:]]*:[[:space:]]*"[^"]*"' | head -1 | cut -d'"' -f4 | sed 's/{.*//')
REL_ID=$(printf '%s' "$REL" | grep -o '"id"[[:space:]]*:[[:space:]]*[0-9]*' | head -1 | grep -o '[0-9]*')

if [ -z "$UPLOAD" ]; then
  ylw "• الإصدار موجود مسبقاً — سأرفع الملفات إليه"
  REL=$(api GET "/repos/$LOGIN/$REPO_NAME/releases/tags/$TAG")
  UPLOAD=$(printf '%s' "$REL" | grep -o '"upload_url"[[:space:]]*:[[:space:]]*"[^"]*"' | head -1 | cut -d'"' -f4 | sed 's/{.*//')
  REL_ID=$(printf '%s' "$REL" | grep -o '"id"[[:space:]]*:[[:space:]]*[0-9]*' | head -1 | grep -o '[0-9]*')
  # حذف الأصول القديمة بنفس الاسم حتى لا يتكرر
  for a in "VoicePilot.apk" "SHA256.txt"; do
    AID=$(api GET "/repos/$LOGIN/$REPO_NAME/releases/$REL_ID/assets" | grep -o "{\"url\"[^}]*\"name\"[[:space:]]*:[[:space:]]*\"$a\"" | grep -o '"id"[[:space:]]*:[[:space:]]*[0-9]*' | head -1 | grep -o '[0-9]*')
    if [ -n "$AID" ]; then
      curl -sS -X DELETE -H "Authorization: Bearer $GITHUB_TOKEN" "$API/repos/$LOGIN/$REPO_NAME/releases/assets/$AID" >/dev/null
    fi
  done
fi

[ -n "$UPLOAD" ] || { red "✖ تعذر الحصول على رابط الرفع"; echo "$REL"; exit 1; }

# ---------- 4) رفع الـ APK ----------
ylw "→ رفع $APK إلى الإصدار…"
curl -sS -X POST \
  -H "Authorization: Bearer $GITHUB_TOKEN" \
  -H "Content-Type: application/vnd.android.package-archive" \
  --data-binary @"$APK" "$UPLOAD?name=VoicePilot.apk&label=APK%20%D9%85%D9%88%D9%82%D9%91%D8%B9" \
  -o /tmp/vp_upload.json
if grep -q '"state"[[:space:]]*:[[:space:]]*"uploaded"' /tmp/vp_upload.json; then
  grn "✔ تم رفع الـ APK"
else
  ylw "• نتيجة الرفع:"; head -c 400 /tmp/vp_upload.json; echo
fi

# ---------- 5) رفع البصمة ----------
sha256sum "$APK" > SHA256.txt
curl -sS -X POST \
  -H "Authorization: Bearer $GITHUB_TOKEN" \
  -H "Content-Type: text/plain" \
  --data-binary @"SHA256.txt" "$UPLOAD?name=SHA256.txt" >/dev/null || true

# ---------- 6) النتيجة ----------
BASE="https://github.com/$LOGIN/$REPO_NAME"
echo
grn "════════════════════════════════════════════════════════"
grn " المستودع : $BASE"
grn " الإصدار  : $BASE/releases/tag/$TAG"
grn " تحميل APK: $BASE/releases/download/$TAG/VoicePilot.apk"
grn "════════════════════════════════════════════════════════"
echo " (افتح الرابط الأخير من الهاتف لتحميل التطبيق مباشرة)"
