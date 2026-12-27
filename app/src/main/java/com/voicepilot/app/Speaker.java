package com.voicepilot.app;

import android.content.Context;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.Locale;

/** النطق الصوتي */
public final class Speaker {

    private static TextToSpeech tts;
    private static boolean ok = false;
    private static Runnable after = null;
    private static final String UTT = "vp_utt";
    private static final android.os.Handler H = new android.os.Handler(android.os.Looper.getMainLooper());
    private static boolean fired = false;

    public static void init(Context c) {
        if (tts != null) return;
        try {
            tts = new TextToSpeech(c.getApplicationContext(), new TextToSpeech.OnInitListener() {
                @Override
                public void onInit(int status) {
                    if (status == TextToSpeech.SUCCESS && tts != null) {
                        ok = true;
                        try {
                            int r = tts.setLanguage(new Locale("ar"));
                            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                                tts.setLanguage(Locale.US);
                            }
                        } catch (Throwable ignored) { }
                        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                            @Override
                            public void onStart(String id) { }

                            @Override
                            public void onDone(String id) { fire(); }

                            @Override
                            public void onError(String id) { fire(); }
                        });
                    } else {
                        ok = false;
                        Tracker.log("تعذر تشغيل النطق الصوتي (TTS)");
                    }
                }
            });
        } catch (Throwable t) {
            ok = false;
        }
    }

    private static void fire() {
        if (fired) return;
        fired = true;
        H.removeCallbacksAndMessages(null);
        final Runnable r = after;
        after = null;
        if (r != null) r.run();
    }

    public static void speak(String text) {
        speak(text, null);
    }

    public static void speak(String text, Runnable onDone) {
        fired = false;
        after = onDone;
        if (Ar.empty(text)) { fire(); return; }
        if (!Prefs.tts()) { fire(); return; }
        init(App.c());
        if (tts == null || !ok) { fire(); return; }
        // مهلة أمان: لا ندع الاستماع يتوقف للأبد إن لم يُبلغ المحرك بانتهاء النطق
        H.postDelayed(new Runnable() {
            @Override
            public void run() {
                fire();
            }
        }, 12000);
        if (text.length() > 300) text = text.substring(0, 300);
        try {
            tts.setSpeechRate(Prefs.rate());
            Bundle p = new Bundle();
            p.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f);
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, p, UTT);
        } catch (Throwable t) {
            fire();
        }
    }

    /** نطق طويل مع إعادة الوصول للاستماع بعد الانتهاء */
    public static void stop() {
        try {
            if (tts != null) tts.stop();
        } catch (Throwable ignored) { }
    }

    public static void shutdown() {
        try {
            if (tts != null) { tts.stop(); tts.shutdown(); }
        } catch (Throwable ignored) { }
        tts = null;
        ok = false;
    }
}
