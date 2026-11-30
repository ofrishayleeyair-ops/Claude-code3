package com.simple.adblock;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/** App settings. Values read on hot paths are cached in memory. */
public final class Prefs {
    private static final String FILE = "settings";
    private static final String KEY_PAUSED = "paused";
    private static final String KEY_AUTOCLOSE = "autoclose_on";
    private static final String KEY_ALLOWED = "ads_allowed_apps";

    private static final String KEY_LIST_COUNT = "list_count";

    private static volatile Boolean pausedCache;

    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** True while the user has paused all blocking (DNS blocking and auto-close). */
    public static boolean isPaused(Context c) {
        Boolean v = pausedCache;
        if (v == null) pausedCache = v = sp(c).getBoolean(KEY_PAUSED, false);
        return v;
    }

    public static void setPaused(Context c, boolean paused) {
        pausedCache = paused;
        sp(c).edit().putBoolean(KEY_PAUSED, paused).apply();
    }

    /** The user's switch for the auto-close feature itself. */
    public static boolean autoCloseOn(Context c) {
        return sp(c).getBoolean(KEY_AUTOCLOSE, true);
    }

    public static void setAutoCloseOn(Context c, boolean on) {
        sp(c).edit().putBoolean(KEY_AUTOCLOSE, on).apply();
    }

    /** Apps (package names) where ads are neither blocked nor closed, e.g. for revive ads. */
    public static Set<String> adsAllowedApps(Context c) {
        return new HashSet<>(sp(c).getStringSet(KEY_ALLOWED, new HashSet<>()));
    }

    public static void setAdsAllowedApps(Context c, Set<String> pkgs) {
        sp(c).edit().putStringSet(KEY_ALLOWED, new HashSet<>(pkgs)).apply();
    }

    /** Number of domains in the last loaded block list, for display when blocking is off. */
    public static int listCount(Context c) {
        return sp(c).getInt(KEY_LIST_COUNT, 0);
    }

    public static void setListCount(Context c, int n) {
        sp(c).edit().putInt(KEY_LIST_COUNT, n).apply();
    }
}
