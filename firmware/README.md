# Firmware ESP8266 — IOT Manager

Sketch: [`IOT_Manager_ESP8266.ino`](IOT_Manager_ESP8266/IOT_Manager_ESP8266.ino)

Firmware ini adalah versi **ESP8266** dari proyek IOT Manager. Logika yang sama
dengan versi ESP32 (otomatis/manual, hysteresis, heartbeat, proteksi, command
acknowledgement), tetapi memakai ADC 10-bit dan pin ESP8266.

## 1. Library & board package (Arduino IDE)

| Library / package | Versi | Penulis |
|---|---|---|
| **esp8266** (Boards Manager) | 3.x (terbaru) | ESP8266 Community |
| Firebase Arduino Client Library for ESP8266 and ESP32 | 4.x (mis. 4.4.17) | Mobizt |
| ArduinoJson | 7.x | Benoit Blanchon |

Board yang dipakai:

- **NodeMCU 1.0 (ESP-12E Module)**, atau
- **LOLIN(WEMOS) D1 R2 & mini**.

> Pastikan memilih library **“Firebase Arduino Client Library for ESP8266 and
> ESP32”** (header `Firebase_ESP_Client.h`). Jangan memakai
> `Firebase_ESP32_Client` (khusus ESP32) atau `Firebase_ESP8266_Client`
> (header `FirebaseESP8266.h`) karena kode ini memakai API
> `Firebase_ESP_Client.h`.

## 2. Wiring default

| Komponen | Pin ESP8266 | Catatan |
|---|---|---|
| Soil moisture sensor AO | **A0** | ADC 10-bit (0–1023) |
| Soil moisture sensor VCC | **3V3** | kapasitif lebih stabil di 3.3 V |
| Soil moisture sensor GND | **GND** | |
| Relay IN / MOSFET gate | **D1 / GPIO5** | default active LOW |
| Relay VCC | 5 V (modul relay) atau 3.3 V sesuai modul | |
| Relay GND | **GND** | |
| Pompa | Kontak relay / MOSFET + catu daya terpisah | jangan memberi daya pompa dari ESP8266 |

Ubah pin di firmware bila berbeda:

```cpp
#define SOIL_PIN        A0
#define RELAY_PIN       5       // D1 = GPIO5
#define RELAY_ACTIVE_LOW true
```

> Relay modul sering aktif LOW. Jika pompa menyala saat GPIO HIGH, ubah
> `RELAY_ACTIVE_LOW` menjadi `false`.
>
> Hindari GPIO0, GPIO2, GPIO15 (pin boot) untuk relay. D1/GPIO5 aman.

### Penting: tegangan A0

- **NodeMCU / Wemos D1 mini**: A0 sudah memakai pembagi tegangan di board,
  menerima **0–3.3 V**.
- **Modul ESP-12 / ESP-01 polos**: A0 hanya menerima **0–1.0 V**. Gunakan
  pembagi tegangan (mis. 220 kΩ + 100 kΩ) sebelum masuk ke A0.
- Jangan memberi tegangan lebih dari batas board; ADC ESP8266 bisa rusak.

## 3. Kalibrasi sensor

ADC ESP8266 adalah **10-bit**, sehingga nilai mentah berkisar **0–1023**
(berbeda dari ESP32 yang 12-bit/0–4095).

1. Buka Serial Monitor **115200**.
2. Lihat nilai `raw` pada log `[SOIL]`.
3. Catat nilai ADC saat sensor **di udara kering** → `ADC_DRY`
   (biasanya lebih besar, sekitar 600–850).
4. Catat nilai ADC saat sensor **dicelup air** → `ADC_WET`
   (biasanya lebih kecil, sekitar 250–450).
5. Isi konstanta:

```cpp
#define ADC_DRY 800
#define ADC_WET 350
```

Persentase dihitung:

```text
moisture = (ADC_DRY - raw) / (ADC_DRY - ADC_WET) × 100
```

Nilai di-clamp 0–100. ADC di luar `SENSOR_MIN_VALID_ADC` /
`SENSOR_MAX_VALID_ADC` dianggap tidak valid (kabel lepas / sensor rusak).

> Nilai default `800` / `350` hanya perkiraan. Wajib dikalibrasi untuk sensor
> dan catu daya yang Anda pakai.

## 4. Konfigurasi Firebase

Isi nilai berikut:

```cpp
#define WIFI_SSID       "..."
#define WIFI_PASSWORD   "..."
#define API_KEY         "Web API Key Firebase"
#define USER_EMAIL      "admin@contoh.com"
#define USER_PASSWORD   "..."
#define DATABASE_URL    "https://<project>-default-rtdb.<region>.firebasedatabase.app"
#define DEVICE_ID       "esp8266_001"
```

Gunakan user Firebase Authentication yang sama dengan aplikasi Android. Jangan
menaruh Admin SDK private key di firmware.

`DEVICE_ID` harus sama dengan `AppConstants.DEVICE_ID` di aplikasi Android.
Untuk region `asia-southeast1`, format URL:

```text
https://<project-id>-default-rtdb.asia-southeast1.firebasedatabase.app
```

### Migrasi data dari versi ESP32

Versi ini memakai node baru `devices/esp8266_001` (sebelumnya `esp32_001`).
Data lama tidak otomatis terbaca. Jika ingin mempertahankan pengaturan, salin
node berikut di Firebase Console:

```text
/devices/esp32_001/settings  ->  /devices/esp8266_001/settings
```

History lama tetap tersimpan di `/history/esp32_001`; aplikasi akan membaca
`/history/esp8266_001` setelah perangkat baru mengirim data.

## 5. Perilaku firmware

- **Sensor interval** dari `settings/sensorInterval` (2–3600 detik).
- **Heartbeat** setiap 5 detik: node `telemetry` ditulis lengkap dalam **satu
  request JSON** (lebih ringan untuk ESP8266). Aplikasi tetap menghitung online
  dari `lastUpdate`.
- **Otomatis** (hysteresis):
  - moisture ≤ `dryThreshold` → pompa ON
  - moisture ≥ `wetThreshold` → pompa OFF
  - di antaranya → status sebelumnya dipertahankan
- **Manual**: mengikuti `manualPumpCommand` selama tidak ada proteksi.
- **Proteksi**:
  - sensor invalid → pompa OFF, `protectionReason=SENSOR_INVALID`;
  - durasi ≥ `maxPumpDuration` → pompa OFF, latch `MAX_DURATION` selama 5 menit
    (perhitungan cooldown aman terhadap rollover `millis()`);
  - command manual saat proteksi → `commandAck.success=false`.
- **Command ack** memakai UUID dari aplikasi; firmware menulis `id`, `success`,
  `executedAt`, `message`, dan mengubah `command.status` menjadi `DONE` /
  `REJECTED`.
- **Anti re-eksekusi saat reboot**: command lama yang sudah `DONE`/`REJECTED`
  tidak dijalankan ulang ketika ESP8266 restart.
- **Wi-Fi/Firebase terputus**: otomatis lokal tetap berjalan, heartbeat berhenti
  (aplikasi mendeteksi offline), perintah manual baru tidak diproses sampai
  koneksi pulih. Pompa tetap dibatasi durasi maksimum.
- **NTP**: dibutuhkan untuk timestamp history. Jika NTP gagal, history tidak
  ditulis; kontrol tetap berjalan.
- **History sensor** ditulis tiap 60 detik (`SENSOR_HISTORY_INTERVAL_MS`), history
  pompa setiap perubahan status.

## 6. Upload & verifikasi

1. Pilih board **NodeMCU 1.0 (ESP-12E Module)** atau
   **LOLIN(WEMOS) D1 R2 & mini**.
2. Pilih port COM yang benar. Jika board tidak terdeteksi, pasang driver
   **CP2102** atau **CH340** sesuai chip USB-serial di board.
3. Upload. Jika gagal, coba turunkan **Upload Speed** ke `115200`.
4. Buka Serial Monitor **115200**. Contoh log sehat:

```text
[WiFi] Connected, IP: 192.168.1.20
[NTP] Synchronising OK
[Firebase] Authenticated and ready.
[SOIL] raw=654 moisture=32.4% valid=yes protection=none heap=31240
[CMD] 2f3a... -> ON
[PUMP] ON (MANUAL_COMMAND)
```

5. Di Firebase Console, node berikut harus terisi:
   - `devices/esp8266_001/telemetry`
   - `devices/esp8266_001/status`
   - `history/esp8266_001/sensor`
6. Di aplikasi Android, status berubah menjadi **Online**.

## 7. Troubleshooting

| Gejala | Penyebab umum | Solusi |
|---|---|---|
| `auth error` | email/password/API key salah | cek user Auth dan Web API Key |
| `permission denied` | rules belum deploy / user belum login | deploy rules, cek `auth != null` |
| Database URL error | region/URL salah | salin URL dari Firebase Console |
| Sensor selalu 0/100% | kalibrasi terbalik | tukar `ADC_DRY`/`ADC_WET` |
| Sensor invalid terus | kabel AO lepas / pin salah | cek A0 dan GND |
| Nilai ADC mentok 1023 | tegangan A0 melebihi batas / sensor 5 V | pakai 3.3 V dan pembagi tegangan bila perlu |
| Pompa terbalik | relay active LOW/HIGH | ubah `RELAY_ACTIVE_LOW` |
| Aplikasi selalu offline | heartbeat tidak tertulis | cek koneksi dan `lastUpdate` |
| History kosong | NTP gagal atau timestamp 0 | pastikan akses internet/UDP NTP |
| Compile error library | memakai library ESP32 / versi lama | pakai Firebase Arduino Client Library 4.x + ArduinoJson 7.x |
| Board tidak terdeteksi | driver USB-serial belum terpasang | pasang driver CP2102/CH340 |
| Upload gagal / reset terus | upload speed terlalu tinggi | turunkan ke 115200 |
| Heap menurun / restart | payload/buffer terlalu besar | pastikan `setBSSLBufferSize(4096, 1024)` dan `setResponseSize(2048)` |

## 8. Catatan keamanan produksi

- Gunakan user khusus perangkat dengan hak terbatas (atau custom claims) bila
  jumlah perangkat bertambah.
- Batasi akses rules ke admin tertentu.
- Jangan menuliskan kredensial di repositori publik; gunakan file konfigurasi
  lokal yang tidak di-commit.
- Library legacy memakai TLS/BearSSL. Untuk produksi, pertimbangkan certificate
  pinning/CA root sesuai dukungan library.
