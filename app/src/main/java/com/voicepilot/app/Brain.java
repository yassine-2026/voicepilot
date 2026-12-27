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
            Runner.submit(cmds, onDone);
            return;
        }

        if (Prefs.ai() && !Ar.empty(Prefs.aiKey())) {
            Tracker.log("أفكر بالوضع الذكي…");
            Ai.plan(text, new Ai.Callback() {
                @Override
                public void onPlan(List<Cmd> plan, String info) {
                    if (plan == null || plan.isEmpty()) {
                        Speaker.speak("لم أفهم الأمر. قل مساعدة.", onDone);
                    } else {
                        Runner.submit(plan, onDone);
                    }
                }
            });
            return;
        }

        Tracker.log("لم أفهم: " + text);
        Ui.toastLong("لم أفهم: " + text + "\nقل «مساعدة» للأمثلة أو فعّل الوضع الذكي المجاني (Gemini/Groq)");
        Speaker.speak("لم أفهم الأمر. قل مساعدة.", onDone);
    }
}
