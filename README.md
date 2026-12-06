# DRIVE AI — Smart Automotive Cockpit, Launcher & MONYET AI

**DRIVE AI** adalah launcher dan kokpit kendaraan pintar berbasis **Android Native Kotlin + Jetpack Compose** dengan arsitektur **MVVM + Room + DataStore**, **Smart DJ**, **Smart Car Automation**, dan asisten suara bahasa Indonesia **MONYET AI** (`"Hey Monyet"`).

---

## Fitur Utama Aplikasi
1. **Default Car Launcher & Zero-Scroll Cockpit**: Tata letak 3 kolom adaptif untuk tablet/head unit 11" landscape maupun ponsel, lengkap dengan App Manager dan penyematan aplikasi favorit.
2. **Smart DJ & Universal Music Engine**: Rekomendasi musik berbasis waktu, cuaca nyata (Open-Meteo), mood, dan riwayat putar/skip yang dipelajari secara lokal di Room, terintegrasi dengan YouTube Music / Spotify / pemutar media aktif melalui Android `MediaSession`.
3. **MONYET AI Voice Assistant (`"Hey Monyet"`)**: Deteksi wake word lokal melalui Foreground Service yang transparan, Push-to-Talk, pengenalan ucapan bahasa Indonesia, penalaran Gemini (Firebase AI Logic + App Check), kontrol aplikasi multi-perintah, dan Text-to-Speech.
4. **Smart Car Automation V5**:
   - 7 **Smart Car Mode** yang dapat dikustomisasi (`Daily Drive`, `Long Journey`, `Night Drive`, `Rainy Drive`, `Relax Drive`, `Focus Drive`, `Parking Mode`).
   - **Bluetooth Automation Engine** untuk mengenali profil Bluetooth kendaraan terdaftar dan keluar ke mode standar secara aman saat terputus.
   - **IF–THEN Automation Rule Engine** dengan prioritas, kondisi waktu, cooldown anti-loop, dan riwayat eksekusi.
   - **Navigation Center** (peluncur resmi Google Maps, Waze, dan aplikasi `geo:`) & **Journey Manager**.
5. **Download Center & GitHub Releases Update Checker**: Pembaruan aplikasi langsung dari GitHub Releases (`Settings -> About DRIVE AI -> Updates & Downloads`) dengan pilihan saluran **STABLE** atau **BETA** serta verifikasi **SHA-256**.

---

## Cara Menghubungkan Repository GitHub & Merilis APK Pertama
> **Catatan:** Jangan menyimpan keystore atau Personal Access Token di dalam repository GitHub.

1. **Hubungkan proyek ke repository GitHub Anda:**
   ```bash
   git init
   git remote add origin https://github.com/egisbahricha-commits/Launcher-mobil.git
   git add .
   git commit -m "DRIVE AI V5 + GitHub Release Distribution"
   git push -u origin main
   ```
   *(Jika repository sudah memiliki riwayat commit, cukup tambahkan remote atau pull tanpa menimpa commit yang sudah ada.)*

2. **Signing Keystore & GitHub Actions Secrets:**
   - Untuk APK **Production Release** (`assembleRelease`), simpan upload keystore ber-alias `upload` ke **GitHub Repository → Settings → Secrets and variables → Actions**:
     - `ANDROID_KEYSTORE_BASE64`: isi Base64 file `.jks`
     - `ANDROID_STORE_PASSWORD`: password keystore
     - `ANDROID_KEY_PASSWORD`: password key alias `upload`
   - Jika ketiga secret belum diisi, workflow otomatis menyiapkan `debug.keystore` sementara pada runner (dari `debug.keystore.base64` atau `keytool`) agar APK tetap dapat dibangun, diuji, dan dirilis. Untuk pembaruan OTA tanpa mismatch tanda tangan di masa depan, disarankan mengisi ketiga Secrets upload keystore di atas.

3. **Terbitkan Release APK Otomatis:**
   - Setiap **push ke branch `main`** yang lolos pemeriksaan dan pengujian otomatis menerbitkan GitHub Release `v1.0.<nomor-run>` (`DRIVE-AI-v1.0.<nomor-run>.apk`) secara langsung.
   - Untuk versi khusus, buat tag SemVer dan push ke GitHub (`git tag v1.1.0 && git push origin v1.1.0`) atau jalankan manual melalui tab **Actions → DRIVE AI Android Release → Run workflow** (pilih versi & saluran `STABLE` atau `BETA`).
   - Workflow `.github/workflows/android-release.yml` akan menjalankan compile check, unit test, build `DRIVE-AI-vX.Y.Z.apk`, menghasilkan file `.sha256`, mengunggah artifact, dan menerbitkan halaman GitHub Release **hanya jika semua langkah berhasil**.

---

## Cara Mengunduh & Memasang APK
1. Buka halaman resmi rilis repository di browser atau lewat menu aplikasi:
   `https://github.com/egisbahricha-commits/Launcher-mobil/releases`
   *(Pastikan visibilitas repository sudah **Public** jika ingin APK dapat diunduh langsung oleh fitur **Updates & Downloads** tanpa login GitHub.)*
2. Unduh aset `DRIVE-AI-vX.Y.Z.apk` (atau ketuk `[CHECK FOR UPDATES]` → `[DOWNLOAD LATEST APK]` di dalam aplikasi).
3. Jika diminta oleh Android, berikan izin **Install unknown apps** untuk aplikasi DRIVE AI.
4. Konfirmasi pemasangan melalui **Android Package Installer** resmi.
5. **Penting mengenai pembaruan data:** Pembaruan APK mempertahankan seluruh database Room dan preferensi DataStore pengguna selama APK ditandatangani dengan keystore yang sama. Jika signature berbeda, Android dapat menolak pemasangan pembaruan.

---

## Cara Mengatur DRIVE AI sebagai Default Launcher
1. Tekan tombol **Home** di tablet/head unit/ponsel, atau buka **Settings → Default apps → Home app**.
2. Pilih **Monyet AI (DRIVE AI)** dan tetapkan sebagai **Always / Selalu**.

---

## Persyaratan Android
- **Minimum:** Android 7.0 Nougat (API 24)
- **Target / Kompilasi:** Android 16 (API 36)
- **Perangkat Disarankan:** Tablet / Head Unit Android 11" Landscape maupun Smartphone Android.

---

## Informasi Keamanan, Privasi & Izin
- **Integritas Unduhan:** `GitHubUpdateManager` hanya menerima URL HTTPS dari domain GitHub resmi (`api.github.com`, `github.com`, `*.githubusercontent.com`) dan wajib memverifikasi kecocokan **SHA-256** sebelum membuka Package Installer.
- **Tanpa Instalasi Diam-Diam:** Pemasangan APK selalu melalui Android Package Installer resmi dengan persetujuan eksplisit pengguna.
- **Izin Runtime Minimum:**
  - `INTERNET` & `ACCESS_NETWORK_STATE`: Memeriksa rilis GitHub, cuaca Open-Meteo, dan AI.
  - `REQUEST_INSTALL_PACKAGES`: Hanya dipakai saat pengguna menekan instalasi pembaruan APK yang telah diunduh.
  - `RECORD_AUDIO` & `POST_NOTIFICATIONS`: Hanya saat fitur suara MONYET AI / notifikasi unduhan diaktifkan pengguna.
  - `BLUETOOTH_CONNECT` & `ACCESS_COARSE_LOCATION`: Opsional untuk deteksi Car Mode Bluetooth dan cuaca lokasi.

---

## Riwayat Versi
Lihat detail lengkap perubahan tiap rilis pada [`CHANGELOG.md`](CHANGELOG.md).
