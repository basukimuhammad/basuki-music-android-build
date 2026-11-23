package com.alya.music.security;

import android.content.Context;
import android.content.res.AssetManager;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Memilih sumber HTML untuk server lokal.
 * Urutan: update terverifikasi di penyimpanan aplikasi (kalau lengkap), lalu .bsk bawaan APK.
 * HTML hanya hidup di memori; tidak pernah ditulis sebagai file HTML biasa.
 */
public final class HtmlSource {
    private static volatile Context app;

    private HtmlSource() {}

    /** Dipanggil dari konstruktor AlyaServer. */
    public static void init(Context c) {
        if (c == null) return;
        Context a = c.getApplicationContext();
        app = a != null ? a : c;
    }

    static File updateDir(Context c) {
        return new File(c.getFilesDir(), "html-update");
    }

    /** Pengganti AssetManager.open(name) di AlyaServer.asset(). */
    public static InputStream open(AssetManager am, String name) throws IOException {
        if (!"index.html".equals(name) && !"player.html".equals(name)) {
            return am.open(name);
        }
        Context c = app;
        if (c == null) throw new IOException("HTML belum siap");
        try {
            byte[] html = loadUpdated(c, name);
            if (html == null) html = EncryptedHtmlAssetLoader.load(c, name);
            return new ByteArrayInputStream(html);
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("Gagal membuka HTML terenkripsi", e);
        }
    }

    /** Update dipakai hanya kalau index.bsk dan player.bsk sama-sama ada dan lolos dekripsi; kalau tidak, null. */
    private static byte[] loadUpdated(Context c, String name) {
        try {
            File dir = updateDir(c);
            File idx = new File(dir, "index.bsk"), ply = new File(dir, "player.bsk");
            if (!idx.isFile() || !ply.isFile()) return null;
            File f = "index.html".equals(name) ? idx : ply;
            try (InputStream in = new FileInputStream(f)) {
                return EncryptedAssetCodec.decrypt(in, AndroidAssetKeyStore.getAssetKey(c), name);
            }
        } catch (Exception e) {
            return null;
        }
    }
}
