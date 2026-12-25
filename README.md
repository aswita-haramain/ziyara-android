# ZiyaraID Android App (APK Wrapper)

Proyek Android Studio (Kotlin + Gradle) untuk membungkus website **[ziyara.id](https://www.ziyara.id/)** sekaligus akses cepat ke **[ziyara.id/admin](https://www.ziyara.id/admin)** dan **[ziyara.id/keagenan](https://www.ziyara.id/keagenan)**.

## Fitur Utama
- **Navigasi Bawah (3 Tab):**
  - **Beranda** → `https://www.ziyara.id/`
  - **Keagenan** → `https://www.ziyara.id/keagenan`
  - **Admin CMS** → `https://www.ziyara.id/admin`
- **Shortcut Ikon Android:** Tekan lama ikon aplikasi di layar utama untuk langsung membuka **Admin CMS** atau **Beranda**.
- **Sesi & Cookie Tersimpan:** Login di `Admin CMS` tidak langsung hilang saat aplikasi ditutup.
- **Upload File / Foto:** Mendukung pemilihan file/kamera untuk upload dokumen atau gambar paket di Admin CMS.
- **Tautan Eksternal Otomatis:** Link WhatsApp (`wa.me`), telepon (`tel:`), email (`mailto:`), dan link luar domain `ziyara.id` dibuka di aplikasi terkait.
- **Tarik untuk Muat Ulang (*Pull-to-Refresh*)** & indikator progres emas di bagian atas.
- **Layar Offline Ramah Pengguna** dengan tombol **Coba Lagi**.
- **Keamanan Dasar:** Hanya mengizinkan HTTPS di dalam WebView (`usesCleartextTraffic="false"`), menonaktifkan `allowFileAccess`.
- **Kompatibel Android 8.0 (API 26) – Android 15 (API 35)** dengan penanganan *edge-to-edge system bar insets*.

---

## Cara Mendapatkan File APK

### Opsi 1: Build Otomatis di Cloud (Tanpa Install Android Studio) — *Paling Mudah*
1. Buat repository baru di **GitHub**.
2. Upload seluruh isi folder `ziyara-android` ini ke repository tersebut (pastikan folder `.github/workflows/build-apk.yml` ikut terupload).
3. Buka tab **Actions** di repository GitHub Anda → tunggu workflow **Build ZiyaraID APK** selesai (sekitar 2–4 menit).
4. Klik run yang sudah centang hijau → unduh file **`ZiyaraID-debug-apk`** di bagian **Artifacts**.
5. Ekstrak file zip tersebut untuk mendapatkan `app-debug.apk`, lalu kirim ke HP Android dan install.

### Opsi 2: Build Lokal Menggunakan Android Studio
1. Install **Android Studio** (terbaru).
2. Buka menu **Open** → pilih folder `ziyara-android` ini.
3. Tunggu proses *Gradle Sync* selesai (membutuhkan koneksi internet).
4. Klik menu **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
5. File APK akan tersedia di:
   `app/build/outputs/apk/debug/app-debug.apk`

---

## Catatan Penting
- Untuk memasang APK di luar Play Store, aktifkan izin **Install unknown apps / Sumber tidak dikenal** pada HP Android Anda.
- Proyek ini ditujukan sebagai **APK uji coba / pemakaian internal**. Jika kelak akan dirilis ke **Google Play Store**, pastikan Anda adalah pemilik resmi atau mendapat izin dari ZiyaraID, tambahkan *Privacy Policy*, dan buat *signed release AAB*.
