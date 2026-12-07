# PROMPT PEMBUATAN APLIKASI MONITORING IOT KELEMBAPAN TANAH DAN KONTROL POMPA AIR BERBASIS ANDROID DENGAN FIREBASE REALTIME DATABASE

Bertindaklah sebagai seorang Android Developer, IoT Engineer, dan Software Architect yang berpengalaman dalam pengembangan aplikasi Android berbasis Kotlin, Jetpack Compose, ESP32, dan Firebase.

Buatlah aplikasi Android untuk monitoring kelembapan tanah dan pengendalian pompa air berbasis Internet of Things (IoT). Aplikasi digunakan untuk memantau kondisi tanah secara real-time, mengendalikan penyiraman tanaman, mengatur parameter sistem, serta melihat riwayat kelembapan tanah dan aktivitas pompa.

Aplikasi terhubung dengan perangkat ESP32 yang menggunakan sensor kelembapan tanah dan pompa air. Seluruh komunikasi data antara aplikasi Android dan ESP32 dilakukan melalui Firebase Realtime Database.

## 1. Teknologi yang digunakan

Gunakan teknologi berikut:

- Bahasa pemrograman Android: Kotlin.
- UI: Jetpack Compose dengan Material Design 3.
- Arsitektur aplikasi: MVVM (Model-View-ViewModel).
- Database: Firebase Realtime Database.
- Autentikasi: Firebase Authentication.
- Grafik: Library grafik yang kompatibel dengan Jetpack Compose.
- Komunikasi IoT: ESP32 menggunakan koneksi Wi-Fi dan Firebase Realtime Database.
- Asynchronous programming: Kotlin Coroutines dan Flow.
- Dependency injection: gunakan Hilt jika diperlukan.
- Navigasi: Navigation Compose.

Gunakan Gradle Kotlin DSL dan struktur proyek Android yang modern serta kompatibel dengan Android Studio.

Gunakan Firebase BoM untuk mengelola versi dependensi Firebase. Jangan menggunakan Firebase Realtime Database versi lama atau library yang sudah deprecated.

## 2. Fitur utama aplikasi

### A. Dashboard monitoring

Buat halaman dashboard sebagai halaman utama aplikasi.

Dashboard harus menampilkan:

1. Persentase kelembapan tanah secara real-time.
2. Indikator kondisi tanah: kering, cukup lembap, atau terlalu basah.
3. Status pompa air: ON atau OFF.
4. Status koneksi ESP32: online atau offline.
5. Mode penyiraman: otomatis atau manual.
6. Waktu pembaruan data terakhir.
7. Grafik perubahan kelembapan tanah.
8. Informasi aktivitas penyiraman terakhir.

Gunakan kartu informasi, indikator warna, dan grafik yang mudah dipahami.

Warna indikator kelembapan:
- Merah: tanah kering.
- Kuning: tanah cukup lembap.
- Hijau: tanah berada pada kondisi kelembapan yang diinginkan.

Gunakan desain yang modern, responsif, minimalis, dan nyaman digunakan pada perangkat Android.

### B. Monitoring kelembapan tanah

Aplikasi harus menerima data sensor kelembapan tanah dari ESP32 melalui Firebase Realtime Database.

Data ditampilkan secara real-time tanpa pengguna perlu melakukan refresh manual.

Fitur yang diperlukan:

- Menampilkan nilai kelembapan dalam persentase.
- Menampilkan nilai sensor ADC mentah untuk kebutuhan debugging.
- Menampilkan grafik kelembapan berdasarkan waktu.
- Menampilkan riwayat pembacaan sensor.
- Menampilkan waktu pembacaan sensor terakhir.
- Mendeteksi data sensor yang tidak valid.
- Menampilkan kondisi sensor ketika data tidak diperbarui.

Gunakan nilai persentase hasil kalibrasi sensor, bukan langsung menganggap nilai ADC sebagai persentase.

### C. Kontrol pompa air

Buat halaman kontrol pompa air dengan dua mode operasi.

**Mode otomatis**

Pompa dikendalikan secara otomatis berdasarkan nilai kelembapan tanah dan batas yang telah ditentukan.

Contoh aturan:
- Kelembapan kurang dari atau sama dengan 30%: pompa menyala.
- Kelembapan mencapai atau melebihi 60%: pompa mati.
- Kelembapan berada di antara kedua nilai tersebut: pompa mempertahankan status sebelumnya.

Gunakan mekanisme hysteresis agar pompa tidak terlalu sering menyala dan mati.

**Mode manual**

Pengguna dapat menyalakan atau mematikan pompa melalui aplikasi.

Ketika mode manual aktif, status pompa harus mengikuti perintah pengguna selama tidak ada kondisi proteksi yang mengharuskan pompa berhenti.

Tampilkan status perintah pompa dan status aktual pompa secara terpisah agar pengguna dapat mengetahui apakah perintah telah berhasil dijalankan oleh ESP32.

Tambahkan konfirmasi ketika pengguna ingin menyalakan atau mematikan pompa secara manual.

### D. Pengaturan sistem

Buat halaman pengaturan untuk mengubah parameter sistem.

Parameter yang dapat diatur:

- Batas kelembapan untuk menyalakan pompa.
- Batas kelembapan untuk mematikan pompa.
- Durasi maksimum pompa menyala.
- Interval pembacaan sensor.
- Mode operasi otomatis atau manual.

Sediakan tombol simpan dan validasi input.

Pastikan nilai batas kelembapan untuk menyalakan pompa lebih rendah daripada nilai batas untuk mematikan pompa.

Perubahan pengaturan harus dikirim ke Firebase Realtime Database dan diterima oleh ESP32.

### E. Grafik dan riwayat

Buat halaman riwayat yang menampilkan:

- Grafik kelembapan tanah.
- Waktu pembacaan sensor.
- Riwayat pompa menyala dan mati.
- Durasi setiap aktivitas penyiraman.
- Mode penyiraman yang digunakan.

Sediakan filter data berdasarkan:
- Hari ini.
- 7 hari terakhir.
- 30 hari terakhir.

Data harus diambil dari Firebase Realtime Database.

Gunakan pagination atau pembatasan jumlah data yang diambil agar aplikasi tetap ringan ketika jumlah data bertambah.

### F. Notifikasi dan peringatan

Buat sistem notifikasi untuk kondisi berikut:

- Kelembapan tanah terlalu rendah.
- Sensor tidak memberikan data.
- ESP32 kehilangan koneksi.
- Pompa gagal merespons perintah.
- Durasi pompa melebihi batas yang ditentukan.

Gunakan notifikasi lokal Android untuk versi awal.

Pastikan notifikasi tidak muncul berulang kali untuk kondisi yang sama. Tambahkan mekanisme pembatasan frekuensi notifikasi.

### G. Proteksi pompa

Tambahkan sistem proteksi untuk mencegah pompa bekerja secara berlebihan.

Aturan proteksi:

- Pompa harus berhenti ketika mencapai durasi maksimum.
- Pompa harus berhenti ketika sensor memberikan data tidak valid.
- Pompa tidak boleh menyala ketika perangkat tidak dapat memastikan kondisi sensor.
- Pengguna tidak boleh mengaktifkan pompa jika kondisi proteksi sedang aktif.
- Status proteksi harus ditampilkan pada aplikasi.

Logika proteksi harus dijalankan pada ESP32, bukan hanya di aplikasi Android.

## 3. Integrasi Firebase Realtime Database

Gunakan Firebase Realtime Database sebagai pusat komunikasi antara aplikasi Android dan ESP32.

Buat struktur database yang terorganisasi seperti berikut:

```json
{
  "devices": {
    "esp32_001": {
      "telemetry": {
        "soilMoisture": 32,
        "rawSensor": 2100,
        "pumpStatus": false,
        "lastUpdate": 0,
        "deviceOnline": true
      },
      "control": {
        "mode": "AUTO",
        "manualPumpCommand": false
      },
      "settings": {
        "dryThreshold": 30,
        "wetThreshold": 60,
        "maxPumpDuration": 30,
        "sensorInterval": 5
      },
      "status": {
        "protectionActive": false,
        "sensorValid": true,
        "lastPumpEvent": 0
      }
    }
  },
  "history": {
    "esp32_001": {
      "sensor": {},
      "pump": {}
    }
  }
}
```

Struktur tersebut merupakan rancangan awal dan boleh disesuaikan selama tetap konsisten antara aplikasi Android dan ESP32.

Gunakan timestamp Unix dalam milidetik untuk data riwayat.

Implementasikan listener Firebase Realtime Database agar perubahan data dari ESP32 langsung ditampilkan pada aplikasi.

Ketentuan integrasi:

1. Aplikasi membaca data sensor dari node telemetry.
2. Aplikasi mengirim perintah pompa melalui node control.
3. Aplikasi menyimpan pengaturan sistem pada node settings.
4. ESP32 membaca perintah dan pengaturan dari Firebase.
5. ESP32 mengirim status pompa aktual dan status perangkat ke Firebase.
6. Data sensor dan aktivitas pompa disimpan dalam node history.
7. Aplikasi menampilkan status koneksi berdasarkan heartbeat atau waktu pembaruan terakhir.
8. Gunakan ServerValue.TIMESTAMP atau mekanisme timestamp yang sesuai untuk mencatat waktu perubahan data.
9. Gunakan Firebase Realtime Database Rules untuk membatasi akses pengguna.
10. Jangan menyimpan Firebase Admin SDK credentials atau private key di aplikasi Android maupun firmware ESP32.

Untuk mendeteksi perangkat offline, jangan hanya mengandalkan nilai boolean deviceOnline. Gunakan heartbeat atau timestamp pembaruan terakhir dengan batas waktu tertentu.

Untuk komunikasi perintah, implementasikan mekanisme command acknowledgment agar aplikasi dapat mengetahui apakah ESP32 telah menerima dan menjalankan perintah.

Jangan menganggap perintah berhasil hanya karena nilai database berhasil ditulis.

## 4. Integrasi dengan ESP32

Buat rancangan komunikasi yang kompatibel dengan ESP32 menggunakan sensor kelembapan tanah analog dan pompa air yang dikendalikan melalui relay atau MOSFET.

ESP32 harus menjalankan tugas berikut:

- Membaca nilai sensor kelembapan tanah.
- Mengubah nilai ADC menjadi persentase berdasarkan hasil kalibrasi.
- Mengirim data sensor ke Firebase.
- Membaca mode operasi dan pengaturan dari Firebase.
- Menjalankan penyiraman otomatis berdasarkan ambang kelembapan.
- Menjalankan perintah pompa manual.
- Mengirim status pompa aktual ke Firebase.
- Mengirim heartbeat untuk mendeteksi koneksi perangkat.
- Menyimpan riwayat penyiraman.
- Menjalankan proteksi pompa secara lokal.
- Menangani koneksi internet terputus dengan aman.

Jangan membuat pompa menyala hanya berdasarkan nilai perintah dari Firebase tanpa melakukan pemeriksaan kondisi sensor dan sistem proteksi.

Pastikan ESP32 tidak bergantung pada aplikasi Android agar sistem otomatis tetap berjalan.

## 5. Autentikasi dan keamanan

Buat halaman login menggunakan Firebase Authentication.

Sediakan autentikasi email dan password.

Fitur:
- Login.
- Logout.
- Validasi input.
- Menampilkan pesan kesalahan autentikasi.
- Menjaga sesi login pengguna.

Gunakan Firebase Realtime Database Security Rules untuk mengatur hak akses.

Untuk versi awal, cukup gunakan satu jenis pengguna, yaitu pemilik atau administrator sistem.

Pastikan pengguna yang belum login tidak dapat membaca atau mengubah data perangkat.

Jangan menggunakan aturan database yang memberikan akses baca dan tulis kepada semua pengguna.

## 6. Desain antarmuka

Gunakan Material Design 3 dengan tema warna:

- Merah sebagai warna utama.
- Putih sebagai warna latar.
- Abu-abu untuk elemen sekunder.
- Hijau untuk status normal.
- Kuning untuk peringatan.
- Merah untuk kondisi bahaya.

Buat navigasi bawah dengan menu:

1. Dashboard.
2. Kontrol.
3. Riwayat.
4. Pengaturan.

Tambahkan halaman login sebelum pengguna dapat mengakses dashboard.

Pastikan seluruh halaman memiliki tampilan konsisten, mendukung dark mode jika memungkinkan, dan nyaman digunakan pada layar smartphone.

## 7. Struktur proyek

Gunakan struktur proyek yang rapi dengan pemisahan tanggung jawab.

Contoh struktur:

```text
app/
└── src/main/java/
    └── com/example/soilmonitor/
        ├── data/
        │   ├── model/
        │   ├── repository/
        │   └── firebase/
        ├── domain/
        │   └── usecase/
        ├── presentation/
        │   ├── login/
        │   ├── dashboard/
        │   ├── control/
        │   ├── history/
        │   └── settings/
        ├── navigation/
        ├── ui/
        └── MainActivity.kt
```

Pisahkan model data, repository Firebase, ViewModel, dan komponen UI.

Gunakan StateFlow atau Flow untuk mengelola perubahan data real-time.

Hindari menempatkan seluruh kode aplikasi dalam satu file.

## 8. Hasil yang harus diberikan

Buat aplikasi secara bertahap dan berikan hasil yang benar-benar dapat digunakan, bukan hanya contoh UI.

Hasil yang diminta:

1. Penjelasan arsitektur aplikasi.
2. Struktur folder proyek.
3. Konfigurasi Gradle dan dependensi.
4. Konfigurasi Firebase Realtime Database.
5. Struktur database JSON.
6. Firebase Security Rules.
7. Model data Kotlin.
8. Repository untuk membaca dan menulis data Firebase.
9. ViewModel untuk setiap halaman.
10. Implementasi seluruh halaman Jetpack Compose.
11. Navigasi aplikasi.
12. Implementasi autentikasi.
13. Integrasi kontrol pompa dan monitoring real-time.
14. Contoh kode ESP32 yang kompatibel dengan struktur Firebase.
15. Panduan konfigurasi Firebase dan ESP32.
16. Panduan menjalankan aplikasi di Android Studio.
17. Skenario pengujian untuk monitoring, kontrol pompa, dan koneksi perangkat.

Berikan kode secara lengkap dan konsisten. Jangan menggunakan pseudocode atau fungsi yang belum diimplementasikan pada bagian yang diminta sebagai hasil akhir.

Jika ada konfigurasi yang memerlukan informasi dari pengguna, seperti Firebase Project ID, URL Realtime Database, atau pin sensor ESP32, gunakan placeholder yang jelas dan jelaskan bagian yang harus disesuaikan.

Mulailah dengan menjelaskan arsitektur dan struktur database, kemudian implementasikan aplikasi secara bertahap. Pastikan setiap bagian dapat dikompilasi dan terintegrasi dengan bagian lainnya.