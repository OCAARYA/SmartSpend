package com.example.smartspend;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

/**
 * Persists user-facing preferences such as onboarding state and theme selection.
 */
public final class PrefsHelper {

    public static final String THEME_LIGHT = "light";
    public static final String THEME_DARK = "dark";

    private static final String PREFS_NAME = "smartspend_prefs";
    private static final String KEY_HAS_SEEN_ONBOARDING = "has_seen_onboarding";
    private static final String KEY_SELECTED_THEME = "selected_theme";
    private static final String KEY_READ_NOTIF_HASH = "read_notif_hash";
    private static final String KEY_CACHED_NAME_PREFIX = "cached_user_name_";

    private PrefsHelper() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static boolean hasSeenOnboarding(Context context) {
        return prefs(context).getBoolean(KEY_HAS_SEEN_ONBOARDING, false);
    }

    public static void setHasSeenOnboarding(Context context, boolean seen) {
        prefs(context).edit().putBoolean(KEY_HAS_SEEN_ONBOARDING, seen).apply();
    }

    public static String getSelectedTheme(Context context) {
        return prefs(context).getString(KEY_SELECTED_THEME, THEME_LIGHT);
    }

    public static boolean isDarkMode(Context context) {
        return THEME_DARK.equals(getSelectedTheme(context));
    }

    public static void setTheme(Context context, String theme) {
        String normalized = THEME_DARK.equals(theme) ? THEME_DARK : THEME_LIGHT;
        prefs(context).edit().putString(KEY_SELECTED_THEME, normalized).apply();
        applyTheme(normalized);
    }

    public static void applySavedTheme(Context context) {
        applyTheme(getSelectedTheme(context));
    }

    public static String getReadNotificationHash(Context context) {
        return prefs(context).getString(KEY_READ_NOTIF_HASH, "");
    }

    public static void setReadNotificationHash(Context context, String hash) {
        prefs(context).edit().putString(KEY_READ_NOTIF_HASH, hash == null ? "" : hash).apply();
    }

    public static String getCachedUserName(Context context, String uid) {
        if (uid == null || uid.trim().isEmpty()) return "";
        return prefs(context).getString(KEY_CACHED_NAME_PREFIX + uid.trim(), "");
    }

    public static void setCachedUserName(Context context, String uid, String name) {
        if (uid == null || uid.trim().isEmpty()) return;
        String normalized = name == null ? "" : name.trim();
        prefs(context).edit().putString(KEY_CACHED_NAME_PREFIX + uid.trim(), normalized).apply();
    }

    private static void applyTheme(String theme) {
        int mode = THEME_DARK.equals(theme)
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO;
        if (AppCompatDelegate.getDefaultNightMode() != mode) {
            AppCompatDelegate.setDefaultNightMode(mode);
        }
    }
}
