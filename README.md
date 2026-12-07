# IOT Manager — Monitoring Kelembapan Tanah & Kontrol Pompa Air

Aplikasi Android (Kotlin + Jetpack Compose + Material 3) untuk memantau kelembapan
tanah dan mengendalikan pompa air melalui ESP8266 dan Firebase Realtime Database.
Firmware ESP8266 disertakan dan menjalankan seluruh logika proteksi secara lokal.

> **Penting:** file `app/google-services.json` saat ini berisi konfigurasi
> placeholder. Ganti dengan file dari Firebase Console Anda sebelum menjalankan
> aplikasi. Lihat [Konfigurasi Firebase](#4-konfigurasi-firebase).

---

## 1. Arsitektur aplikasi

Aplikasi memakai **MVVM + repository + unidirectional data flow**.

```text
┌──────────────────────────────────────────────────────────────┐
│                     Jetpack Compose UI                        │
│  Login · Dashboard · Kontrol · Riwayat · Pengaturan          │
└──────────────────────────────┬───────────────────────────────┘
                               │ StateFlow / collectAsStateWithLifecycle
┌──────────────────────────────▼───────────────────────────────┐
│                        ViewModel                              │
│  AuthViewModel · DashboardViewModel · ControlViewModel       │
│  HistoryViewModel · SettingsViewModel                        │
└──────────────────────────────┬───────────────────────────────┘
                               │ Flow<DeviceSnapshot> / suspend
┌──────────────────────────────▼───────────────────────────────┐
│                    Repository (interface)                     │
│  AuthRepository · DeviceRepository                            │
│  Implementasi: FirebaseAuthRepository,                        │
│                FirebaseDeviceRepository                      │
└──────────────────────────────┬───────────────────────────────┘
                               │ ValueEventListener / Task.await()
┌──────────────────────────────▼───────────────────────────────┐
│              Firebase Authentication + Realtime DB            │
└──────────────────────────────┬───────────────────────────────┘
                               │ HTTPS / WebSocket
┌──────────────────────────────▼───────────────────────────────┐
│                  ESP8266 + sensor + relay                      │
│  Otomatis/manual, hysteresis, proteksi, heartbeat, ack        │
└──────────────────────────────────────────────────────────────┘
```

Prinsip penting:

- **Realtime**: setiap node dibungkus `callbackFlow` + `ValueEventListener`,
  sehingga UI berubah tanpa refresh manual.
- **Command acknowledgement**: aplikasi tidak menganggap perintah berhasil
  hanya karena penulisan database berhasil. Aplikasi menunggu `commandAck`
  dengan `id` yang sama, lalu memverifikasi `telemetry.pumpStatus` aktual.
- **Sumber kebenaran adalah ESP8266**: logika otomatis, hysteresis, durasi
  maksimum, dan validitas sensor dijalankan di firmware. Aplikasi hanya
  mengirim perintah dan menampilkan status.
- **Dependency injection manual**: `AppContainer` + `AppViewModelFactory`.
  Ini menghindari code generation (Hilt/KSP) dan tetap mempertahankan
  constructor injection serta testability. Hilt dapat ditambahkan tanpa
  mengubah ViewModel/screen.
- **Grafik**: line chart dibuat dengan Compose `Canvas` (tanpa dependency
  chart tambahan) agar ringan, responsif, dan otomatis mengikuti light/dark
  theme.

### Alur perintah manual

```text
Pengguna menekan "Nyalakan"
        │
        ▼
Tulis mode=MANUAL, manualPumpCommand=true,
command={id, pumpOn=true, issuedAt, status=PENDING}
        │
        ▼
ESP8266 membaca control → validasi sensor/proteksi
        │
        ├── ditolak → commandAck={id, success=false, message}
        │
        └── diterima → relay ON
                       commandAck={id, success=true}
                       command.status=DONE
                       telemetry.pumpStatus=true
        │
        ▼
Aplikasi menunggu ack id yang sama (timeout 10 s),
lalu menunggu telemetry.pumpStatus sesuai target (timeout 4 s).
Jika tidak sesuai → tampilkan pesan gagal + notifikasi.
```

---

## 2. Struktur folder proyek

```text
IOT_Manager/
├── app/
│   ├── google-services.json                  # PLACEHOLDER — ganti
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── res/
│       │   ├── drawable/ic_notification.xml
│       │   ├── values/strings.xml
│       │   └── values/themes.xml
│       └── java/com/unival/iotmanager/
│           ├── IotApplication.kt
│           ├── MainActivity.kt
│           ├── di/
│           │   └── AppContainer.kt
│           ├── data/
│           │   ├── firebase/
│           │   │   ├── FirebaseAuthRepository.kt
│           │   │   ├── FirebaseDeviceRepository.kt
│           │   │   ├── FirebaseExt.kt
│           │   │   └── FirebasePaths.kt
│           │   ├── model/
│           │   │   ├── AuthUser.kt
│           │   │   ├── ControlState.kt
│           │   │   ├── DeviceSettings.kt
│           │   │   ├── DeviceSnapshot.kt
│           │   │   ├── DeviceStatus.kt
│           │   │   ├── DeviceTelemetry.kt
│           │   │   ├── HistoryData.kt
│           │   │   ├── HistoryRange.kt
│           │   │   └── PumpMode.kt
│           │   └── repository/
│           │       ├── AuthRepository.kt
│           │       └── DeviceRepository.kt
│           ├── domain/
│           │   ├── model/
│           │   │   ├── ConnectionStatus.kt
│           │   │   ├── PumpCommandResult.kt
│           │   │   └── SoilCondition.kt
│           │   └── usecase/
│           │       └── AlertEngine.kt
│           ├── navigation/
│           │   ├── IotApp.kt
│           │   ├── MainScaffold.kt
│           │   └── Routes.kt
│           ├── notifications/
│           │   └── NotificationHelper.kt
│           ├── presentation/
│           │   ├── AppViewModelFactory.kt
│           │   ├── control/
│           │   ├── dashboard/
│           │   ├── history/
│           │   ├── login/
│           │   └── settings/
│           ├── ui/
│           │   ├── components/
│           │   │   ├── MoistureChart.kt
│           │   │   ├── MoistureGauge.kt
│           │   │   └── StatusComponents.kt
│           │   └── theme/
│           │       ├── Color.kt
│           │       ├── Theme.kt
│           │       └── Type.kt
│           └── util/
│               ├── AppConstants.kt
│               └── TimeUtils.kt
├── firebase/
│   └── database.rules.json
├── firmware/
│   ├── IOT_Manager_ESP8266/IOT_Manager_ESP8266.ino
│   └── README.md
├── gradle/libs.versions.toml
├── settings.gradle.kts
├── build.gradle.kts
└── README.md
```

---

## 3. Konfigurasi Gradle & dependensi

Versi utama (lihat `gradle/libs.versions.toml`):

| Komponen | Versi | Catatan |
|---|---|---|
| Android Gradle Plugin | 9.1.1 | built-in Kotlin |
| Kotlin / Compose compiler plugin | 2.4.21 | AGP 9 memakai KGP built-in |
| Gradle | 9.3.1 | wrapper proyek |
| Compose BOM | 2026.06.01 | Compose UI 1.11.4, Material3 1.4.0 |
| Navigation Compose | 2.9.8 | |
| Lifecycle | 2.10.0 | ViewModel + runtime compose |
| Firebase BoM | 35.2.0 | auth + database (bukan KTX deprecated) |
| Coroutines | 1.10.2 | termasuk `play-services` untuk `Task.await()` |
| compileSdk / targetSdk | 36.1 / 36 | minSdk 24, Java 17 |

Catatan:

- AGP 9 memiliki **built-in Kotlin**, sehingga plugin
  `org.jetbrains.kotlin.android` tidak dipakai. Compose tetap membutuhkan
  `org.jetbrains.kotlin.plugin.compose`.
- Firebase KTX (`firebase-auth-ktx`, `firebase-database-ktx`) sudah deprecated;
  proyek memakai `firebase-auth` + `firebase-database` dan
  `kotlinx-coroutines-play-services` untuk `await()`.
- `settings.gradle.kts` menambahkan mirror Maven Central resmi karena beberapa
  jaringan (termasuk sandbox pengembangan ini) memblokir Maven Central langsung.
  Mirror tidak mengubah artefak, hanya rute unduhan. Anda dapat menghapusnya
  jika jaringan normal.

---

## 4. Konfigurasi Firebase

### 4.1 Membuat proyek

1. Buka [Firebase Console](https://console.firebase.google.com/), buat proyek.
2. Tambahkan aplikasi Android dengan package **`com.unival.iotmanager`**.
3. Unduh `google-services.json` dan **ganti** file placeholder di
   `app/google-services.json`.
4. Aktifkan **Realtime Database** (bukan Firestore), pilih region (misalnya
   `asia-southeast1`).
5. Aktifkan **Authentication → Sign-in method → Email/Password**.
6. Tambahkan satu user admin (email + password) pada tab Users.
7. Salin **Web API Key** (Project settings → General → Web API Key) dan
   **Database URL** untuk firmware ESP8266.

### 4.2 Placeholder yang harus diganti

| Lokasi | Placeholder | Keterangan |
|---|---|---|
| `app/google-services.json` | seluruh isi file | unduh dari Firebase Console |
| `firmware/IOT_Manager_ESP8266/IOT_Manager_ESP8266.ino` | `WIFI_SSID`, `WIFI_PASSWORD` | kredensial Wi-Fi |
| firmware | `API_KEY` | Web API Key Firebase |
| firmware | `USER_EMAIL`, `USER_PASSWORD` | user Firebase Auth |
| firmware | `DATABASE_URL` | URL Realtime Database |
| `AppConstants.kt` + firmware | `esp8266_001` | ID perangkat, harus sama |
| firmware | `ADC_DRY`, `ADC_WET` | hasil kalibrasi sensor |
| firmware | `SOIL_PIN`, `RELAY_PIN`, `RELAY_ACTIVE_LOW` | wiring |

### 4.3 Deploy Security Rules

```bash
firebase login
firebase init database           # pilih project, gunakan file rules yang ada
firebase deploy --only database
```

Atau salin isi `firebase/database.rules.json` ke tab **Rules** di Firebase
Console, lalu Publish.

Rules yang dipakai:

- Semua node `devices` dan `history` hanya dapat dibaca/ditulis oleh pengguna
  yang **sudah login** (`auth != null`).
- Tidak ada akses publik.
- Validasi tipe dan rentang nilai untuk kelembapan, threshold, mode, durasi,
  interval, dan event pompa.
- Index `timestamp` pada history agar query `orderByChild("timestamp")` cepat
  dan tidak ditolak.

Untuk produksi dengan beberapa admin, tambahkan node `admins/{uid} = true` dan
ganti aturan root menjadi:

```json
".read": "auth != null && root.child('admins').child(auth.uid).val() === true",
".write": "auth != null && root.child('admins').child(auth.uid).val() === true"
```

---

## 5. Struktur database JSON

```json
{
  "devices": {
    "esp8266_001": {
      "telemetry": {
        "soilMoisture": 32.4,
        "rawSensor": 654,
        "pumpStatus": false,
        "lastUpdate": 1765000000000,
        "deviceOnline": true,
        "sensorValid": true,
        "protectionActive": false
      },
      "control": {
        "mode": "AUTO",
        "manualPumpCommand": false,
        "command": {
          "id": "8f14e45f-ea3b-4f1c-9b6a-command",
          "pumpOn": true,
          "action": "PUMP_ON",
          "issuedAt": 1765000001234,
          "status": "DONE"
        },
        "commandAck": {
          "id": "8f14e45f-ea3b-4f1c-9b6a-command",
          "success": true,
          "executedAt": 1765000002345,
          "message": "OK"
        }
      },
      "settings": {
        "dryThreshold": 30,
        "wetThreshold": 60,
        "maxPumpDuration": 30,
        "sensorInterval": 5
      },
      "status": {
        "protectionActive": false,
        "protectionReason": "",
        "sensorValid": true,
        "lastPumpEvent": 1765000002345,
        "pumpOnSince": 0
      }
    }
  },
  "history": {
    "esp8266_001": {
      "sensor": {
        "t_1765000000000": {
          "timestamp": 1765000000000,
          "soilMoisture": 32.4,
          "rawSensor": 654
        }
      },
      "pump": {
        "p_1765000002345": {
          "timestamp": 1765000002345,
          "event": "OFF",
          "mode": "AUTO",
          "durationSeconds": 95,
          "reason": "AUTO_WET"
        }
      }
    }
  }
}
```

Catatan:

- Timestamp memakai **Unix millisecond**.
- `lastUpdate` diperbarui heartbeat setiap 5 detik. Aplikasi menghitung offline
  dari selisih waktu (15 detik), **bukan** dari `deviceOnline`.
- History memakai key berprefix `t_`/`p_` agar tidak dianggap array oleh
  Firebase.
- Firmware menulis sampel history sensor tiap 60 detik untuk membatasi ukuran
  data; aktivitas pompa selalu ditulis saat berubah. Ubah
  `SENSOR_HISTORY_INTERVAL_MS` bila perlu.

---

## 6. Firebase Security Rules

File lengkap: [`firebase/database.rules.json`](firebase/database.rules.json).

Ringkasan:

```json
{
  "rules": {
    ".read": "auth != null",
    ".write": "auth != null",
    "devices": {
      "$deviceId": {
        "settings": {
          "dryThreshold": { ".validate": "newData.isNumber() && newData.val() >= 0 && newData.val() <= 100" },
          "wetThreshold": { ".validate": "newData.isNumber() && newData.val() >= 0 && newData.val() <= 100" },
          "maxPumpDuration": { ".validate": "newData.isNumber() && newData.val() >= 1 && newData.val() <= 120" },
          "sensorInterval": { ".validate": "newData.isNumber() && newData.val() >= 2 && newData.val() <= 3600" }
        }
      }
    },
    "history": {
      "$deviceId": {
        "sensor": { ".indexOn": ["timestamp"] },
        "pump": { ".indexOn": ["timestamp"] }
      }
    }
  }
}
```

---

## 7. Model data Kotlin

Terletak di `data/model` dan `domain/model`:

| Model | Fungsi |
|---|---|
| `DeviceTelemetry` | nilai sensor terkalibrasi, ADC mentah, status pompa, heartbeat |
| `ControlState`, `PumpCommand`, `CommandAck` | mode, perintah manual, acknowledgement |
| `DeviceSettings` | threshold kering/basah, durasi maksimum, interval sensor |
| `DeviceStatus` | proteksi, validitas sensor, event pompa terakhir |
| `DeviceSnapshot` | gabungan realtime seluruh node |
| `SensorReading`, `PumpEvent`, `HistoryData` | data history |
| `HistoryRange` | filter Hari Ini / 7 / 30 hari |
| `SoilCondition` | Kering / Ideal / Terlalu Basah |
| `ConnectionStatus` | Online / Offline / Menunggu Data |
| `PumpCommandResult` | hasil command: success/rejected/error/timeout |
| `ProtectionState` | state proteksi untuk UI |

Nilai persentase kelembapan **bukan** ADC mentah. Firmware melakukan kalibrasi
`(ADC_DRY - raw) / (ADC_DRY - ADC_WET) * 100`, lalu aplikasi menampilkan nilai
persentase tersebut beserta ADC mentah untuk debugging.

---

## 8. Repository Firebase

`FirebaseDeviceRepository` menyediakan:

- `observeDevice(deviceId)` → `Flow<DeviceSnapshot>` hasil `combine` telemetry,
  control, settings, dan status.
- `observeHistory(deviceId, range, limit)` → query `orderByChild("timestamp")`,
  `startAt`, `limitToLast(300)`.
- `setMode(...)`.
- `sendPumpCommand(...)` → tulis command, tunggu ack (10 s), verifikasi status
  pompa aktual (4 s).
- `updateSettings(...)`.

`FirebaseAuthRepository` menyediakan `Flow<AuthUser?>`, login, logout. Sesi
dipertahankan otomatis oleh Firebase Authentication.

---

## 9. ViewModel

| ViewModel | Tanggung jawab |
|---|---|
| `AuthViewModel` | sesi login, validasi form, pesan error Firebase |
| `DashboardViewModel` | combine snapshot + history + ticker detik, evaluasi alert |
| `ControlViewModel` | mode, command manual, feedback, proteksi |
| `HistoryViewModel` | filter periode + query history realtime |
| `SettingsViewModel` | form, validasi, simpan ke Firebase |

Semua memakai `StateFlow` dan `SharingStarted.WhileSubscribed(5_000)`.

---

## 10. Halaman Jetpack Compose

| Halaman | File | Isi |
|---|---|---|
| Login | `presentation/login/LoginScreen.kt` | email/password, show password, error |
| Dashboard | `presentation/dashboard/DashboardScreen.kt` | gauge, kondisi, pompa, koneksi, mode, grafik, aktivitas terakhir |
| Kontrol | `presentation/control/ControlScreen.kt` | mode auto/manual, tombol ON/OFF + konfirmasi, status perintah vs aktual, proteksi |
| Riwayat | `presentation/history/HistoryScreen.kt` | filter, grafik, event pompa, pembacaan sensor, pagination limit |
| Pengaturan | `presentation/settings/SettingsScreen.kt` | threshold, durasi, interval, mode, validasi, simpan |

Komponen reusable: `MoistureGauge`, `MoistureLineChart`, `StatusPill`,
`InfoRow`, `ErrorBanner`, `EmptyState`.

Warna status:

- Merah: tanah kering / bahaya.
- Kuning: terlalu basah / peringatan.
- Hijau: kondisi ideal / normal.
- Abu-abu: belum ada data / offline.

Dark mode mengikuti sistem.

---

## 11. Navigasi

- `IotApp` adalah auth gate: `Loading → Splash`, `LoggedOut → Login`,
  `LoggedIn → MainScaffold`.
- `MainScaffold` memakai `NavigationBar` 4 tab + `NavHost`:
  `dashboard`, `control`, `history`, `settings`.
- State tab disimpan dengan `saveState`/`restoreState`.

---

## 12. Autentikasi

- Firebase Authentication email/password.
- Validasi email, password minimal 6 karakter.
- Pesan error dipetakan dari `FirebaseAuthException` (wrong password, user not
  found, network, too many requests, dll).
- Logout tersedia di Dashboard.
- Sesi otomatis dipulihkan; user yang belum login tidak dapat mengakses data
  karena rules menolak `auth == null`.

---

## 13. Integrasi kontrol pompa & monitoring realtime

- Dashboard dan Kontrol memakai listener realtime; tidak ada refresh manual.
- Ticker 1 detik memperbarui status offline dan waktu relatif.
- Perintah manual:

  1. UI meminta konfirmasi (`AlertDialog`).
  2. Repository menulis `mode=MANUAL`, `manualPumpCommand`, dan objek `command`
     dengan UUID.
  3. Aplikasi menunggu `commandAck.id == command.id` (10 detik).
  4. Jika ack sukses, aplikasi menunggu `telemetry.pumpStatus == target`
     (4 detik).
  5. Jika gagal/timeout, UI menampilkan pesan dan `AlertEngine` mengirim
     notifikasi lokal.

- Saat proteksi aktif, tombol manual dinonaktifkan dan status proteksi
  ditampilkan di Dashboard + Kontrol.
- Hysteresis otomatis (di ESP8266): nyala saat `≤ dryThreshold`, mati saat
  `≥ wetThreshold`, mempertahankan status di antaranya.

---

## 14. Firmware ESP8266

File: [`firmware/IOT_Manager_ESP8266/IOT_Manager_ESP8266.ino`](firmware/IOT_Manager_ESP8266/IOT_Manager_ESP8266.ino)

Board yang dipakai: **NodeMCU 1.0 (ESP-12E)** atau **LOLIN(WEMOS) D1 mini**.
Wiring default: sensor AO → **A0**, relay IN → **D1/GPIO5**.

Fitur firmware:

- Membaca sensor analog **10-bit** ESP8266 (0–1023, 10 sampel dirata-rata).
- Kalibrasi ADC → persentase.
- Menjalankan otomatis/manual, hysteresis, heartbeat.
- Menulis telemetry, status, history sensor dan pompa.
- Menjalankan proteksi lokal:
  - sensor tidak valid → pompa OFF + proteksi;
  - durasi maksimum → pompa OFF + latch cooldown 5 menit;
  - perintah manual ditolak saat proteksi;
  - pompa tidak pernah dinyalakan hanya karena perintah Firebase tanpa
    memeriksa sensor/proteksi.
- Tetap menjalankan otomatis lokal saat Wi-Fi/Firebase terputus (perintah
  manual baru jelas tidak bisa diterima).
- Command acknowledgement per UUID, dan command lama tidak dieksekusi ulang
  setelah ESP8266 reboot.
- Heartbeat menulis node `telemetry` lengkap dalam satu request JSON agar lebih
  ringan di heap ESP8266.

Detail wiring, kalibrasi, dan library ada di
[`firmware/README.md`](firmware/README.md).

---

## 15. Panduan konfigurasi Firebase & ESP8266 (ringkas)

1. Selesaikan langkah pada bagian 4.
2. Isi `google-services.json` asli.
3. Deploy rules.
4. Buat user admin.
5. Isi placeholder firmware (Wi-Fi, API key, email/password, database URL).
6. Kalibrasi `ADC_DRY` / `ADC_WET`.
7. Upload firmware, buka Serial Monitor 115200.
8. Pastikan node `devices/esp8266_001/telemetry` terisi dan `lastUpdate` terus
   berubah.
9. Login aplikasi dengan user yang sama.

ESP8266 tidak menyimpan Admin SDK credential/private key. Ia login sebagai user
biasa melalui Firebase Authentication, sama seperti aplikasi.

---

## 16. Menjalankan aplikasi di Android Studio

Prasyarat:

- Android Studio dengan JDK 21.
- Android SDK Platform **36.1** (compileSdk proyek).
- Koneksi internet untuk mengunduh dependensi.
- Perangkat/emulator Android 7.0+ (minSdk 24).

Langkah:

1. Buka folder proyek di Android Studio.
2. Ganti `app/google-services.json` dengan file asli.
3. Tunggu Gradle Sync.
4. Jalankan konfigurasi `app` pada emulator/perangkat.
5. Izinkan notifikasi (Android 13+).
6. Login dengan akun Firebase.

Build dari terminal:

```bash
./gradlew :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

Catatan memori: proyek ini diuji pada mesin 6 GB dengan Android Studio terbuka,
sehingga `gradle.properties` memakai heap 1 GB, metaspace 512 MB, satu worker,
dan Kotlin in-process. Di mesin dengan RAM lebih besar Anda dapat menaikkan
`org.gradle.jvmargs` menjadi `-Xmx4096m` dan menghapus
`kotlin.compiler.execution.strategy=in-process`.

---

## 17. Skenario pengujian

### A. Autentikasi

| No | Skenario | Hasil yang diharapkan |
|---|---|---|
| A1 | Login email/password valid | masuk Dashboard |
| A2 | Password salah | pesan "Password salah" / kredensial tidak valid |
| A3 | Email tidak valid | validasi lokal menolak |
| A4 | Tutup & buka aplikasi | sesi tetap login |
| A5 | Logout | kembali ke Login; listener data berhenti |
| A6 | Baca database tanpa login (REST) | `401/permission denied` |

### B. Monitoring realtime

| No | Skenario | Hasil |
|---|---|---|
| B1 | Ubah `telemetry.soilMoisture` di Console | gauge + grafik berubah tanpa refresh |
| B2 | `lastUpdate` tidak berubah > 15 s | status Offline, notifikasi (sekali per cooldown) |
| B3 | `sensorValid=false` | indikator tidak valid, pompa terkunci |
| B4 | `rawSensor` berubah | nilai ADC debug berubah |
| B5 | History ditambah | grafik/riwayat bertambah realtime |

### C. Kontrol pompa

| No | Skenario | Hasil |
|---|---|---|
| C1 | Mode AUTO, moisture 25% | pompa ON |
| C2 | Mode AUTO, moisture 65% | pompa OFF |
| C3 | Mode AUTO, moisture 45% | status pompa tidak berubah (hysteresis) |
| C4 | Manual ON + konfirmasi | command ditulis, ack diterima, `pumpStatus=true` |
| C5 | Manual OFF | relay OFF, durasi tercatat di history |
| C6 | Proteksi aktif | tombol manual disabled; command ditolak |
| C7 | ESP8266 dimatikan | command timeout 10 s, snackbar + notifikasi |
| C8 | Ack sukses tetapi relay tidak berubah | pesan "status pompa aktual masih …" |
| C9 | Durasi maksimum tercapai | pompa OFF, proteksi MAX_DURATION, notifikasi |

### D. Pengaturan

| No | Skenario | Hasil |
|---|---|---|
| D1 | dry=70, wet=60 | validasi menolak (harus dry < wet) |
| D2 | dry=101 / interval=1 / durasi=0 | validasi menolak |
| D3 | Simpan nilai valid | node settings berubah, ESP8266 memakai nilai baru ≤ 30 s |
| D4 | Ganti mode | node control/mode berubah |
| D5 | Offline | pesan error, data lama tidak hilang |

### E. Riwayat & grafik

| No | Skenario | Hasil |
|---|---|---|
| E1 | Filter Hari Ini / 7 / 30 hari | query berubah, grafik + list terfilter |
| E2 | Data > 300 | hanya 300 terakhir dimuat (limit) |
| E3 | Belum ada data | empty state, bukan crash |
| E4 | Event pompa ON/OFF | durasi + mode tampil |

### F. Notifikasi

| No | Skenario | Hasil |
|---|---|---|
| F1 | Kelembapan < batas | notifikasi lokal |
| F2 | Kondisi sama < 5 menit | tidak spam (cooldown) |
| F3 | Sensor invalid | notifikasi + status proteksi |
| F4 | Perintah timeout | notifikasi "pompa tidak merespons" |
| F5 | Izin notifikasi ditolak | aplikasi tetap berjalan tanpa crash |

### G. Keamanan & ketahanan

| No | Skenario | Hasil |
|---|---|---|
| G1 | Cabut Wi-Fi ESP8266 | otomatis lokal tetap jalan, app mendeteksi offline |
| G2 | Cabut sensor | pompa OFF, proteksi SENSOR_INVALID |
| G3 | Relay/aktuator gagal | status aktual tetap dilaporkan; app tidak mengklaim sukses |
| G4 | Restart ESP8266 | relay OFF saat boot, heartbeat pulih |

---

## 18. Batasan versi awal & catatan produksi

- Notifikasi lokal dievaluasi saat aplikasi hidup. Untuk monitoring latar
  belakang penuh, pindahkan `AlertEngine` ke `WorkManager` atau foreground
  service (misalnya dengan Firebase Cloud Messaging).
- History dibatasi 300 baris per query di aplikasi. Untuk penyimpanan jangka
  panjang, tambahkan retensi/cleanup (Cloud Functions atau cron ESP8266).
- Library Firebase legacy memakai TLS/BearSSL. Untuk produksi, pertimbangkan
  certificate pinning/CA root sesuai dukungan library.
- Ganti aturan `auth != null` menjadi allowlist admin untuk produksi.
- Samakan ID perangkat `esp8266_001` di aplikasi dan firmware, atau tambahkan
  pemilih perangkat di versi berikutnya.
- Pastikan NTP ESP8266 berhasil sinkron; tanpa waktu valid history tidak ditulis.

---

## 19. Checklist hasil yang diminta prompt

| # | Hasil | Lokasi |
|---|---|---|
| 1 | Penjelasan arsitektur | README §1 |
| 2 | Struktur folder | README §2 |
| 3 | Gradle & dependensi | `app/build.gradle.kts`, `gradle/libs.versions.toml` |
| 4 | Konfigurasi Firebase | README §4 |
| 5 | Struktur JSON | README §5 |
| 6 | Security Rules | `firebase/database.rules.json` |
| 7 | Model Kotlin | `data/model`, `domain/model` |
| 8 | Repository | `data/repository`, `data/firebase` |
| 9 | ViewModel | `presentation/*/*ViewModel.kt` |
| 10 | Semua halaman Compose | `presentation/**/ *Screen.kt` |
| 11 | Navigasi | `navigation/` |
| 12 | Autentikasi | `FirebaseAuthRepository`, `AuthViewModel`, `LoginScreen` |
| 13 | Kontrol & monitoring realtime | `FirebaseDeviceRepository`, `ControlViewModel`, screens |
| 14 | Contoh kode ESP8266 | `firmware/IOT_Manager_ESP8266/` |
| 15 | Panduan Firebase & ESP8266 | README §4, §14, §15; `firmware/README.md` |
| 16 | Panduan Android Studio | README §16 |
| 17 | Skenario pengujian | README §17 |
