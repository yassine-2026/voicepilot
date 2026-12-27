package com.voicepilot.app;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * الوكيل الذكي: يقرأ الشاشة، يسأل نموذج الذكاء الاصطناعي عن الخطوة التالية،
 * ينفّذها فعلياً (نقر/كتابة/تمرير)، ثم يقرأ الشاشة مجدداً… حتى ينجز الهدف.
 * هذا هو المحرك الذي يجعل التطبيق ينفّذ «أي شيء» خطوة بخطوة (مثل:
 * تفعيل التنقل بالإيماءات داخل الإعدادات).
 */
public final class Agent {

    private static final int MAX_STEPS = 12;
    private static volatile boolean running = false;

    public static boolean isRunning() {
        return running;
    }

    public static void run(final String goal, final Runnable onDone) {
        if (running) {
            Ui.toast("هناك مهمة قيد التنفيذ…");
            if (onDone != null) onDone.run();
            return;
        }
        running = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                String finalMsg = "";
                try {
                    finalMsg = loop(goal);
                } catch (Throwable t) {
                    finalMsg = "تعذر إكمال المهمة: " + t;
                    Tracker.log("✖ الوكيل: " + t);
                } finally {
                    running = false;
                }
                Ui.toastLong(finalMsg);
                Tracker.log("🧠 النتيجة: " + finalMsg);
                Speaker.speak(finalMsg, onDone);
            }
        }, "vp-agent").start();
    }

    // ================= الحلقة =================

    private static String loop(String goal) {
        if (!Access.ready()) return "خدمة الوصول غير مفعّلة";
        if (Ar.empty(Prefs.aiKey()) && !Prefs.aiBase().contains("192.168") && !Prefs.aiBase().contains("localhost")) {
            return "الوكيل الذكي يحتاج مفتاح API مجاني (Gemini أو Groq) — الإعدادات ← الوضع الذكي";
        }

        String memory = "";
        for (int step = 1; step <= MAX_STEPS; step++) {
            Snapshot snap = snapshot();
            if (snap.nodes.isEmpty()) {
                Exec.sleep(700);
                continue;
            }

            String sys = "أنت وكيل تحكم في هاتف أندرويد. مهمتك تنفيذ هدف المستخدم بالضغط على عناصر الشاشة الحقيقية.\n"
                    + "قواعد صارمة:\n"
                    + "1) أعد كائن JSON واحداً فقط بدون أي شرح أو Markdown.\n"
                    + "2) الصيغ المسموحة:\n"
                    + "   {\"action\":\"tap\",\"index\":<رقم العنصر>}\n"
                    + "   {\"action\":\"type\",\"index\":<رقم حقل الكتابة>,\"text\":\"<النص>\"}\n"
                    + "   {\"action\":\"long_press\",\"index\":<رقم>}\n"
                    + "   {\"action\":\"swipe\",\"dir\":\"down|up\"}\n"
                    + "   {\"action\":\"back\"}\n"
                    + "   {\"action\":\"open_app\",\"name\":\"<اسم التطبيق>\"}\n"
                    + "   {\"action\":\"wait\",\"seconds\":2}\n"
                    + "   {\"action\":\"done\",\"message\":\"<رسالة قصيرة للمستخدم>\"}\n"
                    + "   {\"action\":\"fail\",\"message\":\"<سبب الفشل>\"}\n"
                    + "3) استخدم الأرقام الظاهرة بين [ ] فقط، ولا تخترع عناصر.\n"
                    + "4) إذا كان المطلوب غير ظاهر، مرّر (swipe) للبحث عنه في الصفحة.\n"
                    + "5) إذا كان الهدف قد تحقّق فعلاً (أو لا يوجد ما تفعله)، أعد done.\n"
                    + "6) لا تضغط أزراراً خطيرة (حذف/شراء/تأكيد دفع) إلا إذا كان الهدف نفسه هو ذلك.\n";

            String user = "الهدف: " + goal + "\n"
                    + "التطبيق الحالي: " + snap.pkg + "\n"
                    + (memory.isEmpty() ? "" : "الخطوات السابقة: " + memory + "\n")
                    + "عناصر الشاشة:\n" + snap.text;

            String reply;
            try {
                reply = Ai.chat(sys, user);
            } catch (Throwable t) {
                return "تعذر الاتصال بالذكاء الاصطناعي: " + t;
            }
            Tracker.log("🤖 خطوة " + step + ": " + shorten(reply));

            JSONObject act = extractJson(reply);
            if (act == null) {
                memory += "خطأ تنسيق؛ ";
                continue;
            }
            String action = act.optString("action", "").toLowerCase();

            if (action.equals("done")) return act.optString("message", "تم");
            if (action.equals("fail")) return act.optString("message", "لم أستطع إكمال المهمة");

            String res = execute(act, snap, action);
            memory += action + (res.isEmpty() ? "" : "(" + res + ")") + " ← ";
            if (memory.length() > 600) memory = memory.substring(memory.length() - 600);
            Exec.sleep(action.equals("wait") ? 400 : 1300);
        }
        return "أنجزت ما استطعت في " + MAX_STEPS + " خطوة — أكمل يدوياً أو أعد الأمر";
    }

    private static String execute(JSONObject act, Snapshot snap, String action) {
        try {
            if (action.equals("tap") || action.equals("long_press") || action.equals("type")) {
                int idx = act.optInt("index", -1);
                if (idx < 0 || idx >= snap.nodes.size()) return "رقم عنصر غير صالح";
                AccessibilityNodeInfo n = snap.nodes.get(idx);
                if (action.equals("type")) {
                    String text = act.optString("text", "");
                    boolean ok = Nodes.setText(n, text);
                    return ok ? "كتبت" : "تعذرت الكتابة";
                }
                boolean ok = action.equals("long_press") ? Nodes.longClick(n) : Nodes.click(n);
                return ok ? ("ضغطت " + shorten(Nodes.label(n))) : "تعذر الضغط";
            }
            if (action.equals("swipe")) {
                String dir = act.optString("dir", "down");
                Exec.scroll(dir.contains("up") ? -1 : 1);
                return "تمرير " + dir;
            }
            if (action.equals("back")) {
                Access a = Access.get();
                if (a != null) a.global(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK);
                return "رجوع";
            }
            if (action.equals("open_app")) {
                return Exec.openApp(act.optString("name", ""));
            }
            if (action.equals("wait")) {
                int s = act.optInt("seconds", 2);
                Exec.sleep(Math.min(8, Math.max(1, s)) * 1000L);
                return "انتظار";
            }
            return "إجراء غير معروف: " + action;
        } catch (Throwable t) {
            return "خطأ: " + t;
        }
    }

    // ================= قراءة الشاشة =================

    static class Snapshot {
        String pkg = "";
        String text = "";
        List<AccessibilityNodeInfo> nodes = new ArrayList<AccessibilityNodeInfo>();
    }

    static Snapshot snapshot() {
        Snapshot s = new Snapshot();
        Access a = Access.get();
        if (a == null) return s;
        AccessibilityNodeInfo root;
        try {
            root = a.getRootInActiveWindow();
        } catch (Throwable t) {
            return s;
        }
        if (root == null) return s;
        try {
            CharSequence p = root.getPackageName();
            s.pkg = p == null ? "" : p.toString();
        } catch (Throwable ignored) { }

        StringBuilder b = new StringBuilder();
        int limit = 70;
        for (AccessibilityNodeInfo n : Nodes.tree(root)) {
            if (s.nodes.size() >= limit) break;
            boolean visible, clickable = false, editable = false, scrollable = false, checked = false, enabled = true;
            String label;
            try {
                visible = n.isVisibleToUser();
                clickable = n.isClickable();
                editable = n.isEditable();
                scrollable = n.isScrollable();
                checked = n.isChecked();
                enabled = n.isEnabled();
            } catch (Throwable t) {
                continue;
            }
            if (!visible || !enabled) continue;
            label = Nodes.label(n).trim().replaceAll("\\s+", " ");
            if (label.isEmpty() && !editable && !clickable) continue;
            if (label.length() > 60) label = label.substring(0, 60);
            Rect r = new Rect();
            try { n.getBoundsInScreen(r); } catch (Throwable t) { continue; }
            if (r.width() < 8 || r.height() < 8) continue;

            int idx = s.nodes.size();
            s.nodes.add(n);
            b.append('[').append(idx).append("] ");
            if (editable) b.append("حقل ");
            else if (clickable) b.append("زر ");
            else if (scrollable) b.append("قائمة ");
            if (checked) b.append("(مُفعّل) ");
            b.append(label.isEmpty() ? "(بدون نص)" : label);
            b.append('\n');
        }
        s.text = b.toString();
        return s;
    }

    // ================= أدوات =================

    private static JSONObject extractJson(String reply) {
        if (reply == null) return null;
        int a = reply.indexOf('{');
        int b = reply.lastIndexOf('}');
        if (a < 0 || b <= a) return null;
        try {
            return new JSONObject(reply.substring(a, b + 1));
        } catch (Throwable t) {
            return null;
        }
    }

    private static String shorten(String s) {
        if (s == null) return "";
        String x = s.replaceAll("\\s+", " ").trim();
        return x.length() > 70 ? x.substring(0, 70) + "…" : x;
    }
}
