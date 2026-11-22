package com.alya.music.security;

/**
 * Obfuscated key material for the offline HTML bundle.
 * This deters casual extraction; it is not unbreakable DRM.
 */
final class AssetKeyMaterial {
    private AssetKeyMaterial() {}

    static byte[] decode() {
        byte[] a = new byte[] {
            (byte)0x58, (byte)0xc9, (byte)0xbb, (byte)0x68, (byte)0xda, (byte)0x9b,
            (byte)0x53, (byte)0x1a, (byte)0xdc, (byte)0x05, (byte)0x0a, (byte)0x2e,
            (byte)0x50, (byte)0xec, (byte)0xfd, (byte)0x92, (byte)0x31, (byte)0x45,
            (byte)0x1f, (byte)0xb8, (byte)0x8e, (byte)0xd2, (byte)0xcc, (byte)0xb8,
            (byte)0x94, (byte)0xc9, (byte)0x03, (byte)0x95, (byte)0xc0, (byte)0xc9,
            (byte)0xdb, (byte)0x58
        };
        byte[] b = new byte[] {
            (byte)0x23, (byte)0xcd, (byte)0xe9, (byte)0xf4, (byte)0xb4, (byte)0x95,
            (byte)0x9f, (byte)0x77, (byte)0x7f, (byte)0x36, (byte)0x84, (byte)0x26,
            (byte)0x59, (byte)0x61, (byte)0xef, (byte)0xe4, (byte)0xb6, (byte)0x96,
            (byte)0x48, (byte)0x66, (byte)0x68, (byte)0x7c, (byte)0x5a, (byte)0xe8,
            (byte)0x11, (byte)0xd8, (byte)0x11, (byte)0xef, (byte)0x5b, (byte)0x70,
            (byte)0x89, (byte)0xb6
        };
        byte[] out = new byte[32];
        for (int i = 0; i < out.length; i++) out[i] = (byte)(a[i] ^ b[i]);
        return out;
    }
}
