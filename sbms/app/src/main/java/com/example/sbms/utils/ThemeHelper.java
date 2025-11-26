package com.example.sbms.utils;

import android.content.Context;
import androidx.appcompat.app.AppCompatDelegate;

public class ThemeHelper {

    /**
     * Apply theme based on preference
     * @param theme Theme string ("light" or "dark")
     */
    public static void applyTheme(String theme) {
        switch (theme) {
            case "dark":
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                break;
            case "light":
            default:
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
                break;
        }
    }

    /**
     * Apply saved theme from preferences
     * @param context Context to get preferences
     */
    public static void applyTheme(Context context) {
        PreferencesManager prefs = new PreferencesManager(context);
        String theme = prefs.getTheme();
        applyTheme(theme);
    }

    /**
     * Check if dark mode is enabled
     * @param context Context to get preferences
     * @return true if dark mode, false otherwise
     */
    public static boolean isDarkMode(Context context) {
        PreferencesManager prefs = new PreferencesManager(context);
        return prefs.isDarkMode();
    }

    /**
     * Toggle between light and dark mode
     * @param context Context to save preference
     */
    public static void toggleTheme(Context context) {
        PreferencesManager prefs = new PreferencesManager(context);
        String currentTheme = prefs.getTheme();
        String newTheme = currentTheme.equals("dark") ? "light" : "dark";
        prefs.setTheme(newTheme);
        applyTheme(newTheme);
    }
}