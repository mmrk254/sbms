package com.example.sbms.utils;

import android.content.Context;
import android.content.SharedPreferences;

public class PreferencesManager {
    private static final String PREF_NAME = "SBMSPreferences";
    private static final String KEY_LANGUAGE = "language";
    private static final String KEY_THEME = "theme";
    private static final String KEY_BUSINESS_ID = "business_id";
    private static final String KEY_BUSINESS_NAME = "business_name";
    private static final String KEY_OWNER_NAME = "owner_name";
    private static final String KEY_BUSINESS_CATEGORY = "business_category";
    private static final String KEY_SUBSHOP_MODE = "subshop_mode";
    private static final String KEY_SUBSHOP_EMPLOYEE_ID = "subshop_employee_id";
    private static final String KEY_SUBSHOP_EMPLOYEE_NAME = "subshop_employee_name";
    private static final String KEY_SUBSHOP_EMPLOYEE_EMAIL = "subshop_employee_email";
    private static final String KEY_SUBSHOP_PASSWORD_PREFIX = "subshop_pwd_";

    private SharedPreferences preferences;
    private SharedPreferences.Editor editor;

    public PreferencesManager(Context context) {
        preferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        editor = preferences.edit();
    }

    // Language
    public void setLanguage(String language) {
        editor.putString(KEY_LANGUAGE, language);
        editor.apply();
    }

    public String getLanguage() {
        return preferences.getString(KEY_LANGUAGE, "en"); // Default: English
    }

    // Theme
    public void setTheme(String theme) {
        editor.putString(KEY_THEME, theme);
        editor.apply();
    }

    public String getTheme() {
        return preferences.getString(KEY_THEME, "light"); // Default: Light
    }

    public boolean isDarkMode() {
        return "dark".equals(getTheme());
    }

    // Business Info
    public void setBusinessId(Long businessId) {
        editor.putLong(KEY_BUSINESS_ID, businessId);
        editor.apply();
    }

    public Long getBusinessId() {
        return preferences.getLong(KEY_BUSINESS_ID, -1L);
    }

    public void setBusinessName(String businessName) {
        editor.putString(KEY_BUSINESS_NAME, businessName);
        editor.apply();
    }

    public String getBusinessName() {
        return preferences.getString(KEY_BUSINESS_NAME, "");
    }

    public void setOwnerName(String ownerName) {
        editor.putString(KEY_OWNER_NAME, ownerName);
        editor.apply();
    }

    public String getOwnerName() {
        return preferences.getString(KEY_OWNER_NAME, "");
    }

    public void setBusinessCategory(String category) {
        editor.putString(KEY_BUSINESS_CATEGORY, category);
        editor.apply();
    }

    public String getBusinessCategory() {
        return preferences.getString(KEY_BUSINESS_CATEGORY, "");
    }

    // Subshop Mode
    public void setSubshopMode(boolean isSubshopMode) {
        editor.putBoolean(KEY_SUBSHOP_MODE, isSubshopMode);
        editor.apply();
    }

    public boolean isSubshopMode() {
        return preferences.getBoolean(KEY_SUBSHOP_MODE, false);
    }

    public void setSubshopEmployeeId(Long employeeId) {
        editor.putLong(KEY_SUBSHOP_EMPLOYEE_ID, employeeId);
        editor.apply();
    }

    public Long getSubshopEmployeeId() {
        return preferences.getLong(KEY_SUBSHOP_EMPLOYEE_ID, -1L);
    }

    public void setSubshopEmployeeName(String name) {
        editor.putString(KEY_SUBSHOP_EMPLOYEE_NAME, name);
        editor.apply();
    }

    public String getSubshopEmployeeName() {
        return preferences.getString(KEY_SUBSHOP_EMPLOYEE_NAME, "");
    }

    public void setSubshopEmployeeEmail(String email) {
        editor.putString(KEY_SUBSHOP_EMPLOYEE_EMAIL, email);
        editor.apply();
    }

    public String getSubshopEmployeeEmail() {
        return preferences.getString(KEY_SUBSHOP_EMPLOYEE_EMAIL, "");
    }

    public void setSubshopPassword(String email, String password) {
        editor.putString(KEY_SUBSHOP_PASSWORD_PREFIX + email, password);
        editor.apply();
    }

    public String getSubshopPassword(String email) {
        return preferences.getString(KEY_SUBSHOP_PASSWORD_PREFIX + email, "");
    }

    // Clear all data
    public void clearAll() {
        editor.clear();
        editor.apply();
    }
}
