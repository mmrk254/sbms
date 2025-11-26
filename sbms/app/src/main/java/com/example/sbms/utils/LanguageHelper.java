package com.example.sbms.utils;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;

import java.util.Locale;

public class LanguageHelper {

    /**
     * Set the locale for the app
     * @param context Context
     * @param language Language code ("en" for English, "sw" for Swahili)
     * @return Updated context with new locale
     */
    public static Context setLocale(Context context, String language) {
        Locale locale = new Locale(language);
        Locale.setDefault(locale);

        Resources resources = context.getResources();
        Configuration config = new Configuration(resources.getConfiguration());
        config.setLocale(locale);

        return context.createConfigurationContext(config);
    }

    /**
     * Apply the saved language preference to an activity
     * @param activity The activity to apply language to
     */
    public static void applyLanguage(Activity activity) {
        PreferencesManager prefs = new PreferencesManager(activity);
        String language = prefs.getLanguage();
        setLocale(activity, language);
    }

    /**
     * Get the current language name
     * @param context Context
     * @return Language name (e.g., "English" or "Swahili")
     */
    public static String getCurrentLanguageName(Context context) {
        PreferencesManager prefs = new PreferencesManager(context);
        String language = prefs.getLanguage();
        return language.equals("sw") ? "Swahili" : "English";
    }

    /**
     * Check if current language is Swahili
     * @param context Context
     * @return true if Swahili, false otherwise
     */
    public static boolean isSwahili(Context context) {
        PreferencesManager prefs = new PreferencesManager(context);
        return "sw".equals(prefs.getLanguage());
    }
}