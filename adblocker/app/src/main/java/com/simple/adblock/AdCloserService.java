package com.simple.adblock;

import android.accessibilityservice.AccessibilityService;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayDeque;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Watches for full-screen ads (ad SDK screens) in any app. When one appears it taps the
 * ad's close/skip button as soon as one shows up, and presses Back, until the ad is gone
 * and you are back in your game.
 */
public class AdCloserService extends AccessibilityService {
    public static volatile boolean connected = false;
    public static final AtomicLong adsClosed = new AtomicLong();

    private static final long TICK_MS = 250;
    private static final long GIVE_UP_MS = 60_000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private String adPackage;     // app whose ad is currently on screen
    private long adSince;
    private long lastBack;

    private final Runnable tick = this::tryClose;

    @Override
    protected void onServiceConnected() {
        connected = true;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence cls = e.getClassName();
        CharSequence pkg = e.getPackageName();
        if (AdRules.isAdScreen(cls)) {
            if (adPackage == null && shouldClose(pkg)) {
                adPackage = pkg == null ? "" : pkg.toString();
                adSince = SystemClock.uptimeMillis();
                handler.removeCallbacks(tick);
                handler.post(tick);
            }
        } else if (adPackage != null && pkg != null && "com.android.vending".contentEquals(pkg)) {
            // The ad opened the Play Store on its own; tryClose() will go back.
        } else if (adPackage != null && cls != null && isActivity(cls)) {
            // A normal (non-ad) screen came to the front: the ad is gone.
            finishAd(true);
        }
    }

    /** False when auto-close is paused, or the user allowed ads in this app (for rewards). */
    private boolean shouldClose(CharSequence pkg) {
        if (Prefs.isPaused(this) || !Prefs.autoCloseOn(this)) return false;
        return pkg == null || !Prefs.adsAllowedApps(this).contains(pkg.toString());
    }

    /** Popups/dialogs/toasts also send window events; only real Activities end the ad. */
    private static boolean isActivity(CharSequence cls) {
        String c = cls.toString();
        return !c.startsWith("android.") && !c.startsWith("com.android.internal")
                && !c.equals("android.widget.FrameLayout");
    }

    private void finishAd(boolean closed) {
        if (closed) adsClosed.incrementAndGet();
        adPackage = null;
        handler.removeCallbacks(tick);
    }

    private void tryClose() {
        if (adPackage == null) return;
        if (Prefs.isPaused(this) || !Prefs.autoCloseOn(this)) { finishAd(false); return; }
        if (SystemClock.uptimeMillis() - adSince > GIVE_UP_MS) { finishAd(false); return; }

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root != null && root.getPackageName() != null
                && !adPackage.isEmpty() && !adPackage.contentEquals(root.getPackageName())) {
            // User (or the ad) switched to another app, e.g. the Play Store. Stop here.
            if (!"com.android.vending".contentEquals(root.getPackageName())) { finishAd(false); return; }
            // An ad opened the Play Store by itself: go back to the game.
            back();
            handler.postDelayed(tick, TICK_MS * 2);
            return;
        }

        if (root != null && clickCloseButton(root)) {
            handler.postDelayed(tick, TICK_MS * 2);
            return;
        }
        // No close button visible yet (countdown) – Back works on many ads, even mid-countdown.
        if (SystemClock.uptimeMillis() - lastBack > 1000) back();
        handler.postDelayed(tick, TICK_MS);
    }

    private void back() {
        lastBack = SystemClock.uptimeMillis();
        performGlobalAction(GLOBAL_ACTION_BACK);
    }

    /** Breadth-first search for a visible close/skip button; clicks it if found. */
    private boolean clickCloseButton(AccessibilityNodeInfo root) {
        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<>();
        queue.add(root);
        int visited = 0;
        while (!queue.isEmpty() && visited++ < 600) {
            AccessibilityNodeInfo n = queue.poll();
            if (n == null) continue;
            if (n.isVisibleToUser() && looksLikeClose(n)) {
                AccessibilityNodeInfo target = n;
                while (target != null && !target.isClickable()) target = target.getParent();
                if (target != null && target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    return true;
                }
            }
            for (int i = 0; i < n.getChildCount(); i++) queue.add(n.getChild(i));
        }
        return false;
    }

    private static boolean looksLikeClose(AccessibilityNodeInfo n) {
        return AdRules.isCloseLabel(n.getText())
                || AdRules.isCloseLabel(n.getContentDescription())
                || AdRules.isCloseViewId(n.getViewIdResourceName());
    }

    @Override
    public void onInterrupt() { }

    @Override
    public boolean onUnbind(android.content.Intent intent) {
        connected = false;
        handler.removeCallbacks(tick);
        return super.onUnbind(intent);
    }
}
