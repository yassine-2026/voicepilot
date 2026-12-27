package com.voicepilot.app;

import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.io.File;
import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;

/** سجل داخلي بسيط يظهر في الواجهة */
public final class Tracker {

    public interface Listener {
        void onNewLine(String line);
    }

    private static final List<String> LINES = Collections.synchronizedList(new ArrayList<String>());
    private static final CopyOnWriteArrayList<Listener> LISTENERS = new CopyOnWriteArrayList<Listener>();
    private static final SimpleDateFormat FMT = new SimpleDateFormat("HH:mm:ss", Locale.US);

    private static void toFile(String line) {
        try {
            File f = logFile();
            if (f == null) return;
            if (f.length() > 400000L) {
                File old = new File(f.getParentFile(), "voicepilot.log.old");
                if (old.exists()) old.delete();
                f.renameTo(old);
            }
            FileWriter w = new FileWriter(f, true);
            w.append(line).append('\n');
            w.close();
        } catch (Throwable ignored) { }
    }

    public static File logFile() {
        try {
            Context c = App.c();
            if (c == null) return null;
            File d = new File(c.getExternalFilesDir(null), "logs");
            if (!d.exists()) d.mkdirs();
            return new File(d, "voicepilot.log");
        } catch (Throwable t) {
            return null;
        }
    }

    public static String readFile() {
        try {
            File f = logFile();
            if (f == null || !f.exists()) return "";
            java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(f));
            StringBuilder b = new StringBuilder();
            String l;
            int lines = 0;
            while ((l = r.readLine()) != null) {
                b.append(l).append('\n');
                if (++lines > 800) break;
            }
            r.close();
            return b.toString();
        } catch (Throwable t) {
            return "تعذر قراءة الملف: " + t;
        }
    }

    /** مشاركة السجل كاملاً كنص (بدون أي مكتبات إضافية) */
    public static void share(Context c) {
        try {
            String text = readFile();
            if (Ar.empty(text)) text = "لا يوجد سجل بعد";
            if (text.length() > 200000) text = text.substring(text.length() - 200000);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_SUBJECT, "سجل المساعد الصوتي");
            i.putExtra(Intent.EXTRA_TEXT, text);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(Intent.createChooser(i, "مشاركة السجل").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable t) {
            Ui.toast("تعذر مشاركة السجل: " + t);
        }
    }

    public static void log(String s) {
        if (s == null) return;
        String line = FMT.format(new Date()) + "  " + s;
        LINES.add(line);
        toFile(line);
        while (LINES.size() > 300) LINES.remove(0);
        for (Listener l : LISTENERS) {
            try { l.onNewLine(line); } catch (Throwable ignored) { }
        }
    }

    public static List<String> lines() {
        synchronized (LINES) {
            return new ArrayList<String>(LINES);
        }
    }

    public static void clear() {
        LINES.clear();
    }

    public static void addListener(Listener l) {
        if (l != null && !LISTENERS.contains(l)) LISTENERS.add(l);
    }

    public static void removeListener(Listener l) {
        LISTENERS.remove(l);
    }
}
