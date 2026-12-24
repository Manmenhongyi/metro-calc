package com.mmhy.metrocalc;

import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;

import androidx.annotation.ColorInt;
import androidx.core.graphics.ColorUtils;

/**
 * Resolves the equals-key accent color. When the user enables the setting on
 * Android 12+, extracts the dominant color from the system wallpaper and
 * adjusts it for legible white text. Otherwise returns the classic Metro green.
 */
final class ThemeHelper {

    static final String PREFS = "metro_calc_prefs";
    static final String KEY_WALLPAPER_COLOR = "use_wallpaper_color";

    private ThemeHelper() {
    }

    static boolean isWallpaperColorEnabled(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_WALLPAPER_COLOR, false);
    }

    static void setWallpaperColorEnabled(Context context, boolean enabled) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_WALLPAPER_COLOR, enabled).apply();
    }

    @ColorInt
    static int resolveEqualsColor(Context context) {
        int classicGreen = context.getColor(R.color.tile_equals);
        if (!isWallpaperColorEnabled(context) || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return classicGreen;
        }
        try {
            WallpaperManager manager = WallpaperManager.getInstance(context);
            WallpaperColors colors = manager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM);
            if (colors == null) {
                return classicGreen;
            }
            Color primary = colors.getPrimaryColor();
            if (primary == null) {
                return classicGreen;
            }
            return ensureContrast(primary.toArgb());
        } catch (RuntimeException ignored) {
            return classicGreen;
        }
    }

    /** Darken overly light colors so white glyphs stay readable. */
    @ColorInt
    private static int ensureContrast(@ColorInt int color) {
        double luminance = ColorUtils.calculateLuminance(color);
        if (luminance <= 0.32) {
            return color;
        }
        float[] hsl = new float[3];
        ColorUtils.colorToHSL(color, hsl);
        hsl[2] = Math.max(0.18f, 0.32f);
        return ColorUtils.HSLToColor(hsl);
    }
}
