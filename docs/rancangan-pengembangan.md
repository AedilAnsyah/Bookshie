# Rancangan pengembangan Bookshie

**Usulan versi 1.4–1.9 · Acuan awal versi 1.3 · Android 8.0 ke atas**

Versi [1.4.0](../README.md#fitur-140) mencakup mode fokus, timer, estimasi selesai, serta pencadangan dan pemulihan lokal. Versi [1.4.1](../README.md#fitur-141) menambahkan sorotan, pencarian isi, dan pengelolaan kutipan untuk EPUB. Versi [1.4.2](../README.md#fitur-142) memperluas fitur ini ke PDF dengan lapisan teks. OCR untuk hasil pindai masih dalam tahap evaluasi.

Bookshie membantu pembaca mengelola buku sendiri, membaca tanpa koneksi, dan menemukan kembali gagasan yang ingin diingat. Ukuran keberhasilan utamanya sederhana. Setelah mengaktifkan mode pesawat, pembaca bisa mengimpor buku dari penyimpanan lokal, melanjutkan bacaan, mencatat kutipan, dan memulihkan data dari cadangan.

Dokumen ini memandu urutan pekerjaan. Nomor versi menunjukkan sasaran pengembangan. Tanggal rilis dan pilihan pustaka masih terbuka. Fitur di bagian rencana belum tentu tersedia di aplikasi.

[Prinsip](#prinsip) · [Peta rilis](#peta-rilis) · [Rincian versi 14](#rincian-versi-14) · [Desain data](#desain-data) · [Pengujian](#pengujian)

## Prinsip

1. **Koleksi milik pembaca.** Instalasi baru selalu kosong. Pengguna memilih PDF atau EPUB melalui pemilih berkas Android. Aplikasi membaca salinan lokal dan menjaga berkas asli tetap utuh.
2. **Offline sejak pertama dibuka.** Fitur inti berjalan tanpa akun, server, API berbayar, telemetri, atau izin internet. Berkas dari penyedia awan perlu tersedia secara lokal terlebih dahulu. Pengunduhan dependensi saat membangun aplikasi adalah kegiatan pengembang.
3. **Data bisa dibawa pindah.** Dahulukan pencadangan dan pemulihan sebelum memperluas data yang disimpan. Ekspor dan berbagi selalu dimulai oleh pengguna.
4. **Layar baca tetap tenang.** Pertahankan tema terang dan gelap, warna pastel, serta empat tab utama. Tampilkan alat lanjutan saat dibutuhkan. Hindari menambah satu tombol permanen untuk setiap fitur.
5. **Tetap ringan.** Bangun indeks per buku secara bertahap. Batasi penggunaan memori saat membuka PDF besar. Beri pilihan menghapus indeks tanpa menghapus catatan.

## Titik awal versi 1.3

| Area | Sudah tersedia | Pengembangan berikutnya |
| --- | --- | --- |
| Koleksi | Impor PDF dan EPUB, kategori, favorit, pencarian judul dan penulis | Rak buatan pengguna, antrean, pencarian isi |
| Membaca | Lanjut baca, navigasi, penanda dan catatan, warna kertas, zoom PDF, tipografi EPUB | Sorotan teks, mode fokus, timer, estimasi selesai |
| Kebiasaan | Target harian, streak, aktivitas mingguan, riwayat | Kalender aktivitas, tren, tantangan tahunan |
| Penyimpanan | Salinan lokal dan preferensi di perangkat | Cadangan portabel, pemulihan, migrasi data teruji |

**Contoh perjalanan pembaca.** Seseorang menambahkan EPUB di rumah, lalu membacanya di kereta dalam mode pesawat. Ia menyorot satu paragraf dan menulis alasan kutipan itu penting. Besok ia membuka kutipan tersebut, kembali ke paragraf asal, lalu melanjutkan bacaan. Ketika berganti HP, ia memulihkan buku dan catatan dari berkas yang dipilihnya sendiri.

## Peta rilis

| Versi | Hasil yang diinginkan | Syarat utama sebelum rilis |
| --- | --- | --- |
| **1.4** | Membaca dengan fokus, menyorot, mencari isi, dan mencadangkan data | Kutipan EPUB tetap ditemukan setelah ukuran huruf berubah. Cadangan bisa dipulihkan saat offline |
| **1.5** | Mengatur koleksi dengan rak pribadi, status, dan antrean | Satu buku bisa masuk beberapa rak tanpa menggandakan berkas |
| **1.6** | Memahami pola membaca lewat kalender dan laporan | Total waktu sesuai sesi aktif, termasuk sesi yang melintasi tengah malam |
| **1.7** | Meninjau catatan dan membuat kartu kutipan | Kutipan bisa dibuka di sumbernya dan diekspor tanpa mengirim data otomatis |
| **1.8** | Menyesuaikan tampilan, widget, dan pengingat | Aplikasi tetap berfungsi saat izin notifikasi ditolak |
| **1.9** | Memindahkan koleksi dan memperluas aksesibilitas | Pemulihan di perangkat kedua berhasil. Ketiadaan suara atau kamus lokal ditangani dengan jelas |

Lima prioritas produk adalah sorotan dan koleksi kutipan, kalender aktivitas, rak dan status, estimasi selesai, serta pembuat kartu kutipan. Urutannya mempertimbangkan ketergantungan data. Misalnya, kalender memerlukan pencatatan sesi yang konsisten dan kartu kutipan memerlukan sumber teks yang dapat ditemukan kembali.

## Rincian versi 1.4

### 1. Lindungi data sebelum mengubah penyimpanan

- Tambahkan **Pengaturan → Data saya → Buat cadangan / Pulihkan**. Tawarkan pilihan data baca saja atau data beserta buku. Tampilkan perkiraan ukuran dan peringatan bahwa arsip biasa dapat dibaca siapa pun yang memegangnya.
- Simpan arsip ZIP berisi manifest versi, data JSON, dan berkas pilihan. Untuk cadangan tanpa buku, simpan identitas berkas agar data bisa disambungkan kembali saat berkas yang sama diimpor.
- Saat memulihkan, tampilkan jumlah buku, catatan, konflik, dan ruang yang dibutuhkan. Periksa format, ukuran, jalur entri, dan integritas sebelum mengubah koleksi. Pulihkan ke lokasi sementara dan batalkan seluruh perubahan bila validasi gagal.
- Pilihan awal untuk konflik adalah mempertahankan data yang sudah ada. Minta keputusan sebelum menimpa. Uji arsip rusak, penyimpanan penuh, pembatalan, dan pemulihan berulang.

### 2. Sorotan dan pencarian isi

| Jenis buku | Rancangan | Jika teks tidak tersedia |
| --- | --- | --- |
| EPUB berisi teks | Tekan lama, pilih teks, pilih satu dari lima warna, lalu tambahkan catatan opsional. Cari per bab atau seluruh buku | Pertahankan navigasi bab dan penanda pada bagian bergambar |
| PDF dengan lapisan teks | Uji ekstraksi teks dan pemetaan koordinat di beberapa versi Android. Aktifkan pencarian dan sorotan hanya saat posisi hasil dapat diandalkan | Tawarkan lompat halaman, penanda, dan catatan manual |
| PDF hasil pindai | Tetap bisa dibaca, diperbesar, dan diberi penanda | Jelaskan bahwa halaman berupa gambar. Evaluasi OCR lokal terpisah setelah mengukur ukuran model, memori, dan baterai |

**Alur sorotan.** Tekan lama teks → pilih warna → simpan → buka **Penanda & kutipan** → ketuk kutipan untuk kembali ke sumber. Sediakan tindakan ubah warna, edit catatan, dan hapus dengan opsi urungkan. Gunakan label warna yang dapat dibacakan pembaca layar.

**Alur pencarian.** Buka pencarian dari menu pembaca → ketik kata → tampilkan potongan kalimat dan lokasi → ketuk hasil → kembali ke daftar tanpa kehilangan kueri. Bedakan kondisi indeks sedang dibuat, tidak ada hasil, dan halaman tanpa teks. Prioritaskan EPUB untuk rilis pertama bila PDF belum lolos pengujian.

### 3. Mode fokus dan waktu baca

- **Mode fokus.** Ketuk tengah layar untuk menyembunyikan atau menampilkan kontrol. Tombol kembali keluar dari mode fokus terlebih dahulu. Pertahankan akses ke navigasi dan penanda.
- **Timer.** Pilihan 15, 30, atau 60 menit. Jeda saat pembaca meninggalkan aplikasi atau layar terkunci. Ketika waktu habis, berikan pilihan lanjut atau selesai tanpa menutup buku.
- **Estimasi selesai.** Gunakan halaman untuk PDF dan jumlah kata untuk EPUB yang dapat diekstrak. Hitung dari median kecepatan sesi aktif yang bergerak maju. Abaikan lompatan besar, sesi diam, dan pembacaan ulang. Tampilkan “Belum cukup data” hingga tersedia tiga sesi valid. Ambang ini perlu diuji.
- **Contoh.** Jika tersisa 60 halaman dengan kecepatan 20 halaman per jam, tampilkan sekitar 3 jam. Dengan target 30 menit per hari, perkiraannya 6 hari baca. Sembunyikan proyeksi harian jika target tidak tersedia.

### Urutan pengerjaan

1. Buat data uji sintetis versi 1.3, uji pemulihan, lalu siapkan migrasi yang dapat diulang.
2. Simpan sesi aktif dan lokasi sumber. Uji setelah aplikasi ditutup paksa dan dibuka kembali.
3. Bangun sorotan dan pencarian EPUB, kemudian uji kelayakan PDF secara terpisah.
4. Tambahkan mode fokus, timer, dan estimasi. Ukur kinerja dengan fitur aktif dan nonaktif.
5. Uji dalam mode pesawat, dokumentasikan keterbatasan format, lalu siapkan catatan rilis.

## Pengembangan lanjutan

### 1.5 · Rak dan status membaca

[Versi 1.5.0](../README.md#fitur-150--koleksi) menyimpan rak, antrean, dan penilaian secara lokal. Keanggotaan rak menggunakan ID buku lama. Sampul pilihan disimpan sebagai gambar kecil terpisah. Pengujian mencakup keanggotaan rak, urutan antrean, filter gabungan, daftar keinginan, ulasan, dan penghapusan rak tanpa menghapus buku.

Ubah tab Kategori menjadi Koleksi dengan pilihan kategori, rak pribadi, dan antrean. Pertahankan akses cepat ke Favorit. Sediakan pembuatan rak, pengurutan manual, filter format dan progres, penilaian 1–5 bintang, ulasan pribadi, serta sampul pilihan pengguna.

- Status awal **Belum dibaca** berubah menjadi **Sedang dibaca** setelah ada aktivitas. **Ditunda** dan **Selesai** dipilih pembaca. Membuka halaman terakhir cukup memunculkan tawaran menandai selesai.
- Menghapus rak hanya melepaskan keanggotaan. Bedakan tindakan tersebut dari menghapus salinan buku. Deteksi duplikat berdasarkan isi berkas saat impor.
- Tambahkan daftar keinginan berupa judul dan penulis, pilihan buku acak, serta rekomendasi lokal dari kategori favorit dan riwayat. Sembunyikan rekomendasi jika koleksi kosong.

### 1.6 · Kebiasaan membaca

Tempatkan ringkasan di kartu target Beranda. Ketukan membuka kalender aktivitas, laporan mingguan dan bulanan, rekor streak, hari aktif, dan tantangan tahunan. Tampilkan angka menit bersama warna kalender agar tetap terbaca tanpa mengandalkan warna.

- Hitung waktu hanya saat pembaca aktif. Pertahankan jeda otomatis setelah tiga menit tanpa interaksi untuk bacaan manual. Pisahkan durasi per tanggal lokal dan simpan target yang berlaku pada hari tersebut.
- Streak bertambah satu ketika target harian tercapai. Hari ini yang belum selesai tetap memberi kesempatan mempertahankan streak kemarin. Perubahan target tidak mengubah pencapaian hari sebelumnya.
- Contoh lencana opsional meliputi buku pertama, tujuh hari beruntun, lima kategori, serta 25 atau 100 buku selesai. Hitung buku unik untuk mencegah penghitungan ganda.
- Buat rangkuman tahunan **Bookshie Wrapped** di perangkat. Tawarkan pratinjau dan pilihan menyembunyikan judul sebelum berbagi.

### 1.7 · Kutipan dan belajar

Perluas Favorit dengan pilihan Buku, Kutipan, dan Catatan. Sediakan pencarian lintas buku, filter warna, kutipan harian, serta ekspor Markdown dengan judul, penulis, dan lokasi sumber. Tampilkan riwayat lokasi jika buku sudah tidak tersedia.

Pembuat kartu kutipan menghasilkan PNG lokal dari kutipan yang dipilih. Pengguna memilih tema, meninjau atribusi dan isi, lalu menyimpan atau membuka menu berbagi Android. Catatan pribadi tidak disertakan secara otomatis. Untuk belajar, pembaca dapat membuat kartu tanya jawab dan menjadwalkan pengulangan berdasarkan hasil peninjauan terakhir.

### 1.8 · Personalisasi

Tambahkan tema Mint, Lavender, Peach, Ocean, dan AMOLED, tampilan daftar atau kisi, font lokal berlisensi, serta animasi ringan yang bisa dimatikan. Sediakan kontrol opsional untuk gulir otomatis dan pindah halaman dengan tombol volume.

Widget lanjut baca dan target harian memakai data lokal. Sembunyikan judul di widget bila kunci aplikasi aktif. Pengingat lokal harus bisa dimatikan. Suara latar seperti hujan atau perapian dapat berasal dari berkas pilihan pengguna untuk menjaga ukuran aplikasi.

### 1.9 · Aksesibilitas, privasi, dan transfer

- **Baca nyaring.** Pilih suara Android yang dapat bekerja offline dan uji di mode pesawat. Jika belum tersedia, tampilkan petunjuk pemasangan suara. Jangan mengalihkan teks ke layanan jaringan.
- **Kamus.** Gunakan paket lokal dengan izin distribusi yang jelas atau dukung impor kamus oleh pengguna. Pencarian kosakata tidak mengirim isi buku keluar perangkat.
- **Privasi.** Evaluasi kunci biometrik atau kredensial perangkat dan perlindungan cadangan terenkripsi yang tetap bisa dipulihkan di HP lain. Pisahkan akses aplikasi dari perlindungan arsip.
- **Transfer.** Kembangkan cadangan manual versi 1.4 menjadi cadangan berkala ke folder pilihan, pengelolaan ruang, dan pemulihan lintas perangkat. Jika akses folder dicabut, pertahankan data lokal dan minta pemilihan ulang.

## Desain data

Versi 1.3 memakai Java, WebView lokal, PdfRenderer, jsoup, berkas privat, dan SharedPreferences. Pertahankan komponen yang masih memadai. Pilihan berikut merupakan usulan yang perlu divalidasi melalui prototipe.

| Kebutuhan | Usulan penyimpanan dan aturan |
| --- | --- |
| Buku | Simpan salinan di ruang privat. Pertahankan ID lama. Gunakan sidik berkas untuk mencocokkan impor ulang |
| Rak dan antrean | Room di atas SQLite. Relasi banyak-ke-banyak untuk buku dan rak. Simpan urutan terpisah dari metadata buku |
| Posisi dan sorotan | EPUB menyimpan identitas bab, rentang teks, kutipan, dan konteks sebelum serta sesudah. PDF menyimpan halaman dan koordinat relatif terhadap ukuran halaman |
| Sesi dan target | Simpan waktu mulai, durasi aktif, tanggal lokal, dan progres. Catat perubahan target. Cegah pencatatan sesi yang sama dua kali |
| Pencarian | SQLite FTS untuk teks yang tersedia. Bangun bertahap di luar layar utama dan hapus indeks saat buku dihapus |
| Preferensi | Pertahankan SharedPreferences untuk pengaturan sederhana. Evaluasi DataStore hanya jika migrasi memberi manfaat terukur |
| Tugas terjadwal | Evaluasi WorkManager untuk pekerjaan yang boleh tertunda. Beri pengguna kendali atas jadwal dan penggunaan baterai |

**Migrasi dari 1.3.** Baca data lama dari preferensi `personal` dan `rak`. Pertahankan ID, favorit, posisi, catatan, target, dan total durasi. Salin dalam transaksi, cocokkan jumlah entri dan sampel posisi, lalu tandai migrasi selesai. Jika gagal, pertahankan sumber lama. Jangan membuat riwayat sesi fiktif dari total harian.

**Bila lokasi berubah.** Cari ulang kutipan memakai konteks di bab yang sama. Jika ada beberapa kecocokan atau sumber sudah berubah, simpan teks dan beri tanda bahwa lokasi perlu diperiksa. Jangan memindahkan sorotan diam-diam.

## Pengujian

| Skenario | Kriteria lulus |
| --- | --- |
| Instalasi bersih dalam mode pesawat | Rak kosong, tombol impor terlihat, tidak ada permintaan akun atau akses internet |
| Impor PDF dan EPUB lokal | Buku tetap dapat dibaca setelah berkas sumber dipindah dan aplikasi dibuka ulang |
| Impor gagal atau dibatalkan | Tidak ada buku semu atau salinan parsial. Koleksi lama tetap dapat dibuka |
| Tipografi EPUB dan zoom PDF berubah | Kutipan kembali ke teks atau area yang benar pada format yang didukung |
| Aktivitas melintasi hari | Sesi aktif 23.55–00.05 menyumbang lima menit ke setiap hari tanpa hitungan ganda |
| Pemulihan dan pembaruan | Cadangan pulih pada instalasi bersih. Arsip rusak ditolak tanpa menghilangkan data lama |
| Kinerja | Bandingkan waktu buka, respons pindah halaman, dan memori dengan versi 1.3 pada perangkat serta berkas uji yang sama. Catat hasil sebelum menetapkan batas |
| Aksesibilitas | Uji tema gelap, teks besar, TalkBack, rotasi layar, dan izin opsional yang ditolak |
| Privasi publik | Periksa perubahan kode, isi APK, dan log pengujian. Gunakan berkas sintetis dan jangan unggah koleksi pengguna |

### Ketentuan tiap iterasi

- Kaitkan perubahan dengan sasaran rilis dan kriteria lulus. Perbarui panduan jika alur pengguna berubah.
- Jalankan build, pemeriksaan APK, dan simulasi antarmuka sesuai [README](../README.md). Tambahkan uji regresi untuk masalah yang diperbaiki.
- Uji fitur Android terkait di perangkat atau emulator dalam mode pesawat. Simulasi antarmuka saja belum menguji pemilih berkas, perender PDF, atau pemulihan sebenarnya.
- Tinjau berkas yang akan dikirim, simpan commit ke GitHub, lalu periksa hasil GitHub Actions. Catat keterbatasan yang belum terselesaikan.
