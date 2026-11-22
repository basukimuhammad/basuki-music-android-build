package com.alya.music.security;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** Extracts the current HTML payloads from the supplied APK and encrypts them as BSKHTML1. */
public final class BuildEncryptedHtmlFromApk {
    private static final byte[] MAGIC = new byte[] {'B','S','K','H','T','M','L','1'};
    private static final int HEADER_LENGTH = 24;
    private static final SecureRandom RANDOM = new SecureRandom();

    private static byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[16 * 1024];
        int n;
        while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
        return out.toByteArray();
    }

    private static String sha256(byte[] value) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(value);
        StringBuilder out = new StringBuilder(digest.length * 2);
        for (byte b : digest) out.append(String.format("%02x", b & 0xff));
        return out.toString();
    }

    private static byte[] encrypt(byte[] plain, byte[] key, String logicalName, int assetId)
            throws Exception {
        byte[] nonce = new byte[12];
        RANDOM.nextBytes(nonce);
        byte[] aad = ("com.alya.music|html-binary-v1|" + logicalName)
                .getBytes(StandardCharsets.UTF_8);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"),
                new GCMParameterSpec(128, nonce));
        cipher.updateAAD(aad);
        byte[] encrypted = cipher.doFinal(plain);
        ByteArrayOutputStream out = new ByteArrayOutputStream(HEADER_LENGTH + encrypted.length);
        out.write(MAGIC);
        out.write(1);
        out.write(assetId);
        out.write(0);
        out.write(0);
        out.write(nonce);
        out.write(encrypted);
        return out.toByteArray();
    }

    private static byte[] extract(ZipFile apk, String path) throws Exception {
        ZipEntry entry = apk.getEntry(path);
        if (entry == null) throw new IllegalStateException("Missing APK asset: " + path);
        try (InputStream in = apk.getInputStream(entry)) { return readAll(in); }
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            throw new IllegalArgumentException(
                    "Usage: BuildEncryptedHtmlFromApk <input.apk> <output-assets-dir>");
        }
        Path apkPath = Path.of(args[0]);
        Path outDir = Path.of(args[1]);
        Files.createDirectories(outDir);
        byte[] key = AssetKeyMaterial.decode();
        Map<String, String> manifest = new LinkedHashMap<>();
        try (ZipFile apk = new ZipFile(apkPath.toFile())) {
            String[] logicalNames = {"index.html", "player.html"};
            String[] apkPaths = {"assets/index.html", "assets/player.html"};
            String[] encryptedNames = {"index.bsk", "player.bsk"};
            int[] ids = {1, 2};
            for (int i = 0; i < logicalNames.length; i++) {
                byte[] plain = extract(apk, apkPaths[i]);
                byte[] encrypted = encrypt(plain, key, logicalNames[i], ids[i]);
                Files.write(outDir.resolve(encryptedNames[i]), encrypted);
                manifest.put(logicalNames[i],
                    "{\n" +
                    "  \"encryptedFile\": \"" + encryptedNames[i] + "\",\n" +
                    "  \"plainBytes\": " + plain.length + ",\n" +
                    "  \"encryptedBytes\": " + encrypted.length + ",\n" +
                    "  \"plainSha256\": \"" + sha256(plain) + "\",\n" +
                    "  \"encryptedSha256\": \"" + sha256(encrypted) + "\",\n" +
                    "  \"aad\": \"com.alya.music|html-binary-v1|" + logicalNames[i] + "\",\n" +
                    "  \"assetId\": " + ids[i] + "\n" + "}");
                System.out.println(logicalNames[i] + ": extracted=" + plain.length
                        + " bytes, encrypted=" + encrypted.length + " bytes, plainSha256="
                        + sha256(plain));
            }
        }
        String json = "{\n  \"sourceApk\": \"" + apkPath.getFileName() + "\",\n" +
                "  \"sourceApkSha256\": \"" + sha256(Files.readAllBytes(apkPath)) + "\",\n" +
                "  \"format\": \"BSKHTML1 / AES-256-GCM / 12-byte nonce / 128-bit tag\",\n" +
                "  \"assets\": {\n    \"index.html\": " + manifest.get("index.html") +
                ",\n    \"player.html\": " + manifest.get("player.html") + "\n  }\n}\n";
        Files.writeString(outDir.resolve("asset-manifest.json"), json, StandardCharsets.UTF_8);
    }
}
