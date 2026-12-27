package com.voicepilot.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            Prefs.init(context);
            if (!Prefs.boot()) return;
            if (context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
            VoiceService.start(context);
            Tracker.log("تشغيل تلقائي بعد الإقلاع");
        } catch (Throwable t) {
            Tracker.log("فشل التشغيل التلقائي: " + t);
        }
    }
}
