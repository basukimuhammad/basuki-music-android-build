package com.alya.music.security;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Decrypts BSKHTML1 assets in memory. No plaintext temp file is created. */
public final class EncryptedAssetCodec {
    private static final byte[] MAGIC = new byte[] {'B','S','K','H','T','M','L','1'};
    private static final int HEADER_LENGTH = 8 + 1 + 1 + 2 + 12;
    private EncryptedAssetCodec() {}

    public static byte[] decrypt(InputStream input, SecretKey key, String logicalName)
            throws IOException, GeneralSecurityException {
        if (input == null || key == null) {
            throw new GeneralSecurityException("Encrypted asset or key is missing.");
        }
        byte[] blob = readAll(input);
        if (blob.length <= HEADER_LENGTH + 16) {
            throw new GeneralSecurityException("Encrypted asset is truncated.");
        }
        if (!Arrays.equals(Arrays.copyOfRange(blob, 0, 8), MAGIC)) {
            throw new GeneralSecurityException("Unknown encrypted asset format.");
        }
        if ((blob[8] & 0xff) != 1) {
            throw new GeneralSecurityException("Unsupported encrypted asset version.");
        }
        int expectedId = "index.html".equals(logicalName) ? 1
                : "player.html".equals(logicalName) ? 2 : -1;
        if (expectedId < 0 || (blob[9] & 0xff) != expectedId) {
            throw new GeneralSecurityException("Asset identity mismatch.");
        }
        byte[] nonce = Arrays.copyOfRange(blob, 12, 24);
        byte[] ciphertextAndTag = Arrays.copyOfRange(blob, HEADER_LENGTH, blob.length);
        byte[] aad = ("com.alya.music|html-binary-v1|" + logicalName)
                .getBytes(StandardCharsets.UTF_8);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, nonce));
        cipher.updateAAD(aad);
        return cipher.doFinal(ciphertextAndTag);
    }

    public static byte[] readAll(InputStream input) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[16 * 1024];
        int n;
        while ((n = input.read(buffer)) != -1) out.write(buffer, 0, n);
        return out.toByteArray();
    }
}
