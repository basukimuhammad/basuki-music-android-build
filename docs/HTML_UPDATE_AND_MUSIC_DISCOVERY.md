# Basuki Music — Rencana update HTML terenkripsi dan pencarian musik

> Status dokumen: rancangan implementasi. Ini belum berarti fitur sudah terpasang di APK.

## Tujuan

1. Pengguna menerima pembaruan tampilan/fitur HTML tanpa memasang APK baru.
2. Aplikasi tetap dapat dibuka offline.
3. File HTML yang dikirim ke perangkat tetap berupa `.bsk`; HTML mentah hanya berada di source project untuk diedit pemilik.
4. Setelah pembaruan berhasil diaktifkan, paket update lama di penyimpanan aplikasi dihapus. Tidak menyimpan arsip versi demi versi.
5. Pencarian musik tidak berhenti pada 12 hasil, tidak terus menampilkan lagu yang sama, dan pemutaran dapat berlanjut ke lagu lain secara otomatis.

## A. Model update HTML

### File dan peran

- Source project: `index.html` dan `player.html` (editable; jangan masukkan source mentah ke server publik).
- Payload distribusi: `index.bsk` dan `player.bsk` (terenkripsi, format BSK yang kompatibel dengan loader aplikasi).
- Manifest: `update-manifest.json` berisi versi, versi minimum aplikasi, nama file, ukuran, dan SHA-256 setiap payload.
- Signature: `update-manifest.sig`, tanda tangan digital atas byte persis dari `update-manifest.json`.
- Kunci privat penandatangan manifest hanya disimpan offline/di secret manager yang aman. Jangan pernah dimasukkan ke APK, repo, HTML, atau pesan chat.
- APK menyimpan kunci publik untuk memverifikasi signature. Jangan memakai token rahasia server yang ditanam di APK.

### Alur update pada perangkat

1. Saat online, aplikasi mengambil manifest melalui HTTPS. Saat offline atau server tidak dapat dihubungi, lewati pemeriksaan dan buka HTML lokal yang tersedia.
2. Verifikasi signature manifest memakai kunci publik yang ditanam di APK. Tolak manifest/file jika signature tidak sah.
3. Pastikan versi remote lebih tinggi daripada versi aktif dan kompatibel dengan versi aplikasi.
4. Unduh kedua file `.bsk` ke folder staging sementara. Jangan mengganti file aktif saat unduhan masih berjalan.
5. Periksa ukuran dan SHA-256 kedua file, lalu coba autentikasi/dekripsi GCM untuk memastikan payload tidak rusak.
6. Aktifkan pasangan file secara konsisten (jangan sampai `index.bsk` baru bercampur dengan `player.bsk` lama). Gunakan folder versi staging dan perpindahan/pointer aktif yang atomik.
7. Setelah loader berhasil membuka aset baru, jadikan versi baru aktif, catat nomor versinya, lalu hapus folder update lama dari penyimpanan aplikasi.
8. Pada pemasangan berikutnya, gunakan update lokal terakhir tanpa perlu internet. Jika belum pernah update, gunakan aset bawaan APK.
9. Jika unduhan atau verifikasi gagal, hapus staging yang gagal dan jangan sentuh versi aktif. Beri pesan yang jelas; lanjutkan memakai HTML yang sudah aktif.

### Kebijakan penyimpanan yang sesuai keinginan pemilik

- Simpan hanya satu pasangan HTML hasil update sebagai versi aktif.
- Setelah penggantian berhasil, hapus pasangan hasil update sebelumnya; jangan simpan arsip 1.0, 1.1, 1.2, dan seterusnya.
- Aset `index.bsk`/`player.bsk` yang tertanam di dalam APK tidak bisa dihapus oleh aplikasi Android. Aplikasi dapat berhenti menggunakannya setelah update aktif, tetapi byte di dalam APK tetap ada sampai APK versi baru dipasang.
- Untuk menghindari kerusakan saat update, file aktif sebelumnya boleh tetap ada selama proses staging/verifikasi saja; hapus segera setelah aktivasi berhasil. Ini bukan arsip/fitur rollback.
- Jangan menghapus file aktif sebelum payload baru lengkap, valid, dan siap dipakai.

### Format manifest — contoh rancangan

```json
{
  "schema": 1,
  "htmlVersion": 2,
  "minAppVersionCode": 11,
  "assets": [
    {
      "name": "index.bsk",
      "size": 73290,
      "sha256": "HEX_SHA256_OF_ENCRYPTED_FILE"
    },
    {
      "name": "player.bsk",
      "size": 101018,
      "sha256": "HEX_SHA256_OF_ENCRYPTED_FILE"
    }
  ]
}
```

Angka, ukuran, dan hash di atas hanya contoh format; generator harus mengisi nilai sebenarnya. Signature detached ditandatangani atas byte UTF-8 persis dari manifest. Implementasi harus memilih algoritma signature yang aman dan didukung pada Android minSdk 24, lalu mengujinya pada perangkat Android yang didukung.

### Catatan keamanan

- AES-GCM memberikan autentikasi payload, sementara signature manifest memercayai penerbit update. Keduanya punya tugas berbeda.
- Kunci enkripsi yang tertanam/diobfuscate dalam APK hanya memperlambat ekstraksi; jangan menjanjikan bahwa itu mustahil dibongkar. Kunci publik signature boleh ditanam di APK; kunci privat penandatangan tidak boleh.
- Jangan menerima URL/filename arbitrer dari manifest. Hanya izinkan nama aset tetap yang sudah ditentukan.
- Terapkan batas ukuran, timeout, validasi versi, pencegahan downgrade, dan penanganan ruang penyimpanan yang tidak cukup.
- Jangan mengubah repositori lisensi yang terpisah. Endpoint update HTML harus disiapkan sebagai layanan/penyimpanan terpisah yang memang dapat diakses aplikasi tanpa membocorkan token privat.

## B. Pencarian musik — perilaku yang diminta

### Hasil pencarian

- Angka 12 menjadi jumlah hasil awal per halaman, bukan batas total.
- Tampilkan 12 hasil pertama, lalu ambil halaman berikutnya saat pengguna menekan “Muat lagi” atau menggulir ke bawah.
- Gunakan pagination/cursor dari API sumber. Jika API sumber memang hanya menyediakan 12 item total, backend harus memakai endpoint/provider resmi lain yang mendukung halaman berikutnya; jangan sekadar menggandakan hasil.
- Saat kata kunci berubah (contoh “DJ” menjadi “dangdut”), batalkan request sebelumnya, kosongkan daftar query lama, reset cursor, dan tampilkan hasil untuk kata kunci baru.
- Hilangkan duplikat berdasarkan track/video ID. Jika ID tidak tersedia, gunakan kombinasi judul + artis yang dinormalisasi.
- Urutkan berdasarkan kecocokan kata kunci, tetapi tambahkan keragaman artis/lagu agar daftar tidak dipenuhi versi lagu yang sama.
- Tampilkan keadaan loading, tidak ada hasil, gagal memuat, dan tombol coba lagi.

### Putar otomatis dan rekomendasi

- Default repeat adalah OFF. Ketika lagu selesai (`ended`), putar lagu berikutnya dalam antrean, bukan memulai ulang lagu sebelumnya.
- Antrean satu sesi menyimpan ID lagu yang sudah diputar agar tidak dipilih lagi selama masih ada pilihan lain.
- Setelah antrean hasil pencarian habis, minta halaman berikutnya atau rekomendasi terkait dari provider/API yang sah, lalu masukkan lagu yang belum pernah diputar.
- Rekomendasi boleh terkait genre/kata kunci/artis (misalnya dangdut), tetapi harus tetap bervariasi dan menghindari ID/judul yang sudah diputar.
- Jika satu lagu gagal dimuat, tandai gagal untuk sesi itu dan lanjutkan ke kandidat berikutnya; jangan terjebak mengulang lagu yang sama.
- Mode “Ulangi satu lagu” hanya berjalan jika pengguna memilihnya secara eksplisit.
- Saat pengguna mencari kata kunci baru, jangan merusak lagu yang sedang diputar. Query baru mengisi hasil/antrean berikutnya; sediakan aksi yang jelas untuk memutar hasil baru sekarang.

### Pembatas teknis

- Menambah limit di UI saja tidak akan membantu jika backend/API sumber selalu mengirim 12 item. Perlu memeriksa endpoint, parameter pagination, dan ketentuan provider yang dipakai.
- Gaya pengalaman boleh mirip aplikasi musik/video populer, tetapi sumber lagu harus dari API/provider yang diizinkan; jangan mengandalkan scraping yang melanggar ketentuan layanan.

## C. File dan source yang masih diperlukan

Repositori saat ini berisi APK v11, prototipe enkripsi, dan loader/helper awal. Integrasi nyata memerlukan:
- hasil decompile yang bisa dibangun ulang (terutama implementasi `AlyaServer`, `MainActivity`, bridge WebView, service audio, manifest);
- source HTML/JavaScript asli atau source project terbaru, termasuk fungsi pencarian dan pemutar;
- identifikasi API/provider musik yang saat ini menghasilkan 12 lagu;
- konfigurasi endpoint update HTML yang terpisah dari backend lisensi.

Jangan mengubah APK produksi atau signing key sebelum build dan tes penuh tersedia.

## D. Kriteria penerimaan sebelum rilis

### Update HTML
- Fresh install tanpa internet membuka HTML bawaan.
- Online dengan manifest sah mengunduh dan mengaktifkan kedua aset.
- Offline setelah update tetap membuka versi aktif terbaru.
- Update rusak, signature salah, hash tidak cocok, versi downgrade, atau jaringan terputus tidak merusak versi aktif.
- Setelah aktivasi sukses, paket update sebelumnya di penyimpanan app dihapus.
- Uji bahwa aset bawaan APK tetap menjadi fallback untuk instalasi yang belum pernah update.
- Uji Android API 24 sampai versi target, termasuk WebView bridge, playlist, audio background, lisensi, dan offline playback.

### Pencarian dan pemutar
- Pencarian menampilkan lebih dari 12 lagu ketika provider menyediakan hasil tambahan.
- Mengganti kata kunci DJ ke dangdut menghasilkan daftar baru, bukan data query sebelumnya.
- Hasil duplikat disaring.
- Saat lagu selesai, lagu berbeda diputar otomatis dan tidak mengulang sampai kandidat unik habis.
- Lagu gagal dilewati dengan aman.
- Repeat OFF tidak mengulang track; Repeat One hanya aktif setelah dipilih.
- Playlist, tombol next/previous, seek, dan pemutaran latar belakang tidak rusak.

## Status

Dokumen ini adalah spesifikasi kerja untuk implementasi. Tidak ada perubahan APK, pencarian, atau pemutaran yang diklaim selesai hanya dengan menambahkan dokumen ini.
