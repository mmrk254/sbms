package com.example.sbms.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.ByteBuffer;
import java.security.KeyStore;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public final class SecureTokenStore {
    private static final String KEY_ALIAS = "sbms_api_token_key_v1";
    private static final String PREFS_NAME = "sbms_secure_tokens";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static volatile Context appContext;

    private SecureTokenStore() {}

    public static void initialize(Context context) {
        appContext = context.getApplicationContext();
    }

    public static synchronized void setToken(String name, String token) {
        if (token == null || token.isBlank()) {
            clearToken(name);
            return;
        }
        Context context = requireContext();
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
            byte[] iv = cipher.getIV();
            byte[] encrypted = cipher.doFinal(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            ByteBuffer payload = ByteBuffer.allocate(iv.length + encrypted.length);
            payload.put(iv).put(encrypted);
            preferences(context).edit().putString(name, Base64.encodeToString(payload.array(), Base64.NO_WRAP)).apply();
        } catch (Exception ex) {
            throw new IllegalStateException("Could not securely store the SBMS session", ex);
        }
    }

    public static synchronized String getToken(String name) {
        Context context = requireContext();
        String encoded = preferences(context).getString(name, null);
        if (encoded == null || encoded.isBlank()) return null;
        byte[] payload = null;
        try {
            payload = Base64.decode(encoded, Base64.NO_WRAP);
            if (payload.length <= 12) throw new IllegalArgumentException("Invalid encrypted token");
            byte[] iv = Arrays.copyOfRange(payload, 0, 12);
            byte[] ciphertext = Arrays.copyOfRange(payload, 12, payload.length);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(ciphertext), java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception ex) {
            clearToken(name);
            return null;
        }
    }

    public static synchronized void clearToken(String name) {
        Context context = appContext;
        if (context != null) preferences(context).edit().remove(name).apply();
    }

    private static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    private static Context requireContext() {
        Context context = appContext;
        if (context == null) throw new IllegalStateException("SecureTokenStore is not initialized");
        return context;
    }

    private static SecretKey getOrCreateKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        java.security.Key existing = keyStore.getKey(KEY_ALIAS, null);
        if (existing instanceof SecretKey) return (SecretKey) existing;

        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }
}