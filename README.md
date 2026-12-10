# Saku — Catatan Keuangan

Aplikasi pencatat pemasukan, pengeluaran, dan pengatur anggaran bulanan dengan antarmuka adaptif untuk ponsel, dan tablet Android.

## Fitur Utama
- **Ringkasan Saldo & Arus Kas: Saldo bersih bulan berjalan, total pemasukan vs pengeluaran, filter jenis transaksi, dan pencarian catatan/kategori.
- **Pencatatan Cepat**: Bottom sheet minimalis dengan pilihan nominal cepat (`+10rb`, `+25rb`, `+50rb`, `+100rb`), kategori berbahasa Indonesia, catatan opsional, dan pemilih tanggal.
- **Analitik & Grafik**: Grafik donat proporsi per kategori + grafik batang tren pemasukan vs pengeluaran 6 bulan terakhir.
- **Pengatur Anggaran**: Batas pengeluaran bulanan total dan per kategori dengan indikator progres & peringatan warna.
- **Profil Pengguna**: Sesuaikan nama tampilan dan foto profil; perubahan tersimpan lokal di perangkat.
- **Tampilan Adaptif**: Navigasi bawah pada ponsel, navigasi samping pada layar lebar, serta lebar konten yang dibatasi agar nyaman dibaca.
- **Tema AMOLED & Terang**: Mode Gelap AMOLED murni (`#000000`) untuk menghemat baterai layar AMOLED, Mode Terang minimalis, dan Ikuti Sistem.
- **Offline 100%**: Data tersimpan lokal di perangkat menggunakan Room Database & DataStore.
- **Deteksi Pembayaran dari Notifikasi**: Membaca notifikasi pembayaran bank/e-wallet, menebak kategori merchant, lalu meminta konfirmasi sebelum dicatat. Nonaktif secara default.
- **Cadangkan & Pulihkan Data**: Simpan seluruh riwayat transaksi, kategori, dan anggaran ke file JSON lokal, lalu pulihkan kapan saja.

## Deteksi Pembayaran Otomatis
- Aktifkan di tab **Atur** → **Deteksi Pembayaran Otomatis**, lalu izinkan **Akses baca notifikasi** dan **Notifikasi konfirmasi**.
- Saat pembayaran atau pemasukan terdeteksi, Saku menampilkan notifikasi konfirmasi dengan tiga pilihan: **Ya, benar**, **Tidak, edit**, dan **Bukan saya**.
- Item yang belum dikonfirmasi disimpan lokal di Room. Saat aplikasi dibuka kembali atau perangkat reboot, Saku menampilkan ringkasan transaksi yang menunggu konfirmasi.
- Kategori ditebak dari nama merchant dan isi notifikasi (contoh: makanan → Makan & Minum, TIZO/Timezone → Hiburan, minimarket → Belanja). Tebakan selalu dapat diubah di editor sebelum disimpan.
- Jika notifikasi menyebut biaya admin secara terpisah, biaya tersebut ditambahkan ke nominal transaksi. Jika notifikasi sudah mencantumkan total, total itulah yang dipakai.
- Parser bersifat heuristik dan sengaja konservatif: OTP, promo, top up, transaksi gagal, dan notifikasi tanpa nominal diabaikan. Format bank yang belum dikenali tetap dapat dicatat manual.
- Seluruh pemrosesan terjadi di perangkat; isi notifikasi tidak diunggah ke server.
- Android kadang melepas koneksi layanan pembaca notifikasi setelah aplikasi lama tidak aktif, dihentikan paksa, atau diperbarui. Saku menghubungkan ulang layanan saat aplikasi dibuka dan secara berkala di latar belakang. Jika deteksi tetap berhenti, tekan **Sambungkan ulang deteksi** di kartu pengaturan. Pada Android 13 ke bawah, reboot masih mungkin diperlukan dalam kasus langka. Pada perangkat dengan manajemen baterai agresif, izinkan Saku berjalan di latar belakang.

## Cadangan & Pemulihan
- **Cadangkan Data** di tab **Atur** menyimpan seluruh riwayat pemasukan dan pengeluaran, kategori, batas anggaran, serta preferensi tampilan ke file JSON pilihan Anda.
- **Pulihkan Data** mengganti data saat ini dengan isi file cadangan. Konfirmasi ditampilkan sebelum file dipilih.
- File dibuat dan dibaca di perangkat; tidak ada data yang diunggah.

## Instalasi
- **Play Store / internal testing (disarankan).** Distribusi lewat Play Store menghindari peringatan Play Protect dan pembatasan "Setelan dibatasi" pada Android 13+.
- **ADB.** Unduh `app-release.apk` dari artifact Actions atau Releases, lalu jalankan:

  ```bash
  adb install -r app-release.apk
  ```

- **Sideload biasa.** Play Protect dapat memblokir aplikasi sideload yang meminta akses baca notifikasi. Jika itu terjadi, jangan matikan Play Protect; gunakan ADB atau distribusi lewat Play Store. Di Android 13+, buka **Info aplikasi → Setelan dibatasi → Izinkan setelan dibatasi** sebelum mengaktifkan **Akses baca notifikasi**.

## Tanda Tangan Rilis
CI memakai debug key selama empat secret berikut belum diisi. Karena debug key dibuat ulang, APK dari build berbeda tidak dapat memperbarui satu sama lain.
- `SIGNING_KEYSTORE_BASE64`: file keystore `.jks` yang di-encode base64.
- `SIGNING_STORE_PASSWORD`
- `SIGNING_KEY_ALIAS`
- `SIGNING_KEY_PASSWORD`

Setelah keempat secret diisi, workflow menyiapkan keystore sementara dan build rilis memakai kunci tersebut. Simpan keystore dan kata sandinya; kehilangan kunci berarti pengguna harus mencopot pemasangan aplikasi sebelum dapat memperbarui.

## Versi 1.4.0
- new curency and languages
