package com.dev.ministudio;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Stores the Groq API key encrypted with an Android Keystore AES-GCM key.
 * Migrates the legacy plaintext preference once, then removes it.
 */
public final class AiKeyStorage {
    private static final String PREFS = "ai_settings";
    private static final String LEGACY_KEY = "groq_api_key";
    private static final String ENCRYPTED_KEY = "groq_api_key_enc";
    private static final String KEY_ALIAS = "nexus_studio_ai_key_v1";
    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";

    private AiKeyStorage() {}

    public static synchronized String getApiKey(Context context) {
        if (context == null) return "";
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String encrypted = prefs.getString(ENCRYPTED_KEY, "");
        if (encrypted != null && !encrypted.isEmpty()) {
            try {
                return decrypt(encrypted);
            } catch (Exception e) {
                // Do not fall back to plaintext: a damaged ciphertext must not silently
                // downgrade the security of the stored credential.
                return "";
            }
        }

        String legacy = prefs.getString(LEGACY_KEY, "");
        if (legacy == null || legacy.trim().isEmpty()) return "";
        try {
            saveApiKey(context, legacy.trim());
            return legacy.trim();
        } catch (Exception e) {
            return "";
        }
    }

    public static synchronized void saveApiKey(Context context, String apiKey) throws Exception {
        if (context == null) throw new IllegalArgumentException("Context is required");
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String value = apiKey == null ? "" : apiKey.trim();
        if (value.isEmpty()) {
            prefs.edit().remove(ENCRYPTED_KEY).remove(LEGACY_KEY).apply();
            return;
        }
        String encrypted = encrypt(value);
        prefs.edit().putString(ENCRYPTED_KEY, encrypted).remove(LEGACY_KEY).apply();
    }

    private static SecretKey getOrCreateKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance(ANDROID_KEYSTORE);
        keyStore.load(null);
        java.security.Key existing = keyStore.getKey(KEY_ALIAS, null);
        if (existing instanceof SecretKey) return (SecretKey) existing;

        KeyGenerator generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE);
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }

    private static String encrypt(String plainText) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
        byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
        byte[] iv = cipher.getIV();
        byte[] combined = new byte[iv.length + encrypted.length];
        System.arraycopy(iv, 0, combined, 0, iv.length);
        System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);
        return Base64.encodeToString(combined, Base64.NO_WRAP);
    }

    private static String decrypt(String encoded) throws Exception {
        byte[] combined = Base64.decode(encoded, Base64.NO_WRAP);
        if (combined.length <= 12) throw new IllegalArgumentException("Invalid encrypted key");
        byte[] iv = new byte[12];
        byte[] encrypted = new byte[combined.length - iv.length];
        System.arraycopy(combined, 0, iv, 0, iv.length);
        System.arraycopy(combined, iv.length, encrypted, 0, encrypted.length);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(128, iv));
        return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
    }
}
