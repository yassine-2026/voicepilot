# دليل إنشاء توكن GitHub ونشر التطبيق — خطوة بخطوة

> اقرأ هذا الملف كاملاً مرة واحدة (٣ دقائق)، ثم نفّذ الخطوات. الهدف: توكن يسمح بإنشاء المستودع ودفع الكود وإنشاء إصدار ورفع ملف `VoicePilot.apk` للتحميل.

---

## أولاً: ما هو التوكن ولماذا نحتاجه؟

التوكن (Personal Access Token) = **كلمة سر بديلة** تسمح لبرنامج (أنا، أو `publish.sh` على جهازك) بأن يعمل على حسابك على GitHub **بدون أن يعرف كلمة سرّك**، وبصلاحيات محدودة يمكنك سحبها في أي لحظة.

بدونه لا يستطيع أي أحد إنشاء مستودع باسمك — ولهذا لا أستطيع إكمال النشر وحده.

---

## ثانياً: الصلاحيات المطلوبة بالضبط

| الصلاحية | لماذا نحتاجها | القيمة المطلوبة |
|---|---|---|
| **Contents** | دفع ملفات الكود + إنشاء الإصدار (Release) ورفع APK | **Read and write** |
| **Administration** | إنشاء مستودع جديد باسمك | **Read and write** |
| **Workflows** | دفع ملف `.github/workflows/build-release.yml` (GitHub يمنع دفعه بدونها) | **Read and write** |
| **Metadata** | تُضاف تلقائياً ولا يمكن إلغاؤها | Read-only |
| **وصول المستودعات** | المستودع الجديد غير موجود بعد، فلا يمكن اختياره مسبقاً | **All repositories** |
| **مدة الصلاحية** | أمان | **7 أيام** (أو أقصر) |

### الطريقة الأسرع (توكن كلاسيكي) — تكفي تماماً
اختر فقط نطاقين:
- ✅ `repo` (كل ما يتعلق بالمستودعات: دفع، إصدارات، رفع ملفات)
- ✅ `workflow` (السماح بدفع ملفات GitHub Actions)

---

## ثالثاً: الخطوات (الطريقة الكلاسيكية — الأسهل)

### 1) ادخل إلى إعدادات التوكنات
افتح هذا الرابط مباشرة (وأنت مسجّل الدخول في GitHub):

**https://github.com/settings/tokens/new**

أو يدوياً: زر صورتك أعلى اليمين ← **Settings** ← في القائمة الجانبية انزل حتى **Developer settings** (أسفل القائمة) ← **Personal access tokens** ← **Tokens (classic)** ← زر **Generate new token** ← **Generate new token (classic)**.

قد يطلب GitHub كلمة سرّك أو رمز التحقق (2FA) — أدخله.

### 2) املأ الحقول
- **Note** (ملاحظة): `VoicePilot publish` — أي اسم تتذكّره.
- **Expiration** (الانتهاء): اختر **7 days**. (لا تختر No expiration.)
- **Select scopes** (النطاقات): علّم ✅ **`repo`** (ستتفرّع تحته قائمة، اتركها كما هي) و ✅ **`workflow`**.

### 3) أنشئ التوكن
انزل لأسفل الصفحة ← **Generate token**.

### 4) انسخه فوراً
سيظهر نص يبدأ بـ `ghp_` … **يُعرض مرة واحدة فقط** ولا يمكن رؤيته مرة أخرى. انسخه الآن.

- لا ترسله في مجموعات عامة ولا تصوّره.
- إن ضاع، احذفه وأنشئ غيره (لا مشكلة إطلاقاً).

### 5) سلّمني التوكن (أو نفّذ بنفسك)
**الخيار أ — أنا أنشر نيابةً عنك:** أرسله لي في ردّ واضح هكذا:
```
TOKEN: ghp_xxxxxxxxxxxxxxxxxxxxxxxxxxxx
REPO: voicepilot
```
سأنشئ المستودع وأدفع الكود وأصنع الإصدار وأرفع الـ APK، وأعطيك رابط تحميل مباشر — ثم **احذف التوكن فوراً** (الخطوة 7).

**الخيار ب — تنفّذ على جهازك:** في مجلد المشروع `voicepilot`:
```bash
cd voicepilot
export GITHUB_TOKEN=ghp_xxxxxxxxxxxxxxxxxxxx
./publish.sh
```
سيطبع في النهاية رابط التحميل:
`https://github.com/<اسمك>/voicepilot/releases/download/v1.0.0/VoicePilot.apk`

### 6) (اختياري) اضبط المستودع من المتصفح
بعد النشر يمكنك تعديل الوصف، إضافة صورة، أو تشغيل البناء الآلي:
**Actions** ← «بناء APK وإصدار» ← **Run workflow**. ولإنشاء إصدار جديد لاحقاً:
```bash
git tag v1.0.1 && git push origin v1.0.1
```

### 7) احذف التوكن بعد الانتهاء (مهم)
**https://github.com/settings/tokens** ← بجانب التوكن ← **Delete**. (أو **Revoke**.)
هذه أهم خطوة أمنية: التوكن الذي يُكتب في محادثة يجب أن يُعتبر «مكشوفاً» ويُلغى بعد استخدامه.

---

## رابعاً: الطريقة الأحدث (Fine-grained) إن فضّلتها

1. افتح: **https://github.com/settings/personal-access-tokens/new**
2. **Token name**: `VoicePilot publish`
3. **Expiration**: 7 days
4. **Resource owner**: حسابك الشخصي
5. **Repository access**: اختر **All repositories** ← (ضروري لأن المستودع سيُنشأ الآن)
6. **Permissions** ← **Repository permissions**، ثم:

   | Permission | القيمة |
   |---|---|
   | Administration | **Read and write** |
   | Contents | **Read and write** |
   | Workflows | **Read and write** |
   | Metadata | Read-only (تلقائي) |

7. **Generate token** ← انسخه (يبدأ بـ `github_pat_`).

ملاحظة: إن نسيت **Workflows** سيفشل دفع ملف GitHub Actions برسالة:
`refusing to allow a Personal Access Token to create or update workflow` — الحل: أضف الصلاحية أو استخدم التوكن الكلاسيكي.

---

## خامساً: البرومبت الجاهز (انسخه واستخدمه مع أي مساعد)

إن أردت أن يتابع أي مساعد ذكي العمل بعد إدخال التوكن، أعطه هذا النص:

```text
أنت تنشر مشروع أندرويد جاهز على GitHub.
معطيات: التوكن في المتغيّر GITHUB_TOKEN، واسم المستودع voicepilot، ومجلد المشروع الحالي يحتوي:
  VoicePilot.apk (موقّع)، build.sh، publish.sh، README.md، RELEASE_NOTES_v1.0.0.md، .github/workflows/build-release.yml
المطلوب بدون أي خطأ:
1. تحقّق من التوكن عبر GET https://api.github.com/user — إن كان غير صالح توقّف وأبلغ.
2. أنشئ المستودع عبر POST https://api.github.com/user/repos بالحقول:
   {"name":"voicepilot","description":"تطبيق أندرويد للتحكم الكامل بالجهاز بالصوت","private":false}
   وإن أعاد 422 فالمستودع موجود — تابع.
3. ادفع الكود إلى الفرع main مع وسم v1.0.0:
   git remote add origin https://x-access-token:$GITHUB_TOKEN@github.com/<user>/voicepilot.git
   git push -u origin main --force && git push -f origin v1.0.0
   ثم أزل التوكن من رابط الريموت: git remote set-url origin https://github.com/<user>/voicepilot.git
4. أنشئ إصداراً: POST /repos/<user>/voicepilot/releases بالحقول
   {"tag_name":"v1.0.0","name":"المساعد الصوتي — VoicePilot v1.0.0","body":"<محتوى RELEASE_NOTES_v1.0.0.md>","draft":false}
5. ارفع الأصل: POST إلى upload_url مع ?name=VoicePilot.apk و Content-Type: application/vnd.android.package-archive
   و--data-binary @VoicePilot.apk، وتأكّد أن الرد يحتوي "state":"uploaded".
6. ارفع أيضاً SHA256.txt (من sha256sum VoicePilot.apk).
7. أبلغني بروابط: المستودع، الإصدار، ورابط التحميل المباشر
   https://github.com/<user>/voicepilot/releases/download/v1.0.0/VoicePilot.apk
شروط: لا تضع التوكن في أي ملف أو commit، لا تبنِ مستودعاً خاصاً إلا إن طلبت، وأبلغني بأي رمز HTTP غير 200/201/422 مع جسم الرد.
```

---

## سادساً: حلّ المشاكل الشائعة

| المشكلة | السبب | الحل |
|---|---|---|
| `Bad credentials` | توكن خاطئ/منتهٍ/منسوخ ناقصاً | أعد إنشاء توكن وانسخه كاملاً |
| `Resource not accessible by personal access token` | صلاحية ناقصة (غالباً Administration أو Contents) | أضف الصلاحية أو استخدم توكن كلاسيكي بـ `repo` |
| `refusing to allow a Personal Access Token to create or update workflow` | لا توجد صلاحية `workflow` | أضِفها |
| `name already exists on this account` | مستودع بنفس الاسم موجود | غيّر الاسم: `REPO_NAME=voicepilot2 ./publish.sh` |
| `Validation Failed: already_exists` عند رفع APK | أصل بنفس الاسم موجود في الإصدار | السكربت يحذفه تلقائياً قبل الرفع |
| لا أريد رفع الكود من الجهاز | — | ارفع المجلد من واجهة GitHub (**Add file → Upload files**) ثم أنشئ الإصدار من صفحة **Releases** وأرفق الـ APK يدوياً |

---

## سابعاً: بدون أي توكن إطلاقاً (الرفع اليدوي)

1. GitHub ← **New repository** ← الاسم `voicepilot` ← Public ← Create.
2. **Add file → Upload files** ← اسحب كل ملفات المشروع (بدون مجلد `build/`).
3. **Releases → Draft a new release** ← Tag: `v1.0.0` ← العنوان ← الصق محتوى `RELEASE_NOTES_v1.0.0.md` ← **Attach binaries** ← اختر `VoicePilot.apk` ← **Publish release**.
4. رابط التحميل سيكون: `https://github.com/<اسمك>/voicepilot/releases/download/v1.0.0/VoicePilot.apk`
