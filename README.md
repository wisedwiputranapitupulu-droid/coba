<<<<<<< HEAD
# EventCraft AI

EventCraft AI adalah aplikasi web berbahasa Indonesia untuk mengelola acara dan menyusun rundown, checklist persiapan, serta materi promosi. Aplikasi menggunakan Java 17, Spring Boot 3.3.5, Thymeleaf, Spring JDBC (tanpa JPA), Spring Security, dan H2 untuk pengembangan. Konten dapat dibuat dengan Gemini atau generator contoh bawaan.

## Fitur

- Registrasi, login/logout, remember-me, profil, dan penggantian password dengan BCrypt.
- CRUD acara dengan validasi jadwal satu hari, jam selesai setelah jam mulai, peserta 1–100.000, dan status acara.
- Isolasi acara beserta rundown dan checklist berdasarkan pemilik.
- Rundown, checklist bertenggat, dan materi promosi dengan AI atau generator contoh.
- Pemeriksaan struktur dan rentang waktu hasil rundown AI; data tidak valid atau kegagalan AI beralih ke generator contoh.
- Pencarian, filter status, urutan tanggal, dan pagination daftar acara.
- Cetak rundown dan ekspor CSV.
- Proteksi CSRF, header keamanan, validasi password, dan penguncian login sementara setelah lima percobaan gagal.
- Tampilan responsif dan halaman error yang tidak menampilkan detail internal.

Konten AI disimpan bersama data acara. Nama acara, jenis, tanggal, jumlah peserta, dan catatan dikirim ke Google Gemini ketika fitur tersebut digunakan. Jangan kirim data pribadi atau rahasia yang tidak diperlukan. Generator bawaan menghasilkan konten contoh, bukan hasil AI.

## Arsitektur dan struktur

```mermaid
flowchart LR
    Browser --> Controller
    Controller --> Service
    Service --> Repository
    Repository --> JDBC[Spring JDBC]
    JDBC --> DB[(H2 / PostgreSQL)]
    Service --> TextGenerator
    TextGenerator --> Gemini[Google Gemini API]
    Service --> Template[Thymeleaf]
```

```text
src/main/java/com/eventcraft/
├── config/       # Security dan konfigurasi AI
├── controller/  # HTTP, validasi form, dan penanganan error
├── model/       # Model domain dan form
├── repository/  # SQL parameter-terikat melalui JdbcTemplate
└── service/     # Aturan bisnis, akun, dan generator teks
src/main/resources/
├── db/migration/ # Migrasi Flyway H2 dan PostgreSQL
├── static/      # CSS dan JavaScript
└── templates/   # Halaman Thymeleaf dan fragmen bersama
src/test/        # Tes service serta MockMvc dengan H2 in-memory
```

## Prasyarat

- JDK 17
- Koneksi internet saat pertama kali menjalankan Maven Wrapper agar Maven dan dependensi dapat diunduh.
- Docker Compose (opsional, hanya untuk cara menjalankan melalui Docker).

Maven Wrapper disertakan; Maven yang terpasang global tidak diperlukan.

## Menjalankan lokal

Di Windows PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

Buka <http://localhost:8080>, buat akun, kemudian masuk. Profil bawaan adalah `dev`, menggunakan database H2 file pada `./data/eventcraft`. API key Gemini tidak dibutuhkan untuk mencoba alur generator contoh.

Untuk memakai Gemini, atur variabel lingkungan sebelum menjalankan:

```powershell
$env:GEMINI_API_KEY = "ISI_DARI_GOOGLE_AI_STUDIO"
.\mvnw.cmd spring-boot:run
```

Alternatif tanpa menulis key ke terminal atau source code:

```powershell
Copy-Item .env.example .env
# Isi GEMINI_API_KEY dan GEMINI_MODEL pada .env
.\mvnw.cmd spring-boot:run
```

`application-local.properties.example` juga tersedia untuk konfigurasi Spring lokal. Salin menjadi
`application-local.properties`, isi `eventcraft.ai.api-key`, lalu jalankan Maven. Kedua file lokal
diabaikan oleh Git.

Di VS Code, buka Run and Debug lalu jalankan **EventCraft AI (Spring Boot)**. Konfigurasi
`.vscode/launch.json` membaca `.env` dan variabel lingkungan proses.

Skrip PowerShell opsional membaca `GEMINI_API_KEY` dan `GEMINI_MODEL` dari `.env` (atau environment
proses). Jika key tidak diatur, skrip meminta key dari clipboard agar nilainya tidak perlu ditempel
pada perintah:

```powershell
.\run-with-gemini.ps1
```

Skrip membutuhkan Windows PowerShell dan koneksi internet. Jika key dibaca dari clipboard, skrip
mengosongkan clipboard sesudahnya serta memulihkan environment proses setelah aplikasi berhenti.

## Profil dan environment variable

| Variabel | Penggunaan | Nilai bawaan |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | Profil Spring | `dev` |
| `SERVER_PORT` | Port HTTP | `8080` |
| `GEMINI_API_KEY` | Kunci akses Gemini | kosong (generator contoh) |
| `GEMINI_MODEL` | Nama model Gemini | `gemini-3.5-flash` |
| `REMEMBER_ME_KEY` | Kunci remember-me; wajib minimal 32 karakter di `prod` | kunci lokal untuk `dev` |
| `DB_URL` | URL JDBC saat profil `prod` aktif | wajib; PostgreSQL `jdbc:postgresql://localhost:5432/eventcraft` atau MySQL `jdbc:mysql://localhost:3306/eventcraft` |
| `DB_USERNAME` | Pengguna database profil `prod` | wajib |
| `DB_PASSWORD` | Password database profil `prod` | wajib |

- `dev`: H2 file `./data/eventcraft`; jangan hapus atau bagikan berkas database.
- `test`: H2 in-memory; seluruh tes mengaktifkan profil ini dan tidak menggunakan `./data`.
- `prod`: MySQL atau PostgreSQL melalui environment variable. Profil ini menolak remember-me key yang kosong atau pendek dan mengaktifkan cookie Secure.

Database berjalan melalui Flyway. Database lama yang sudah mempunyai tabel akan di-baseline pada versi 1, kemudian migrasi versi berikutnya memasang indeks dan CHECK constraint. Buat cadangan database sebelum deployment pertama; data lama yang melanggar CHECK constraint harus diperiksa terlebih dahulu.

## Menjalankan tes

```powershell
.\mvnw.cmd clean test
```

Tes mencakup validasi jadwal, generator dan fallback, autentikasi, CSRF, header, pencarian/pagination, ekspor rundown, serta percobaan akses lintas pengguna.

## CI dengan Jenkins

`Jenkinsfile` di root repository menjalankan `./mvnw --batch-mode clean verify`,
menerbitkan laporan tes, dan menyimpan JAR sebagai artefak build yang berhasil.
Pipeline ini hanya menjalankan CI; belum melakukan deploy atau push image Docker.

Yang diperlukan:

- Jenkins dengan dukungan Pipeline dan plugin Git, JUnit, serta Pipeline: Declarative.
- Agent Linux dengan Git, JDK 17, akses internet untuk mengunduh Maven/dependensi, dan izin menjalankan Maven Wrapper.
- Repository Git yang dapat diakses Jenkins. Buat job **Pipeline** atau **Multibranch Pipeline** dan arahkan SCM ke repository tersebut; Jenkins akan membaca `Jenkinsfile`.
- Tidak diperlukan credential aplikasi atau database untuk pipeline tes ini; tes menggunakan H2 in-memory.

Docker hanya diperlukan jika nanti pipeline diperluas untuk membangun image. Deploy otomatis membutuhkan target deployment dan kredensialnya, jadi tidak disertakan dalam pipeline dasar ini.

## Menjalankan dengan Docker

Docker Compose memakai profil `dev` dan menyimpan H2 pada named volume:

```powershell
docker compose up --build
```

Buka <http://localhost:8080>. Untuk mematikan layanan:

```powershell
docker compose down
```

Jangan memakai kunci bawaan Compose untuk deployment publik. Gunakan profil `prod`, PostgreSQL, dan rahasia yang dikelola oleh platform deployment.

## Keamanan dan operasional

- Semua perubahan data menggunakan POST dengan CSRF Spring Security.
- SQL menggunakan parameter binding; query acara dan turunannya dibatasi berdasarkan pemilik.
- Password disimpan sebagai hash BCrypt, minimal 8 karakter dengan huruf dan angka.
- Pembuatan rundown/checklist/promosi dibatasi lima permintaan per pengguna per menit; klik ganda untuk jenis yang sama ditolak selama tiga detik.
- Header CSP, `X-Content-Type-Options`, `X-Frame-Options`, dan `Referrer-Policy` diterapkan. Cookie sesi HttpOnly dan SameSite=Lax; cookie Secure aktif pada profil produksi.
- `GEMINI_API_KEY` hanya dikirim melalui header HTTPS ke Google, tidak ditulis ke URL atau log aplikasi.
- Hanya `/actuator/health` yang dibuka; endpoint Actuator lain dinonaktifkan.
- Database lokal, build, log, dan file rahasia dikecualikan dari Git dan konteks Docker.

## Batasan dan pengembangan berikutnya

- Migrasi MySQL dan PostgreSQL tersedia, tetapi perlu diuji pada server database target sebelum deployment karena lingkungan tes hanya menjalankan H2. CHECK constraint membutuhkan MySQL 8.0.16 atau lebih baru.
- Kolom waktu rundown dan tenggat checklist tetap berupa teks agar data lama tidak dikonversi secara berisiko. Migrasi ke tipe `TIME`/`DATE` memerlukan rencana konversi data terpisah.
- Penguncian login disimpan di memori proses (lima kegagalan selama 15 menit), sehingga tidak dibagikan antar-instance dan akan hilang saat restart.
- Pembatasan login dan generate AI disimpan di memori proses, sehingga tidak dibagikan antar-instance dan akan hilang saat restart.
- Pengujian integrasi PostgreSQL, pengiriman email verifikasi/reset password, observabilitas produksi, dan pengelolaan rahasia deployment merupakan pekerjaan lanjutan.

## Kontribusi

Jalankan `.\mvnw.cmd clean test` sebelum mengirim perubahan. Jangan menambahkan API key, berkas database, atau kredensial ke repository.
=======
# EventCraft AI

EventCraft AI adalah aplikasi web berbahasa Indonesia untuk mengelola acara dan menyusun rundown, checklist persiapan, serta materi promosi. Aplikasi menggunakan Java 17, Spring Boot 3.3.5, Thymeleaf, Spring JDBC (tanpa JPA), Spring Security, dan H2 untuk pengembangan. Konten dapat dibuat dengan Gemini atau generator contoh bawaan.

## Fitur

- Registrasi, login/logout, remember-me, profil, dan penggantian password dengan BCrypt.
- CRUD acara dengan validasi jadwal satu hari, jam selesai setelah jam mulai, peserta 1–100.000, dan status acara.
- Isolasi acara beserta rundown dan checklist berdasarkan pemilik.
- Rundown, checklist bertenggat, dan materi promosi dengan AI atau generator contoh.
- Pemeriksaan struktur dan rentang waktu hasil rundown AI; data tidak valid atau kegagalan AI beralih ke generator contoh.
- Pencarian, filter status, urutan tanggal, dan pagination daftar acara.
- Cetak rundown dan ekspor CSV.
- Proteksi CSRF, header keamanan, validasi password, dan penguncian login sementara setelah lima percobaan gagal.
- Tampilan responsif dan halaman error yang tidak menampilkan detail internal.

Konten AI disimpan bersama data acara. Nama acara, jenis, tanggal, jumlah peserta, dan catatan dikirim ke Google Gemini ketika fitur tersebut digunakan. Jangan kirim data pribadi atau rahasia yang tidak diperlukan. Generator bawaan menghasilkan konten contoh, bukan hasil AI.

## Arsitektur dan struktur

```mermaid
flowchart LR
    Browser --> Controller
    Controller --> Service
    Service --> Repository
    Repository --> JDBC[Spring JDBC]
    JDBC --> DB[(H2 / PostgreSQL)]
    Service --> TextGenerator
    TextGenerator --> Gemini[Google Gemini API]
    Service --> Template[Thymeleaf]
```

```text
src/main/java/com/eventcraft/
├── config/       # Security dan konfigurasi AI
├── controller/  # HTTP, validasi form, dan penanganan error
├── model/       # Model domain dan form
├── repository/  # SQL parameter-terikat melalui JdbcTemplate
└── service/     # Aturan bisnis, akun, dan generator teks
src/main/resources/
├── db/migration/ # Migrasi Flyway H2 dan PostgreSQL
├── static/      # CSS dan JavaScript
└── templates/   # Halaman Thymeleaf dan fragmen bersama
src/test/        # Tes service serta MockMvc dengan H2 in-memory
```

## Prasyarat

- JDK 17
- Koneksi internet saat pertama kali menjalankan Maven Wrapper agar Maven dan dependensi dapat diunduh.
- Docker Compose (opsional, hanya untuk cara menjalankan melalui Docker).

Maven Wrapper disertakan; Maven yang terpasang global tidak diperlukan.

## Menjalankan lokal

Di Windows PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

Buka <http://localhost:8080>, buat akun, kemudian masuk. Profil bawaan adalah `dev`, menggunakan database H2 file pada `./data/eventcraft`. API key Gemini tidak dibutuhkan untuk mencoba alur generator contoh.

Untuk memakai Gemini, atur variabel lingkungan sebelum menjalankan:

```powershell
$env:GEMINI_API_KEY = "ISI_DARI_GOOGLE_AI_STUDIO"
.\mvnw.cmd spring-boot:run
```

Alternatif tanpa menulis key ke terminal atau source code:

```powershell
Copy-Item .env.example .env
# Isi GEMINI_API_KEY dan GEMINI_MODEL pada .env
.\mvnw.cmd spring-boot:run
```

`application-local.properties.example` juga tersedia untuk konfigurasi Spring lokal. Salin menjadi
`application-local.properties`, isi `eventcraft.ai.api-key`, lalu jalankan Maven. Kedua file lokal
diabaikan oleh Git.

Di VS Code, buka Run and Debug lalu jalankan **EventCraft AI (Spring Boot)**. Konfigurasi
`.vscode/launch.json` membaca `.env` dan variabel lingkungan proses.

Skrip PowerShell opsional membaca `GEMINI_API_KEY` dan `GEMINI_MODEL` dari `.env` (atau environment
proses). Jika key tidak diatur, skrip meminta key dari clipboard agar nilainya tidak perlu ditempel
pada perintah:

```powershell
.\run-with-gemini.ps1
```

Skrip membutuhkan Windows PowerShell dan koneksi internet. Jika key dibaca dari clipboard, skrip
mengosongkan clipboard sesudahnya serta memulihkan environment proses setelah aplikasi berhenti.

## Profil dan environment variable

| Variabel | Penggunaan | Nilai bawaan |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | Profil Spring | `dev` |
| `SERVER_PORT` | Port HTTP | `8080` |
| `GEMINI_API_KEY` | Kunci akses Gemini | kosong (generator contoh) |
| `GEMINI_MODEL` | Nama model Gemini | `gemini-3.5-flash` |
| `REMEMBER_ME_KEY` | Kunci remember-me; wajib minimal 32 karakter di `prod` | kunci lokal untuk `dev` |
| `DB_URL` | URL JDBC saat profil `prod` aktif | wajib; PostgreSQL `jdbc:postgresql://localhost:5432/eventcraft` atau MySQL `jdbc:mysql://localhost:3306/eventcraft` |
| `DB_USERNAME` | Pengguna database profil `prod` | wajib |
| `DB_PASSWORD` | Password database profil `prod` | wajib |

- `dev`: H2 file `./data/eventcraft`; jangan hapus atau bagikan berkas database.
- `test`: H2 in-memory; seluruh tes mengaktifkan profil ini dan tidak menggunakan `./data`.
- `prod`: MySQL atau PostgreSQL melalui environment variable. Profil ini menolak remember-me key yang kosong atau pendek dan mengaktifkan cookie Secure.

Database berjalan melalui Flyway. Database lama yang sudah mempunyai tabel akan di-baseline pada versi 1, kemudian migrasi versi berikutnya memasang indeks dan CHECK constraint. Buat cadangan database sebelum deployment pertama; data lama yang melanggar CHECK constraint harus diperiksa terlebih dahulu.

## Menjalankan tes

```powershell
.\mvnw.cmd clean test
```

Tes mencakup validasi jadwal, generator dan fallback, autentikasi, CSRF, header, pencarian/pagination, ekspor rundown, serta percobaan akses lintas pengguna.

## CI dengan Jenkins

`Jenkinsfile` di root repository menjalankan `./mvnw --batch-mode clean verify`,
menerbitkan laporan tes, dan menyimpan JAR sebagai artefak build yang berhasil.
Pipeline ini hanya menjalankan CI; belum melakukan deploy atau push image Docker.

Yang diperlukan:

- Jenkins dengan dukungan Pipeline dan plugin Git, JUnit, serta Pipeline: Declarative.
- Agent Linux dengan Git, JDK 17, akses internet untuk mengunduh Maven/dependensi, dan izin menjalankan Maven Wrapper.
- Repository Git yang dapat diakses Jenkins. Buat job **Pipeline** atau **Multibranch Pipeline** dan arahkan SCM ke repository tersebut; Jenkins akan membaca `Jenkinsfile`.
- Tidak diperlukan credential aplikasi atau database untuk pipeline tes ini; tes menggunakan H2 in-memory.

Docker hanya diperlukan jika nanti pipeline diperluas untuk membangun image. Deploy otomatis membutuhkan target deployment dan kredensialnya, jadi tidak disertakan dalam pipeline dasar ini.

## Menjalankan dengan Docker

Docker Compose memakai profil `dev` dan menyimpan H2 pada named volume:

```powershell
docker compose up --build
```

Buka <http://localhost:8080>. Untuk mematikan layanan:

```powershell
docker compose down
```

Jangan memakai kunci bawaan Compose untuk deployment publik. Gunakan profil `prod`, PostgreSQL, dan rahasia yang dikelola oleh platform deployment.

## Keamanan dan operasional

- Semua perubahan data menggunakan POST dengan CSRF Spring Security.
- SQL menggunakan parameter binding; query acara dan turunannya dibatasi berdasarkan pemilik.
- Password disimpan sebagai hash BCrypt, minimal 8 karakter dengan huruf dan angka.
- Pembuatan rundown/checklist/promosi dibatasi lima permintaan per pengguna per menit; klik ganda untuk jenis yang sama ditolak selama tiga detik.
- Header CSP, `X-Content-Type-Options`, `X-Frame-Options`, dan `Referrer-Policy` diterapkan. Cookie sesi HttpOnly dan SameSite=Lax; cookie Secure aktif pada profil produksi.
- `GEMINI_API_KEY` hanya dikirim melalui header HTTPS ke Google, tidak ditulis ke URL atau log aplikasi.
- Hanya `/actuator/health` yang dibuka; endpoint Actuator lain dinonaktifkan.
- Database lokal, build, log, dan file rahasia dikecualikan dari Git dan konteks Docker.

## Batasan dan pengembangan berikutnya

- Migrasi MySQL dan PostgreSQL tersedia, tetapi perlu diuji pada server database target sebelum deployment karena lingkungan tes hanya menjalankan H2. CHECK constraint membutuhkan MySQL 8.0.16 atau lebih baru.
- Kolom waktu rundown dan tenggat checklist tetap berupa teks agar data lama tidak dikonversi secara berisiko. Migrasi ke tipe `TIME`/`DATE` memerlukan rencana konversi data terpisah.
- Penguncian login disimpan di memori proses (lima kegagalan selama 15 menit), sehingga tidak dibagikan antar-instance dan akan hilang saat restart.
- Pembatasan login dan generate AI disimpan di memori proses, sehingga tidak dibagikan antar-instance dan akan hilang saat restart.
- Pengujian integrasi PostgreSQL, pengiriman email verifikasi/reset password, observabilitas produksi, dan pengelolaan rahasia deployment merupakan pekerjaan lanjutan.

## Kontribusi

Jalankan `.\mvnw.cmd clean test` sebelum mengirim perubahan. Jangan menambahkan API key, berkas database, atau kredensial ke repository.
>>>>>>> 9929a62a5e120d3671ecc882dc444cfce8c455b0
