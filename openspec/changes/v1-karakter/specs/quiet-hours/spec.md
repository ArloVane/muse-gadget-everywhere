## ADDED Requirements

### Requirement: Kontrak berkas quiet-hours.json
Jendela Jam Tenang dinamis SHALL dibaca dari `workspace/asta/quiet-hours.json` berformat JSON UTF-8 dengan kolom: `version` (angka, wajib, nilai 1), `updated_at` (ISO-8601 dengan offset, wajib), `windows` (larik 1–14 objek `{ "start": ISO-8601, "end": ISO-8601 }` dengan `start` < `end`, wajib). Berkas > 8 KiB atau tidak valid SHALL diabaikan dan isi valid terakhir dipertahankan hingga kedaluwarsa. Penulis SHALL menulis lewat `file.write` workspace yang atomik.

#### Scenario: Berkas valid dibaca
- **WHEN** berkas berisi satu jendela 2026-12-04T23:30+09:00 hingga 2026-12-05T07:00+09:00
- **THEN** Jam Tenang aktif pada 2026-12-05T01:00+09:00 dan tidak aktif pada 2026-12-04T20:00+09:00

#### Scenario: Jendela tidak valid
- **WHEN** sebuah jendela memiliki `end` ≤ `start`
- **THEN** jendela itu diabaikan dan jendela valid lain tetap dipakai

### Requirement: Resolusi jendela dinamis dan manual
Jam Tenang SHALL ditentukan oleh jendela dinamis hanya bila saklar "Ikuti jadwal dinamis" aktif (default aktif), berkas valid, `updated_at` tidak lebih tua dari 7 hari, dan waktu sekarang berada dalam cakupan dinamis, yaitu dari `updated_at` hingga `end` jendela terakhir. Di dalam cakupan, jendela dinamis SHALL berwenang penuh (di luar semua jendela = tidak tenang, meskipun rentang manual mencakup waktu itu). Di luar cakupan, berkas kedaluwarsa, tidak ada, tidak valid, atau saklar mati, Jam Tenang SHALL jatuh ke rentang manual.

#### Scenario: Dinamis berwenang
- **WHEN** berkas valid memiliki jendela malam ini 02:00–09:00, rentang manual 23:00–07:00, dan waktu sekarang 23:30 dalam cakupan
- **THEN** Jam Tenang tidak aktif (dinamis mengalahkan manual)

#### Scenario: Kedaluwarsa 7 hari
- **WHEN** `updated_at` berumur 7 hari 1 menit
- **THEN** berkas diabaikan dan rentang manual berlaku

#### Scenario: Lewat jendela terakhir
- **WHEN** waktu sekarang melewati `end` jendela terakhir tetapi `updated_at` masih dalam 7 hari
- **THEN** rentang manual berlaku

#### Scenario: Saklar mati
- **WHEN** "Ikuti jadwal dinamis" dimatikan
- **THEN** berkas dinamis diabaikan seluruhnya dan rentang manual berlaku

### Requirement: Rentang manual
Rentang manual SHALL berisi jam mulai dan jam akhir lokal (HH:MM) dan pil hari (Sen–Min) yang menentukan hari tempat rentang dimulai. Rentang yang melewati tengah malam (mis. 23:00–07:00) SHALL dihitung milik hari tempat ia dimulai. Nilai default SHALL 23:00–07:00 untuk semua hari dan tersimpan di pengaturan. Mulai sama dengan akhir SHALL berarti Jam Tenang manual nonaktif.

#### Scenario: Melewati tengah malam
- **WHEN** rentang manual 23:00–07:00 untuk semua hari dan waktu sekarang Sabtu 02:00
- **THEN** Jam Tenang aktif

#### Scenario: Hari tidak dipilih
- **WHEN** rentang manual 23:00–07:00 hanya untuk Sen–Jum dan sekarang Sabtu 23:30
- **THEN** Jam Tenang tidak aktif

### Requirement: Efek Jam Tenang
Selama Jam Tenang aktif: (a) aplikasi SHALL tidak mengeluarkan suara maupun overlay yang tidak diminta pengguna, yaitu panggilan `speech.say` dan `screen.show` dari luar interaksi di device SHALL ditolak dengan hasil galat terstruktur berkode `quiet_hours`; (b) interaksi yang dimulai pengguna di device (sentuh, ketuk avatar, `voice.listen` yang dipicu pengguna) SHALL membuka jendela pengecualian 120 detik di mana `speech.say` dan `screen.show` diizinkan; (c) Mode Malam otomatis SHALL aktif bila pengaturan Mode Malam bernilai Otomatis. Alarm dan timer yang disetel pemilik SHALL dikecualikan dari (a) bila fitur itu ada.

#### Scenario: Suara proaktif ditolak
- **WHEN** Jam Tenang aktif, tidak ada interaksi pengguna dalam 120 detik, dan `speech.say` dipanggil
- **THEN** tidak ada suara dan hasil perintah berupa galat `quiet_hours`

#### Scenario: Jawaban atas pengguna
- **WHEN** Jam Tenang aktif, pengguna mengetuk avatar dan berbicara, lalu `speech.say` dipanggil 30 detik kemudian
- **THEN** suara diputar

#### Scenario: Layar kartu proaktif
- **WHEN** Jam Tenang aktif dan `screen.show` dipanggil tanpa interaksi
- **THEN** kartu tidak tampil dan hasil perintah berupa galat `quiet_hours`

### Requirement: Peralihan tepat waktu
Perubahan status Jam Tenang (masuk/keluar jendela, edit pengaturan, berkas berubah) SHALL berlaku dalam ≤ 30 detik tanpa perlu memulai ulang aplikasi, dan SHALL dievaluasi ulang saat zona waktu atau jam sistem berubah.

#### Scenario: Masuk jendela
- **WHEN** waktu sistem melewati `start` jendela dinamis
- **THEN** Jam Tenang aktif dalam ≤ 30 detik
