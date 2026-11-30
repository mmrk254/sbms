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
    private static final String KEY_SUBSHOP_PASSWORD_PREFIX = "subshop_pwd_";
    private static final String KEY_SUBSHOP_EMPLOYEE_ID = "subshop_employee_id";
    private static final String KEY_SUBSHOP_EMPLOYEE_NAME = "subshop_employee_name";
    private static final String KEY_SUBSHOP_EMPLOYEE_EMAIL = "subshop_employee_email";
    private static final String KEY_LOGO_URI = "logo_uri";
    private static final String KEY_BUSINESS_LOGO_BASE64 = "business_logo_base64";
    private static final String KEY_LOGO_COLOR_START = "logo_color_start";
    private static final String KEY_LOGO_COLOR_END = "logo_color_end";
    private static final String KEY_ONBOARDING_COMPLETE = "onboarding_complete";

    private SharedPreferences preferences;
    private SharedPreferences.Editor editor;

    public PreferencesManager(Context context) {
        preferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        editor = preferences.edit();
    }

    // ── Language ─────────────────────────────────────────────────

    public void setLanguage(String language) {
        editor.putString(KEY_LANGUAGE, language);
        editor.apply();
    }

    public String getLanguage() {
        return preferences.getString(KEY_LANGUAGE, "en");
    }

    // ── Theme ─────────────────────────────────────────────────────

    public void setTheme(String theme) {
        editor.putString(KEY_THEME, theme);
        editor.apply();
    }

    public String getTheme() {
        return preferences.getString(KEY_THEME, "light");
    }

    public boolean isDarkMode() {
        return "dark".equals(getTheme());
    }

    public boolean isOnboardingComplete() {
        return preferences.getBoolean(KEY_ONBOARDING_COMPLETE, false);
    }

    public void setOnboardingComplete(boolean complete) {
        editor.putBoolean(KEY_ONBOARDING_COMPLETE, complete).apply();
    }

    // ── Business Info ─────────────────────────────────────────────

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

    // ── Business Logo URI ─────────────────────────────────────────
    // Stores the gallery URI of the business logo so it persists across sessions.

    public void setLogoUri(String uri) {
        editor.putString(KEY_LOGO_URI + "_" + getBusinessId(), uri);
        editor.apply();
    }

    public String getLogoUri() {
        String businessLogo = preferences.getString(KEY_LOGO_URI + "_" + getBusinessId(), null);
        return businessLogo != null ? businessLogo : preferences.getString(KEY_LOGO_URI, null);
    }

    public void setBusinessLogoBase64(String value) {
        editor.putString(KEY_BUSINESS_LOGO_BASE64 + "_" + getBusinessId(), value).apply();
    }

    public String getBusinessLogoBase64() {
        return preferences.getString(KEY_BUSINESS_LOGO_BASE64 + "_" + getBusinessId(), null);
    }

    public void setLogoColors(int startColor, int endColor) {
        editor.putInt(KEY_LOGO_COLOR_START, startColor);
        editor.putInt(KEY_LOGO_COLOR_END, endColor);
        editor.apply();
    }

    public int getLogoColorStart() {
        return preferences.getInt(KEY_LOGO_COLOR_START, 0xFF4D8BF5);
    }

    public int getLogoColorEnd() {
        return preferences.getInt(KEY_LOGO_COLOR_END, 0xFF6A5AE0);
    }

    // ── Subshop Mode ──────────────────────────────────────────────

    public void setSubshopMode(boolean isSubshopMode) {
        editor.putBoolean(KEY_SUBSHOP_MODE, isSubshopMode);
        editor.apply();
    }

    public boolean isSubshopMode() {
        return preferences.getBoolean(KEY_SUBSHOP_MODE, false);
    }

    public void setSubshopAccessToken(String token) {
        SecureTokenStore.setToken("subshop", token);
    }

    public String getSubshopAccessToken() {
        return SecureTokenStore.getToken("subshop");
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



    // ── Notification Count ────────────────────────────────────────

    public void setUnreadNotificationCount(long employeeId, int count) {
        editor.putInt("notification_count_" + employeeId, count);
        editor.apply();
    }

    public int getUnreadNotificationCount(long employeeId) {
        return preferences.getInt("notification_count_" + employeeId, 0);
    }

    public void incrementNotificationCount(long employeeId) {
        int current = getUnreadNotificationCount(employeeId);
        setUnreadNotificationCount(employeeId, current + 1);
    }

    public void clearSubshopSession() {
        editor.putBoolean(KEY_SUBSHOP_MODE, false);
        SecureTokenStore.clearToken("subshop");
        for (String key : preferences.getAll().keySet()) {
            if (key.startsWith(KEY_SUBSHOP_PASSWORD_PREFIX)) editor.remove(key);
        }
        editor.putLong(KEY_SUBSHOP_EMPLOYEE_ID, -1L);
        editor.putString(KEY_SUBSHOP_EMPLOYEE_NAME, "");
        editor.putString(KEY_SUBSHOP_EMPLOYEE_EMAIL, "");
        editor.apply();
    }

    // ── Clear All ─────────────────────────────────────────────────

    public void clearAll() {
        boolean onboardingComplete = isOnboardingComplete();
        editor.clear();
        editor.putBoolean(KEY_ONBOARDING_COMPLETE, onboardingComplete);
        editor.apply();
        SecureTokenStore.clearToken("owner");
        SecureTokenStore.clearToken("subshop");
    }
}
