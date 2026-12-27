package com.voicepilot.app;

import java.util.List;

/** العقل: يستقبل النص (صوتاً أو كتابةً) ويقرر ماذا يفعل */
public final class Brain {

    public static void handle(final String text, final Runnable onDone) {
        if (Ar.empty(text)) {
            if (onDone != null) onDone.run();
            return;
        }
        Prefs.setLastCmd(text);
        Ui.toast("🎧 " + text);
        Tracker.log("أمر: " + text);
        List<Cmd> cmds = Parser.parse(text);

        boolean unknown = cmds.isEmpty();
        if (!unknown) {
            for (Cmd c : cmds) {
                if (A.UNKNOWN.equals(c.action)) { unknown = true; break; }
            }
        }

        if (!unknown) {
            if (cmds.size() == 1 && A.STOP.equals(cmds.get(0).action)) {
                VoiceService.pause();
                Speaker.speak("أوقفت الاستماع");
                return;
            }
            if (cmds.size() == 1 && A.START.equals(cmds.get(0).action)) {
                VoiceService.resume();
                Speaker.speak("أستمع الآن");
                return;
            }
            // مهام معقّدة أو تنقّل داخل الإعدادات: يستخدم الوكيل الذكي إن كان مفعّلاً
            boolean needsAgent = false;
            for (Cmd c : cmds) {
                if (A.AGENT.equals(c.action)) needsAgent = true;
                if (A.SETTINGS_NAV.equals(c.action) && Prefs.ai()) needsAgent = true;
            }
            if (needsAgent && Prefs.ai() && !Ar.empty(Prefs.aiKey())) {
                String goal = A.AGENT.equals(cmds.get(0).action) ? cmds.get(0).arg : text;
                Agent.run(goal, onDone);
                return;
            }
            if (needsAgent && A.AGENT.equals(cmds.get(0).action) && (!Prefs.ai() || Ar.empty(Prefs.aiKey()))) {
                Speaker.speak("وكيل المهام يحتاج مفتاح API مجاني — فعّل الوضع الذكي", onDone);
                Ui.toastLong("فعّل الوضع الذكي (Gemini/Groq مجاناً) من الإعدادات");
                return;
            }
            // مسار الإعدادات: ننفّذه مباشرة، وإن فشل نسلّم المهمة للوكيل الذكي
            if (cmds.size() == 1 && A.SETTINGS_NAV.equals(cmds.get(0).action)) {
                final String path = cmds.get(0).arg;
                final String goal = text;
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        String r = Exec.settingsNav(path);
                        Tracker.log(r);
                        if (r.startsWith("✔")) {
                            Ui.toastLong(r);
                            Speaker.speak("تم", onDone);
                        } else if (Prefs.ai() && !Ar.empty(Prefs.aiKey())) {
                            Tracker.log("أكمل بالوكيل الذكي…");
                            Agent.run(goal, onDone);
                        } else {
                            Ui.toastLong(r + "\n(فعّل الوضع الذكي المجاني ليتولّى المهمة كاملة)");
                            Speaker.speak("لم أستطع إكمال المسار", onDone);
                        }
                    }
                }, "settings-nav").start();
                return;
            }
            Runner.submit(cmds, onDone);
            return;
        }

        if (Prefs.ai() && !Ar.empty(Prefs.aiKey())) {
            Tracker.log("أشغّل الوكيل الذكي…");
            Agent.run(text, onDone);
            return;
        }

        Tracker.log("لم أفهم: " + text);
        Ui.toastLong("لم أفهم: " + text + "\nقل «مساعدة» للأمثلة أو فعّل الوضع الذكي المجاني (Gemini/Groq)");
        Speaker.speak("لم أفهم الأمر. قل مساعدة.", onDone);
    }
}
