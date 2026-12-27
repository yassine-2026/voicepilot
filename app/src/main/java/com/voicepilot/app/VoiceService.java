package com.voicepilot.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** خدمة الاستماع الدائم: ميكروفون + تعرّف صوتي + تنفيذ الأوامر */
public class VoiceService extends Service implements RecognitionListener {

    public static final String ACTION_START = "com.voicepilot.app.action.START";
    public static final String ACTION_STOP = "com.voicepilot.app.action.STOP";

    private static final String CHANNEL = "vp_voice";
    private static final int NOTIF_ID = 4242;

    private static VoiceService inst;

    public interface Listener {
        void onVoice(boolean listening, String text);
    }

    private static final CopyOnWriteArrayList<Listener> UIS = new CopyOnWriteArrayList<Listener>();

    private SpeechRecognizer sr;
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean listening = false;
    private boolean want = true;
    private int langCycle = 0;
    private String note = "";

    public static void addUi(Listener u) {
        if (u != null && !UIS.contains(u)) UIS.add(u);
    }

    public static void removeUi(Listener u) {
        UIS.remove(u);
    }

    public static boolean running() {
        return inst != null;
    }

    public static boolean isListening() {
        return inst != null && inst.listening;
    }

    public static VoiceService get() {
        return inst;
    }

    public static void start(Context c) {
        try {
            Intent i = new Intent(c, VoiceService.class);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
        } catch (Throwable t) {
            Tracker.log("تعذر تشغيل الخدمة: " + t);
        }
    }

    public static void stop(Context c) {
        try {
            if (inst != null) inst.want = false;
            c.stopService(new Intent(c, VoiceService.class));
        } catch (Throwable ignored) { }
    }

    /** إيقاف الاستماع مؤقتاً (بدون إغلاق الخدمة) */
    public static void pause() {
        if (inst == null) return;
        inst.want = false;
        inst.stopRecognizer();
        inst.notifyUi(false, "أوقفت الاستماع — قل أو اضغط للتشغيل");
        Tracker.log("⏸ إيقاف الاستماع");
    }

    public static void resume() {
        if (inst == null) {
            start(App.c());
            return;
        }
        inst.want = true;
        inst.h.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (inst != null) inst.startListening();
            }
        }, 200);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        inst = this;
        createChannel();
        try {
            startForeground(NOTIF_ID, buildNotif(false));
        } catch (Throwable t) {
            Tracker.log("تعذر تشغيل الإشعار الأمامي: " + t);
        }
        Speaker.init(this);
        want = true;
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                startListening();
            }
        }, 700);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            want = false;
            stopRecognizer();
            stopSelf();
            return START_NOT_STICKY;
        }
        if (intent != null && ACTION_START.equals(intent.getAction())) {
            want = true;
            startListening();
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        want = false;
        stopRecognizer();
        try { Speaker.stop(); } catch (Throwable ignored) { }
        inst = null;
        notifyUi(false, "");
        super.onDestroy();
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        // لا نتوقف عند إزالة التطبيق من المهام
        super.onTaskRemoved(rootIntent);
    }

    // ================= الاستماع =================

    private String langTag() {
        String p = Prefs.lang();
        if ("en".equals(p)) return "en-US";
        if ("ar".equals(p)) return "ar";
        langCycle++;
        return (langCycle % 2 == 0) ? "ar" : "en-US";
    }

    void startListening() {
        if (!want) return;
        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Tracker.log("إذن الميكروفون غير ممنوح");
            Ui.toastLong("⚠ امنح إذن الميكروفون من الشاشة الرئيسية");
            notifyUi(false, "إذن الميكروفون مطلوب");
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Tracker.log("لا يوجد محرك تعرّف صوتي مثبت على الجهاز");
            Ui.toastLong("⚠ لا يوجد محرك تعرّف صوتي على الجهاز — ثبّت تطبيق Google أو ثبّت حزمة اللغة العربية");
            notifyUi(false, "لا يوجد محرك تعرّف صوتي — ثبّت Google");
            return;
        }
        try {
            Speaker.stop();
            if (sr == null) {
                sr = SpeechRecognizer.createSpeechRecognizer(this);
                sr.setRecognitionListener(this);
            }
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag());
            i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
            i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
            // المستخدم يريد: تكلّم… وعند الصمت 4 ثوانٍ يُنفّذ فوراً
            int silence = Prefs.num("silence_ms", 4000);
            i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, silence);
            i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, silence);
            i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 700);
            try {
                i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, Prefs.offline());
            } catch (Throwable ignored) { }
            sr.startListening(i);
            listening = true;
            notifyUi(true, "");
            updateNotif(true);
        } catch (Throwable t) {
            listening = false;
            Tracker.log("خطأ بدء الاستماع: " + t);
            restart(1500);
        }
    }

    private void stopRecognizer() {
        listening = false;
        try {
            if (sr != null) {
                sr.cancel();
                sr.destroy();
            }
        } catch (Throwable ignored) { }
        sr = null;
        updateNotif(false);
    }

    private void restart(long delay) {
        if (!want) return;
        h.removeCallbacksAndMessages(null);
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                startListening();
            }
        }, Math.max(200, delay));
    }

    // ================= RecognitionListener =================

    @Override
    public void onReadyForSpeech(Bundle params) {
        notifyUi(true, "");
    }

    @Override
    public void onBeginningOfSpeech() {
    }

    @Override
    public void onRmsChanged(float rmsdB) {
    }

    @Override
    public void onBufferReceived(byte[] buffer) {
    }

    @Override
    public void onEndOfSpeech() {
        listening = false;
    }

    @Override
    public void onError(int error) {
        listening = false;
        long delay = 300;
        String m = null;
        switch (error) {
            case SpeechRecognizer.ERROR_NO_MATCH:
            case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                delay = 250;
                break;
            case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:
                delay = 1200;
                break;
            case SpeechRecognizer.ERROR_NETWORK:
            case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
                delay = 1800;
                m = "تعذر الاتصال بمحرك الصوت — تحقق من الإنترنت أو ثبّت حزمة اللغة";
                break;
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                m = "إذن الميكروفون مرفوض";
                want = false;
                break;
            case SpeechRecognizer.ERROR_CLIENT:
                try { if (sr != null) { sr.cancel(); sr.destroy(); } } catch (Throwable ignored) { }
                sr = null;
                delay = 800;
                break;
            case SpeechRecognizer.ERROR_SERVER:
                delay = 1500;
                m = "خطأ من خدمة التعرّف الصوتي";
                break;
            default:
                delay = 700;
        }
        if (m != null) {
            Tracker.log("⚠ " + m);
            note = m;
            Ui.toastLong("⚠ " + m);
            updateNotif(false);
        }
        if (want) restart(delay);
        else notifyUi(false, "");
    }

    @Override
    public void onResults(Bundle results) {
        listening = false;
        ArrayList<String> list = results == null ? null
                : results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        String best = pick(list);
        if (Ar.empty(best)) {
            restart(300);
            return;
        }
        handle(best);
    }

    @Override
    public void onPartialResults(Bundle partialResults) {
        ArrayList<String> list = partialResults == null ? null
                : partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        String t = pick(list);
        if (!Ar.empty(t)) notifyUi(true, t);
    }

    @Override
    public void onEvent(int eventType, Bundle params) {
    }

    private String pick(List<String> list) {
        if (list == null || list.isEmpty()) return "";
        for (String s : list) {
            if (!Ar.empty(s)) return s.trim();
        }
        return "";
    }

    // ================= معالجة الأمر =================

    private void handle(String text) {
        String wake = Prefs.wake();
        String cmd = text;
        if (!Ar.empty(wake)) {
            String n = Ar.norm(text);
            String w = Ar.norm(wake);
            int idx = n.indexOf(w);
            if (idx < 0) {
                Tracker.log("تجاهلت (لا تحتوي كلمة التنبيه): " + text);
                restart(250);
                return;
            }
            cmd = (text.substring(0, Math.min(idx, text.length()))
                    + text.substring(Math.min(idx + w.length(), text.length()))).trim();
            if (cmd.isEmpty()) {
                restart(250);
                return;
            }
        }
        notifyUi(false, cmd);
        Tracker.log("🎧 " + cmd);
        stopRecognizer();
        Brain.handle(cmd, new Runnable() {
            @Override
            public void run() {
                restart(400);
            }
        });
    }

    // ================= الإشعار =================

    private void createChannel() {
        if (Build.VERSION.SDK_INT < 26) return;
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            NotificationChannel ch = new NotificationChannel(CHANNEL,
                    getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        } catch (Throwable ignored) { }
    }

    private Notification buildNotif(boolean isListening) {
        int flags = Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
        Intent open = new Intent(this, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 1, open, flags);

        Intent stop = new Intent(this, VoiceService.class).setAction(ACTION_STOP);
        PendingIntent psi = PendingIntent.getService(this, 2, stop, flags);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        b.setContentTitle(getString(R.string.notif_title))
                .setContentText(isListening ? getString(R.string.listening)
                        : (Ar.empty(note) ? getString(R.string.notif_text) : note))
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setOngoing(true)
                .setContentIntent(pi)
                .addAction(new Notification.Action.Builder(
                        android.R.drawable.ic_menu_close_clear_cancel,
                        getString(R.string.notif_stop), psi).build());
        return b.build();
    }

    private void updateNotif(boolean isListening) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            nm.notify(NOTIF_ID, buildNotif(isListening));
        } catch (Throwable ignored) { }
    }

    private void notifyUi(final boolean lis, final String text) {
        h.post(new Runnable() {
            @Override
            public void run() {
                for (Listener u : UIS) {
                    try { u.onVoice(lis, text); } catch (Throwable ignored) { }
                }
            }
        });
    }
}
