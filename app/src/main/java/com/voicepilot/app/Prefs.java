package com.voicepilot.app;

import android.content.Context;
import android.content.SharedPreferences;

public final class Prefs {

    private static SharedPreferences sp;

    public static void init(Context c) {
        if (sp == null) sp = c.getApplicationContext().getSharedPreferences("voicepilot", Context.MODE_PRIVATE);
    }

    public static SharedPreferences s() {
        return sp;
    }

    public static String get(String k, String d) {
        try { return sp.getString(k, d); } catch (Throwable t) { return d; }
    }

    public static void set(String k, String v) {
        sp.edit().putString(k, v).apply();
    }

    public static boolean bool(String k, boolean d) {
        try { return sp.getBoolean(k, d); } catch (Throwable t) { return d; }
    }

    public static void setBool(String k, boolean v) {
        sp.edit().putBoolean(k, v).apply();
    }

    public static int num(String k, int d) {
        try { return sp.getInt(k, d); } catch (Throwable t) { return d; }
    }

    public static void setNum(String k, int v) {
        sp.edit().putInt(k, v).apply();
    }

    public static float flt(String k, float d) {
        try { return sp.getFloat(k, d); } catch (Throwable t) { return d; }
    }

    public static void setFlt(String k, float v) {
        sp.edit().putFloat(k, v).apply();
    }

    // ---- مفاتيح الإعدادات ----
    public static String lang() { return get("lang", "auto"); }
    public static String wake() { return get("wake", ""); }
    public static boolean tts() { return bool("tts", true); }
    public static float rate() { return flt("rate", 1.0f); }
    public static boolean ai() { return bool("ai", false); }
    public static String aiKey() { return get("ai_key", ""); }
    public static String aiModel() { return get("ai_model", "gpt-4o-mini"); }
    public static String aiBase() { return get("ai_base", "https://api.openai.com/v1/chat/completions"); }
    public static boolean boot() { return bool("boot", false); }
    public static boolean offline() { return bool("offline", false); }
    public static boolean money() { return bool("money", true); }
    public static String provider() { return get("provider", "gemini"); }
    public static String lastCmd() { return get("last_cmd", ""); }
    public static void setLastCmd(String s) { set("last_cmd", s); }
}
