package com.voicepilot.app;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

/** ردود فعل مرئية فورية من أي خيط */
public final class Ui {

    private static final Handler H = new Handler(Looper.getMainLooper());

    public static void toast(final String msg) {
        if (Ar.empty(msg)) return;
        H.post(new Runnable() {
            @Override
            public void run() {
                try {
                    Toast t = Toast.makeText(App.c(), msg, Toast.LENGTH_SHORT);
                    t.show();
                } catch (Throwable ignored) { }
            }
        });
    }

    public static void toastLong(final String msg) {
        if (Ar.empty(msg)) return;
        H.post(new Runnable() {
            @Override
            public void run() {
                try {
                    Toast t = Toast.makeText(App.c(), msg, Toast.LENGTH_LONG);
                    t.show();
                } catch (Throwable ignored) { }
            }
        });
    }
}
