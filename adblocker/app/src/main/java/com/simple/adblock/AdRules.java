package com.simple.adblock;

import java.util.Locale;

/** Pure rules for recognizing full-screen ad screens and their close/skip buttons. */
public final class AdRules {
    private AdRules() {}

    /** Screens (Activity class names) that belong to ad SDKs, not to the game itself. */
    private static final String[] AD_CLASS_PREFIXES = {
            "com.google.android.gms.ads.",          // AdMob
            "com.applovin.",                        // AppLovin / MAX
            "com.unity3d.services.ads.",            // Unity Ads
            "com.unity3d.ads.",
            "com.ironsource.sdk.",                  // ironSource / LevelPlay
            "com.ironsource.mediationsdk.",
            "com.vungle.",                          // Vungle / Liftoff
            "com.facebook.ads.",                    // Meta Audience Network
            "com.mbridge.msdk.",                    // Mintegral
            "com.mintegral.msdk.",
            "com.bytedance.sdk.openadsdk.",         // Pangle
            "com.pgl.sys.ces.",
            "com.chartboost.",
            "com.adcolony.",
            "com.inmobi.",
            "com.fyber.",
            "com.digitalturbine.",
            "com.my.target.",
            "com.yandex.mobile.ads.",
            "com.startapp.",
            "com.smaato.",
            "com.amazon.device.ads.",
            "com.mopub.",
            "com.tapjoy.",
            "com.bigosdk.",
            "sg.bigo.ads.",
            "com.moloco.",
            "com.verve.",
            "net.pubnative.",
            "io.bidmachine.",
            "com.hyprmx.",
            "com.kidoz.",
            "com.ogury.",
            "com.criteo.",
    };

    public static boolean isAdScreen(CharSequence className) {
        if (className == null) return false;
        String c = className.toString();
        for (String p : AD_CLASS_PREFIXES) if (c.startsWith(p)) return true;
        return false;
    }

    private static final String[] CLOSE_LABELS = {
            "close", "close ad", "close ads", "close video", "close this ad", "skip", "skip ad",
            "skip ads", "skip video", "skip >", "skip ›", "dismiss", "x", "×", "✕", "✖", "╳",
            "no thanks", "continue to app", "back to app", "return to app", "done",
            "סגור", "דלג", "סגירה", "דלג על המודעה",
    };

    /** True if a button's text / content description looks like a close or skip button. */
    public static boolean isCloseLabel(CharSequence label) {
        if (label == null) return false;
        String s = label.toString().trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty() || s.length() > 24) return false;
        for (String l : CLOSE_LABELS) if (s.equals(l)) return true;
        // e.g. "Skip in 3", "Close Ad (5)", "Skip ad ›"
        return s.startsWith("skip ad") || s.startsWith("close ad") || s.startsWith("close ")
                || s.equals("skip") || s.startsWith("skip ") && !s.matches(".*\\d.*");
    }

    /** True if a view id (e.g. "com.game:id/btn_close") looks like a close or skip button. */
    public static boolean isCloseViewId(String viewId) {
        if (viewId == null) return false;
        int slash = viewId.indexOf(":id/");
        String id = (slash >= 0 ? viewId.substring(slash + 4) : viewId).toLowerCase(Locale.ROOT);
        return id.contains("close") || id.contains("skip") || id.contains("dismiss")
                || id.equals("x") || id.endsWith("_x") || id.contains("btn_x");
    }
}
