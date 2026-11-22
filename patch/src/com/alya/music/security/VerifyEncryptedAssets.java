package com.alya.music.security;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.zip.ZipFile;
import javax.crypto.AEADBadTagException;
import javax.crypto.spec.SecretKeySpec;

/** Checks decryption against the exact APK input and rejects modified ciphertext. */
public final class VerifyEncryptedAssets {
    private static byte[] readAll(InputStream in) throws Exception { return in.readAllBytes(); }

    private static String sha256(byte[] value) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(value);
        StringBuilder out = new StringBuilder(digest.length * 2);
        for (byte b : digest) out.append(String.format("%02x", b & 0xff));
        return out.toString();
    }

    private static void verify(ZipFile apk, Path assets, String logical,
            String apkPath, String encryptedName) throws Exception {
        byte[] source;
        try (InputStream in = apk.getInputStream(apk.getEntry(apkPath))) {
            source = readAll(in);
        }
        byte[] encrypted = Files.readAllBytes(assets.resolve(encryptedName));
        byte[] decrypted = EncryptedAssetCodec.decrypt(
                new ByteArrayInputStream(encrypted),
                new SecretKeySpec(AssetKeyMaterial.decode(), "AES"), logical);
        if (!Arrays.equals(source, decrypted)) {
            throw new AssertionError(logical + " decrypted bytes differ from APK source");
        }
        byte[] tampered = encrypted.clone();
        tampered[tampered.length - 1] ^= 1;
        try {
            EncryptedAssetCodec.decrypt(new ByteArrayInputStream(tampered),
                    new SecretKeySpec(AssetKeyMaterial.decode(), "AES"), logical);
            throw new AssertionError(logical + " tamper test unexpectedly passed");
        } catch (AEADBadTagException expected) {
            // Correct: GCM authentication rejected modified ciphertext.
        }
        System.out.println(logical + ": EXACT MATCH; bytes=" + source.length
                + "; SHA-256=" + sha256(source) + "; tamper=REJECTED");
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            throw new IllegalArgumentException(
                    "Usage: VerifyEncryptedAssets <input.apk> <assets-dir>");
        }
        try (ZipFile apk = new ZipFile(Path.of(args[0]).toFile())) {
            Path assets = Path.of(args[1]);
            verify(apk, assets, "index.html", "assets/index.html", "index.bsk");
            verify(apk, assets, "player.html", "assets/player.html", "player.bsk");
        }
    }
}
