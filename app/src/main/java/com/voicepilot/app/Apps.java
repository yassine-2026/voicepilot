package com.voicepilot.app;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;

import java.util.ArrayList;
import java.util.List;

/** فهرس التطبيقات المثبتة + أسماء بديلة عربية */
public final class Apps {

    public static class Info {
        public String pkg = "";
        public String label = "";
        public String norm = "";
    }

    private static List<Info> cache;
    private static long cacheAt = 0L;

    /** أسماء شائعة ← حزم معروفة */
    private static final String[][] ALIASES = {
            {"واتساب", "واتس", "وتساب", "whatsapp", "com.whatsapp"},
            {"فيسبوك", "فايسبوك", "فيس بوك", "facebook", "com.facebook.katana", "com.facebook.lite"},
            {"يوتيوب", "يتيوب", "youtube", "com.google.android.youtube"},
            {"انستغرام", "انستقرام", "انستجرام", "instagram", "com.instagram.android"},
            {"تويتر", "twitter", "x", "com.twitter.android"},
            {"تيك توك", "تيكتوك", "تيك توك", "tiktok", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill"},
            {"تلغرام", "تلجرام", "تيليجرام", "telegram", "org.telegram.messenger"},
            {"سناب شات", "سناب", "snapchat", "com.snapchat.android"},
            {"ايمو", "imo", "com.imo.android.imoim"},
            {"فايبر", "viber", "com.viber.voip"},
            {"سيجنال", "signal", "org.thoughtcrime.securesms"},
            {"المتصفح", "المتصفح", "browser", "com.android.browser", "org.mozilla.firefox"},
            {"خرائط", "الخرائط", "خرائط جوجل", "maps", "com.google.android.apps.maps"},
            {"جيميل", "البريد", "gmail", "com.google.android.gm"},
            {"الكاميرا", "كاميرا", "camera", "com.google.android.GoogleCamera", "com.android.camera", "com.android.camera2", "com.sec.android.app.camera"},
            {"الهاتف", "الاتصال", "phone", "dialer", "com.google.android.dialer", "com.android.dialer", "com.samsung.android.dialer"},
            {"الرسائل", "الرسايل", "messages", "sms", "com.google.android.apps.messaging", "com.android.mms", "com.samsung.android.messaging"},
            {"المعرض", "الصور", "gallery", "photos", "com.google.android.apps.photos", "com.android.gallery3d", "com.sec.android.gallery3d"},
            {"الاعدادات", "الضبط", "settings", "com.android.settings"},
            {"بلاي ستور", "متجر بلاي", "المتجر", "بلاي", "play store", "google play", "جوجل بلاي", "play",
                    "com.android.vending", "com.google.android.finsky"},
            {"جوجل", "google", "محرك بحث", "com.google.android.googlequicksearchbox"},
            {"كروم", "جوجل كروم", "متصفح كروم", "chrome", "com.android.chrome"},
            {"الاله الحاسبه", "الحاسبه", "calculator", "com.google.android.calculator", "com.android.calculator2", "com.sec.android.app.popupcalculator"},
            {"الساعه", "المنبه", "clock", "alarm", "com.google.android.deskclock", "com.android.deskclock", "com.sec.android.app.clockpackage"},
            {"التقويم", "calendar", "com.google.android.calendar"},
            {"جهات الاتصال", "الاتصالات", "contacts", "com.google.android.contacts", "com.android.contacts"},
            {"الملفات", "مدير الملفات", "files", "com.google.android.documentsui", "com.android.documentsui"},
            {"سبوتيفاي", "spotify", "com.spotify.music"},
            {"نيتفليكس", "netflix", "com.netflix.mediaclient"},
            {"زوم", "zoom", "us.zoom.videomeetings"},
            {"ميت", "جوجل ميت", "meet", "com.google.android.apps.meetings"},
            {"درايف", "drive", "com.google.android.apps.docs"},
            {"يوتيوب ميوزك", "youtube music", "com.google.android.apps.youtube.music"},
            {"شاهد", "shahid", "net.shahid.android.tv"},
            {"ترجمة جوجل", "الترجمه", "translate", "com.google.android.apps.translate"},
    };

    public static List<Info> list(Context c) {
        long now = System.currentTimeMillis();
        if (cache != null && now - cacheAt < 120000L) return cache;
        List<Info> out = new ArrayList<Info>();
        try {
            PackageManager pm = c.getPackageManager();
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> ris;
            if (Build.VERSION.SDK_INT >= 33) {
                ris = pm.queryIntentActivities(i, PackageManager.ResolveInfoFlags.of(0L));
            } else {
                ris = pm.queryIntentActivities(i, 0);
            }
            for (ResolveInfo ri : ris) {
                if (ri == null || ri.activityInfo == null) continue;
                Info in = new Info();
                in.pkg = ri.activityInfo.packageName;
                CharSequence lb = ri.loadLabel(pm);
                in.label = lb == null ? in.pkg : lb.toString();
                in.norm = Ar.norm(Ar.plain(in.label));
                out.add(in);
            }
        } catch (Throwable t) {
            Tracker.log("تعذر قراءة قائمة التطبيقات: " + t);
        }
        cache = out;
        cacheAt = now;
        return out;
    }

    public static void invalidate() {
        cache = null;
        cacheAt = 0L;
    }

    /** البحث عن تطبيق بالاسم (عربي/إنجليزي) */
    public static Info find(Context c, String query) {
        String q = Ar.norm(Ar.plain(query));
        if (q.isEmpty()) return null;

        List<Info> all = list(c);

        // 1) اسم بديل معروف — الأولوية القصوى للتطابق التام كي لا تُفتح نافذة خطأ
        String[] row = exactAliasRow(q);
        boolean strict = row != null;
        if (row == null) row = containAliasRow(q);
        if (row != null) {
            for (int i = 1; i < row.length; i++) {
                String cand = row[i];
                if (!cand.contains(".")) continue;
                for (Info in : all) if (in.pkg.equals(cand)) return in;
            }
            // اسم معروف تماماً لكن تطبيقه غير مثبّت: لا نخمّن تطبيقاً آخر أبداً
            if (strict) {
                Tracker.log("التطبيق «" + query + "» غير مثبّت على هذا الجهاز");
                return null;
            }
        }

        // 2) تطابق تام مع الاسم الظاهر
        for (Info in : all) if (in.norm.equals(q)) return in;

        // 3) اسم التطبيق يبدأ بما قلته
        for (Info in : all) if (in.norm.startsWith(q)) return in;
        // 3ب) ما قلته يبدأ باسم التطبيق — بشرط أن يكون الفرق كلمة واحدة فقط
        for (Info in : all) {
            if (q.startsWith(in.norm) && in.norm.length() >= 5
                    && (q.length() - in.norm.length()) <= 2) return in;
        }

        // 4) يحتوي
        for (Info in : all) if (in.norm.contains(q)) return in;

        // 5) كلمة من الكلمات
        String[] words = q.split(" ");
        for (String w : words) {
            if (w.length() < 3) continue;
            for (Info in : all) if (in.norm.contains(w)) return in;
        }

        // 6) اسم حزمة مباشر
        if (query.contains(".")) {
            for (Info in : all) if (in.pkg.equalsIgnoreCase(query.trim())) return in;
        }
        return null;
    }

    /** صف الأسماء البديلة المطابق تماماً لما قاله المستخدم (بدون جهاز — قابل للاختبار) */
    public static String[] exactAliasRow(String q) {
        for (String[] row : ALIASES) {
            for (int i = 0; i < row.length; i++) {
                if (row[i].contains(".")) continue;
                String alias = Ar.norm(row[i]);
                if (!alias.isEmpty() && q.equals(alias)) return row;
            }
        }
        return null;
    }

    /** الاسم البديل موجود داخل ما قاله المستخدم (كلمة كاملة، 4 أحرف على الأقل) */
    public static String[] containAliasRow(String q) {
        String best = null;
        String[] bestRow = null;
        for (String[] row : ALIASES) {
            for (int i = 0; i < row.length; i++) {
                String alias = Ar.norm(row[i]);
                if (alias.length() < 4 || row[i].contains(".")) continue;
                if (!q.contains(alias)) continue;
                if (best == null || alias.length() > best.length()) { best = alias; bestRow = row; }
            }
        }
        return bestRow;
    }

    /** الحزمة المتوقعة لاسم (للاختبار وللإرشاد) */
    public static String aliasTarget(String query) {
        String q = Ar.norm(Ar.plain(query));
        String[] row = exactAliasRow(q);
        if (row == null) row = containAliasRow(q);
        if (row == null) return null;
        for (int i = 1; i < row.length; i++) if (row[i].contains(".")) return row[i];
        return null;
    }

    public static boolean launch(Context c, String pkg) {
        try {
            Intent i = c.getPackageManager().getLaunchIntentForPackage(pkg);
            if (i == null) return false;
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            c.startActivity(i);
            return true;
        } catch (Throwable t) {
            Tracker.log("تعذر فتح " + pkg + ": " + t);
            return false;
        }
    }

    public static boolean openUrl(Context c, String url) {
        try {
            String u = url.trim();
            if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://" + u;
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(u));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** أسماء التطبيقات فقط (لعرضها في السجل) */
    public static List<String> labels(Context c) {
        List<String> out = new ArrayList<String>();
        for (Info in : list(c)) out.add(in.label);
        return out;
    }
}
