package com.voicepilot.app;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Intent;
import android.graphics.Path;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.accessibility.AccessibilityEvent;

/**
 * خدمة الوصول: هي "اليد" التي تنقر وتُمرّر وتكتب على الشاشة.
 */
public class Access extends AccessibilityService {

    private static Access inst;

    public int w = 1080;
    public int h = 1920;

    public static Access get() {
        return inst;
    }

    public static boolean ready() {
        return inst != null;
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        inst = this;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        w = dm.widthPixels;
        h = dm.heightPixels;
        Tracker.log("✔ خدمة الوصول متصلة — الشاشة " + w + "×" + h);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // لا نحتاج تحليل الأحداث، نقرأ الشاشة عند الطلب فقط (أسرع وأخف)
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public boolean onUnbind(Intent intent) {
        inst = null;
        Tracker.log("✖ تم إيقاف خدمة الوصول");
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        inst = null;
        super.onDestroy();
    }

    // ---------- الإيماءات (اللمس الحقيقي) ----------

    public boolean tap(float x, float y) {
        return tap(x, y, 70);
    }

    public boolean tap(float x, float y, long ms) {
        try {
            Path p = new Path();
            p.moveTo(clampX(x), clampY(y));
            GestureDescription.StrokeDescription s =
                    new GestureDescription.StrokeDescription(p, 0, Math.max(30, ms));
            return dispatchGesture(new GestureDescription.Builder().addStroke(s).build(), null, null);
        } catch (Throwable t) {
            Tracker.log("خطأ في اللمس: " + t);
            return false;
        }
    }

    public boolean longPress(float x, float y) {
        return tap(x, y, 650);
    }

    public boolean swipe(float x1, float y1, float x2, float y2, long dur) {
        try {
            Path p = new Path();
            p.moveTo(clampX(x1), clampY(y1));
            p.lineTo(clampX(x2), clampY(y2));
            GestureDescription.StrokeDescription s = new GestureDescription.StrokeDescription(
                    p, 0, Math.max(80, dur), false);
            return dispatchGesture(new GestureDescription.Builder().addStroke(s).build(), null, null);
        } catch (Throwable t) {
            Tracker.log("خطأ في التمرير: " + t);
            return false;
        }
    }

    public boolean global(int action) {
        try {
            return performGlobalAction(action);
        } catch (Throwable t) {
            return false;
        }
    }

    public boolean lockScreen() {
        if (Build.VERSION.SDK_INT >= 28) return global(GLOBAL_ACTION_LOCK_SCREEN);
        return false;
    }

    public boolean powerMenu() {
        if (Build.VERSION.SDK_INT >= 30) return global(GLOBAL_ACTION_POWER_DIALOG);
        return false;
    }

    private float clampX(float x) {
        return Math.max(1f, Math.min(w - 2f, x));
    }

    private float clampY(float y) {
        return Math.max(1f, Math.min(h - 2f, y));
    }
}
