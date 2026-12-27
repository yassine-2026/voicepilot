package com.voicepilot.app;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * محلّل الأوامر: عربي + إنجليزي، يعمل محلياً وبدون إنترنت.
 * يستخدم تطبيعاً بنفس الطول كي تبقى مواضع النصوص (الوسائط) صحيحة.
 */
public final class Parser {

    private static final int F = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    public static List<Cmd> parse(String raw) {
        List<Cmd> out = new ArrayList<Cmd>();
        if (raw == null) return out;
        String t = Ar.soft(raw);
        if (t.isEmpty()) return out;

        // أوامر مركّبة: "افتح واتساب ثم اضغط على البحث"
        String[] parts = t.split("(?i)\\s+ثم\\s+|\\s+then\\s+|\\s+وبعدها\\s+|\\s+وبعد\\s+|\\s*;\\s*|\\s*؛\\s*");
        for (String p : parts) {
            String one = p.trim();
            if (one.isEmpty()) continue;
            Cmd c = one(one);
            if (c != null) out.add(c);
        }
        return out;
    }

    // ================== أدوات ==================

    private static String[] g(String t, String regex) {
        String n = Ar.norm(t);
        try {
            Matcher m = Pattern.compile(Ar.fold(regex), F).matcher(n);
            if (!m.find()) return null;
            String a = "";
            String b = "";
            if (m.groupCount() >= 1 && m.group(1) != null) a = t.substring(m.start(1), m.end(1)).trim();
            if (m.groupCount() >= 2 && m.group(2) != null) b = t.substring(m.start(2), m.end(2)).trim();
            return new String[]{a, b};
        } catch (Throwable e) {
            return null;
        }
    }

    /** تطبيع النصوص الثابتة مرة واحدة (مع تخزين مؤقت) */
    private static final java.util.HashMap<String, String> NC = new java.util.HashMap<String, String>();

    private static String N(String s) {
        String v = NC.get(s);
        if (v == null) {
            v = Ar.norm(s);
            NC.put(s, v);
        }
        return v;
    }

    /** استخراج حتى 4 مجموعات من مطابقة regex */
    private static String[] graw(String t, String regex) {
        String n = Ar.norm(t);
        try {
            Matcher m = Pattern.compile(Ar.fold(regex), F).matcher(n);
            if (!m.find()) return null;
            int gc = m.groupCount();
            String[] out = new String[gc];
            for (int i = 1; i <= gc; i++) {
                out[i - 1] = (m.group(i) == null) ? "" : t.substring(m.start(i), m.end(i)).trim();
            }
            return out;
        } catch (Throwable e) {
            return null;
        }
    }

    private static boolean eq(String n, String... alts) {
        for (String a : alts) if (n.equals(N(a))) return true;
        return false;
    }

    private static boolean has(String n, String... alts) {
        for (String a : alts) if (n.contains(N(a))) return true;
        return false;
    }

    private static int ordinal(String s) {
        String x = Ar.norm(s);
        if (x.contains("اول")) return 1;
        if (x.contains("ثاني") || x.contains("تاني")) return 2;
        if (x.contains("ثالث") || x.contains("تالت")) return 3;
        if (x.contains("رابع")) return 4;
        if (x.contains("خامس")) return 5;
        if (x.contains("اخير")) return -1;
        if (x.contains("first")) return 1;
        if (x.contains("second")) return 2;
        if (x.contains("third")) return 3;
        if (x.contains("fourth")) return 4;
        if (x.contains("fifth")) return 5;
        if (x.contains("last")) return -1;
        return 0;
    }

    private static boolean clickVerb(String n) {
        return has(n, "اضغط", "انقر", "اختر", "حدد", "المس", "دوس", "دق", "click", "tap", "press", "select", "touch");
    }

    // ================== التحليل ==================

    private static Cmd one(String t) {
        String n = Ar.norm(t);
        Cmd c;

        // ------- تنقّل داخل الإعدادات (عربي/إنجليزي) -------
        if (has(n, "التنقل بالايماءات", "التنقل بالايماءات", "gesture navigation", "التنقل بالايماء")) {
            c = new Cmd(A.SETTINGS_NAV, "شريط التنقل~طريقة التنقل|الإيماءات~التنقل بالإيماءات");
            c.raw = t;
            return c;
        }
        if (has(n, "التنقل بالازرار", "التنقل بثلاث ازرار", "navigation buttons", "3 button navigation")) {
            c = new Cmd(A.SETTINGS_NAV, "شريط التنقل~طريقة التنقل|الأزرار~التنقل بأزرار");
            c.raw = t;
            return c;
        }

        // ------- وكيل ذكي ينفّذ مهمة كاملة -------
        String[] ag = g(t, "^(?:دبر|دبّر|سو|نفذ المهمه|اعمل مهمه|تصرف|وكيل|agent)\\s+(.+)$");
        if (ag != null && !ag[0].isEmpty()) {
            c = new Cmd(A.AGENT, ag[0]); c.raw = t; return c;
        }

        // ------- مساعدة -------
        if (eq(n, "مساعده", "مساعده صوتيه", "الاوامر", "قائمه الاوامر", "help", "commands",
                "ماذا تستطيع", "ماذا يمكنك ان تفعل", "ماذا تفعل")) {
            c = new Cmd(A.HELP);
            c.raw = t;
            return c;
        }

        // ------- إيقاف / بدء الاستماع -------
        if (eq(n, "توقف", "توقفي", "اسكت", "اصمت", "اوقف الاستماع", "توقف عن الاستماع", "وقف", "اقف", "توقف عن الكلام",
                "stop", "stop listening", "quiet", "be quiet", "silence")) {
            c = new Cmd(A.STOP);
            c.raw = t;
            return c;
        }
        if (eq(n, "ابدا", "استمع", "انصت", "ابدا الاستماع", "start", "start listening", "listen")) {
            c = new Cmd(A.START);
            c.raw = t;
            return c;
        }

        // ------- أزرار النظام -------
        if (eq(n, "رجوع", "ارجع", "الخلف", "للخلف", "عد", "back", "go back")) {
            c = new Cmd(A.BACK); c.raw = t; return c;
        }
        if (eq(n, "الرئيسيه", "الشاشه الرئيسيه", "الصفحه الرئيسيه", "للرئيسيه", "روح للرئيسيه", "روح للرئيسيه", "home", "go home", "main screen")) {
            c = new Cmd(A.HOME); c.raw = t; return c;
        }
        if (eq(n, "التطبيقات الحديثه", "التطبيقات المفتوحه", "البرامج المفتوحه", "المهام",
                "recents", "recent apps", "recent", "app switcher")) {
            c = new Cmd(A.RECENTS); c.raw = t; return c;
        }
        if (eq(n, "الاشعارات", "لوحه الاشعارات", "اشعارات", "notifications", "notification panel", "notification shade")) {
            c = new Cmd(A.NOTIF); c.raw = t; return c;
        }
        if (eq(n, "الاعدادات السريعه", "لوحه التحكم", "quick settings", "quick panel")) {
            c = new Cmd(A.QUICK); c.raw = t; return c;
        }
        if (eq(n, "اقفل الشاشه", "اغلق الشاشه", "قفل الشاشه", "اقفل الجهاز", "lock", "lock screen")) {
            c = new Cmd(A.LOCK); c.raw = t; return c;
        }
        if (eq(n, "قائمه الطاقه", "زر الطاقه", "power menu", "power button")) {
            c = new Cmd(A.POWER); c.raw = t; return c;
        }

        // ------- قراءة الشاشة -------
        if (eq(n, "اقرا الشاشه", "اقرا لي", "اقرا لي الشاشه", "ماذا علي الشاشه", "ماذا في الشاشه",
                "read", "read screen", "read the screen", "what is on the screen")) {
            c = new Cmd(A.READ); c.raw = t; return c;
        }

        // ------- الصوت والسطوع -------
        if (eq(n, "زد الصوت", "ارفع الصوت", "علي الصوت", "زود الصوت", "الصوت اعلي", "زيد الصوت", "كبر الصوت", "علي صوتك",
                "volume up", "louder", "increase volume", "turn it up")) {
            c = new Cmd(A.VOL_UP); c.raw = t; return c;
        }
        if (eq(n, "انقص الصوت", "اخفض الصوت", "قلل الصوت", "نزل الصوت", "خفض الصوت", "نقص الصوت", "صغر الصوت",
                "volume down", "quieter", "decrease volume", "turn it down")) {
            c = new Cmd(A.VOL_DOWN); c.raw = t; return c;
        }
        if (eq(n, "اكتم", "كتم", "اكتم الصوت", "كتم الصوت", "وضع الصامت", "صامت", "mute", "mute volume", "silent")) {
            c = new Cmd(A.MUTE); c.raw = t; return c;
        }
        if (eq(n, "زد السطوع", "ارفع السطوع", "علي السطوع", "brightness up", "increase brightness")) {
            c = new Cmd(A.BRIGHT_UP); c.raw = t; return c;
        }
        if (eq(n, "انقص السطوع", "اخفض السطوع", "قلل السطوع", "brightness down", "decrease brightness")) {
            c = new Cmd(A.BRIGHT_DOWN); c.raw = t; return c;
        }

        // ------- إعدادات النظام -------
        if (eq(n, "الواي فاي", "واي فاي", "الوايفاي", "wifi", "wi fi", "افتح الواي فاي",
                "شغل الواي فاي", "wifi settings", "اعدادات الواي فاي")) {
            c = new Cmd(A.WIFI); c.raw = t; return c;
        }
        if (eq(n, "البلوتوث", "بلوتوث", "bluetooth", "افتح البلوتوث", "شغل البلوتوث", "bluetooth settings")) {
            c = new Cmd(A.BT); c.raw = t; return c;
        }
        if (eq(n, "وضع الطيران", "الطيران", "airplane mode", "flight mode")) {
            c = new Cmd(A.AIRPLANE); c.raw = t; return c;
        }
        if (eq(n, "الموقع", "الموقع الجغرافي", "gps", "location", "location settings")) {
            c = new Cmd(A.LOCATION); c.raw = t; return c;
        }
        if (eq(n, "بيانات الجوال", "البيانات", "الانترنت", "mobile data", "data settings")) {
            c = new Cmd(A.DATA); c.raw = t; return c;
        }

        // ------- التمرير -------
        if (eq(n, "اعلي الشاشه", "اعلي الصفحه", "اعلي القائمه", "top", "scroll to top", "go to top", "بدايه الصفحه")) {
            c = new Cmd(A.SCROLL_TOP); c.raw = t; return c;
        }
        if (eq(n, "اسفل الشاشه", "اسفل الصفحه", "اسفل القائمه", "bottom", "scroll to bottom", "go to bottom", "نهايه الصفحه")) {
            c = new Cmd(A.SCROLL_BOTTOM); c.raw = t; return c;
        }
        if (eq(n, "مرر لاسفل", "مرر اسفل", "اسحب لاسفل", "اسفل", "تحت", "للاسفل", "مرر تحت", "نزل", "نزل لتحت",
                "scroll down", "down", "page down", "scroll")) {
            c = new Cmd(A.SCROLL_DOWN); c.raw = t; return c;
        }
        if (eq(n, "مرر لاعلي", "مرر اعلي", "اسحب لاعلي", "اعلي", "فوق", "لل اعلي", "مرر فوق", "طلع", "طلع لفوق",
                "scroll up", "up", "page up")) {
            c = new Cmd(A.SCROLL_UP); c.raw = t; return c;
        }

        // ------- السحب الأفقي -------
        String[] sw = g(t, "^(?:اسحب|مرر|swipe|slide)\\s+(يمين|يسار|right|left)$");
        if (sw != null) {
            c = new Cmd(A.SWIPE, sw[0]); c.raw = t; return c;
        }

        // ------- اللمس في منطقة -------
        String[] tz = g(t, "^(?:اضغط|انقر|المس|tap|click|touch)\\s+(?:في|علي|on)\\s+(الوسط|المنتصف|وسط|الاعلي|اعلي|الاسفل|اسفل|اليمين|يمين|اليسار|يسار|center|middle|top|bottom|left|right)$");
        if (tz != null) {
            c = new Cmd(A.TAP_ZONE, tz[0]); c.raw = t; return c;
        }

        // ------- انتر -------
        if (eq(n, "اضغط انتر", "اضغط ادخال", "اضغط علي انتر", "انتر", "ادخال", "enter", "press enter",
                "اضغط بحث", "اضغط علي بحث", "اضغط زر البحث")) {
            c = new Cmd(A.ENTER); c.raw = t; return c;
        }

        // ------- ضغط مطوّل -------
        String[] lp = g(t, "^(?:اضغط|انقر|المس|دوس)\\s+(?:مطولا|طويلا|باستمرار|مع الاستمرار|long press|hold)\\s*(?:علي|on)?\\s*(.+)$|^(?:long press|hold)\\s+(.+)$");
        if (lp != null) {
            String arg = !lp[0].isEmpty() ? lp[0] : lp[1];
            c = new Cmd(A.LONG_PRESS, arg); c.raw = t; return c;
        }

        // ------- ترتيب العناصر (الأول/الثاني…) -------
        int ord = ordinal(n);
        if (ord != 0 && clickVerb(n) && !has(n, "مطولا", "طويلا", "long")) {
            c = new Cmd(A.CLICK_INDEX);
            c.num = ord;
            c.arg = t;
            c.raw = t;
            return c;
        }

        // ------- الكتابة -------
        String[] ty = g(t, "^(?:اكتب|اكتبي|اكتب لي|ادخل النص|ادخل نص|type|write|type text)\\s+(?:في\\s+(?:خانه|حقل|مربع)\\s*(?:البحث|الكتابه|النص)?\\s*)?(.+)$");
        if (ty != null && !ty[0].isEmpty()) {
            c = new Cmd(A.TYPE, ty[0]); c.raw = t; return c;
        }

        // ------- مسح النص -------
        if (eq(n, "امسح", "احذف", "امسح النص", "احذف النص", "امسح الحقل", "مسح", "مسح النص",
                "clear", "clear text", "delete text", "erase")) {
            c = new Cmd(A.CLEAR); c.raw = t; return c;
        }

        // ------- البحث -------
        String[] si = g(t, "^(?:ابحث|دور|search|look)\\s+(?:في|علي|in|on)\\s+(.+?)\\s+(?:عن|for)\\s+(.+)$");
        if (si != null && !si[1].isEmpty()) {
            c = new Cmd(A.SEARCH_IN, si[0], si[1]); c.raw = t; return c;
        }
        String[] yt = g(t, "^(?:شغل|افتح|play|open)\\s+(?:فيديو|اغنيه|مقطع|مقطع فيديو|clip|video|song)\\s+(.+?)(?:\\s+(?:علي|في|on)\\s+يوتيوب)?$");
        if (yt != null && !yt[0].isEmpty()) {
            c = new Cmd(A.SEARCH_IN, "youtube", yt[0]); c.raw = t; return c;
        }
        String[] se = g(t, "^(?:ابحث عن|ابحث|دور علي|بحث عن|قلب علي|قلب على|دير بحث علي|دير بحث على|حوس علي|search for|search|google)\\s+(.+)$");
        if (se != null && !se[0].isEmpty()) {
            c = new Cmd(A.SEARCH, se[0]); c.raw = t; return c;
        }

        // ------- الروابط -------
        String[] ur = g(t, "^(?:افتح|اذهب الي|open|go to)\\s+(?:الرابط|رابط|الموقع|موقع|url|link)\\s+(.+)$");
        if (ur != null && !ur[0].isEmpty()) {
            c = new Cmd(A.URL, ur[0]); c.raw = t; return c;
        }

        // ------- واتساب -------
        String[] wa = g(t, "^(?:ارسل|ابعث|ارسال|send)\\s+(?:رساله|رساله واتساب|واتساب|whatsapp|message|msg)?\\s*(?:الي|علي|ل|to)?\\s*(.+)$");
        if (wa != null && !wa[0].isEmpty() && has(n, "واتساب", "whatsapp", "رساله", "message", "msg", "sms")) {
            Cmd w = new Cmd(A.WHATSAPP);
            String rest = wa[0];
            rest = rest.replaceAll("(?i)\\s*(?:علي|على|في|on)\\s+(?:واتساب|whatsapp)\\s*", " ").trim();
            String name = rest;
            String msg = "";
            String[] cut = rest.split("\\s*(?::|نصها|نص الرساله|يقول|قل له|محتواها|بها|:\\s*)\\s*", 2);
            if (cut.length == 2) {
                name = cut[0].trim();
                msg = cut[1].trim();
            }
            w.arg = name;
            w.arg2 = msg;
            w.raw = t;
            return w;
        }

        // ------- الاتصال -------
        String[] cl = g(t, "^(?:اتصل|كلم|هاتف|call|dial|phone)\\s*(?:ب|علي|to)?\\s*(.+)$");
        if (cl != null && !cl[0].isEmpty()) {
            c = new Cmd(A.CALL, cl[0]); c.raw = t; return c;
        }

        // ------- الكاميرا -------
        if (eq(n, "التقط صوره", "خذ صوره", "التقاط صوره", "صوره", "صور", "take a photo", "take photo", "capture", "photo")) {
            c = new Cmd(A.PHOTO); c.raw = t; return c;
        }
        if (eq(n, "التقط صوره سيلفي", "سيلفي", "selfie", "take a selfie")) {
            c = new Cmd(A.PHOTO); c.num = 1; c.raw = t; return c;
        }

        // ------- الانتظار -------
        String[] wt = g(t, "^(?:انتظر|استني|انتظار|wait|sleep)\\s*(\\d+)?\\s*(?:ثانيه|ثواني|ثوان|ث|دقيقه|دقايق|seconds|second|sec|s|minutes|min)?$");
        if (wt != null) {
            int sec = 2;
            try { sec = Integer.parseInt(wt[0]); } catch (Throwable ignored) { }
            if (has(n, "دقيقه", "دقايق", "minute", "minutes", "min")) sec *= 60;
            if (sec > 120) sec = 120;
            c = new Cmd(A.WAIT); c.num = sec; c.raw = t; return c;
        }

        // ------- التكرار -------
        if (eq(n, "كرر", "اعد", "اعد الامر", "مره اخري", "كرر الامر", "عاود", "عاودها", "كررها", "again", "repeat", "do it again", "repeat last")) {
            c = new Cmd(A.REPEAT); c.raw = t; return c;
        }

        // ------- الماكرو -------
        String[] mc = g(t, "^(?:نفذ|شغل|run|play)\\s+(?:ماكرو|التسلسل|تسلسل|macro)\\s+(.+)$|^(?:ماكرو|macro)\\s+(.+)$");
        if (mc != null) {
            String arg = !mc[0].isEmpty() ? mc[0] : mc[1];
            if (!arg.isEmpty()) { c = new Cmd(A.MACRO_RUN, arg); c.raw = t; return c; }
        }

        // ------- اللغة -------
        String[] lg = g(t, "^(?:حول|بدل|غير|change)\\s+(?:اللغه|لغه|language)\\s*(?:الي|to)?\\s*(العربيه|arabic|الانجليزيه|english|auto|تلقايي)?$");
        if (lg != null) {
            c = new Cmd(A.LANG, lg[0]); c.raw = t; return c;
        }

        // ------- وسائط -------
        if (eq(n, "شغل الموسيقي", "شغل الموسيقى", "شغل الاغنيه", "شغل المقطع", "شغل الموسيقا",
                "play music", "play song", "resume music")) {
            c = new Cmd(A.MEDIA, "play"); c.raw = t; return c;
        }
        if (eq(n, "ايقاف الموسيقي", "اوقف الموسيقي", "وقف الموسيقي", "ايقاف الموسيقى", "وقف الاغنيه",
                "pause music", "pause", "stop music")) {
            c = new Cmd(A.MEDIA, "pause"); c.raw = t; return c;
        }
        if (eq(n, "التالي", "المقطع التالي", "الاغنيه التاليه", "next", "next song", "skip")) {
            c = new Cmd(A.MEDIA, "next"); c.raw = t; return c;
        }
        if (eq(n, "السابق", "الاغنيه السابقه", "previous", "prev")) {
            c = new Cmd(A.MEDIA, "prev"); c.raw = t; return c;
        }

        // ------- الخروج الكامل من أي تطبيق -------
        if (eq(n, "اخرج", "اطلع", "اخرج من التطبيق", "اطلع من التطبيق", "اخرج نهائيا", "اقفل التطبيق نهائيا",
                "اخرج من اللعبه", "اطلع من اللعبه", "exit app", "close app fully", "quit app")) {
            c = new Cmd(A.CLOSE_FULL); c.raw = t; return c;
        }

        // ------- تأكيد (للعمليات المالية) -------
        if (eq(n, "اكد", "تاكيد", "أكد", "تأكيد", "نفذ", "confirm", "yes buy", "تاكيد العمليه")) {
            c = new Cmd(A.CONFIRM); c.raw = t; return c;
        }

        // ------- النقر على إحداثيات (مهم للألعاب) -------
        String[] xy = graw(t, "^(?:اضغط|انقر|المس|دوس|لمس|tap|click|touch)\\s+(?:عند|في|علي|at|on)?\\s*(\\d{1,5})\\s+(\\d{1,5})$");
        if (xy != null) {
            c = new Cmd(A.TAP_XY, xy[0] + "," + xy[1]); c.raw = t; return c;
        }
        String[] sw4 = graw(t, "^(?:اسحب|مرر|swipe|slide|drag)\\s+(?:من|from)?\\s*(\\d{1,5})\\s+(\\d{1,5})\\s+(?:الي|إلى|to)\\s+(\\d{1,5})\\s+(\\d{1,5})$");
        if (sw4 != null) {
            c = new Cmd(A.SWIPE_XY, sw4[0] + "," + sw4[1] + "," + sw4[2] + "," + sw4[3]);
            c.raw = t;
            return c;
        }

        // ------- تكرار الضغط (للألعاب) -------
        String[] lp2 = graw(t, "^(?:اضغط|انقر|دوس|tap|click)\\s+(\\d{1,3})\\s*(?:مره|مرات|مرة|مراتا|times|x)\\s*(?:علي|على|on)?\\s*(.*)$");
        if (lp2 != null) {
            c = new Cmd(A.TAP_LOOP, lp2[1]);
            try { c.num = Integer.parseInt(lp2[0]); } catch (Throwable ignored) { c.num = 5; }
            if (c.num < 1) c.num = 1;
            if (c.num > 200) c.num = 200;
            c.raw = t;
            return c;
        }

        // ------- شراء سهم -------
        String[] tr = graw(t, "^(?:اشتري|اشتر|ابتاع|buy|trade)\\s+(?:سهم|اسهم|stock|shares?)\\s+(.+)$");
        if (tr != null && !tr[0].isEmpty()) {
            c = new Cmd(A.TRADE, tr[0]); c.raw = t; return c;
        }

        // ------- إغلاق تطبيق -------
        String[] ca = g(t, "^(?:اغلق|اقفل|سكر|غلق|اخرج من|close|exit|quit)\\s+(.+)$");
        if (ca != null && !ca[0].isEmpty()) {
            c = new Cmd(A.CLOSE_APP, ca[0]); c.raw = t; return c;
        }

        // ------- الضغط على عنصر -------
        String[] ck = g(t, "^(?:اضغط|انقر|المس|اختر|حدد|دوس|دق|click|tap|press|select|touch)\\s+(?:علي|علي|on|the)?\\s*(.+)$");
        if (ck != null && !ck[0].isEmpty()) {
            c = new Cmd(A.CLICK, ck[0]); c.raw = t; return c;
        }

        // ------- فتح تطبيق (الأخير لأنه واسع) -------
        String[] op = g(t, "^(?:افتح|افتحلي|حل|شغل|فتح|ادخل|دخل|اذهب الي|اذهب ل|روح الي|روح ل|سير علي|العب|open|launch|start|run|go to|play)\\s+(.+)$");
        if (op != null && !op[0].isEmpty()) {
            String target = op[0].replaceFirst("^(?:تطبيق|برنامج|لعبه|لعبة|app|game)\\s+", "").trim();
            c = new Cmd(A.OPEN_APP, target); c.raw = t; return c;
        }

        c = new Cmd(A.UNKNOWN, t);
        c.raw = t;
        return c;
    }
}
