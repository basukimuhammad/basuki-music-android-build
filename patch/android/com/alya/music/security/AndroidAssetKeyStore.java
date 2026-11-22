package com.alya.music.security;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Caches the offline asset key encrypted at rest using an Android Keystore AES key.
 * The bundled offline key remains recoverable by a determined reverse engineer.
 */
public final class AndroidAssetKeyStore {
    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    private static final String WRAP_ALIAS = "basuki_html_wrap_v1";
    private static final String PREFS = "basuki_secure_assets";
    private static final String PREF_WRAPPED_KEY = "wrapped_asset_key";

    private AndroidAssetKeyStore() {}

    public static SecretKey getAssetKey(Context context) throws Exception {
        if (context == null) throw new IllegalArgumentException("Context is required.");
        SharedPreferences prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String stored = prefs.getString(PREF_WRAPPED_KEY, null);
        if (stored != null) {
            try {
                byte[] combined = Base64.decode(stored, Base64.NO_WRAP);
                if (combined.length <= 12 + 16) throw new IllegalStateException("Wrapped key is truncated.");
                byte[] iv = new byte[12];
                byte[] ciphertext = new byte[combined.length - iv.length];
                System.arraycopy(combined, 0, iv, 0, iv.length);
                System.arraycopy(combined, iv.length, ciphertext, 0, ciphertext.length);
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.DECRYPT_MODE, getOrCreateWrappingKey(),
                        new GCMParameterSpec(128, iv));
                byte[] raw = cipher.doFinal(ciphertext);
                if (raw.length != 32) throw new IllegalStateException("Unexpected asset key size.");
                return new SecretKeySpec(raw, "AES");
            } catch (Exception staleKeystoreOrPrefs) {
                prefs.edit().remove(PREF_WRAPPED_KEY).apply();
            }
        }

        byte[] raw = AssetKeyMaterial.decode();
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateWrappingKey());
        byte[] encrypted = cipher.doFinal(raw);
        byte[] iv = cipher.getIV();
        byte[] combined = new byte[iv.length + encrypted.length];
        System.arraycopy(iv, 0, combined, 0, iv.length);
        System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);
        prefs.edit().putString(PREF_WRAPPED_KEY,
                Base64.encodeToString(combined, Base64.NO_WRAP)).apply();
        return new SecretKeySpec(raw, "AES");
    }

    private static SecretKey getOrCreateWrappingKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance(ANDROID_KEYSTORE);
        keyStore.load(null);
        if (keyStore.containsAlias(WRAP_ALIAS)) {
            return (SecretKey) keyStore.getKey(WRAP_ALIAS, null);
        }
        KeyGenerator generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE);
        generator.init(new KeyGenParameterSpec.Builder(
                WRAP_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }
}
