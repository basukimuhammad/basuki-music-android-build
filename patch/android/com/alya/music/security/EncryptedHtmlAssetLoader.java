package com.alya.music.security;

import android.content.Context;

import java.io.InputStream;
import javax.crypto.SecretKey;

/** Opens the encrypted APK asset and returns authenticated plaintext bytes in memory only. */
public final class EncryptedHtmlAssetLoader {
    private EncryptedHtmlAssetLoader() {}

    public static byte[] load(Context context, String logicalName) throws Exception {
        if (!"index.html".equals(logicalName) && !"player.html".equals(logicalName)) {
            throw new IllegalArgumentException("Unsupported HTML asset: " + logicalName);
        }
        String encryptedName = "index.html".equals(logicalName) ? "index.bsk" : "player.bsk";
        SecretKey key = AndroidAssetKeyStore.getAssetKey(context);
        try (InputStream input = context.getAssets().open(encryptedName)) {
            return EncryptedAssetCodec.decrypt(input, key, logicalName);
        }
    }
}
