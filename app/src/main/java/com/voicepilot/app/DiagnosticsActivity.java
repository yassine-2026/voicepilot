package com.voicepilot.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * شاشة التشخيص الذاتي: تفحص كل طبقة على حدة وتقول بالضبط أين المشكلة،
 * مع أزرار إصلاح واختبارات حقيقية (لمس، فتح تطبيق، قراءة شاشة، صوت).
 */
public class DiagnosticsActivity extends Activity {

    private static final int BG = 0xFF080C14;
    private static final int CARD = 0xFF141F31;
    private static final int TEXT = 0xFFEAF2FB;
    private static final int MUTED = 0xFF93A7BE;
    private static final int OK = 0xFF22C55E;
    private static final int BAD = 0xFFEF4444;
    private static final int ACCENT = 0xFF22D3A6;

    private LinearLayout list;
    private TextView summary;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        buildUi();
        runChecks();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (list != null) runChecks();
    }

    // ================= بناء الواجهة =================

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(28));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("فحص وتشخيص");
        title.setTextColor(TEXT);
        title.setTextSize(22f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        summary = new TextView(this);
        summary.setTextColor(MUTED);
        summary.setTextSize(13f);
        summary.setPadding(0, dp(6), 0, dp(10));
        root.addView(summary);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list);

        // أزرار الإصلاح السريع
        root.addView(sectionTitle("إصلاح سريع"));
        root.addView(row(button("منح إذن الميكروفون", ACCENT, 0xFF06121C, new Runnable() {
            public void run() {
                if (Build.VERSION.SDK_INT >= 23)
                    requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 21);
            }
        }), button("خدمة الوصول", CARD, TEXT, new Runnable() {
            public void run() {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            }
        })));
        root.addView(row(button("الظهور فوق التطبيقات", CARD, TEXT, new Runnable() {
            public void run() {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
            }
        }), button("إعدادات الصوت/اللغة", CARD, TEXT, new Runnable() {
            public void run() {
                try {
                    startActivity(new Intent("com.android.settings.TTS_SETTINGS"));
                } catch (Throwable t) {
                    startActivity(new Intent(Settings.ACTION_SETTINGS));
                }
            }
        })));

        // اختبارات حقيقية
        root.addView(sectionTitle("اختبارات فعلية"));
        root.addView(button("① اختبار اللمس (نقرة في وسط الشاشة)", CARD, TEXT, new Runnable() {
            public void run() { testTap(); }
        }));
        root.addView(button("② اختبار فتح تطبيق (الإعدادات)", CARD, TEXT, new Runnable() {
            public void run() { testOpen(); }
        }));
        root.addView(button("③ اختبار قراءة الشاشة", CARD, TEXT, new Runnable() {
            public void run() { testRead(); }
        }));
        root.addView(button("④ اختبار النطق الصوتي", CARD, TEXT, new Runnable() {
            public void run() { testTts(); }
        }));
        root.addView(button("⑤ اختبار التعرّف الصوتي (قل: افتح الإعدادات)", ACCENT, 0xFF06121C, new Runnable() {
            public void run() { testVoice(); }
        }));
        root.addView(row(
            button("⑥ افتح Google Play", CARD, TEXT, new Runnable() {
                public void run() { testPlay(); }
            }),
            button("⑦ فعّل التنقل بالإيماءات", CARD, TEXT, new Runnable() {
                public void run() { testGestures(); }
            })
        ));
        root.addView(button("⑧ ابدأ الإعداد بضغطة واحدة (كل الصلاحيات)", ACCENT, 0xFF06121C, new Runnable() {
            public void run() { startActivity(new Intent(DiagnosticsActivity.this, MainActivity.class)); }
        }));

        root.addView(sectionTitle("السجل"));
        root.addView(button("مشاركة ملف السجل (واتساب/تيليجرام)", CARD, TEXT, new Runnable() {
            public void run() { Tracker.share(DiagnosticsActivity.this); }
        }));
        root.addView(button("إعادة الفحص", CARD, TEXT, new Runnable() {
            public void run() { runChecks(); }
        }));

        setContentView(scroll);
    }

    private TextView sectionTitle(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(ACCENT);
        t.setTextSize(15f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(18), 0, dp(8));
        return t;
    }

    private LinearLayout row(View a, View b) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, dp(46), 1f);
        p1.rightMargin = dp(8);
        a.setLayoutParams(p1);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, dp(46), 1f);
        b.setLayoutParams(p2);
        l.addView(a);
        l.addView(b);
        return l;
    }

    private TextView button(String label, int bgColor, int textColor, final Runnable action) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(textColor);
        t.setTextSize(13f);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable g = new GradientDrawable();
        g.setColor(bgColor);
        g.setCornerRadius(dp(12));
        g.setStroke(dp(1), 0x33FFFFFF);
        t.setBackground(g);
        t.setClickable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(6);
        t.setLayoutParams(lp);
        t.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    action.run();
                } catch (Throwable e) {
                    Ui.toast("خطأ: " + e);
                }
            }
        });
        return t;
    }

    // ================= الفحص =================

    private static class Item {
        String name;
        boolean ok;
        String detail;

        Item(String n, boolean o, String d) {
            name = n;
            ok = o;
            detail = d;
        }
    }

    private void runChecks() {
        List<Item> items = new ArrayList<Item>();

        boolean mic = Build.VERSION.SDK_INT < 23
                || checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        items.add(new Item("إذن الميكروفون", mic, mic ? "ممنوح" : "مرفوض — اضغط الزر أعلاه"));

        boolean rec = false;
        try {
            rec = SpeechRecognizer.isRecognitionAvailable(this);
        } catch (Throwable ignored) { }
        items.add(new Item("محرك التعرّف الصوتي", rec,
                rec ? "متاح" : "غير متاح — ثبّت تطبيق Google أو حزمة اللغة العربية"));

        boolean connected = Access.ready();
        items.add(new Item("خدمة الوصول متصلة الآن", connected,
                connected ? "متصلة ✔" : "غير متصلة — فعّلها من إعدادات إمكانية الوصول"));

        boolean enabledInSystem = false;
        try {
            String s = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            enabledInSystem = s != null && s.contains(getPackageName());
        } catch (Throwable ignored) { }
        items.add(new Item("خدمة الوصول مفعّلة في النظام", enabledInSystem,
                enabledInSystem ? "مفعّلة" : "غير مفعّلة — بدونها لا يمكن النقر أو فتح التطبيقات"));

        boolean overlay = false;
        try {
            overlay = Settings.canDrawOverlays(this);
        } catch (Throwable ignored) { }
        items.add(new Item("إذن الظهور فوق التطبيقات", overlay,
                overlay ? "ممنوح" : "غير ممنوح — مطلوب لفتح التطبيقات من الخلفية"));

        boolean notif = Build.VERSION.SDK_INT < 33
                || checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED;
        items.add(new Item("إذن الإشعارات", notif, notif ? "ممنوح" : "غير ممنوح"));

        boolean battery = false;
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            battery = pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Throwable ignored) { }
        items.add(new Item("إلغاء تحسين البطارية", battery,
                battery ? "مُستثنى" : "غير مستثنى — قد يوقف النظام الاستماع"));

        boolean svc = VoiceService.running();
        items.add(new Item("خدمة الاستماع تعمل", svc, svc ? "تعمل" : "متوقفة — اضغط زر الميكروفون في الشاشة الرئيسية"));

        boolean bubble = BubbleService.active;
        items.add(new Item("الدائرة العائمة", bubble,
                bubble ? "ظاهرة الآن ✔" : (overlay ? "غير ظاهرة — اضغط «الدائرة العائمة» في الرئيسية" : "تحتاج إذن الظهور فوق التطبيقات")));

        int silence = Prefs.num("silence_ms", 4000);
        items.add(new Item("التنفيذ عند الصمت", true,
                silence + " مللي ثانية (4 ثوانٍ) — تتكلّم ثم تصمت فيُنفّذ فوراً"));

        boolean brain = !Ar.empty(Prefs.aiKey()) || Prefs.aiBase().contains("192.168") || Prefs.aiBase().contains("localhost");
        items.add(new Item("العقل / الوكيل الذكي", true,
                brain ? "مفعّل — ينفّذ أوامر معقدة خطوة بخطوة"
                      : "غير مفعّل: الأوامر المباشرة والمسارات تعمل، وللأوامر المعقّدة أضف مفتاحاً مجانياً من الإعدادات"));

        boolean ttsOk = false;
        String ttsDetail = "غير مهيأ";
        try {
            TextToSpeech probe = new TextToSpeech(this, null);
            ttsOk = true;
            ttsDetail = "متاح";
            probe.shutdown();
        } catch (Throwable t) {
            ttsDetail = "تعذر التهيئة";
        }
        items.add(new Item("محرك النطق (TTS)", ttsOk, ttsDetail));

        String pkg = Exec.currentPackage();
        boolean canRead = Access.ready() && !Ar.empty(pkg);
        items.add(new Item("قراءة محتوى الشاشة", canRead,
                canRead ? ("التطبيق الحالي: " + pkg) : "تعذرت القراءة — تأكد من خدمة الوصول"));

        items.add(new Item("أندرويد", true, Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")"));
        int w = 0, h = 0;
        try {
            android.util.DisplayMetrics dm = new android.util.DisplayMetrics();
            getWindowManager().getDefaultDisplay().getMetrics(dm);
            w = dm.widthPixels;
            h = dm.heightPixels;
        } catch (Throwable ignored) { }
        items.add(new Item("دقة الشاشة", w > 0, w + " × " + h + " (استخدمها في: اضغط عند X Y)"));

        int failed = 0;
        list.removeAllViews();
        for (Item it : items) {
            if (!it.ok) failed++;
            list.addView(itemView(it));
        }
        if (failed == 0) {
            summary.setText("✔ كل الفحوصات ناجحة — التطبيق جاهز. جرّب: «افتح الإعدادات»");
            summary.setTextColor(OK);
        } else {
            summary.setText("⚠ " + failed + " فحص/فحوصات تحتاج إصلاحاً (بالأحمر). أصلحها بالترتيب من الأعلى.");
            summary.setTextColor(BAD);
        }
    }

    private View itemView(Item it) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(dp(12));
        g.setStroke(dp(1), it.ok ? 0x4422C55E : 0x55EF4444);
        l.setBackground(g);
        l.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(6);
        l.setLayoutParams(lp);

        TextView a = new TextView(this);
        a.setText((it.ok ? "✔ " : "✖ ") + it.name);
        a.setTextColor(it.ok ? OK : BAD);
        a.setTextSize(14f);
        a.setTypeface(Typeface.DEFAULT_BOLD);
        l.addView(a);

        TextView d = new TextView(this);
        d.setText(it.detail);
        d.setTextColor(MUTED);
        d.setTextSize(12f);
        l.addView(d);
        return l;
    }

    // ================= الاختبارات =================

    private void testTap() {
        Access a = Access.get();
        if (a == null) {
            Ui.toastLong("✖ خدمة الوصول غير متصلة — فعّلها أولاً");
            return;
        }
        boolean ok = a.tap(a.w / 2f, a.h / 2f);
        Ui.toast(ok ? "✔ اللمس يعمل — اضغطت وسط الشاشة" : "✖ فشل اللمس");
        Tracker.log("اختبار اللمس: " + ok);
    }

    private void testOpen() {
        String r = Exec.openApp("الإعدادات");
        Ui.toast(r);
        Tracker.log("اختبار فتح تطبيق: " + r);
    }

    private void testRead() {
        String r = Exec.read();
        Ui.toastLong(r.length() > 120 ? r.substring(0, 120) + "…" : r);
        Tracker.log("اختبار قراءة: " + r);
    }

    private void testTts() {
        Speaker.init(this);
        Speaker.speak("اختبار النطق: واحد، اثنان، ثلاثة");
        Ui.toast("إن لم تسمع صوتاً: ثبّت محرك نطق عربي من إعدادات النظام");
    }

    /** اختبار حقيقي: يجب أن يفتح متجر Google Play نفسه (ليس جوجل ولا كروم) */
    private void testPlay() {
        Brain.handle("افتح google play", null);
        Ui.toast("راقب: يجب أن يُفتح متجر Google Play");
    }

    /** اختبار حقيقي: يجب أن يدخل الإعدادات ويضغط الخطوات حتى خيار التنقل بالإيماءات */
    private void testGestures() {
        Brain.handle("فعّل التنقل بالإيماءات", null);
        Ui.toast("راقب: سيدخل الإعدادات ويضغط الخطوات بنفسه");
    }

    private void testVoice() {
        if (!VoiceService.running()) {
            if (!VoiceService.running()) VoiceService.start(this);
            Ui.toast("شغّلت الاستماع — قل: افتح الإعدادات");
        } else {
            VoiceService.resume();
            Ui.toast("الاستماع يعمل — قل: افتح الإعدادات");
        }
        Tracker.log("اختبار التعرّف الصوتي بدأ");
    }

    private int dp(int v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }
}
