# Project Summary - Ketuk Project MAP

**Terakhir diperbarui:** 2026-12-07 (Tahap 6 Final Polish UAS — Auto-Link Penjaga Lintas-Perangkat, Unit Tests 14/14 PASS, & Verifikasi 3 APK Siap Demo Video)

---

## 1. Gambaran Proyek dan Peran Pengguna

**Ketuk** adalah aplikasi Android pemantau aktivitas harian orang tua (Oma/Opa) untuk keluarga dengan dukungan tetangga terdekat (Penjaga).

### Tiga Peran Pengguna:
1. **Wali (Keluarga):** Memantau status harian Oma/Opa, mengelola Circle Keluarga, melihat riwayat aktivitas & lokasi, serta menindaklanjuti eskalasi peringatan.
2. **Penjaga (Tetangga Terdekat):** Menerima permintaan ketuk pintu (eskalasi L3) saat Oma/Opa tidak merespons, memeriksa kondisi di rumah Oma/Opa, dan melaporkan hasilnya.
3. **Oma/Opa (Lansia yang Dipantau):** Melakukan pairing lewat QR Wali, menyetujui izin pemantauan, menggunakan tampilan Mode Pasif berhuruf besar, dan merespons sapaan L1 (`"Oma baik-baik saja?"`).

---

## 2. Tech Stack & Konfigurasi Build Variant (`demo` vs `full`)

### Platform & Versi Aktual (`app/build.gradle.kts` & `gradle/libs.versions.toml`)
- **Bahasa & Build:** Kotlin `2.2.10`, AGP `9.4.1`, KSP `2.3.6`, Compose BOM `2026.02.01`
- **Offline-First & Background:** Room `2.8.5`, DataStore Preferences `1.3.0`, WorkManager `2.12.0`
- **Native QR & Camera (Flavor `full`):** ZXing Core `3.5.4`, CameraX `1.7.0`, ML Kit Barcode Scanning `17.3.0`
- **Native GPS & Maps (Flavor `full`):** Google Play Services Location `21.4.0`, OSMDroid `6.1.20` (offline tile cache)
- **Backend (Flavor `full`):** Supabase Kotlin SDK BOM `3.2.6` (`auth-kt`, `postgrest-kt`, `compose-auth`), Ktor Client Android `3.3.1`
- **SDK:** `minSdk = 26`, `compileSdk = 37`, `targetSdk = 37`
- **Package Name:** `com.chat.ketukprojectmap` (variant `demo`: `com.chat.ketukprojectmap.demo`)

### Pemisahan Product Flavors (`flavorDimensions += "mode"`)
1. **`demo` (Khusus Pengumpulan UTS IF570L):**
   - `applicationIdSuffix = ".demo"`, `versionNameSuffix = "-demo"`
   - `buildConfigField("boolean", "DEMO_MODE", "true")`
   - `buildConfigField("String", "SUPABASE_URL", "\"\"")` (dan seluruh anon key / OAuth ID dikosongkan agar aman dari kebocoran kredensial)
   - Berjalan **100% offline in-memory** menggunakan `FakeAuthRepository` dan `DummyData` tanpa menginisialisasi `SupabaseProvider.client`.
2. **`full` (Khusus Kelanjutan UAS / Project Akhir):**
   - `buildConfigField("boolean", "DEMO_MODE", "false")`
   - Tetap menggunakan `SupabaseAuthRepository` (Supabase Auth, Postgrest `profiles`, verifikasi OTP email 6 digit, dan Google Sign-In native via `ComposeAuth`).

---

## 3. Arsitektur MVVM & Struktur Package

```
com.chat.ketukprojectmap/
├── KetukApplication.kt                 # (BARU Tahap 2 UAS) Application entry point + start NetworkMonitor & Periodic Sync
├── MainActivity.kt
├── data/
│   ├── KetukAppContainer.kt            # (BARU Tahap 2 UAS) Manual DI container singleton Room/DataStore/Sync/Repository
│   ├── dummy/
│   │   ├── DummyModels.kt              # Data class Elder, CircleMember, Guardian, ActivityItem, dll.
│   │   └── DummyData.kt                # Data terpusat sesuai Figma 01-05 & 3 Akun Demo
│   ├── local/                          # (BARU Tahap 1 UAS) Lapisan Offline-First Room & DataStore
│   │   ├── SyncStatus.kt               # Konstanta SYNCED / PENDING_CREATE / PENDING_UPDATE / PENDING_DELETE
│   │   ├── KetukDatabase.kt            # Singleton RoomDatabase (7 tabel)
│   │   ├── UserPreferencesDataStore.kt # Jetpack DataStore Preferences (sesi, elder aktif, tema, sync)
│   │   ├── entity/KetukEntities.kt     # 7 Room @Entity (client UUID, syncStatus, updatedAt, isDeleted)
│   │   └── dao/KetukDaos.kt            # 7 Room @Dao Full CRUD + pending sync & observePendingCount
│   ├── model/                          # Model data Home & Lokasi
│   │   ├── HomeSampleData.kt
│   │   └── LokasiSampleData.kt
│   ├── nativehelper/                   # (BARU Tahap 5 UAS) Helper fitur native perangkat
│   │   ├── LocationHelper.kt           # FusedLocationProviderClient + Geocoder
│   │   ├── BatteryHelper.kt            # BatteryManager pembacaan baterai nyata
│   │   ├── KetukNotificationHelper.kt  # Channel & Local Notifications Android 13+ safe
│   │   ├── NativeIntentHelper.kt       # Intent geo: peta & tel: dialer
│   │   └── OmaHeartbeatWorker.kt       # Periodic WorkManager (15m) baterai/GPS Oma
│   ├── remote/
│   │   ├── SupabaseProvider.kt         # Lazy SupabaseClient (hanya diakses saat DEMO_MODE == false)
│   │   ├── KetukRemoteDataSource.kt    # (BARU Tahap 2 UAS) Wrapper Postgrest 8 tabel + idempotent upsert
│   │   └── dto/KetukDtos.kt            # (BARU Tahap 1 UAS) 8 DTO @Serializable + Entity <-> DTO mappers
│   ├── sync/                           # (BARU Tahap 2 UAS) Mesin Auto-Sync Offline-First
│   │   ├── NetworkMonitor.kt           # ConnectivityManager.NetworkCallback + auto-trigger reconnect sync
│   │   ├── SyncScheduler.kt            # WorkManager OneTime & Periodic (15m) connected sync scheduler
│   │   ├── KetukSyncManager.kt         # Push FK-ordered + Pull Last-Write-Wins + reactive SyncUiState
│   │   └── KetukSyncWorker.kt          # CoroutineWorker latar belakang
│   └── repository/
│       ├── AuthRepository.kt           # Interface + factory tunggal via BuildConfig.DEMO_MODE
│       ├── SupabaseAuthRepository.kt   # Pembungkus kode Supabase Auth asli (100% utuh)
│       ├── FakeAuthRepository.kt       # Autentikasi in-memory (delay 800ms) untuk 3 akun demo
│       └── KetukRepository.kt          # (BARU Tahap 2 UAS) Full CRUD Offline-First Repository
├── navigation/
│   ├── KetukNavHost.kt                 # NavHost lengkap dengan route Setup Wali & detail_alert/{itemId}
│   └── Routes.kt                       # Konstanta route + helper homeRouteForRole & setupRouteForRole
└── ui/
    ├── components/
    │   ├── AuthComponents.kt
    │   ├── KetukButton.kt
    │   ├── KetukSecondaryButton.kt
    │   ├── KetukTextField.kt
    │   ├── StatusChip.kt
    │   ├── SyncStatusIndicator.kt      # (BARU Tahap 2 UAS) SyncStatusBadge 5 state Light/Dark
    │   ├── QrBitmapGenerator.kt        # (BARU Tahap 4 UAS) Generator QR ZXing + parser payload
    │   └── KetukOsmMap.kt              # (BARU Tahap 5 UAS) Peta interaktif OSMDroid + controller + cache lokal
    ├── screens/
    │   ├── splash/SplashScreen.kt
    │   ├── onboarding/ (OnboardingScreen.kt, OnboardingViewModel.kt)
    │   ├── login/ (LoginScreen.kt, LoginViewModel.kt)
    │   ├── register/ (RegisterScreen.kt, RegisterViewModel.kt)
    │   ├── verification/ (VerificationScreen.kt, VerificationViewModel.kt)
    │   ├── role/ (RoleSelectScreen.kt, RoleSelectViewModel.kt)
    │   ├── walisetup/WaliSetupScreens.kt   # (BARU Tahap 2) DetailOmaOpa, CircleKeluarga, QrWali+Loading, PilihPenjaga
    │   ├── detail/DetailAlertScreen.kt     # (BARU Tahap 2) Layar Detail Alert / Aktivitas (M8) dengan argumen itemId
    │   ├── home/ (HomeScreen.kt, HomeViewModel.kt)
    │   ├── riwayat/ (RiwayatScreen.kt, RiwayatViewModel.kt)
    │   ├── lokasi/ (LokasiScreen.kt, LokasiViewModel.kt)
    │   ├── notifikasi/NotifikasiScreen.kt
    │   └── profile/ (ProfileScreen.kt, ProfileViewModel.kt)
    └── theme/
        ├── Color.kt
        ├── Shape.kt                        # (BARU Tahap 2) KetukShapes kustom Material 3
        ├── Theme.kt                        # (DIUBAH Tahap 2) Light & Dark ColorScheme + KetukShapes
        └── Type.kt
```

---

## 4. Status Implementasi Layar (M1–M10)

| Kode | Layar | Peran | Status | Catatan |
|---|---|---|---|---|
| M1 | Splash & Onboarding (4 hal.) | Umum | ✅ Selesai | Mengecek sesi via `AuthRepository` |
| M2 | Login, Register, OTP | Umum | ✅ Selesai | Login punya hint 3 akun demo (`DEMO_MODE`), OTP 4 digit (`demo`) / 6 digit (`full`) |
| M3 | Pilih Peran ("Siapa kamu?") | Umum | ✅ Selesai | Navigasi peran Wali (`detail_oma_opa`), Oma (`scan_qr`), Penjaga (`guardian_home`) |
| Setup 1–4 | Detail Oma/Opa, Circle, QR Wali, Pilih Penjaga | Wali | ✅ Selesai | Sesuai `02. Initial Phase Wali.png` (validasi umur 40–120, Radio Button `Ibu Imas`) |
| M6 | Beranda Wali | Wali | ✅ Selesai | Header `"Halo, Nanda"`, tab `rememberSaveable`, panah demo, klik ke `DetailAlertScreen` |
| M7 | Riwayat Aktivitas | Wali | ✅ Selesai | `LazyColumn` 8 item `DummyData` + 4 filter chip + klik item ke `DetailAlertScreen(itemId)` |
| M8 | Detail Alert (`detail_alert/{itemId}`) | Wali | ✅ Selesai | Menerima `itemId`, status reaktif, & 3 tombol aksi dengan Snackbar mockup |
| M9 | Lokasi Oma Diyas, Notifikasi, & Profil Wali | Wali | ✅ Selesai | Foto `penjaga_lintang`, umur `67`, `NotifikasiScreen` 5 item, switch tema & tombol `Keluar` |
| M4 | Pindai QR, Loading Pairing, Persetujuan & Izin | Oma/Opa | ✅ Selesai | Sesuai `03. Initial Phase oma.png` (viewport kamera, reticle, laser animasi, izin, privasi) |
| M5 | Mode Pasif Oma/Opa + Dialog Sapa L1 | Oma/Opa | ✅ Selesai | Sesuai `flowchart.png` (Hero Oma, dialog Sapa L1, switch tema, panah demo, & `Keluar`) |
| M10 | Beranda, Lokasi, Riwayat Lokasi, Profil Penjaga | Penjaga | ✅ Selesai (Tahap 4) | Sesuai `05. Core Phase Penjaga.png` & `flowchart.png` (3 tab + Riwayat Lokasi 7 hari) |

---

## 5. Status Pemenuhan 7 Kriteria Rubrik UTS IF570L

| # | Kriteria Rubrik UTS | Bobot | Status Saat Ini | Catatan Progress |
|---|---|---|---|---|
| 1 | **Screen Implementation (>= 5 Jenis Layar)** | 15 Poin | ✅ **Selesai (100% - 19 Layar)** | Sudah memiliki **List Screen** (`RiwayatScreen`, `GuardianLocationHistoryScreen`), **Detail Screen** (`DetailAlertScreen(itemId)` dengan pemetaan ID langsung), **Form/Input Screen** (`DetailOmaOpaScreen`, `LoginScreen`, `RegisterScreen`, `VerificationScreen`), **Native-Feature Mockup** (`QrWaliScreen`, `ScanQrScreen`, `LokasiScreen`, `GuardianLokasiScreen`), dan **Free Choice** (`Splash`, `Onboarding`, `RoleSelect`, `CircleKeluarga`, `PilihPenjaga`, `HomeScreen`, `OmaPassiveScreen`, `GuardianHomeScreen`, `NotifikasiScreen`, `ProfileScreen`, `GuardianProfileScreen`). |
| 2 | **UI Theming (Material 3 Custom Theme)** | 15 Poin | ✅ **Selesai (100%)** | `Color.kt`, `Type.kt` (`InterFont`), `Shape.kt` (`KetukShapes`), dan `Theme.kt` (`KetukLightColorScheme` + `KetukDarkColorScheme` + `KetukTheme.colors`) aktif penuh dengan switch mode gelap tersimpan di SharedPreferences (`ketuk_prefs`). |
| 3 | **State Management** | 15 Poin | ✅ **Selesai (100%)** | 10 ViewModel dengan StateFlow read-only + `rememberSaveable` pada form Login/Register, dialog logout, status notifikasi dibaca, penambahan anggota circle, dan banner status Penjaga (aman saat rotasi layar). |
| 4 | **Navigation + Argument Passing** | 15 Poin | ✅ **Selesai (100%)** | `KetukNavHost.kt` mengirim dan mengonsumsi argumen `detail_alert/{itemId}` serta `verification?email={email}`, helper terpusat `homeRouteForRole` & `setupRouteForRole`, dan pengelolaan `popUpTo(0, inclusive = true)` yang bersih saat logout. |
| 5 | **Form Input & Validation** | 15 Poin | ✅ **Selesai (100%)** | `LoginScreen`, `RegisterScreen`, `VerificationScreen`, dan `DetailOmaOpaScreen` menggunakan `KeyboardType` tepat, validasi live (email format, digit filter + .take(13) HP, rentang umur 40-120), pesan error merah, dan pemblokiran submit sampai valid. |
| 6 | **Dummy Data Implementation** | 15 Poin | ✅ **Selesai (100%)** | Paket `data/dummy/` (`DummyModels.kt` & `DummyData.kt`) terhubung penuh ke seluruh layar Wali, Oma/Opa, dan Penjaga. Varian `demo` 100% terisolasi tanpa Supabase/jaringan. |
| 7 | **Deliverables (`README.txt` & APK Demo)** | 10 Poin | 🟡 **Siap Finalisasi** | Build `assembleDemoDebug`, `assembleDemoRelease`, dan `assembleFullDebug` sukses; `lintDemoRelease` 0 error; APK demo siap instal; tinggal pembuatan `README.txt` di root project. |

---

## 6. Daftar TODO & Tahap Berikutnya
- **Tahap 4 (Selesai):** Implementasi alur Penjaga (`GuardianHomeScreen` 3 tab: Beranda dengan banner interaktif, Lokasi dengan kontrol peta & `GuardianLocationHistoryScreen` 7 hari, serta `GuardianProfileScreen`).
- **Tahap Audit & Perbaikan (Selesai):** Pembersihan `ic_launcher` di `mipmap-anydpi`, pemetaan ID aktivitas Beranda Wali, form live validation, `rememberSaveable` state preservation, dan proteksi fully-qualified `BuildConfig`.
- **Tahap 1 UAS (Selesai):** Housekeeping repo, migrasi 8 tabel Supabase + 23 index + RLS `TO authenticated`, Room Database (KSP) + DataStore + WorkManager dependency, serta Remote DTO & bidirectional mappers (`supabase/migrations/`).
- **Tahap 2 UAS (Selesai):** `KetukRemoteDataSource` (8 tabel), mesin auto-sync (`NetworkMonitor`, `SyncScheduler`, `KetukSyncManager`, `KetukSyncWorker`), `KetukRepository` Full CRUD offline-first, `KetukAppContainer`/`KetukApplication`, dan komponen `SyncStatusBadge`.
- **Tahap 3 UAS (Selesai):** Sesi offline startup di `SplashScreen`/`KetukNavHost`, sinkronisasi profil auth ke DataStore/Room, serta integrasi penuh Setup Wali (`DetailOmaOpa`, `CircleKeluarga`, `PilihPenjaga`) dan Core Wali (`Home`, `Riwayat`, `DetailAlert`, `Notifikasi`, `Profile`) ke `KetukRepository` + `SyncStatusBadge`.
- **Tahap 4 UAS (Selesai):** Fitur Native QR Pairing nyata (`QrBitmapGenerator` ZXing `3.5.4`, `QrWaliScreen` polling 3 detik + `Intent.ACTION_SEND` & `ClipboardManager`, `OmaViewModel` + `ScanQrScreen` CameraX `1.7.0` + ML Kit `17.3.0` + runtime permission `CAMERA` & manual fallback).
- **Tahap 5 UAS (Selesai):** Fitur Native #2 (`play-services-location:21.4.0`, `osmdroid-android:6.1.20`, `LocationHelper`, `BatteryHelper`, `KetukNotificationHelper`, `NativeIntentHelper`, `OmaHeartbeatWorker`, `KetukOsmMap`) serta integrasi end-to-end Offline-First pada `OmaPermissionsScreen`, `OmaPassiveScreen`, `LokasiScreen`, `GuardianHomeScreen`, `GuardianLokasiScreen`, `GuardianLocationHistoryScreen`, dan `GuardianProfileScreen`.
- **Tahap 6 UAS (Selesai):** Migrasi auto-link Penjaga lintas-perangkat (`guardians.email` + trigger `user_id` di Supabase, Room DB v2, Empty State Penjaga + `"Segarkan Data"`), sapu bersih sisa mockup/fallback (`DetailAlertScreen`, `LoginScreen`), 14 unit test (`KetukMapperAndSyncTest`, `AuthAndValidationTest`, `ExampleUnitTest`) + perbaikan `ExampleInstrumentedTest`, serta verifikasi build `assembleDemoDebug`, `assembleFullDebug`, dan `assembleFullRelease` (0 error).

