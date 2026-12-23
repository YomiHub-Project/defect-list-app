package com.yomihub.defectlist.ui;

import android.annotation.TargetApi;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.Insets;
import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;

/**
 * Edge-to-edge WindowInsets helper compatible with Android API 23..35 (no AndroidX).
 */
public final class EdgeToEdgeHelper {
    private static final int DEFAULT_HEADER_COLOR = Color.parseColor("#152F3A");
    private static final int DEFAULT_NAV_COLOR = Color.parseColor("#EDF2F3");

    private EdgeToEdgeHelper() {
    }

    public static void apply(Activity activity, View root, View header, View scrollOrBody) {
        apply(activity, root, header, scrollOrBody, DEFAULT_HEADER_COLOR, DEFAULT_NAV_COLOR, false, true);
    }

    public static void applyDark(Activity activity, View root, View header, View scrollOrBody, int bgColor) {
        apply(activity, root, header, scrollOrBody, bgColor, bgColor, false, false);
    }

    @SuppressWarnings("deprecation")
    public static void apply(
            Activity activity,
            View root,
            final View header,
            final View scrollOrBody,
            int statusBarColor,
            int navBarColor,
            boolean lightStatusIcons,
            boolean lightNavIcons
    ) {
        if (activity == null || root == null) {
            return;
        }
        Window window = activity.getWindow();
        if (window != null) {
            if (Build.VERSION.SDK_INT < 35) {
                window.setStatusBarColor(statusBarColor);
                window.setNavigationBarColor(navBarColor);
            }
            if (Build.VERSION.SDK_INT >= 30) {
                Api30Impl.configureWindow(window, lightStatusIcons, lightNavIcons);
            } else {
                View decor = window.getDecorView();
                int flags = decor.getSystemUiVisibility();
                flags |= View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN;
                if (lightStatusIcons) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                } else {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                }
                if (Build.VERSION.SDK_INT >= 26) {
                    if (lightNavIcons) {
                        flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    } else {
                        flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    }
                }
                decor.setSystemUiVisibility(flags);
            }
        }

        final int hLeft = header != null ? header.getPaddingLeft() : 0;
        final int hTop = header != null ? header.getPaddingTop() : 0;
        final int hRight = header != null ? header.getPaddingRight() : 0;
        final int hBottom = header != null ? header.getPaddingBottom() : 0;

        final int bLeft = scrollOrBody != null ? scrollOrBody.getPaddingLeft() : 0;
        final int bTop = scrollOrBody != null ? scrollOrBody.getPaddingTop() : 0;
        final int bRight = scrollOrBody != null ? scrollOrBody.getPaddingRight() : 0;
        final int bBottom = scrollOrBody != null ? scrollOrBody.getPaddingBottom() : 0;

        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int[] rect = Build.VERSION.SDK_INT >= 30
                        ? Api30Impl.readInsets(insets)
                        : new int[]{
                                insets.getSystemWindowInsetLeft(),
                                insets.getSystemWindowInsetTop(),
                                insets.getSystemWindowInsetRight(),
                                insets.getSystemWindowInsetBottom()
                        };
                int left = rect[0];
                int top = rect[1];
                int right = rect[2];
                int bottom = rect[3];

                if (header != null) {
                    header.setPadding(hLeft + left, hTop + top, hRight + right, hBottom);
                }
                if (scrollOrBody != null) {
                    int extraTop = header == null ? top : 0;
                    scrollOrBody.setPadding(bLeft + left, bTop + extraTop, bRight + right, bBottom + bottom);
                }
                return insets;
            }
        });

        root.requestApplyInsets();
    }

    @TargetApi(30)
    private static final class Api30Impl {
        static void configureWindow(Window window, boolean lightStatusIcons, boolean lightNavIcons) {
            window.setDecorFitsSystemWindows(false);
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                int appearance = 0;
                if (lightStatusIcons) {
                    appearance |= WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS;
                }
                if (lightNavIcons) {
                    appearance |= WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                }
                controller.setSystemBarsAppearance(appearance, mask);
            }
        }

        static int[] readInsets(WindowInsets insets) {
            Insets sys = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsets.Type.ime());
            return new int[]{sys.left, sys.top, sys.right, Math.max(sys.bottom, ime.bottom)};
        }
    }
}
