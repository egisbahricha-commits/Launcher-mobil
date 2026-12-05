# Riwayat Versi & Kebijakan Versioning DRIVE AI

DRIVE AI menerapkan **Semantic Versioning (`MAJOR.MINOR.PATCH`)**:
- **Major (`X.0.0`)**: Perubahan arsitektur besar atau generasi baru kokpit.
- **Minor (`1.X.0`)**: Penambahan fitur baru yang kompatibel ke belakang.
- **Patch (`1.0.X`)**: Perbaikan bug, penyesuaian performa, atau pembaruan keamanan.

Untuk rilis percobaan (`BETA`), gunakan akhiran pra-rilis seperti `v1.1.0-beta.1`.

---

## v1.0.0 (Version Code: 10000 / Lokal Default: 1) — Initial Public Baseline
- **Nama Versi:** DRIVE AI v1.0.0
- **Version Name:** `1.0.0`
- **Tanggal Rilis:** Mengikuti tanggal pembuatan tag rilis di GitHub Releases
- **Kompatibilitas Android:** Android 7.0 Nougat (API 24) hingga Android 16 (API 36), adaptif untuk Tablet 11" Landscape & Smartphone.
- **Fitur Baru:**
  - Kokpit Otomotif & Default Launcher (Zero-Scroll Dashboard + App Manager).
  - Universal Music Engine + Smart DJ V5 + Pembelajaran Preferensi (Room Database).
  - MONYET AI V4/V5 Voice Assistant dengan Wake Word lokal `"Hey Monyet"`, Push-to-Talk, dan Gemini Brain (Firebase AI Logic).
  - Smart Car Automation V5 (7 Smart Car Mode, Bluetooth Automation Engine, Rule Engine IF–THEN, Navigation Center, Journey Manager).
  - GitHub Release Download Center & Update Checker (`Settings -> About DRIVE AI -> Updates & Downloads`) dengan pilihan saluran `STABLE` / `BETA` dan verifikasi integritas SHA-256.
- **Perbaikan Bug:**
  - Menyatukan tema kokpit VIOLET/AMBER/TEAL/HIGH_CONTRAST dan tombol cepat `Parking Mode` di HUD atas.
  - Memastikan validasi URL & SHA-256 sebelum meluncurkan Android Package Installer.
