# Bookshie

Pembaca PDF dan EPUB offline untuk Android 8.0 atau lebih baru. Rak awal kosong. Tidak perlu akun atau koneksi internet untuk membaca buku yang sudah diimpor.

## Mulai membaca

1. Ketuk **Tambah buku** atau ikon **+**, lalu **Pilih file**.
2. Pilih satu atau beberapa PDF atau EPUB dari perangkat. Bookshie menyimpan salinan di ruang aplikasi.
3. Buka detail buku untuk mengedit judul, penulis, atau kategori. Buku baru masuk ke **Tanpa kategori**.
4. Ketuk **Mulai membaca**. Posisi baca tersimpan di perangkat.

Simpan file asli di tempat aman. Menghapus data aplikasi atau mencopot instalasi dapat menghapus salinan, progres, dan catatan lokal.

## Fitur 1.5.1 · Filter dan sinopsis

- Ketuk Format, Status, Progres atau Nilai untuk memilih filter di panel bawah. Hapus pilihan satu per satu atau ketuk **Atur ulang**.
- Buka detail buku untuk membaca sinopsis. Gunakan **Edit buku & kategori** untuk menambah atau mengubahnya secara offline.
- Impor EPUB membaca deskripsi jika tersedia. Sinopsis ikut dalam cadangan lengkap maupun data saja.
- Pengujian lokal mencakup build Android, pemeriksaan APK kosong dan tes antarmuka offline pada layar 360 px.

## Fitur 1.5.0 · Koleksi

- **Koleksi → Rak saya** untuk membuat dan mengubah rak. Di detail buku, pilih **Atur bacaan** untuk memasukkan buku ke beberapa rak sekaligus. Tombol panah mengubah urutan buku. Menghapus rak mempertahankan buku beserta progresnya.
- **Antrean** menyimpan urutan bacaan berikutnya. Tandai buku sebagai selesai untuk mengeluarkannya dari antrean. Membuka halaman terakhir hanya menawarkan konfirmasi.
- **Atur bacaan** menyimpan status, penilaian satu sampai lima bintang, dan ulasan pribadi. Ketuk lagi bintang yang dipilih untuk menghapus rating. Gunakan filter format, status, progres, dan nilai di daftar buku.
- **Edit buku & kategori** untuk memilih gambar sampul dari perangkat atau mengembalikan sampul asli. File buku tetap utuh.
- **Keinginan** menyimpan judul dan penulis buku yang ingin dibaca. **Pilih buku acak** mengutamakan buku yang belum dibaca. **Pilihan untukmu** memakai kategori favorit, rating, dan riwayat di perangkat.

Rak, antrean, keinginan, ulasan dan sampul khusus ikut dalam cadangan. Jika pengaturan koleksi sudah ada saat pemulihan, Bookshie mempertahankan pengaturan lokal. Semua fitur ini berfungsi offline.

## Fitur 1.4.2

- **Pencarian PDF** — buka **Aa → Cari dalam PDF**. Ketik kata atau frasa. Centang **Hanya halaman ini** untuk membatasi pencarian. Hasil menampilkan nomor halaman dan cuplikan. Ketuk hasil untuk membuka lokasinya dan tekan Kembali untuk melihat daftar lagi. Pencarian bisa dibatalkan dan menampilkan hingga 100 hasil pertama.
- **Sorotan PDF** — tekan dan tahan satu kata sampai terasa getaran, lalu geser ke kata terakhir dan lepaskan. Pilih warna dan tulis catatan jika perlu. Ketuk sorotan untuk mengedit atau menghapusnya. Mengetuk hasil pencarian berwarna jingga di halaman juga membuka editor kutipan.
- **Kutipan saya** — buka lewat **Aa**. Koordinat disimpan relatif terhadap halaman sehingga sorotan mengikuti zoom dan pergeseran. Kutipan tersimpan di ruang aplikasi, ikut dalam ZIP cadangan, dan tidak mengubah PDF asli.

Pencarian dan pemilihan memerlukan lapisan teks yang dapat diekstrak. Hasil pindai berupa gambar belum mendukung OCR. Gunakan penanda dan catatan halaman untuk PDF tersebut. Urutan kata bisa berbeda pada tata letak multikolom, font khusus, atau dokumen yang membatasi ekstraksi teks.

Pemrosesan berlangsung di perangkat melalui [PdfBox-Android 2.0.27.0](https://github.com/TomRoush/PdfBox-Android) (Apache 2.0). Berkas buku dan teks pencarian tidak diunggah. Pencarian memeriksa halaman secara bertahap dan tidak membuat indeks permanen.

## Fitur 1.4.1

- **Sorotan EPUB** — tekan lama teks dan pilih **Sorot** pada menu pemilihan. Pilih salah satu dari lima warna, tulis catatan opsional, lalu simpan. Batas tiap kutipan 2.000 karakter.
- **Kutipan saya** — buka **Aa → Kutipan saya** untuk membaca kutipan dari buku yang aktif, kembali ke sumber, mengganti warna atau catatan, dan menghapus dengan pilihan urungkan. Posisi menggunakan bab, rentang teks, dan konteks sekitar. Kutipan ikut dalam kedua jenis cadangan.
- **Pencarian isi EPUB** — pilih **Aa → Cari dalam EPUB**. Cari di bab aktif atau seluruh buku dan ketuk cuplikan untuk menuju teks. Pencarian lokal menampilkan hingga 100 kecocokan pertama.

## Fitur 1.4.0

- **Mode fokus** — ketuk tengah halaman atau pilih **Aa → Mode fokus**. Ketuk tengah lagi atau tekan Kembali sekali untuk menampilkan kontrol.
- **Timer** — buka **Aa → Timer membaca** atau ketuk progres di kiri bawah. Pilih 15, 30, atau 60 menit. Timer mengikuti waktu baca aktif. Timer berhenti sementara saat aplikasi di latar belakang, dialog terbuka, atau setelah tiga menit tanpa sentuhan. Sisa waktu tersimpan per buku saat keluar. Saat waktu habis, lanjutkan, tambah 15 menit, atau selesai.
- **Estimasi selesai** — buka **Aa** setelah tiga sesi valid pada buku yang sama. Sesi disimpan saat pembaca ditutup atau aplikasi masuk latar belakang. Setiap sesi membutuhkan minimal 30 detik aktif dan kemajuan satu halaman PDF atau sekitar 40 kata EPUB. Aplikasi mengambil median hingga sembilan sesi terakhir dan mengabaikan lompatan besar. Posisi kata EPUB diperkirakan dari guliran per bab. Halaman bergambar tanpa teks dapat membuat estimasi tidak tersedia.
- **Cadangan lokal** — buka **Pengaturan → Data saya**. Simpan ZIP data baca saja atau sertakan buku yang tersedia di perangkat. Arsip memuat metadata, posisi, riwayat, preferensi, penanda, dan catatan. Timer berjalan dan cache dikecualikan. **ZIP tidak dienkripsi.** Simpan di lokasi pribadi di luar ruang aplikasi.

Untuk memulihkan, pilih **Pulihkan dari ZIP**, tinjau isinya, lalu ketuk **Gabungkan**. Nilai lokal dipertahankan saat terjadi konflik. Buku yang belum memiliki salinan lokal akan muncul setelah file asli yang sama diimpor kembali. Gunakan ZIP asli dari Bookshie dan sediakan ruang sementara untuk arsip beserta berkas yang dipulihkan. Untuk arsip data saja, simpan juga semua file asli secara terpisah.

## Pengembangan

Lihat [rancangan pengembangan Bookshie versi 1.4–1.9](docs/rancangan-pengembangan.md) untuk prioritas fitur, desain penyimpanan lokal, dan kriteria pengujian offline.

Gunakan JDK 17 dan Android SDK 35. Buka proyek ini di Android Studio atau atur ANDROID_HOME. Build pertama membutuhkan internet untuk mengambil dependensi.

- Windows — `gradlew.bat :app:assembleDebug`
- Linux dan macOS — `./gradlew :app:assembleDebug`
- APK — `app/build/outputs/apk/debug/app-debug.apk`
- Pemeriksaan APK — `python tests/check_apk.py app/build/outputs/apk/debug/app-debug.apk`
- Uji antarmuka — jalankan `npm install --no-save playwright@1.56.1`, `npx playwright install chromium`, lalu `node tests/library.cjs`.

Aplikasi menggunakan Java, Android WebView, PdfRenderer, dan jsoup. Lisensi ikon Lucide dan font tersedia di direktori assets.

### Uji Android tanpa jaringan

GitHub Actions menjalankan APK khusus pengujian pada emulator Android 13 dalam mode pesawat dengan Wi-Fi mati. PDF dan EPUB sintetis dibuat saat tes. Untuk menjalankannya sendiri pada emulator kosong dengan mode pesawat aktif, gunakan perintah berikut.

```sh
./gradlew -PofflineQa :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am instrument -w id.bookshie.reader.qa/id.baca.rak.OfflineChecks
```

Tes mengosongkan data paket uji `id.bookshie.reader.qa` saja. Cari keluaran `PASS offline`. Bangun ulang tanpa parameter `-PofflineQa` untuk mendapatkan APK biasa.

## Kontribusi

Jaga agar rak awal tetap kosong dan fitur utama berjalan offline. Gunakan data sintetis untuk pengujian. Jangan menyertakan buku, sampul, metadata koleksi pribadi, kunci penandatanganan, atau hasil build dalam commit.
