package com.voicepilot.app;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** منفّذ الأوامر: يحوّل الأمر إلى فعل حقيقي على الجهاز */
public final class Exec {

    private static Context ctx() {
        return App.c();
    }

    public static long settle(String action) {
        if (action == null) return 600;
        switch (action) {
            case A.OPEN_APP:
            case A.WHATSAPP:
            case A.PHOTO:
            case A.SEARCH_IN:
            case A.CALL:
                return 1900;
            case A.CLICK:
            case A.CLICK_INDEX:
            case A.LONG_PRESS:
            case A.MACRO_RUN:
                return 1000;
            case A.TYPE:
            case A.CLEAR:
            case A.ENTER:
            case A.TAP_ZONE:
                return 600;
            case A.BACK:
            case A.HOME:
            case A.RECENTS:
            case A.NOTIF:
            case A.QUICK:
            case A.READ:
                return 900;
            case A.TRADE:
                return 2200;
            case A.TAP_LOOP:
                return 700;
            case A.CLOSE_FULL:
                return 1200;
            case A.WAIT:
            case A.REPEAT:
                return 0;
            default:
                return 550;
        }
    }

    // ================== التنفيذ ==================

    public static String exec(Cmd c) {
        if (c == null || c.action == null) return "";
        try {
            switch (c.action) {
                case A.OPEN_APP: return openApp(c.arg);
                case A.CLOSE_APP: return closeApp(c.arg);
                case A.CLICK: return click(c.arg);
                case A.CLICK_INDEX: return clickIndex(c.num);
                case A.LONG_PRESS: return longPress(c.arg);
                case A.TAP_ZONE: return tapZone(c.arg);
                case A.TYPE: return type(c.arg);
                case A.CLEAR: return clearText();
                case A.ENTER: return enter();
                case A.SEARCH: return search(c.arg);
                case A.SEARCH_IN: return searchIn(c.arg, c.arg2);
                case A.SCROLL_DOWN: return scroll(1);
                case A.SCROLL_UP: return scroll(-1);
                case A.SCROLL_TOP: return scroll(-2);
                case A.SCROLL_BOTTOM: return scroll(2);
                case A.SWIPE: return swipe(c.arg);
                case A.BACK: return globalKey(AccessibilityService.GLOBAL_ACTION_BACK, "رجعت");
                case A.HOME: return globalKey(AccessibilityService.GLOBAL_ACTION_HOME, "الشاشة الرئيسية");
                case A.RECENTS: return globalKey(AccessibilityService.GLOBAL_ACTION_RECENTS, "التطبيقات الحديثة");
                case A.NOTIF: return globalKey(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS, "الإشعارات");
                case A.QUICK: return globalKey(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS, "الإعدادات السريعة");
                case A.LOCK: return lockScreen();
                case A.POWER: return powerMenu();
                case A.READ: return read();
                case A.VOL_UP: return volume(1);
                case A.VOL_DOWN: return volume(-1);
                case A.MUTE: return mute();
                case A.BRIGHT_UP: return brightness(1);
                case A.BRIGHT_DOWN: return brightness(-1);
                case A.WIFI: return settingsPage("wifi");
                case A.BT: return settingsPage("bt");
                case A.AIRPLANE: return settingsPage("airplane");
                case A.LOCATION: return settingsPage("location");
                case A.DATA: return settingsPage("data");
                case A.URL: return openUrl(c.arg);
                case A.CALL: return call(c.arg);
                case A.WHATSAPP: return whatsapp(c.arg, c.arg2);
                case A.PHOTO: return photo(c.num);
                case A.WAIT: return waitSec(c.num);
                case A.MEDIA: return media(c.arg);
                case A.TAP_XY: return tapXY(c.arg);
                case A.SWIPE_XY: return swipeXY(c.arg);
                case A.TAP_LOOP: return tapLoop(c.arg, c.num);
                case A.CLOSE_FULL: return closeFully();
                case A.CONFIRM: return confirmTap();
                case A.TRADE: return trade(c.arg);
                case A.SETTINGS_NAV: return settingsNav(c.arg);
                case A.LANG: return setLang(c.arg);
                case A.HELP: return help();
                case A.STOP: return "أوقفت الاستماع";
                case A.START: return "أستمع الآن";
                default: return "";
            }
        } catch (Throwable t) {
            Tracker.log("خطأ في التنفيذ (" + c.action + "): " + t);
            return "حدث خطأ أثناء التنفيذ";
        }
    }

    // ================== أدوات ==================

    static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) { }
    }

    static String noAccess() {
        return "خدمة الوصول غير مفعّلة — فعّلها من الصفحة الرئيسية";
    }

    static AccessibilityNodeInfo root() {
        Access a = Access.get();
        if (a == null) return null;
        try { return a.getRootInActiveWindow(); } catch (Throwable t) { return null; }
    }

    /** تنظيف اسم الهدف: إزالة "زر/أيقونة/خانة" و"ال" التعريف لتسهيل المطابقة */
    static String clean(String t) {
        if (t == null) return "";
        String x = t.trim();
        for (int i = 0; i < 3; i++) {
            String y = x.replaceFirst("^(?:ال)?(?:أيقونة|ايقونة|ايقونه|زر|خانة|خانه|حقل|خيار|عنصر|كلمة|كلمه|رابط|button|icon|text|tab|link|the)\\s+", "").trim();
            if (y.equals(x)) break;
            x = y;
        }
        String noAl = x.replaceFirst("^ال", "");
        if (noAl.length() >= 3) return noAl;
        return x;
    }

    static String shortText(String s) {
        if (s == null) return "";
        String x = s.trim().replaceAll("\\s+", " ");
        return x.length() > 40 ? x.substring(0, 40) : x;
    }

    // ================== التطبيقات ==================

    static String openApp(String name) {
        if (Ar.empty(name)) return "قل اسم التطبيق";
        name = name.replaceFirst("^(?:لي|ل|من فضلك|please)\\s+", "").trim();
        Apps.Info in = Apps.find(ctx(), name);
        if (in == null) {
            if (name.contains(".") && !name.contains(" ")) return openUrl(name);
            return "لم أجد تطبيقاً باسم " + name;
        }
        if (Apps.launch(ctx(), in.pkg)) return "فتحت " + in.label;
        // محاولة ثانية عبر النقر على أيقونة التطبيق في الدرج غير ممكنة — نبلغ المستخدم
        return "تعذر فتح " + in.label + " — امنح إذن الظهور فوق التطبيقات";
    }

    static String currentPackage() {
        AccessibilityNodeInfo r = root();
        if (r == null) return "";
        try {
            CharSequence p = r.getPackageName();
            return p == null ? "" : p.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    static String closeApp(String name) {
        Access a = Access.get();
        if (a == null) return noAccess();
        String cur = currentPackage();
        if (!Ar.empty(name) && !name.contains("التطبيق") && !name.toLowerCase().contains("app")) {
            Apps.Info in = Apps.find(ctx(), name);
            if (in != null && !in.pkg.equals(cur)) return in.label + " غير مفتوح الآن";
        }
        a.global(AccessibilityService.GLOBAL_ACTION_BACK);
        sleep(450);
        a.global(AccessibilityService.GLOBAL_ACTION_BACK);
        sleep(450);
        a.global(AccessibilityService.GLOBAL_ACTION_HOME);
        sleep(300);
        return "أغلقت التطبيق";
    }

    // ================== النقر ==================

    static String click(String target) {
        Access a = Access.get();
        if (a == null) return noAccess();
        if (Ar.empty(target)) return "قل ماذا تريد أن أضغط";
        String clean = clean(target);
        for (int attempt = 0; attempt < 3; attempt++) {
            AccessibilityNodeInfo r = root();
            List<Nodes.Match> ms = Nodes.find(r, clean);
            if (ms.isEmpty() && !clean.equals(target)) ms = Nodes.find(r, target);
            if (!ms.isEmpty()) {
                Nodes.Match m = ms.get(0);
                if (Nodes.click(m.node)) return "ضغطت على " + (Ar.empty(m.label) ? target : shortText(m.label));
            }
            // لم نجده: نمرّر ونبحث مرة أخرى (حتى يجده في أي مكان بالصفحة)
            if (attempt == 0) { scroll(1); sleep(500); }
            else if (attempt == 1) { scroll(-2); sleep(500); }
            else sleep(300);
        }
        return "لم أجد \"" + target + "\" على الشاشة";
    }

    static String longPress(String target) {
        Access a = Access.get();
        if (a == null) return noAccess();
        if (Ar.empty(target)) {
            float cx = a.w / 2f, cy = a.h / 2f;
            return a.longPress(cx, cy) ? "ضغطت مطولاً في الوسط" : "تعذر الضغط المطول";
        }
        String clean = clean(target);
        List<Nodes.Match> ms = Nodes.find(root(), clean);
        if (ms.isEmpty() && !clean.equals(target)) ms = Nodes.find(root(), target);
        if (ms.isEmpty()) return "لم أجد \"" + target + "\"";
        boolean ok = Nodes.longClick(ms.get(0).node);
        return ok ? "ضغطت مطولاً على " + shortText(ms.get(0).label) : "تعذر الضغط المطول";
    }

    static String clickIndex(int idx) {
        Access a = Access.get();
        if (a == null) return noAccess();
        AccessibilityNodeInfo r = root();
        if (r == null) return "لا أرى الشاشة";
        List<AccessibilityNodeInfo> cands = new ArrayList<AccessibilityNodeInfo>();
        LinkedHashSet<String> seen = new LinkedHashSet<String>();
        for (AccessibilityNodeInfo n : Nodes.tree(r)) {
            boolean clickable, visible;
            try {
                clickable = n.isClickable();
                visible = n.isVisibleToUser();
            } catch (Throwable t) {
                continue;
            }
            if (!clickable || !visible) continue;
            String lbl = Nodes.label(n).trim();
            if (lbl.length() < 1) continue;
            Rect b = new Rect();
            try { n.getBoundsInScreen(b); } catch (Throwable t) { continue; }
            if (b.width() < 40 || b.height() < 40) continue;
            String key = b.centerX() + ":" + b.centerY();
            if (!seen.add(key)) continue;
            cands.add(n);
        }
        if (cands.isEmpty()) return "لا أجد عناصر قابلة للنقر";
        java.util.Collections.sort(cands, new java.util.Comparator<AccessibilityNodeInfo>() {
            @Override
            public int compare(AccessibilityNodeInfo x, AccessibilityNodeInfo y) {
                Rect rx = new Rect(), ry = new Rect();
                x.getBoundsInScreen(rx);
                y.getBoundsInScreen(ry);
                if (Math.abs(rx.top - ry.top) > 24) return rx.top < ry.top ? -1 : (rx.top == ry.top ? 0 : 1);
                return rx.left < ry.left ? -1 : (rx.left == ry.left ? 0 : 1);
            }
        });
        int index = idx == -1 ? cands.size() - 1 : idx - 1;
        if (index < 0) index = 0;
        if (index >= cands.size()) return "لا يوجد عنصر رقم " + idx;
        AccessibilityNodeInfo n = cands.get(index);
        boolean ok = Nodes.click(n);
        return ok ? "ضغطت على " + shortText(Nodes.label(n)) : "تعذر النقر";
    }

    static String tapZone(String zone) {
        Access a = Access.get();
        if (a == null) return noAccess();
        String z = Ar.norm(zone);
        float x = a.w / 2f, y = a.h / 2f;
        if (z.contains("وسط") || z.contains("منتصف") || z.contains("center") || z.contains("middle")) {
            x = a.w / 2f; y = a.h / 2f;
        } else if (z.contains("اعلي") || z.contains("top")) {
            x = a.w / 2f; y = a.h * 0.2f;
        } else if (z.contains("اسفل") || z.contains("bottom")) {
            x = a.w / 2f; y = a.h * 0.8f;
        } else if (z.contains("يمين") || z.contains("right")) {
            x = a.w * 0.8f; y = a.h / 2f;
        } else if (z.contains("يسار") || z.contains("left")) {
            x = a.w * 0.2f; y = a.h / 2f;
        }
        return a.tap(x, y) ? "ضغطت في " + zone : "تعذر اللمس";
    }

    // ================== الكتابة ==================

    static String type(String text) {
        Access a = Access.get();
        if (a == null) return noAccess();
        if (Ar.empty(text)) return "قل النص الذي تريد كتابته";
        for (int i = 0; i < 3; i++) {
            AccessibilityNodeInfo r = root();
            AccessibilityNodeInfo f = Nodes.focusedInput(r);
            if (f == null) f = Nodes.firstEditable(r);
            if (f != null) {
                if (Nodes.setText(f, text)) return "كتبت: " + shortText(text);
            }
            sleep(350);
        }
        return "لا يوجد حقل كتابة على الشاشة";
    }

    static String clearText() {
        Access a = Access.get();
        if (a == null) return noAccess();
        AccessibilityNodeInfo f = Nodes.focusedInput(root());
        if (f == null) f = Nodes.firstEditable(root());
        if (f == null) return "لا يوجد حقل كتابة";
        return Nodes.setText(f, "") ? "مسحت النص" : "تعذر مسح النص";
    }

    static String enter() {
        Access a = Access.get();
        if (a == null) return noAccess();
        AccessibilityNodeInfo r = root();
        AccessibilityNodeInfo f = Nodes.focusedInput(r);
        if (f != null && Build.VERSION.SDK_INT >= 30) {
            try {
                int id = AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.getId();
                if (f.performAction(id)) return "تم التنفيذ";
            } catch (Throwable ignored) { }
        }
        String[] keys = {"بحث", "search", "go", "انتقال", "ارسال", "إرسال", "send", "دخول"};
        for (String k : keys) {
            List<Nodes.Match> ms = Nodes.find(r, k);
            if (!ms.isEmpty() && Nodes.click(ms.get(0).node)) return "تم التنفيذ";
        }
        return "لم أجد زر تنفيذ — قل: اضغط على بحث";
    }

    static String search(String q) {
        if (Ar.empty(q)) return "قل ماذا أبحث عنه";
        Access a = Access.get();
        if (a != null) {
            AccessibilityNodeInfo r = root();
            AccessibilityNodeInfo f = Nodes.firstEditable(r);
            if (f != null && Nodes.setText(f, q)) {
                sleep(300);
                enter();
                return "بحثت عن " + shortText(q);
            }
        }
        try {
            Intent i = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/search?q=" + Uri.encode(q)));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx().startActivity(i);
            return "بحثت في جوجل عن " + shortText(q);
        } catch (Throwable t) {
            return "تعذر البحث";
        }
    }

    static String searchIn(String app, String q) {
        if (Ar.empty(q)) return "قل ماذا أبحث عنه";
        String a = Ar.norm(app);
        try {
            if (a.contains("يوتيوب") || a.contains("youtube")) {
                Intent i = new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(q)));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx().startActivity(i);
                return "أبحث في يوتيوب عن " + shortText(q);
            }
            if (a.contains("جوجل") || a.contains("google") || a.contains("كروم") || a.contains("chrome")
                    || a.contains("المتصفح") || a.contains("browser")) {
                return search(q);
            }
            if (a.contains("خرائط") || a.contains("maps")) {
                Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(q)));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx().startActivity(i);
                return "أبحث في الخرائط عن " + shortText(q);
            }
            if (a.contains("بلاي") || a.contains("play") || a.contains("متجر")) {
                Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=" + Uri.encode(q)));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx().startActivity(i);
                return "أبحث في المتجر عن " + shortText(q);
            }
        } catch (Throwable ignored) { }

        // تطبيقات أخرى: افتحها ثم اكتب في خانة البحث
        String res = openApp(app);
        sleep(2200);
        AccessibilityNodeInfo r = root();
        AccessibilityNodeInfo f = Nodes.focusedInput(r);
        if (f == null) f = Nodes.firstEditable(r);
        if (f != null && Nodes.setText(f, q)) {
            sleep(400);
            enter();
            return "بحثت في " + app + " عن " + shortText(q);
        }
        return res;
    }

    // ================== التمرير ==================

    static String scroll(int dir) {
        Access a = Access.get();
        if (a == null) return noAccess();
        int repeats = (dir == 2 || dir == -2) ? 6 : 1;
        int action = dir > 0 ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD;
        String msg = dir > 0 ? "مررت لأسفل" : "مررت لأعلى";
        if (dir == 2) msg = "ذهبت إلى الأسفل";
        if (dir == -2) msg = "ذهبت إلى الأعلى";

        boolean any = false;
        for (int i = 0; i < repeats; i++) {
            boolean done = false;
            AccessibilityNodeInfo r = root();
            if (r != null) {
                for (AccessibilityNodeInfo n : Nodes.tree(r)) {
                    try {
                        if (n.isScrollable() && n.isVisibleToUser()) {
                            if (n.performAction(action)) { done = true; any = true; break; }
                        }
                    } catch (Throwable ignored) { }
                }
            }
            if (!done) {
                float cx = a.w / 2f;
                float from = dir > 0 ? a.h * 0.78f : a.h * 0.28f;
                float to = dir > 0 ? a.h * 0.28f : a.h * 0.78f;
                if (a.swipe(cx, from, cx, to, 280)) any = true;
            }
            sleep(dir == 2 || dir == -2 ? 260 : 120);
        }
        return any ? msg : "تعذر التمرير";
    }

    static String swipe(String dir) {
        Access a = Access.get();
        if (a == null) return noAccess();
        String d = Ar.norm(dir);
        float cy = a.h * 0.5f;
        boolean right = d.contains("يمين") || d.contains("right");
        float x1 = right ? a.w * 0.2f : a.w * 0.8f;
        float x2 = right ? a.w * 0.8f : a.w * 0.2f;
        return a.swipe(x1, cy, x2, cy, 250) ? "سحبت " + dir : "تعذر السحب";
    }

    // ================== لمس حر / ألعاب ==================

    static String tapXY(String spec) {
        Access a = Access.get();
        if (a == null) return noAccess();
        try {
            String[] p = spec.split(",");
            float x = Float.parseFloat(p[0].trim());
            float y = Float.parseFloat(p[1].trim());
            return a.tap(x, y) ? "لمست " + (int) x + "," + (int) y : "تعذر اللمس";
        } catch (Throwable t) {
            return "إحداثيات غير صحيحة";
        }
    }

    static String swipeXY(String spec) {
        Access a = Access.get();
        if (a == null) return noAccess();
        try {
            String[] p = spec.split(",");
            float x1 = Float.parseFloat(p[0].trim()), y1 = Float.parseFloat(p[1].trim());
            float x2 = Float.parseFloat(p[2].trim()), y2 = Float.parseFloat(p[3].trim());
            return a.swipe(x1, y1, x2, y2, 320) ? "سحبت من " + (int) x1 + "," + (int) y1 + " إلى " + (int) x2 + "," + (int) y2
                    : "تعذر السحب";
        } catch (Throwable t) {
            return "إحداثيات غير صحيحة";
        }
    }

    static String tapLoop(String target, int times) {
        Access a = Access.get();
        if (a == null) return noAccess();
        if (times < 1) times = 1;
        if (times > 200) times = 200;
        int done = 0;
        for (int i = 0; i < times; i++) {
            if (Ar.empty(target)) {
                if (a.tap(a.w / 2f, a.h / 2f)) done++;
            } else {
                List<Nodes.Match> ms = Nodes.find(root(), clean(target));
                if (!ms.isEmpty() && Nodes.click(ms.get(0).node)) done++;
                else break;
            }
            sleep(220);
        }
        return Ar.empty(target) ? ("ضغطت " + done + " مرة في الوسط") : ("ضغطت " + done + " مرة على " + shortText(target));
    }

    // ================== الخروج الكامل ==================

    static String homePackages() {
        StringBuilder b = new StringBuilder();
        try {
            android.content.pm.PackageManager pm = ctx().getPackageManager();
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            java.util.List<android.content.pm.ResolveInfo> ris = pm.queryIntentActivities(i, 0);
            for (android.content.pm.ResolveInfo ri : ris) {
                if (ri.activityInfo != null) b.append(ri.activityInfo.packageName).append(',');
            }
        } catch (Throwable ignored) { }
        return b.toString();
    }

    static boolean isHome(String pkg) {
        if (pkg == null || pkg.isEmpty()) return true;
        if (pkg.contains("launcher") || pkg.contains("home") || pkg.contains("com.android.systemui")) return true;
        return homePackages().contains(pkg + ",");
    }

    /** الخروج من أي تطبيق/لعبة: رجوع متكرر + الرئيسية + إغلاق البطاقة من «الحديثة» */
    static String closeFully() {
        Access a = Access.get();
        if (a == null) return noAccess();
        String before = currentPackage();
        for (int i = 0; i < 8; i++) {
            String cur = currentPackage();
            if (isHome(cur)) break;
            a.global(AccessibilityService.GLOBAL_ACTION_BACK);
            sleep(400);
        }
        a.global(AccessibilityService.GLOBAL_ACTION_HOME);
        sleep(500);

        // إغلاق فعلي للتطبيق من قائمة التطبيقات الحديثة
        if (!Ar.empty(before) && !isHome(before)) {
            a.global(AccessibilityService.GLOBAL_ACTION_RECENTS);
            sleep(900);
            a.swipe(a.w * 0.5f, a.h * 0.55f, a.w * 0.5f, a.h * 0.08f, 260);
            sleep(700);
            a.global(AccessibilityService.GLOBAL_ACTION_HOME);
            sleep(400);
        }
        Tracker.log("خرجت من " + before);
        return "خرجت من التطبيق وأغلقته";
    }

    // ================== التأكيد والشراء ==================

    static String confirmTap() {
        Access a = Access.get();
        if (a == null) return noAccess();
        if (!Prefs.bool("money", true)) return "الأوامر المالية معطّلة من الإعدادات";
        String[] labels = {"تأكيد", "تاكيد", "تأكيد الشراء", "confirm", "شراء", "buy", "نعم", "yes", "موافق", "ok", "إرسال", "send"};
        for (String k : labels) {
            List<Nodes.Match> ms = Nodes.find(root(), k);
            if (!ms.isEmpty() && Nodes.click(ms.get(0).node)) {
                Tracker.log("ضغطت التأكيد: " + k);
                return "ضغطت «" + k + "» — تحقّق من الشاشة";
            }
        }
        return "لم أجد زر تأكيد على الشاشة";
    }

    static Apps.Info findTradingApp() {
        String[] keys = {"تداول", "تداولات", "بورصه", "بورصة", "اسهم", "trading", "trade", "broker", "forex",
                "binance", "etoro", "xtb", "quotex", "pocket option", "iq option", "plus500", "metatrader",
                "exness", "xm", "trading212", "olymptrade", "thndr", "baraka", "stake", "invest"};
        java.util.List<Apps.Info> all = Apps.list(ctx());
        for (Apps.Info in : all) {
            String lbl = Ar.norm(in.label), pkg = in.pkg.toLowerCase();
            for (String k : keys) {
                String kk = Ar.norm(k);
                if (lbl.contains(kk) || pkg.contains(k)) return in;
            }
        }
        return null;
    }

    /** فتح تطبيق التداول والبحث عن السهم والوصول لزر الشراء (يتوقف قبل التأكيد النهائي) */
    static String trade(String symbol) {
        if (Ar.empty(symbol)) return "قل اسم السهم أو رمزه";
        Apps.Info app = findTradingApp();
        if (app == null) {
            return "لم أجد تطبيق تداول مثبتاً — قل: افتح <اسم التطبيق> ثم:اشتري سهم <الرمز>";
        }
        if (Apps.launch(ctx(), app.pkg)) {
            sleep(3200);
        } else {
            return "تعذر فتح " + app.label;
        }

        // البحث عن السهم
        AccessibilityNodeInfo r = root();
        AccessibilityNodeInfo f = Nodes.focusedInput(r);
        if (f == null) f = Nodes.firstEditable(r);
        if (f == null) {
            List<Nodes.Match> s = Nodes.find(r, "بحث");
            if (s.isEmpty()) s = Nodes.find(r, "search");
            if (!s.isEmpty()) {
                Nodes.click(s.get(0).node);
                sleep(1000);
            }
            f = Nodes.focusedInput(root());
        }
        if (f != null) {
            Nodes.setText(f, symbol);
            sleep(1800);
        }

        // اختيار أول نتيجة
        clickIndex(1);
        sleep(2200);

        // زر الشراء
        String[] buy = {"شراء", "buy", "trade", "تداول", "اشتري"};
        boolean opened = false;
        for (String k : buy) {
            List<Nodes.Match> ms = Nodes.find(root(), k);
            if (!ms.isEmpty() && Nodes.click(ms.get(0).node)) { opened = true; break; }
        }
        sleep(1500);
        if (opened) {
            return "فتحت الشراء لـ " + symbol + " — قل «أكد» لأضغط زر التأكيد النهائي، أو أكمل يدوياً";
        }
        return "لم أجد زر الشراء — الصفحة مفتوحة على " + symbol + "، أكمل يدوياً";
    }

    /**
     * التنقّل داخل الإعدادات بضغطات حقيقية.
     * كل خطوة قد تحمل بدائل مفصولة بـ ~ (مثال: «شريط التنقل~طريقة التنقل»)،
     * وإن لم نجد الخطوة نستخدم بحث الإعدادات تلقائياً — ثم نكمل بقية الخطوات.
     */
    static String settingsNav(String path) {
        if (Ar.empty(path)) return "✖ حدّد ما تريد تفعيله";
        Access a = Access.get();
        if (a == null) return noAccess();
        settingsPage("main");
        sleep(2000);

        String[] steps = path.split("\\|");
        StringBuilder done = new StringBuilder();
        for (int si = 0; si < steps.length; si++) {
            if (Ar.empty(steps[si])) continue;
            String[] alts = steps[si].split("~");
            boolean ok = false;
            String last = "";
            for (String alt : alts) {
                String r = click(alt);
                last = r;
                if (!r.startsWith("لم أجد")) { ok = true; done.append(alt).append(" ← "); break; }
            }
            if (!ok) {
                String r = settingsSearch(alts[0]);
                if (!r.startsWith("لم أجد") && !r.startsWith("تعذر")) {
                    ok = true;
                    done.append(alts[0]).append(" (عبر بحث الإعدادات) ← ");
                } else {
                    return "✖ توقفت عند «" + alts[0] + "» داخل الإعدادات";
                }
            }
            sleep(1300);
        }
        String out = done.toString();
        if (out.endsWith(" ← ")) out = out.substring(0, out.length() - 3);
        return "✔ نفّذت داخل الإعدادات: " + out;
    }

    /** بحث داخل شاشة الإعدادات (حل يعمل مع كل الشركات) */
    static String settingsSearch(String q) {
        try {
            settingsPage("main");
            sleep(1500);
            String r = click("بحث في الإعدادات");
            if (r.startsWith("لم أجد")) r = click("بحث");
            if (r.startsWith("لم أجد")) r = click("Search settings");
            if (r.startsWith("لم أجد")) r = click("Search");
            if (r.startsWith("لم أجد")) return r;
            sleep(1000);
            type(q);
            sleep(1800);
            String c = click(q);
            if (c.startsWith("لم أجد")) {
                // أول نتيجة في القائمة
                c = clickIndex(0);
            }
            Tracker.log("بحث الإعدادات عن «" + q + "»: " + c);
            return c;
        } catch (Throwable t) {
            return "تعذر البحث في الإعدادات: " + t;
        }
    }

    // ================== النظام ==================

    static String globalKey(int key, String msg) {
        Access a = Access.get();
        if (a == null) return noAccess();
        return a.global(key) ? msg : "تعذر التنفيذ — فعّل خدمة الوصول";
    }

    static String lockScreen() {
        Access a = Access.get();
        if (a == null) return noAccess();
        if (Build.VERSION.SDK_INT >= 28) {
            return a.lockScreen() ? "أقفلت الشاشة" : "تعذر قفل الشاشة";
        }
        return "قفل الشاشة يحتاج أندرويد 9 أو أحدث";
    }

    static String powerMenu() {
        Access a = Access.get();
        if (a == null) return noAccess();
        if (Build.VERSION.SDK_INT >= 30) {
            return a.powerMenu() ? "فتحت قائمة الطاقة" : "تعذر فتح قائمة الطاقة";
        }
        return "قائمة الطاقة تحتاج أندرويد 11 أو أحدث";
    }

    static String read() {
        Access a = Access.get();
        if (a == null) return noAccess();
        AccessibilityNodeInfo r = root();
        if (r == null) return "لا أرى الشاشة الآن";
        LinkedHashSet<String> parts = new LinkedHashSet<String>();
        for (AccessibilityNodeInfo n : Nodes.tree(r)) {
            try {
                if (!n.isVisibleToUser()) continue;
            } catch (Throwable t) {
                continue;
            }
            String lbl = Nodes.label(n).trim().replaceAll("\\s+", " ");
            if (lbl.isEmpty() || lbl.length() > 90) continue;
            parts.add(lbl);
            if (parts.size() >= 40) break;
        }
        if (parts.isEmpty()) return "الشاشة لا تحتوي نصوصاً مقروءة";
        StringBuilder b = new StringBuilder();
        for (String p : parts) {
            if (b.length() > 0) b.append(" ، ");
            b.append(p);
            if (b.length() > 500) break;
        }
        Tracker.log("محتوى الشاشة: " + b);
        return b.toString();
    }

    static String volume(int dir) {
        try {
            AudioManager am = (AudioManager) ctx().getSystemService(Context.AUDIO_SERVICE);
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                    dir > 0 ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER,
                    AudioManager.FLAG_SHOW_UI);
            int v = am.getStreamVolume(AudioManager.STREAM_MUSIC);
            int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            return "الصوت الآن " + v + " من " + max;
        } catch (Throwable t) {
            return "تعذر تغيير الصوت";
        }
    }

    static String mute() {
        try {
            AudioManager am = (AudioManager) ctx().getSystemService(Context.AUDIO_SERVICE);
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI);
            return "كتمت الصوت";
        } catch (Throwable t) {
            return "تعذر الكتم";
        }
    }

    static String brightness(int dir) {
        try {
            if (Build.VERSION.SDK_INT >= 23 && !Settings.System.canWrite(ctx())) {
                Intent i = new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:" + ctx().getPackageName()));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx().startActivity(i);
                return "امنح إذن تعديل الإعدادات لتغيير السطوع";
            }
            int cur = Settings.System.getInt(ctx().getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128);
            int next = Math.max(10, Math.min(255, cur + (dir > 0 ? 45 : -45)));
            Settings.System.putInt(ctx().getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, next);
            return "السطوع الآن " + Math.round(next * 100f / 255f) + "%";
        } catch (Throwable t) {
            return "تعذر تغيير السطوع";
        }
    }

    static String settingsPage(String key) {
        try {
            Intent i;
            if ("wifi".equals(key)) {
                if (Build.VERSION.SDK_INT >= 29) {
                    i = new Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY);
                } else {
                    i = new Intent(Settings.ACTION_WIFI_SETTINGS);
                }
            } else if ("bt".equals(key)) {
                i = new Intent(Settings.ACTION_BLUETOOTH_SETTINGS);
            } else if ("airplane".equals(key)) {
                i = new Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS);
            } else if ("location".equals(key)) {
                i = new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS);
            } else if ("data".equals(key)) {
                i = new Intent(Settings.ACTION_DATA_ROAMING_SETTINGS);
            } else {
                i = new Intent(Settings.ACTION_SETTINGS);
            }
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx().startActivity(i);
            return "فتحت الإعدادات";
        } catch (Throwable t) {
            try {
                Intent i = new Intent(Settings.ACTION_SETTINGS);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx().startActivity(i);
                return "فتحت الإعدادات";
            } catch (Throwable t2) {
                return "تعذر فتح الإعدادات";
            }
        }
    }

    static String openUrl(String url) {
        if (Ar.empty(url)) return "قل الرابط";
        return Apps.openUrl(ctx(), url) ? "فتحت الرابط" : "تعذر فتح الرابط";
    }

    // ================== الاتصال والرسائل ==================

    static String call(String target) {
        if (Ar.empty(target)) return "قل الرقم أو الاسم";
        String digits = target.replaceAll("[^0-9+]", "");
        try {
            if (digits.length() >= 3) {
                Intent i = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + digits));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx().startActivity(i);
                return "فتحت لوحة الاتصال بالرقم " + digits;
            }
            // اسم: افتح تطبيق الهاتف وابحث عن الاسم
            String r = openApp("الهاتف");
            sleep(1600);
            AccessibilityNodeInfo root = root();
            AccessibilityNodeInfo f = Nodes.firstEditable(root);
            if (f != null) {
                Nodes.setText(f, target);
                sleep(1200);
                List<AccessibilityNodeInfo> hits = Nodes.clickableInList(root(), target);
                if (!hits.isEmpty()) {
                    Nodes.click(hits.get(0));
                    sleep(800);
                    return "فتحت جهة الاتصال " + target;
                }
            }
            return "فتحت الهاتف — اكتب الاسم: " + target + " (" + r + ")";
        } catch (Throwable t) {
            return "تعذر الاتصال";
        }
    }

    static String whatsapp(String name, String msg) {
        if (Ar.empty(name)) return "قل اسم الشخص";
        try {
            String r = openApp("واتساب");
            sleep(2500);

            // 1) البحث
            AccessibilityNodeInfo root = root();
            AccessibilityNodeInfo f = Nodes.focusedInput(root);
            if (f == null) f = Nodes.firstEditable(root);
            if (f != null) {
                Nodes.setText(f, name);
            } else {
                List<Nodes.Match> s = Nodes.find(root, "بحث");
                if (!s.isEmpty()) {
                    Nodes.click(s.get(0).node);
                    sleep(900);
                    root = root();
                    f = Nodes.focusedInput(root);
                    if (f != null) Nodes.setText(f, name);
                }
            }
            sleep(1800);

            // 2) اختيار المحادثة
            root = root();
            List<AccessibilityNodeInfo> hits = Nodes.clickableInList(root, name);
            if (!hits.isEmpty()) {
                Nodes.click(hits.get(0));
            } else {
                String idx = clickIndex(1);
                Tracker.log("لم أجد " + name + " — " + idx);
            }
            sleep(1600);

            if (Ar.empty(msg)) return "فتحت محادثة " + name;

            // 3) كتابة الرسالة
            root = root();
            f = Nodes.focusedInput(root);
            if (f == null) f = Nodes.firstEditable(root);
            if (f == null) return "لم أجد حقل الكتابة في واتساب";
            if (!Nodes.setText(f, msg)) return "تعذرت كتابة الرسالة";
            sleep(700);

            // 4) الإرسال
            String[] sendKeys = {"إرسال", "ارسال", "send", "Send"};
            for (String k : sendKeys) {
                List<Nodes.Match> s = Nodes.find(root(), k);
                if (!s.isEmpty() && Nodes.click(s.get(0).node)) {
                    Tracker.log("تم الإرسال إلى " + name + ": " + msg);
                    return "أرسلت إلى " + name + ": " + shortText(msg);
                }
            }
            return "كتبت الرسالة — اضغط إرسال (" + r + ")";
        } catch (Throwable t) {
            Tracker.log("خطأ واتساب: " + t);
            return "تعذر إرسال رسالة واتساب";
        }
    }

    static String photo(int front) {
        try {
            Intent i = new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx().startActivity(i);
            sleep(2800);
            String[] keys = {"shutter", "capture", "تصوير", "التقاط", "التقط", "take photo", "camera shutter", "photo"};
            for (String k : keys) {
                List<Nodes.Match> ms = Nodes.find(root(), k);
                if (!ms.isEmpty() && Nodes.click(ms.get(0).node)) return "التقطت صورة";
            }
            return "فتحت الكاميرا — لم أجد زر التصوير";
        } catch (Throwable t) {
            return "تعذر فتح الكاميرا";
        }
    }

    static String waitSec(int sec) {
        if (sec <= 0) sec = 2;
        sleep(sec * 1000L);
        return "انتظرت " + sec + " ثانية";
    }

    static String media(String what) {
        try {
            AudioManager am = (AudioManager) ctx().getSystemService(Context.AUDIO_SERVICE);
            int key;
            String msg;
            if ("next".equals(what)) { key = KeyEvent.KEYCODE_MEDIA_NEXT; msg = "المقطع التالي"; }
            else if ("prev".equals(what)) { key = KeyEvent.KEYCODE_MEDIA_PREVIOUS; msg = "المقطع السابق"; }
            else { key = KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE; msg = "تشغيل/إيقاف الموسيقى"; }
            long now = android.os.SystemClock.uptimeMillis();
            am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, key, 0));
            am.dispatchMediaKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, key, 0));
            return msg;
        } catch (Throwable t) {
            return "تعذر التحكم بالوسائط";
        }
    }

    static String setLang(String lang) {
        String l = Ar.norm(lang);
        if (l.contains("عرب")) Prefs.set("lang", "ar");
        else if (l.contains("انجليز") || l.contains("english")) Prefs.set("lang", "en");
        else Prefs.set("lang", "auto");
        return "غيّرت اللغة — أعد تشغيل الاستماع";
    }

    static String help() {
        return "أستطيع: فتح التطبيقات، الضغط على أي زر بالاسم، الكتابة، البحث، التمرير، الرجوع، الصوت، السطوع، قراءة الشاشة، الاتصال، إرسال واتساب، التصوير، والماكرو.";
    }

    /** هل الجهاز مقفل؟ */
    public static boolean locked() {
        try {
            KeyguardManager km = (KeyguardManager) ctx().getSystemService(Context.KEYGUARD_SERVICE);
            return km != null && km.isKeyguardLocked();
        } catch (Throwable t) {
            return false;
        }
    }
}
