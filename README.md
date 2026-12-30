# GalonAsrama

Sistem manajemen jadwal giliran pembelian galon, pencatatan pengeluaran kamar, dan pemesanan kurir untuk asrama. Tersedia dalam versi **Web** dan **Android (khusus penghuni)**.

- **Web App:** https://galonasrama.vercel.app
- **Android APK (Terbaru):** https://github.com/nizan12/galonv4/releases/latest

---

## Fitur Utama

### Penghuni (Web & Android)
- **Giliran otomatis & siklus kamar** — urutan pembeli berpindah otomatis setiap pembelian selesai.
- **Konfirmasi pembelian** — pilih jenis galon (Isi ulang, Aqua, Le Minerale, Lainnya), biaya, sumber dana (pribadi/kas kamar), catatan, dan unggah bukti foto (maks. 5 foto).
- **Sistem bypass & utang galon** — tukar/bypass giliran dengan teman sekamar (mencatat utang galon & skip point), lengkap dengan pelunasan tunai dan riwayat relasi.
- **Mode cuti** — melewati giliran sementara tanpa mengganggu urutan anggota kamar lain.
- **Lapor air habis** — memberi tahu pemegang giliran aktif saat air galon kamar habis.
- **Pesan kurir galon** — kirim pesanan ke kurir yang sedang online (langsung atau broadcast).
- **Profil & keamanan** — ubah nama, nomor WhatsApp, foto profil (tersinkronisasi di web & Android), serta ganti kata sandi dengan re-autentikasi.
- **Khusus Android** — pengaturan tema terang/gelap, Material You (warna dinamis), slider kejernihan kaca (*Clear → Tinted*), tab bar menyusut saat scroll di Beranda, dan **In-App Updater** via GitHub Releases.

### Kurir / Tukang Galon (Web)
- Toggle status online/offline untuk menerima pesanan.
- Proses pesanan masuk dan selesaikan pengantaran dengan bukti foto.

### Admin Asrama (Web)
- Kelola daftar kamar, penempatan penghuni, dan urutan giliran.
- Pantau riwayat serta bukti transaksi dari seluruh kamar.
- Aktifkan/nonaktifkan notifikasi WhatsApp global.

### Notifikasi WhatsApp
- Pengiriman pesan (ganti giliran, bypass, lapor air habis, pesanan kurir, dan pelunasan tunai) dilakukan melalui Vercel Serverless proxy di `api/send-wa.ts` dengan verifikasi Firebase ID Token sehingga `FONNTE_API_KEY` tetap tersimpan aman di sisi server.

---

## Tech Stack

- **Web:** React 19, TypeScript, Vite 6, Tailwind CSS v4, Liquid Glass UI, React Router 7, Lucide Icons, Firebase Auth & Firestore, Vercel Serverless Functions.
- **Android (`android-student/`):** Kotlin, Jetpack Compose, Material 3, Material Glass, Firebase Auth & Firestore.

---

## Struktur Proyek

```text
galonv4/
├── api/                  # Serverless endpoint Vercel (proxy WhatsApp Fonnte)
├── components/           # Komponen UI web (termasuk Liquid Glass & banner Android)
├── context/              # Context aplikasi (toast, dll.)
├── pages/                # Halaman web (Login, Register, Student, TukangGalon, Admin, Profile)
├── utils/                # Utilitas klien (pemanggil /api/send-wa, dll.)
├── android-student/      # Aplikasi Android native (Kotlin + Jetpack Compose)
├── firestore.rules       # Aturan keamanan Firestore
├── storage.rules         # Aturan keamanan Firebase Storage
└── .env.example          # Contoh variabel lingkungan
```

---

## Menjalankan Web Secara Lokal

**Prasyarat:** Node.js (disarankan v18+)

1. Pasang dependensi:
   ```bash
   npm install
   ```
2. Salin `.env.example` menjadi `.env`, lalu isi konfigurasi Firebase dan variabel server:
   - **Server-side (Vercel Environment Variables):**
     - `FONNTE_API_KEY` — API key Fonnte untuk notifikasi WhatsApp
     - `FIREBASE_WEB_API_KEY` — Web API key Firebase untuk verifikasi ID Token
   - **Client-side (opsional override di `.env`):**
     - `VITE_WA_API_ENDPOINT` (default: `/api/send-wa`)
     - `VITE_FIREBASE_*`
3. Jalankan server pengembangan:
   ```bash
   npm run dev
   ```
4. Build untuk produksi:
   ```bash
   npm run build
   ```

---

## Build & Rilis Aplikasi Android

**Prasyarat:** JDK 17+, Android SDK (`ANDROID_HOME`), dan file `google-services.json` dari Firebase Console.

1. Letakkan `google-services.json` di `android-student/app/google-services.json`. *(File ini sudah masuk `.gitignore` dan tidak di-commit.)*
2. Masuk ke folder `android-student/` dan build APK:
   ```powershell
   cd android-student
   .\gradlew.bat assembleRelease
   ```
   Output APK tersedia di `android-student/app/build/outputs/apk/release/app-release.apk`.
3. **Merilis pembaruan (In-App Updater):**
   - Naikkan `versionCode` dan `versionName` di `android-student/app/build.gradle.kts`.
   - Build ulang `app-release.apk` menggunakan signing key yang sama.
   - Buat Release baru di GitHub dengan tag `vX.Y.Z` (mis. `v1.0.3`), lampirkan `app-release.apk`, biarkan **Release label → None**, lalu publikasikan.
   - Aplikasi di perangkat pengguna akan otomatis mendeteksi dan menawarkan pembaruan.
