package com.voicepilot.app;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** ينفّذ الأوامر بالتسلسل في خيط خلفي حتى لا تتجمد الواجهة */
public final class Runner {

    private static final ExecutorService EX = Executors.newSingleThreadExecutor();
    private static List<Cmd> lastList = new ArrayList<Cmd>();

    public static void submit(final List<Cmd> cmds, final Runnable onDone) {
        if (cmds == null || cmds.isEmpty()) {
            Speaker.speak("", onDone);
            return;
        }
        final List<Cmd> copy = new ArrayList<Cmd>(cmds);
        lastList = copy;
        EX.submit(new Runnable() {
            @Override
            public void run() {
                String msg;
                try {
                    msg = runList(copy, 0);
                } catch (Throwable t) {
                    msg = "حدث خطأ: " + t;
                    Tracker.log(msg);
                }
                Speaker.speak(msg, onDone);
            }
        });
    }

    public static void clearLast() {
        lastList = new ArrayList<Cmd>();
    }

    private static String runList(List<Cmd> cmds, int depth) {
        String lastMsg = "";
        for (int i = 0; i < cmds.size(); i++) {
            Cmd c = cmds.get(i);
            if (c == null) continue;

            // تكرار الأمر السابق
            if (A.REPEAT.equals(c.action)) {
                if (depth < 2 && !lastList.isEmpty()) {
                    lastMsg = runList(new ArrayList<Cmd>(lastList), depth + 1);
                } else {
                    lastMsg = "لا يوجد أمر سابق للتكرار";
                }
                continue;
            }

            // تشغيل ماكرو
            if (A.MACRO_RUN.equals(c.action)) {
                List<String> steps = Macros.steps(c.arg);
                if (steps.isEmpty()) {
                    lastMsg = "لا يوجد ماكرو باسم " + c.arg;
                    Tracker.log(lastMsg);
                } else if (depth < 3) {
                    List<Cmd> sub = new ArrayList<Cmd>();
                    for (String s : steps) sub.addAll(Parser.parse(s));
                    Tracker.log("تشغيل ماكرو (" + c.arg + ") — " + steps.size() + " خطوة");
                    lastMsg = runList(sub, depth + 1);
                }
                continue;
            }

            Tracker.log("▶ " + c.raw + "  [" + c + "]");
            String res = Exec.exec(c);
            if (!Ar.empty(res)) {
                lastMsg = res;
                Tracker.log("✓ " + res);
                Ui.toast(res);
            }
            long gap = Exec.settle(c.action);
            if (gap > 0) Exec.sleep(gap);
        }
        return lastMsg;
    }
}
