# Lapor Kampus

Aplikasi Android untuk melaporkan fasilitas kampus yang rusak. Pelapor tidak perlu membuat akun. Proyek tugas akhir.

## Identitas

Nama: Reza Fairul Nizam

NIM: 2305101022

## Fitur

- Kirim laporan kerusakan: foto, judul, lokasi, kategori, dan rincian
- Pantau status laporan dari perangkat sendiri
- Hubungi admin lewat WhatsApp atau email
- Panduan melapor
- Halaman admin: melihat semua laporan, memberi catatan, dan mengubah status (Baru, Diproses, Selesai)

## Teknologi

- Kotlin
- Jetpack Compose (Material 3)
- Firebase Authentication (anonim)
- Cloud Firestore (foto disimpan sebagai teks Base64)
- Minimal Android 7.0 (API 24), target API 37

## Struktur

- `app/src/main/java/com/example/laporkampus/MainActivity.kt`: seluruh logika dan tampilan aplikasi
- `app/build.gradle.kts`: konfigurasi dan dependensi

## Cara Menjalankan

1. Clone repositori:
   ```bash
   git clone https://github.com/EzaMasterpis/Sistem_Pelaporan.git
   ```
2. Buka folder proyek di Android Studio.
3. `google-services.json` sudah ada di folder `app/`. Kalau mau memakai proyek Firebase sendiri, daftarkan aplikasi Android dengan package `com.example.laporkampus`, lalu ganti file tersebut.
4. Aktifkan **Anonymous** di Authentication > Sign-in method.
5. Buat database Firestore dan atur Rules-nya.
6. Ganti `WA_ADMIN` dan `EMAIL_ADMIN` di kode sesuai kontak admin.
7. Sync Gradle, lalu jalankan di HP atau emulator.

## Masalah Umum

Jika build gagal dengan `Java heap space` dan log diawali `Picked up _JAVA_OPTIONS: -Xmx512M`, hapus environment variable `_JAVA_OPTIONS`, lalu buka ulang Android Studio.

## Akun Admin

1. Aktifkan **Email/Password** di Authentication > Sign-in method.
2. Buat akun admin di Authentication > Users, lalu salin **User UID**-nya.
3. Di Firestore, buat koleksi `admins` dengan dokumen ber-ID User UID tersebut.
4. Publish isi `firestore.rules` di tab Rules.
