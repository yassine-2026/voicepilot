import com.voicepilot.app.Apps;

/** اختبار مطابقة أسماء التطبيقات على الحاسب (بدون أندرويد) — يمنع فتح التطبيق الخطأ */
public class AppsTest {
    static int pass = 0, fail = 0;

    static void t(String query, String expect) {
        String got = Apps.aliasTarget(query);
        boolean ok = expect == null ? got == null : expect.equals(got);
        if (ok) pass++; else fail++;
        System.out.println((ok ? "  ok  " : "  FAIL") + " | " + query + "  =>  " + got
                + (ok ? "" : "   (توقعت: " + expect + ")"));
    }

    public static void main(String[] a) {
        System.out.println("== مطابقة أسماء التطبيقات ==");
        t("google play", "com.android.vending");
        t("Google Play", "com.android.vending");
        t("جوجل بلاي", "com.android.vending");
        t("بلاي", "com.android.vending");
        t("بلاي ستور", "com.android.vending");
        t("متجر بلاي", "com.android.vending");
        t("play store", "com.android.vending");
        t("جوجل", "com.google.android.googlequicksearchbox");
        t("google", "com.google.android.googlequicksearchbox");
        t("كروم", "com.android.chrome");
        t("chrome", "com.android.chrome");
        t("واتساب", "com.whatsapp");
        t("يوتيوب", "com.google.android.youtube");
        t("افتح جوجل بلاي", "com.android.vending");
        System.out.println("\nالنجاح: " + pass + "   الفشل: " + fail);
        System.exit(fail == 0 ? 0 : 1);
    }
}
