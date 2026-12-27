package com.voicepilot.app;

import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.animation.ValueAnimator;
import android.os.Handler;
import android.os.Looper;

/** فقاعة عائمة للوصول السريع (اختيارية) */
public class BubbleService extends Service {

    public static boolean active = false;

    private WindowManager wm;
    private ImageView bubble;
    private WindowManager.LayoutParams lp;
    private ValueAnimator breathe;
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean liveState = false;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            Tracker.log("لا يوجد إذن الظهور فوق التطبيقات — لن تظهر الفقاعة");
            stopSelf();
            return;
        }
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        int size = dp(62);
        bubble = new ImageView(this);
        bubble.setImageResource(R.drawable.ic_mic);
        bubble.setBackgroundResource(R.drawable.bg_bubble);
        int pad = dp(16);
        bubble.setPadding(pad, pad, pad, pad);
        bubble.setAlpha(0.95f);

        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        lp = new WindowManager.LayoutParams(size, size, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = dp(12);
        lp.y = dp(240);

        bubble.setOnTouchListener(new View.OnTouchListener() {
            private int startX, startY;
            private float touchX, touchY;
            private long downAt;
            private boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = lp.x;
                        startY = lp.y;
                        touchX = e.getRawX();
                        touchY = e.getRawY();
                        downAt = System.currentTimeMillis();
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int dx = (int) (e.getRawX() - touchX);
                        int dy = (int) (e.getRawY() - touchY);
                        if (Math.abs(dx) > dp(6) || Math.abs(dy) > dp(6)) moved = true;
                        lp.x = startX + dx;
                        lp.y = startY + dy;
                        try { wm.updateViewLayout(bubble, lp); } catch (Throwable ignored) { }
                        return true;
                    case MotionEvent.ACTION_UP:
                        long dur = System.currentTimeMillis() - downAt;
                        if (!moved && dur > 600) {
                            Intent i = new Intent(BubbleService.this, MainActivity.class);
                            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(i);
                        } else if (!moved) {
                            toggle();
                        }
                        return true;
                }
                return false;
            }
        });

        try {
            wm.addView(bubble, lp);
            active = true;
            startBreathe();
            startStateLoop();
            Tracker.log("الفقاعة العائمة ظهرت");
        } catch (Throwable t) {
            Tracker.log("تعذر إظهار الفقاعة: " + t);
            stopSelf();
        }
    }

    /** نبض مستمر حتى تكون الفقاعة «حيّة» وواضحة على أي شاشة */
    private void startBreathe() {
        if (breathe != null) return;
        breathe = ValueAnimator.ofFloat(1f, 1.10f);
        breathe.setDuration(900);
        breathe.setRepeatCount(ValueAnimator.INFINITE);
        breathe.setRepeatMode(ValueAnimator.REVERSE);
        breathe.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float v = (Float) a.getAnimatedValue();
                if (bubble != null) { bubble.setScaleX(v); bubble.setScaleY(v); }
            }
        });
        breathe.start();
    }

    /** متابعة حالة الاستماع: لون + شفافية */
    private void startStateLoop() {
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                try {
                    boolean live = VoiceService.isListening();
                    if (live != liveState) {
                        liveState = live;
                        bubble.setBackgroundResource(live ? R.drawable.bg_bubble_live : R.drawable.bg_bubble);
                        bubble.setAlpha(live ? 1f : 0.92f);
                    }
                } catch (Throwable ignored) { }
                h.postDelayed(this, 500);
            }
        }, 500);
    }

    private void toggle() {
        try {
            if (VoiceService.running()) {
                if (!VoiceService.isListening()) {
                    Ui.toast("تكلّم الآن… وعند صمتك 4 ثوانٍ أنفّذ فوراً");
                }
                if (VoiceService.isListening()) {
                    VoiceService.pause();
                    bubble.setAlpha(0.55f);
                } else {
                    VoiceService.resume();
                    bubble.setAlpha(0.95f);
                }
            } else {
                VoiceService.start(this);
                bubble.setAlpha(0.95f);
            }
        } catch (Throwable ignored) { }
    }

    @Override
    public void onDestroy() {
        active = false;
        h.removeCallbacksAndMessages(null);
        if (breathe != null) { breathe.cancel(); breathe = null; }
        try {
            if (wm != null && bubble != null) wm.removeView(bubble);
        } catch (Throwable ignored) { }
        super.onDestroy();
    }

    private int dp(int v) {
        return Math.round(getResources().getDisplayMetrics().density * v);
    }
}
