# Bookshie

Pembaca PDF dan EPUB offline untuk Android 8.0 atau lebih baru. Rak awal kosong. Tidak perlu akun atau koneksi internet untuk membaca buku yang sudah diimpor.

## Mulai membaca

1. Ketuk **Tambah buku** atau ikon **+**, lalu **Pilih file**.
2. Pilih satu atau beberapa PDF atau EPUB dari perangkat. Bookshie menyimpan salinan di ruang aplikasi.
3. Buka detail buku untuk mengedit judul, penulis, atau kategori. Buku baru masuk ke **Tanpa kategori**.
4. Ketuk **Mulai membaca**. Posisi baca tersimpan di perangkat.

Simpan file asli di tempat aman. Menghapus data aplikasi atau mencopot instalasi dapat menghapus salinan, progres, dan catatan lokal.

## Pengembangan

Lihat [rancangan pengembangan Bookshie versi 1.4–1.9](docs/rancangan-pengembangan.md) untuk prioritas fitur, desain penyimpanan lokal, dan kriteria pengujian offline.

Gunakan JDK 17 dan Android SDK 35. Buka proyek ini di Android Studio atau atur ANDROID_HOME. Build pertama membutuhkan internet untuk mengambil dependensi.

- Windows — `gradlew.bat :app:assembleDebug`
- Linux dan macOS — `./gradlew :app:assembleDebug`
- APK — `app/build/outputs/apk/debug/app-debug.apk`
- Pemeriksaan APK — `python tests/check_apk.py app/build/outputs/apk/debug/app-debug.apk`
- Uji antarmuka — jalankan `npm install --no-save playwright@1.56.1`, `npx playwright install chromium`, lalu `node tests/library.cjs`.

Aplikasi menggunakan Java, Android WebView, PdfRenderer, dan jsoup. Lisensi ikon Lucide dan font tersedia di direktori assets.

## Kontribusi

Jaga agar rak awal tetap kosong dan fitur utama berjalan offline. Gunakan data sintetis untuk pengujian. Jangan menyertakan buku, sampul, metadata koleksi pribadi, kunci penandatanganan, atau hasil build dalam commit.
