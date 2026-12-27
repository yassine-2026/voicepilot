package com.voicepilot.app;

import android.app.Application;
import android.content.Context;

public class App extends Application {

    public static Context ctx;

    @Override
    public void onCreate() {
        super.onCreate();
        ctx = getApplicationContext();
        Prefs.init(this);
        Tracker.log("تشغيل التطبيق — الإصدار 1.0");
    }

    public static Context c() {
        return ctx;
    }
}
