package com.simple.adblock;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/** Settings for auto-close: on/off switch and apps where ads are left alone. */
public final class Prefs {
    private static final String FILE = "settings";
    private static final String KEY_ENABLED = "autoclose_enabled";
    private static final String KEY_ALLOWED = "ads_allowed_apps";

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    private static volatile Boolean enabledCache;

    /** False while the user has paused ad blocking (both DNS blocking and auto-close). */
    public static boolean autoCloseEnabled(Context c) {
        Boolean v = enabledCache;
        if (v == null) enabledCache = v = sp(c).getBoolean(KEY_ENABLED, true);
        return v;
    }

    public static void setAutoCloseEnabled(Context c, boolean on) {
        enabledCache = on;
        sp(c).edit().putBoolean(KEY_ENABLED, on).apply();
    }

    /** Apps (package names) where auto-close never touches ads, e.g. for revive ads. */
    public static Set<String> adsAllowedApps(Context c) {
        return new HashSet<>(sp(c).getStringSet(KEY_ALLOWED, new HashSet<>()));
    }

    public static void setAdsAllowedApps(Context c, Set<String> pkgs) {
        sp(c).edit().putStringSet(KEY_ALLOWED, new HashSet<>(pkgs)).apply();
    }
}
