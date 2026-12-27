package com.voicepilot.app;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/**
 * الوضع الذكي (اختياري): يرسل الأمر إلى خدمة ذكاء اصطناعي متوافقة مع OpenAI
 * ويستلم قائمة أوامر بسيطة يفهمها المحلّل المحلي. إن لم يُفعّل، لا يخرج أي بيانات.
 */
public final class Ai {

    public interface Callback {
        void onPlan(List<Cmd> plan, String info);
    }

    private static final String PROMPT =
            "أنت محوّل أوامر لتطبيق أندرويد للتحكم بالشاشة. حوّل طلب المستخدم إلى مصفوفة JSON من النصوص فقط"
                    + " (بدون شرح، بدون Markdown). كل عنصر جملة أمر واحدة بالعربية بأحد الأشكال التالية حصراً:\n"
                    + "- افتح <اسم تطبيق>\n"
                    + "- اضغط على <نص الزر>\n"
                    + "- اضغط على الأول / الثاني / الثالث\n"
                    + "- اكتب <نص>\n"
                    + "- ابحث عن <نص>\n"
                    + "- ابحث في <تطبيق> عن <نص>\n"
                    + "- مرر لأسفل / مرر لأعلى\n"
                    + "- رجوع / الرئيسية / التطبيقات الحديثة / الإشعارات\n"
                    + "- اقرأ الشاشة\n"
                    + "- انتظر <رقم> ثانية\n"
                    + "- ارسل واتساب إلى <اسم>: <نص الرسالة>\n"
                    + "- اتصل بـ <رقم>\n"
                    + "- التقط صورة\n"
                    + "- زد الصوت / أنقص الصوت / اكتم\n"
                    + "استخدم خطوات متعددة عند الحاجة، وأضف \"انتظر 2 ثانية\" بعد فتح أي تطبيق."
                    + "أخرج JSON فقط.";

    /** نداء عام لأي مزوّد متوافق مع OpenAI — يُرجع نص الردّ أو يرمي استثناء */
    public static String chat(String system, String user) throws Exception {
        if (Ar.empty(Prefs.aiKey()) && !Prefs.aiBase().contains("localhost") && !Prefs.aiBase().contains("192.168")) {
            throw new Exception("لا يوجد مفتاح API");
        }
        JSONArray messages = new JSONArray();
        messages.put(new JSONObject().put("role", "system").put("content", system));
        messages.put(new JSONObject().put("role", "user").put("content", user));
        JSONObject body = new JSONObject();
        body.put("model", Prefs.aiModel());
        body.put("temperature", 0);
        body.put("messages", messages);
        String raw = post(Prefs.aiBase(), Prefs.aiKey(), body.toString());
        return extractContent(raw);
    }

    public static void plan(final String text, final Callback cb) {
        new Thread(new Runnable() {
            @Override
            public void run() {
                List<Cmd> plan = new ArrayList<Cmd>();
                String info = "";
                try {
                    String screen = "";
                    try {
                        screen = Exec.read();
                        if (screen != null && screen.length() > 600) screen = screen.substring(0, 600);
                    } catch (Throwable ignored) { }

                    String pkg = Exec.currentPackage();
                    String user = "الطلب: " + text + "\nالتطبيق الحالي: " + pkg + "\nنصوص الشاشة: " + screen;

                    JSONArray messages = new JSONArray();
                    messages.put(new JSONObject().put("role", "system").put("content", PROMPT));
                    messages.put(new JSONObject().put("role", "user").put("content", user));
                    JSONObject body = new JSONObject();
                    body.put("model", Prefs.aiModel());
                    body.put("temperature", 0);
                    body.put("messages", messages);

                    String raw = post(Prefs.aiBase(), Prefs.aiKey(), body.toString());
                    String content = extractContent(raw);
                    JSONArray arr = extractArray(content);
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            String s = arr.optString(i, "");
                            if (Ar.empty(s)) continue;
                            List<Cmd> parsed = Parser.parse(s);
                            for (Cmd c : parsed) {
                                if (!A.UNKNOWN.equals(c.action)) plan.add(c);
                            }
                        }
                    }
                    info = content;
                    Tracker.log("الوضع الذكي: " + plan.size() + " خطوة");
                } catch (Throwable t) {
                    Tracker.log("تعذر الوضع الذكي: " + t);
                    info = "error";
                }
                cb.onPlan(plan, info);
            }
        }, "ai-plan").start();
    }

    private static String post(String endpoint, String key, String body) throws Exception {
        HttpURLConnection c = null;
        try {
            URL u = new URL(endpoint);
            c = (HttpURLConnection) u.openConnection();
            c.setRequestMethod("POST");
            c.setConnectTimeout(15000);
            c.setReadTimeout(25000);
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            c.setRequestProperty("Authorization", "Bearer " + key);
            OutputStream os = c.getOutputStream();
            os.write(body.getBytes("UTF-8"));
            os.flush();
            os.close();
            int code = c.getResponseCode();
            InputStream is = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
            BufferedReader br = new BufferedReader(new InputStreamReader(is, "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();
            if (code < 200 || code >= 300) throw new Exception("HTTP " + code + ": " + sb);
            return sb.toString();
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static String extractContent(String json) throws Exception {
        JSONObject o = new JSONObject(json);
        JSONArray choices = o.optJSONArray("choices");
        if (choices == null || choices.length() == 0) return "";
        JSONObject ch = choices.getJSONObject(0);
        JSONObject msg = ch.optJSONObject("message");
        if (msg != null) return msg.optString("content", "");
        return ch.optString("text", "");
    }

    private static JSONArray extractArray(String content) {
        if (content == null) return null;
        int a = content.indexOf('[');
        int b = content.lastIndexOf(']');
        if (a < 0 || b <= a) return null;
        try {
            return new JSONArray(content.substring(a, b + 1));
        } catch (Throwable t) {
            return null;
        }
    }
}
