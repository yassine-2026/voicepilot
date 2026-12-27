package com.voicepilot.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

public class MainActivity extends Activity implements Tracker.Listener, VoiceService.Listener {

    private static final int REQ_MIC = 11;
    private static final int REQ_NOTIF = 12;

    private TextView badge, statusText, transcript, micLabel;
    private ImageView micButton;
    private View dot;
    private TextView chipMic, chipAccess, chipOverlay, chipNotif, chipBattery;
    private EditText cmdInput;
    private LinearLayout logBox;
    private TextView warnBanner;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        badge = (TextView) findViewById(R.id.badge);
        statusText = (TextView) findViewById(R.id.statusText);
        transcript = (TextView) findViewById(R.id.transcript);
        micLabel = (TextView) findViewById(R.id.micLabel);
        micButton = (ImageView) findViewById(R.id.micButton);
        dot = findViewById(R.id.dot);
        chipMic = (TextView) findViewById(R.id.chipMic);
        chipAccess = (TextView) findViewById(R.id.chipAccess);
        chipOverlay = (TextView) findViewById(R.id.chipOverlay);
        chipNotif = (TextView) findViewById(R.id.chipNotif);
        chipBattery = (TextView) findViewById(R.id.chipBattery);
        cmdInput = (EditText) findViewById(R.id.cmdInput);
        logBox = (LinearLayout) findViewById(R.id.logBox);
        warnBanner = (TextView) findViewById(R.id.warnBanner);

        micButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleMic();
            }
        });

        findViewById(R.id.runBtn).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                runTyped();
            }
        });

        View.OnClickListener click = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int id = v.getId();
                if (id == R.id.chipMic) askMic();
                else if (id == R.id.chipAccess) openAccessibility();
                else if (id == R.id.chipOverlay) openOverlay();
                else if (id == R.id.chipNotif) askNotif();
                else if (id == R.id.chipBattery) openBattery();
                else if (id == R.id.btnSettings) startActivity(new Intent(MainActivity.this, SettingsActivity.class));
                else if (id == R.id.btnMacros) startActivity(new Intent(MainActivity.this, MacrosActivity.class));
                else if (id == R.id.btnExamples) showExamples();
                else if (id == R.id.btnBubble) toggleBubble();
                else if (id == R.id.btnDiag) startActivity(new Intent(MainActivity.this, DiagnosticsActivity.class));
                else if (id == R.id.btnShare) Tracker.share(MainActivity.this);
                else if (id == R.id.warnBanner) openAccessibility();
                else if (id == R.id.btnClearLog) {
                    Tracker.clear();
                    logBox.removeAllViews();
                }
            }
        };
        chipMic.setOnClickListener(click);
        chipAccess.setOnClickListener(click);
        chipOverlay.setOnClickListener(click);
        chipNotif.setOnClickListener(click);
        chipBattery.setOnClickListener(click);
        findViewById(R.id.btnSettings).setOnClickListener(click);
        findViewById(R.id.btnMacros).setOnClickListener(click);
        findViewById(R.id.btnExamples).setOnClickListener(click);
        findViewById(R.id.btnBubble).setOnClickListener(click);
        findViewById(R.id.btnClearLog).setOnClickListener(click);
        findViewById(R.id.btnDiag).setOnClickListener(click);
        findViewById(R.id.btnShare).setOnClickListener(click);
        warnBanner.setOnClickListener(click);

        Tracker.addListener(this);
        VoiceService.addUi(this);
        Speaker.init(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
        renderLog();
        updateVoiceUi(VoiceService.isListening(), null);
    }

    @Override
    protected void onDestroy() {
        Tracker.removeListener(this);
        VoiceService.removeUi(this);
        super.onDestroy();
    }

    // ================= الصلاحيات =================

    private boolean hasMic() {
        return checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasAccess() {
        if (Access.ready()) return true;
        try {
            String s = Settings.Secure.getString(getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            return s != null && s.contains(getPackageName());
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean hasOverlay() {
        try {
            return Settings.canDrawOverlays(this);
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean hasNotif() {
        if (Build.VERSION.SDK_INT < 33) return true;
        return checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasBattery() {
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            return pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Throwable t) {
            return false;
        }
    }

    private void askMic() {
        if (hasMic()) {
            toast("الميكروفون ممنوح ✔");
            return;
        }
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
    }

    private void askNotif() {
        if (hasNotif()) {
            toast("الإشعارات ممنوحة ✔");
            return;
        }
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_NOTIF);
        }
    }

    private void openAccessibility() {
        try {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            toast("ابحث عن «المساعد الصوتي» وفعّله");
        } catch (Throwable t) {
            toast("تعذر فتح إعدادات الوصول");
        }
    }

    private void openOverlay() {
        try {
            Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Throwable t) {
            toast("تعذر فتح إعدادات الظهور فوق التطبيقات");
        }
    }

    private void openBattery() {
        try {
            Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Throwable t) {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Throwable ignored) { }
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        boolean granted = res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED;
        if (code == REQ_MIC) {
            Tracker.log(granted ? "✔ تم منح إذن الميكروفون" : "✖ رفض إذن الميكروفون");
        }
        refresh();
    }

    // ================= الواجهة =================

    private void refresh() {
        boolean acc = hasAccess();
        warnBanner.setVisibility(acc ? View.GONE : View.VISIBLE);
        chip(chipMic, getString(R.string.perm_mic), hasMic());
        chip(chipAccess, getString(R.string.perm_access), hasAccess());
        chip(chipOverlay, getString(R.string.perm_overlay), hasOverlay());
        chip(chipNotif, getString(R.string.perm_notif), hasNotif());
        chip(chipBattery, getString(R.string.perm_battery), hasBattery());
        updateVoiceUi(VoiceService.isListening(), null);
    }

    private void chip(TextView v, String label, boolean ok) {
        v.setText(label + "  " + (ok ? "✔" : "✖"));
        v.setBackgroundResource(ok ? R.drawable.bg_chip_ok : R.drawable.bg_chip_bad);
    }

    private void updateVoiceUi(boolean listening, String text) {
        boolean running = VoiceService.running();
        if (listening) {
            badge.setText(R.string.listening);
            badge.setBackgroundResource(R.drawable.bg_chip_ok);
            statusText.setText(R.string.listening);
            dot.setBackgroundResource(R.drawable.bg_dot_ok);
            micButton.setBackgroundResource(R.drawable.bg_mic);
            micLabel.setText(R.string.stop);
        } else {
            badge.setText(running ? getString(R.string.paused) : getString(R.string.stopped));
            badge.setBackgroundResource(running ? R.drawable.bg_chip_bad : R.drawable.bg_chip_bad);
            statusText.setText(running ? getString(R.string.paused) : getString(R.string.stopped));
            dot.setBackgroundResource(running ? R.drawable.bg_dot_bad : R.drawable.bg_dot_bad);
            micButton.setBackgroundResource(R.drawable.bg_mic_off);
            micLabel.setText(running ? getString(R.string.start) : getString(R.string.start));
        }
        if (text != null && !text.isEmpty()) transcript.setText(text);
    }

    private void toggleMic() {
        if (!hasMic()) {
            askMic();
            return;
        }
        if (!hasAccess()) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.perm_access)
                    .setMessage(R.string.need_access)
                    .setPositiveButton(R.string.open, new android.content.DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(android.content.DialogInterface d, int w) {
                            openAccessibility();
                        }
                    })
                    .setNegativeButton("إلغاء", null)
                    .show();
            return;
        }
        if (VoiceService.running()) {
            if (VoiceService.isListening()) {
                VoiceService.pause();
                updateVoiceUi(false, null);
            } else {
                VoiceService.resume();
            }
        } else {
            VoiceService.start(this);
            toast("يعمل الآن — تكلّم");
        }
    }

    private void runTyped() {
        String t = cmdInput.getText().toString().trim();
        if (t.isEmpty()) {
            toast("اكتب أمراً أولاً");
            return;
        }
        cmdInput.setText("");
        Tracker.log("⌨ " + t);
        Brain.handle(t, null);
    }

    private void toggleBubble() {
        if (BubbleService.active) {
            stopService(new Intent(this, BubbleService.class));
            toast("أُخفيت الفقاعة");
            return;
        }
        if (!hasOverlay()) {
            openOverlay();
            return;
        }
        startService(new Intent(this, BubbleService.class));
        toast("الفقاعة ظاهرة — اسحبها حيث تريد");
    }

    private void showExamples() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.examples_title)
                .setMessage(R.string.examples_text)
                .setPositiveButton("تم", null)
                .show();
    }

    private void toast(String s) {
        android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show();
    }

    // ================= السجل =================

    private void renderLog() {
        logBox.removeAllViews();
        List<String> lines = Tracker.lines();
        int from = Math.max(0, lines.size() - 60);
        for (int i = from; i < lines.size(); i++) addLine(lines.get(i));
    }

    private void addLine(String line) {
        TextView t = new TextView(this);
        t.setText(line);
        t.setTextSize(11f);
        t.setTypeface(Typeface.MONOSPACE);
        t.setTextColor(getColor(R.color.muted));
        t.setPadding(0, 3, 0, 3);
        logBox.addView(t);
        while (logBox.getChildCount() > 120) logBox.removeViewAt(0);
    }

    @Override
    public void onNewLine(final String line) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                addLine(line);
            }
        });
    }

    @Override
    public void onVoice(final boolean listening, final String text) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                updateVoiceUi(listening, text);
            }
        });
    }
}
