# Jejak Ibadah 🕌

**Catat langkahmu, jaga konsistensimu.**  
Aplikasi asisten ibadah harian berbasis Android yang ringan, bersih, dan mendukung mode *offline-first* dengan opsi pencadangan akun *cloud*. Menggabungkan jadwal salat akurat, pengingat azan, arah kiblat, bacaan dzikir, dan pelacak kebiasaan ibadah (*streak*) yang ramah serta menjaga privasi pengguna.

> **Mata Kuliah:** Pengembangan Aplikasi Mobile  
> **Program Studi:** Teknik Informatika – UIN Sunan Gunung Djati Bandung  
> **Repositori:** [github.com/AdiSatriaPermana/Jejak-Ibadah](https://github.com/AdiSatriaPermana/Jejak-Ibadah.git)

---

## ✨ Fitur Utama (Versi 1.0)

* **Jadwal Salat & Pengingat Azan:** Perhitungan waktu salat lokal (*offline*) menggunakan metode Kemenag RI, hitung mundur waktu salat berikutnya, serta alarm azan tepat waktu (*Exact Alarm*).
* **Pelacak Ibadah & Streak Ramah:** Pencatatan ibadah harian (*Tepat waktu*, *Terlambat*, atau *Jeda hari ini*), perhitungan *streak* per jenis ibadah, *Streak Freeze*, dan *heatmap* bulanan tanpa elemen kompetisi/penghakiman.
* **Dzikir & Tasbih Digital:** Kumpulan dzikir pagi, petang, setelah salat, dan doa harian lengkap dengan teks Arab, latin, terjemahan, serta rujukan sumber terverifikasi.
* **Kompas Arah Kiblat:** Penunjuk arah kiblat berbasis sensor magnetometer perangkat dan perhitungan koordinat GPS.
* **Mode Offline & Sinkronisasi Akun:** Dapat digunakan langsung tanpa akun (penyimpanan lokal penuh) maupun masuk dengan akun email (sandi diamankan menggunakan **PBKDF2WithHmacSHA256** bersalt) untuk pencadangan riwayat ke Turso.
* **Tema Adaptif:** Mendukung **Mode Terang**, **Mode Gelap**, dan **Mengikuti Sistem**.

---

## 🛠️ Tech Stack & Arsitektur

* **Bahasa:** Kotlin
* **UI Toolkit:** Jetpack Compose (Material 3)
* **Arsitektur:** MVVM (*Model-View-ViewModel*)
* **Navigasi:** Navigation Compose (`NavHost`, `Routes`, `JejakIbadahNavGraph`)
* **Database Lokal & Annotation Processing:** Room Database (SQLite + **KSP** dengan `exportSchema = true`) & Jetpack DataStore
* **Backend Opsional (Auth & Backup):** Turso HTTP Pipeline (kredensial dimuat melalui `local.properties` & `BuildConfig`)
* **Keamanan Kredensial:** `PBKDF2WithHmacSHA256` dengan salt acak per pengguna (`SecureRandom`)
* **Layanan Latar Belakang & Lokasi:** AlarmManager, WorkManager, Fused Location Provider
* **Perhitungan Astronomi:** Pustaka `Adhan` (`com.batoulapps.adhan:adhan2`)

---

## ⚙️ Konfigurasi Awal (Build & Run)

1. *Clone* repositori ini dan buka di **Android Studio**.
2. Buka atau buat file **`local.properties`** di root proyek (sejajar dengan `settings.gradle.kts`), lalu tambahkan konfigurasi URL dan token Turso (opsional jika hanya menguji mode *offline*):
   ```properties
   sdk.dir=...
   TURSO_HTTP_URL=https://<nama-database>.turso.io
   TURSO_AUTH_TOKEN=<token-turso-anda>
---

## 📂 Struktur Proyek

```text
app/src/main/
├── assets/
│   └── dzikir_data.json              # Data bacaan dzikir & doa harian
├── res/
│   └── raw/                          # File audio azan (azan_subuh, azan_umum)
└── java/lat/pam/jejakibadah/
    ├── MainActivity.kt               # Entry point aplikasi
    ├── JejakIbadahApplication.kt     # Singleton database & DataStore preferences
    ├── AuthViewModel.kt              # State & logika autentikasi PBKDF2 + sesi
    ├── data/
    │   ├── local/                    # AppDatabase (v2), DAO, Entity Room & TursoClient
    │   ├── preferences/              # UserPreferencesRepository via Jetpack DataStore
    │   └── repository/               # IbadahRepository
    ├── domain/                       # Logika perhitungan streak, waktu salat & kiblat
    ├── service/
    │   ├── alarm/                    # Penjadwalan & penerima notifikasi azan
    │   └── location/                 # Pengambilan koordinat GPS
    ├── util/                         # Security (PBKDF2), CsvExporter & HijriCalendarHelper
    └── ui/
        ├── theme/                    # Konfigurasi warna & tipografi (Light/Dark)
        ├── navigation/               # Routes & JejakIbadahNavGraph (Navigation Compose)
        ├── components/               # Komponen UI reusable (termasuk settings/*)
        └── *Screen.kt                # Layar Login, Beranda, Jejak, Dzikir, Kiblat & Pengaturan