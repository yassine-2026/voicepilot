package com.voicepilot.app;

import java.util.regex.Pattern;

/** أدوات تطبيع النص العربي للمطابقة */
public final class Ar {

    private static final Pattern TASHKEEL =
            Pattern.compile("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]");
    private static final Pattern SPACES = Pattern.compile("[\\s\\u00A0\\u200F\\u200E]+");
    private static final Pattern PUNCT = Pattern.compile("[\\u060C\\u061B\\u061F\\u066B\\u066C!?.,:;\"'()\\[\\]{}«»\\-_/\\\\]+");

    /** إزالة التشكيل والتطويل وضغط الفراغات — يحافظ على الحروف الأصلية */
    public static String soft(String s) {
        if (s == null) return "";
        String x = TASHKEEL.matcher(s).replaceAll("");
        x = SPACES.matcher(x).replaceAll(" ");
        x = x.trim();
        return x;
    }

    /** تبسيط الحروف (بنفس الطول) لأجل المقارنة فقط */
    public static String fold(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case 'أ': case 'إ': case 'آ': case 'ٱ': case 'ٲ': case 'ٳ':
                    c = 'ا'; break;
                case 'ى': case 'ئ': case 'ٸ':
                    c = 'ي'; break;
                case 'ة': c = 'ه'; break;
                case 'ؤ': c = 'و'; break;
                case 'ک': c = 'ك'; break;
                case 'ی': c = 'ي'; break;
                default: c = Character.toLowerCase(c);
            }
            b.append(c);
        }
        return b.toString();
    }

    /** نص جاهز للمطابقة (تطبيع كامل) */
    public static String norm(String s) {
        return fold(soft(s));
    }

    /** إزالة علامات الترقيم لجعل النص أقرب للمطابقة الحرة */
    public static String plain(String s) {
        return PUNCT.matcher(soft(s)).replaceAll(" ").replaceAll("\\s+", " ").trim();
    }

    public static boolean empty(String s) {
        return s == null || s.trim().isEmpty();
    }
}
