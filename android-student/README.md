# GalonAsrama Student (Android)

Aplikasi Android native untuk mahasiswa/penghuni asrama menggunakan **Kotlin**, **Jetpack Compose**, **Material Glass** ([nazrielnr/material-glass](https://github.com/nazrielnr/material-glass)), dan **Firebase** (`splitbillgalonschedule`).

## Fitur Utama
- **Autentikasi**: Masuk, daftar akun penghuni, dan reset kata sandi (Firebase Auth).
- **Beranda**:
  - Status kamar, status air (tersedia/habis), siklus giliran, dan jumlah penghuni.
  - Banner pesanan kurir aktif (konfirmasi diterima / batalkan pesanan).
  - Kartu giliran saat ini dengan aksi **Konfirmasi pembelian galon** dan **Gunakan bypass giliran**.
  - Toggle cepat **Mode cuti** (otomatis melewati giliran bila sedang aktif) dan **Lapor air galon habis**.
  - Ringkasan pengeluaran bulanan/total, kuota bypass, skip point, utang galon, dan antrean giliran.
- **Konfirmasi Pembelian Galon** (halaman push):
  - Pilihan jenis galon (`GlassSegmented`), biaya galon (`LabeledField`), sumber dana (`GlassSegmented`).
  - Upload hingga 5 bukti foto dari galeri (dikompres JPEG Base64 otomatis).
  - Opsional jasa kurir online atau broadcast ke semua kurir.
  - Dilengkapi guard `freshRoom` & pengurutan deterministik (`turnOrder` + `uid`) yang sama dengan versi web.
- **Riwayat & Relasi**:
  - Tab `Bulan ini`, `Semua`, dan `Relasi` (`GlassSegmented`).
  - Konfirmasi **Lunas tunai** untuk utang teman sekamar via `LiquidAlert`.
- **Profil**:
  - Edit nama tampilan & nomor WhatsApp.
  - Ganti kata sandi dengan re-autentikasi kata sandi saat ini.
  - Pengaturan Mode gelap dan Material You (dynamic color).
- **Navigasi Material Glass**:
  - Satu instance `LiquidTabBar` (`Beranda`, `Riwayat`, `Profil`) di atas `HorizontalPager` mendukung tap, swipe layar, dan drag lensa kaca.
  - Efek blur progresif (`ProgressiveBlurEdge`), `LiquidAlert`, dan `LiquidToast`.

## Persyaratan Build
- **Android Studio** terbaru (mendukung AGP 9.5, Gradle 9.9, `compileSdk 37.2`).
- **Android 13 (API 33+)** untuk efek shader AGSL Liquid Glass & Progressive Blur penuh (Android 8–12 otomatis fallback ke translucent fill).

## Cara Menghubungkan Firebase
1. Buka **Firebase Console** → project **`splitbillgalonschedule`** → **Project Settings**.
2. Klik **Add app → Android**.
3. Isi **Android package name**: `com.galonasrama.student`
4. Unduh file **`google-services.json`** dan letakkan di:
   ```text
   android-student/app/google-services.json
   ```
   *(File ini otomatis diabaikan oleh `.gitignore` agar tidak ter-commit ke Git.)*
5. Buka folder `android-student/` di **Android Studio**, lakukan **Sync Project with Gradle Files**, lalu jalankan **Run** (untuk menilai kelancaran animasi Liquid Glass, gunakan build **Release**).
