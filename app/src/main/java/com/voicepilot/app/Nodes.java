package com.voicepilot.app;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;
import java.util.List;

/** البحث في شجرة عناصر الشاشة والنقر عليها */
public final class Nodes {

    private static final int MAX_NODES = 5000;

    public static class Match {
        public AccessibilityNodeInfo node;
        public int score;
        public Rect bounds = new Rect();
        public String label = "";
    }

    // ---------- جمع الشجرة ----------

    private static void walk(AccessibilityNodeInfo n, List<AccessibilityNodeInfo> out, int depth) {
        if (n == null || depth > 60 || out.size() >= MAX_NODES) return;
        out.add(n);
        int c = 0;
        try { c = n.getChildCount(); } catch (Throwable ignored) { }
        for (int i = 0; i < c; i++) {
            AccessibilityNodeInfo ch;
            try { ch = n.getChild(i); } catch (Throwable t) { ch = null; }
            if (ch != null) walk(ch, out, depth + 1);
        }
    }

    public static List<AccessibilityNodeInfo> tree(AccessibilityNodeInfo root) {
        List<AccessibilityNodeInfo> l = new ArrayList<AccessibilityNodeInfo>();
        walk(root, l, 0);
        return l;
    }

    public static String label(AccessibilityNodeInfo n) {
        if (n == null) return "";
        CharSequence t = null, d = null;
        try { t = n.getText(); } catch (Throwable ignored) { }
        try { d = n.getContentDescription(); } catch (Throwable ignored) { }
        StringBuilder b = new StringBuilder();
        if (t != null) b.append(t);
        if (d != null) {
            if (b.length() > 0) b.append(' ');
            b.append(d);
        }
        return b.toString();
    }

    // ---------- البحث ----------

    /** مسافة ليفنشتاين المبسّطة */
    private static int lev(String a, String b) {
        int la = a.length(), lb = b.length();
        if (Math.abs(la - lb) > 4) return 99;
        int[] prev = new int[lb + 1];
        int[] cur = new int[lb + 1];
        for (int j = 0; j <= lb; j++) prev[j] = j;
        for (int i = 1; i <= la; i++) {
            cur[0] = i;
            for (int j = 1; j <= lb; j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                int v = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
                cur[j] = v;
            }
            int[] t = prev; prev = cur; cur = t;
        }
        return prev[lb];
    }

    /** نسبة تشابه 0..100 */
    private static int sim(String a, String b) {
        if (a.isEmpty() || b.isEmpty()) return 0;
        String x = a.length() > 40 ? a.substring(0, 40) : a;
        String y = b.length() > 40 ? b.substring(0, 40) : b;
        int d = lev(x, y);
        int m = Math.max(x.length(), y.length());
        return Math.max(0, 100 - (d * 100 / m));
    }

    private static int scoreOf(String q, String value) {
        if (value == null || value.isEmpty()) return 0;
        if (value.equals(q)) return 100;
        if (value.startsWith(q)) return 86;
        if (value.contains(" " + q)) return 78;
        if (value.contains(q)) return 66;
        // مطابقة عكسية: الأمر أطول من نص الشاشة (مثال: "زر البحث" مقابل "بحث")
        if (value.length() >= 3 && q.contains(value)) return 54;
        // مطابقة تقريبية: تتجاوز أخطاء النطق والكتابة
        if (q.length() >= 4 && value.length() >= 4) {
            int sm = sim(q, value);
            if (sm >= 74) return 44 + (sm - 74) / 2;   // 44..57
        }
        return 0;
    }

    public static List<Match> find(AccessibilityNodeInfo root, String query) {
        List<Match> res = new ArrayList<Match>();
        if (root == null || Ar.empty(query)) return res;
        String q = Ar.norm(Ar.plain(query));
        if (q.length() == 0) return res;
        for (AccessibilityNodeInfo n : tree(root)) {
            boolean visible;
            try { visible = n.isVisibleToUser(); } catch (Throwable t) { visible = true; }
            if (!visible) continue;
            String txt = "";
            String desc = "";
            try {
                CharSequence t = n.getText();
                if (t != null) txt = t.toString();
                CharSequence d = n.getContentDescription();
                if (d != null) desc = d.toString();
            } catch (Throwable ignored) { }
            if (txt.isEmpty() && desc.isEmpty()) continue;

            int s = Math.max(scoreOf(q, Ar.norm(Ar.plain(txt))),
                    scoreOf(q, Ar.norm(Ar.plain(desc))) - 3);
            if (s <= 0) continue;

            Rect r = new Rect();
            try { n.getBoundsInScreen(r); } catch (Throwable ignored) { }
            if (r.width() <= 1 || r.height() <= 1) continue;

            Match m = new Match();
            m.node = n;
            m.score = s;
            m.bounds = r;
            m.label = txt.isEmpty() ? desc : txt;
            boolean enabled = true, clickable = false;
            try {
                enabled = n.isEnabled();
                clickable = n.isClickable();
            } catch (Throwable ignored) { }
            if (!enabled) m.score -= 20;
            if (clickable) m.score += 14;
            if (hasClickableParent(n)) m.score += 6;
            res.add(m);
        }
        java.util.Collections.sort(res, new java.util.Comparator<Match>() {
            @Override
            public int compare(Match a, Match b) {
                return b.score < a.score ? -1 : (b.score == a.score ? 0 : 1);
            }
        });
        return res;
    }

    public static boolean hasClickableParent(AccessibilityNodeInfo n) {
        AccessibilityNodeInfo p = parent(n);
        for (int i = 0; i < 4 && p != null; i++) {
            try {
                if (p.isClickable()) return true;
            } catch (Throwable ignored) { }
            p = parent(p);
        }
        return false;
    }

    public static AccessibilityNodeInfo parent(AccessibilityNodeInfo n) {
        try { return n == null ? null : n.getParent(); } catch (Throwable t) { return null; }
    }

    // ---------- النقر ----------

    /** ينقر العنصر: عبر ACTION_CLICK أو بأقرب أب قابل للنقر أو بلمسة إحداثيات */
    public static boolean click(AccessibilityNodeInfo n) {
        if (n == null) return false;

        AccessibilityNodeInfo cur = n;
        for (int i = 0; i < 10 && cur != null; i++) {
            boolean clickable = false;
            try { clickable = cur.isClickable() && cur.isEnabled(); } catch (Throwable ignored) { }
            if (clickable) {
                try {
                    if (cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true;
                } catch (Throwable ignored) { }
            }
            cur = parent(cur);
        }

        Rect r = new Rect();
        try { n.getBoundsInScreen(r); } catch (Throwable ignored) { }
        if (r.width() > 1 && r.height() > 1) {
            Access a = Access.get();
            if (a != null) return a.tap(r.exactCenterX(), r.exactCenterY());
        }
        return false;
    }

    public static boolean longClick(AccessibilityNodeInfo n) {
        if (n == null) return false;
        AccessibilityNodeInfo cur = n;
        for (int i = 0; i < 10 && cur != null; i++) {
            try {
                if (cur.isLongClickable()) {
                    if (cur.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)) return true;
                }
            } catch (Throwable ignored) { }
            cur = parent(cur);
        }
        Rect r = new Rect();
        try { n.getBoundsInScreen(r); } catch (Throwable ignored) { }
        Access a = Access.get();
        return a != null && r.width() > 1 && a.longPress(r.exactCenterX(), r.exactCenterY());
    }

    // ---------- حقول الكتابة ----------

    public static AccessibilityNodeInfo focusedInput(AccessibilityNodeInfo root) {
        if (root == null) return null;
        try {
            AccessibilityNodeInfo f = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
            if (f != null && f.isEditable()) return f;
        } catch (Throwable ignored) { }
        for (AccessibilityNodeInfo n : tree(root)) {
            try {
                if (n.isEditable() && n.isVisibleToUser() && n.isEnabled()) return n;
            } catch (Throwable ignored) { }
        }
        return null;
    }

    public static AccessibilityNodeInfo firstEditable(AccessibilityNodeInfo root) {
        if (root == null) return null;
        for (AccessibilityNodeInfo n : tree(root)) {
            try {
                if (n.isEditable() && n.isVisibleToUser()) return n;
            } catch (Throwable ignored) { }
        }
        return null;
    }

    public static boolean setText(AccessibilityNodeInfo n, String text) {
        if (n == null) return false;
        try {
            n.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
            android.os.Bundle b = new android.os.Bundle();
            b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
            if (n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b)) return true;
        } catch (Throwable ignored) { }
        // بديل: النسخ واللصق
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    App.c().getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("voicepilot", text));
            return n.performAction(AccessibilityNodeInfo.ACTION_PASTE);
        } catch (Throwable ignored) { }
        return false;
    }

    // ---------- البحث بالنص داخل نافذة معينة ----------

    public static AccessibilityNodeInfo byViewId(AccessibilityNodeInfo root, String id) {
        if (root == null) return null;
        for (AccessibilityNodeInfo n : tree(root)) {
            try {
                String v = n.getViewIdResourceName();
                if (v != null && v.equals(id) && n.isVisibleToUser()) return n;
            } catch (Throwable ignored) { }
        }
        return null;
    }

    public static List<AccessibilityNodeInfo> clickableInList(AccessibilityNodeInfo root, String containing) {
        List<AccessibilityNodeInfo> out = new ArrayList<AccessibilityNodeInfo>();
        String q = Ar.norm(containing);
        for (AccessibilityNodeInfo n : tree(root)) {
            String l = Ar.norm(label(n));
            if (!l.isEmpty() && (q.isEmpty() || l.contains(q) || q.contains(l))) {
                try {
                    if (n.isVisibleToUser() && (n.isClickable() || hasClickableParent(n))) out.add(n);
                } catch (Throwable ignored) { }
            }
        }
        return out;
    }
}
