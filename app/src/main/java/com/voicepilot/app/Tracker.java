package com.voicepilot.app;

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

    public static void log(String s) {
        if (s == null) return;
        String line = FMT.format(new Date()) + "  " + s;
        LINES.add(line);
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
