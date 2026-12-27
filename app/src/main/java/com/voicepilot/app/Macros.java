package com.voicepilot.app;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** تخزين الماكروات (تسلسل أوامر يُنفَّذ بأمر واحد) */
public final class Macros {

    private static final String KEY = "macros_v1";
    private static final String SEP_NAME = "\u0001";
    private static final String SEP_STEP = "\u0002";
    private static final String SEP_ITEM = "\u0003";

    public static LinkedHashMap<String, String> load() {
        LinkedHashMap<String, String> map = new LinkedHashMap<String, String>();
        String raw = Prefs.get(KEY, "");
        if (raw.isEmpty()) return map;
        for (String item : raw.split(SEP_ITEM)) {
            if (item.isEmpty()) continue;
            String[] p = item.split(SEP_NAME, 2);
            if (p.length < 2) continue;
            map.put(p[0], p[1]);
        }
        return map;
    }

    private static void store(Map<String, String> map) {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, String> e : map.entrySet()) {
            if (b.length() > 0) b.append(SEP_ITEM);
            b.append(e.getKey()).append(SEP_NAME).append(e.getValue());
        }
        Prefs.set(KEY, b.toString());
    }

    public static void save(String name, List<String> steps) {
        LinkedHashMap<String, String> map = load();
        StringBuilder b = new StringBuilder();
        for (String s : steps) {
            String x = s.trim();
            if (x.isEmpty()) continue;
            if (b.length() > 0) b.append(SEP_STEP);
            b.append(x);
        }
        map.put(name.trim(), b.toString());
        store(map);
    }

    public static void delete(String name) {
        LinkedHashMap<String, String> map = load();
        map.remove(name);
        store(map);
    }

    /** إيجاد ماكرو بالاسم (تطابق تسامحي) */
    public static String findName(String query) {
        String q = Ar.norm(query);
        for (String name : load().keySet()) {
            String n = Ar.norm(name);
            if (n.equals(q) || n.contains(q) || q.contains(n)) return name;
        }
        return null;
    }

    public static List<String> steps(String query) {
        List<String> out = new ArrayList<String>();
        String name = findName(query);
        if (name == null) return out;
        String raw = load().get(name);
        if (raw == null || raw.isEmpty()) return out;
        for (String s : raw.split(SEP_STEP)) {
            if (!s.trim().isEmpty()) out.add(s.trim());
        }
        return out;
    }
}
