package com.simple.adblock;

import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** Small UI helpers shared by the screens. */
final class Ui {
    private Ui() {}

    /** Keeps content clear of the status bar, navigation bar and cutouts (edge-to-edge). */
    static void applySystemBarPadding(View v, boolean top, boolean bottom) {
        final int l = v.getPaddingLeft(), t = v.getPaddingTop(),
                r = v.getPaddingRight(), b = v.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(v, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(l + bars.left, t + (top ? bars.top : 0),
                    r + bars.right, b + (bottom ? bars.bottom : 0));
            return insets;
        });
    }
}
