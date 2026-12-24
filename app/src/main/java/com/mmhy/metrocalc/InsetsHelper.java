package com.mmhy.metrocalc;

import android.view.View;
import android.view.WindowInsetsController;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Applies system-bar and display-cutout insets as padding so the UI is never
 * drawn under the status bar, navigation bar or notch on full-screen devices.
 */
final class InsetsHelper {

    private InsetsHelper() {
    }

    @SuppressWarnings("deprecation")
    static void apply(AppCompatActivity activity, View root) {
        activity.getWindow().setStatusBarColor(activity.getColor(R.color.metro_background));
        activity.getWindow().setNavigationBarColor(activity.getColor(R.color.metro_background));
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            v.setPadding(
                    insets.getInsets(WindowInsetsCompat.Type.systemBars()).left,
                    insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()).top,
                    insets.getInsets(WindowInsetsCompat.Type.systemBars()).right,
                    insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()).bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        // Keep status/navigation bar icons light against the black background.
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            WindowInsetsController controller = activity.getWindow().getInsetsController();
            if (controller != null) {
                controller.setSystemBarsAppearance(0,
                        WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
        }
    }
}
