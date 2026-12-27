// Telegram - @ZENINXOP
package io.virtualapp.utils;

import android.os.Build;
import android.view.View;
import android.view.WindowInsets;

/** Keeps app toolbars below the status bar when Android enforces edge-to-edge. */
public final class SystemBarInsets {

    private SystemBarInsets() {
    }

    public static void applyTopInset(View toolbar) {
        if (Build.VERSION.SDK_INT < 35) {
            return;
        }

        final int left = toolbar.getPaddingLeft();
        final int top = toolbar.getPaddingTop();
        final int right = toolbar.getPaddingRight();
        final int bottom = toolbar.getPaddingBottom();
        toolbar.setOnApplyWindowInsetsListener((view, insets) -> {
            int statusBarHeight = insets.getInsets(
                    WindowInsets.Type.statusBars() | WindowInsets.Type.displayCutout()).top;
            view.setPadding(left, top + statusBarHeight, right, bottom);
            return insets;
        });
        toolbar.requestApplyInsets();
    }
}
