## ADDED Requirements

### Requirement: Kontrak berkas glance.json
Isi glance line SHALL dibaca dari berkas `workspace/asta/glance.json` (relatif terhadap workspace aplikasi) berformat JSON UTF-8 dengan kolom: `version` (angka, wajib, nilai 1), `text` (string, wajib, 1–80 karakter), `meta` (string, opsional, ≤ 60 karakter), `icon` (string, opsional, salah satu nama ikon N5; bila tak dikenal dipakai `schedule`), `urgency` (`U0` | `U1` | `U2` | `success`, opsional, default `U0`), `progress` (angka 0–1, opsional), `expires_at` (ISO-8601 dengan offset, opsional). Berkas > 4 KiB SHALL diabaikan. Penulis SHALL menulis lewat `file.write` workspace yang atomik (berkas parsial berawalan titik tidak pernah dibaca). Pembaca SHALL mengabaikan JSON tidak valid dan mempertahankan isi valid terakhir sampai kedaluwarsa.

#### Scenario: Berkas valid
- **WHEN** `glance.json` berisi `{"version":1,"text":"Shift baito 18:00","meta":"dalam 2 j 15 m","icon":"schedule","urgency":"U1","progress":0.4}`
- **THEN** kartu glance tampil dengan teks, meta, ikon jadwal, warna U1, dan progress 40%

#### Scenario: JSON rusak
- **WHEN** berkas berubah menjadi JSON tidak valid saat kartu sedang tampil
- **THEN** kartu tetap menampilkan isi valid terakhir dan tidak berkedip atau hilang

#### Scenario: Kedaluwarsa
- **WHEN** waktu sistem melewati `expires_at`
- **THEN** isi dari berkas tidak lagi dipakai dalam ≤ 60 detik

### Requirement: Sumber isi dan prioritas
Isi glance SHALL dipilih dengan prioritas: (1) `glance.json` yang valid dan belum kedaluwarsa; (2) teks glance manual dari kolom di Pengaturan; (3) tidak ada isi. Bila tidak ada isi, kartu glance SHALL tidak tampil sama sekali (bukan kartu kosong).

#### Scenario: Berkas mengalahkan Pengaturan
- **WHEN** `glance.json` valid dan kolom Pengaturan juga berisi teks
- **THEN** kartu menampilkan teks dari `glance.json`

#### Scenario: Pengaturan sebagai cadangan
- **WHEN** `glance.json` tidak ada dan kolom Pengaturan berisi "Belajar Jepang"
- **THEN** kartu menampilkan "Belajar Jepang" dengan urgensi U0

#### Scenario: Tanpa isi
- **WHEN** keduanya kosong
- **THEN** Home hanya menampilkan jam dan tanggal tanpa kartu

### Requirement: Tampilan kartu glance
Kartu SHALL memiliki radius 28 dp, padding 20/16 dp, tinggi 88 dp (104 dp bila ada progress), kontur 1 dp `line.subtle`, ikon 28 dp, teks utama `glance` 32 sp satu baris, meta `meta` 20 sp, progress 6 dp berujung bulat. Teks yang lebih panjang dari ruang SHALL dipotong dengan elipsis, tidak membungkus. Warna isi/garis/teks mengikuti skala urgensi.

#### Scenario: Teks panjang
- **WHEN** `text` berisi 60 karakter
- **THEN** kartu tetap satu baris berakhir elipsis dan tinggi kartu tidak berubah

### Requirement: Pembaruan tanpa polling berat
Perubahan `glance.json` SHALL tampak di layar dalam ≤ 5 detik saat layar menyala dan tidak berada di Mode Malam, tanpa menahan CPU (tanpa polling lebih sering dari sekali per 5 detik). Pada Mode Malam, glance SHALL tidak tampil namun berkas tetap dipantau.

#### Scenario: Pembaruan terlihat
- **WHEN** `glance.json` ditulis ulang dengan teks baru saat Home tampil siang hari
- **THEN** kartu menampilkan teks baru dalam ≤ 5 detik
