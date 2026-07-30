package com.example.sbms.utils;

import android.content.Context;
import androidx.appcompat.app.AppCompatDelegate;

public class ThemeHelper {

    public static final String THEME_LIGHT  = "light";
    public static final String THEME_DARK   = "dark";
    public static final String THEME_SYSTEM = "system";

    /**
     * Apply theme based on preference string.
     * Call in every Activity's onCreate() BEFORE super.onCreate() / setContentView().
     *
     * @param theme Theme string ("light", "dark", or "system")
     */
    public static void applyTheme(String theme) {
        if (theme == null) theme = THEME_LIGHT;
        switch (theme) {
            case THEME_DARK:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                break;
            case THEME_SYSTEM:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
                break;
            case THEME_LIGHT:
            default:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
                break;
        }
    }

    /**
     * Apply saved theme from preferences.
     *
     * @param context Context to get preferences
     */
    public static void applyTheme(Context context) {
        PreferencesManager prefs = new PreferencesManager(context);
        applyTheme(prefs.getTheme());
    }

    /**
     * Check if dark mode is currently active.
     *
     * @param context Context to get preferences
     * @return true if dark mode, false otherwise
     */
    public static boolean isDarkMode(Context context) {
        PreferencesManager prefs = new PreferencesManager(context);
        return prefs.isDarkMode();
    }

    /**
     * Toggle between light and dark mode (ignores system mode).
     *
     * @param context Context to save preference
     */
    public static void toggleTheme(Context context) {
        PreferencesManager prefs = new PreferencesManager(context);
        String newTheme = THEME_DARK.equals(prefs.getTheme()) ? THEME_LIGHT : THEME_DARK;
        prefs.setTheme(newTheme);
        applyTheme(newTheme);
    }
}