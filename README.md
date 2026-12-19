\# OutdoorRent



\## Deskripsi Aplikasi



OutdoorRent merupakan aplikasi penyewaan peralatan outdoor

berbasis Android yang dikembangkan untuk memenuhi tugas Ujian

Akhir Semester mata kuliah Pemrograman Mobile Semester 5.



Aplikasi ini mempermudah pelanggan dalam mencari dan menyewa

peralatan outdoor serta membantu administrator dalam mengelola

data alat, kategori, penyewaan, dan pembayaran.



\## Teknologi yang Digunakan



\- Android Studio

\- Kotlin

\- XML Layout

\- PHP REST API

\- MySQL

\- JSON

\- XAMPP

\- Composer

\- Figma



\## Fitur Pelanggan



\- Registrasi dan login

\- Beranda pelanggan

\- Katalog peralatan outdoor

\- Pencarian dan filter kategori

\- Detail peralatan

\- Pengajuan penyewaan

\- Perhitungan durasi dan biaya otomatis

\- Ringkasan penyewaan

\- Pembayaran COD dan Bayar di Tempat

\- Riwayat penyewaan

\- Detail transaksi

\- Edit profil

\- Ubah kata sandi

\- Logout



\## Fitur Administrator



\- Login administrator

\- Dashboard administrator

\- Tambah, edit, dan hapus alat

\- Upload foto alat

\- Kelola kategori

\- Kelola transaksi penyewaan

\- Persetujuan dan penolakan penyewaan

\- Konfirmasi pembayaran

\- Penyelesaian penyewaan

\- Pengelolaan stok otomatis

\- Edit profil administrator

\- Ubah kata sandi

\- Logout



\## Keamanan Aplikasi



\- Autentikasi menggunakan session token

\- Password hashing

\- Pembagian hak akses pelanggan dan administrator

\- Validasi input

\- Prepared statement pada query database

\- Validasi ketersediaan stok



\## Struktur Database



Database MySQL terdiri dari tujuh tabel:



1\. users

2\. kategori

3\. alat

4\. penyewaan

5\. detail\_penyewaan

6\. pembayaran

7\. user\_sessions



\## Struktur Project



\- app/ : Source code aplikasi Android

\- gradle/ : Konfigurasi Gradle

\- outdoorrent\_api/ : Source code backend PHP

\- database/ : Struktur database MySQL

\- README.md : Dokumentasi project



\## Cara Menjalankan Aplikasi



1\. Clone repository ini.

2\. Buka project menggunakan Android Studio.

3\. Aktifkan Apache dan MySQL pada XAMPP.

4\. Salin folder outdoorrent\_api ke folder htdocs.

5\. Import database/outdoorrent.sql melalui phpMyAdmin.

6\. Salin koneksi.example.php menjadi koneksi.php.

7\. Sesuaikan konfigurasi koneksi database.

8\. Jalankan composer install pada folder API.

9\. Buat folder uploads dan sesuaikan izin akses jika diperlukan.

10\. Sesuaikan URL API pada aplikasi Android.

11\. Jalankan aplikasi pada perangkat Android.

12\. Daftarkan akun pelanggan dan siapkan akun admin.



\## Status Pengembangan



\- Implementasi aplikasi: Selesai

\- Integrasi API dan database: Selesai

\- Pengujian fungsional lokal: Selesai

\- Video demonstrasi: Selesai

\- Hosting online: Dalam persiapan



\## Pengembang



\- Nama: ISI NAMA LENGKAP

\- NPM: ISI NPM

\- Kelas: ISI KELAS

\- Semester: 5

\- Mata Kuliah: Pemrograman Mobile



\## Kesimpulan



OutdoorRent menyediakan layanan penyewaan peralatan outdoor

berbasis Android dengan sistem pengelolaan data yang terintegrasi

melalui PHP REST API, MySQL, dan pertukaran data berformat JSON.

