## ADDED Requirements

### Requirement: Arsitektur hybrid
Proactive Engine SHALL memisahkan **konten** dan **perilaku**: konten (isi briefing, target tidur, daftar tagihan) SHALL berasal dari berkas kontrak `workspace/asta/briefing.json`, `winddown.json`, `reminders.json` yang ditulis Muse lewat `file.write`; keputusan *kapan, apakah boleh, dan bagaimana* menampilkan atau mengucapkannya SHALL dibuat di app (Kotlin) tanpa bergantung pada konektivitas cloud. Engine SHALL tidak mengarang konten: tanpa berkas valid dan belum kedaluwarsa, event yang bersangkutan tidak terjadi. Engine SHALL berjalan selama `GadgetService` hidup (tick 30 detik), bukan hanya saat Home terlihat.

#### Scenario: Cloud putus
- **WHEN** koneksi Muse putus tetapi `reminders.json` valid sudah ada
- **THEN** pengingat tetap terpicu sesuai jadwal lokal

#### Scenario: Tanpa konten
- **WHEN** `briefing.json` tidak ada
- **THEN** tidak ada briefing yang ditampilkan atau diucapkan

#### Scenario: Home tidak terlihat
- **WHEN** `ControlActivity` terbuka (Home berhenti) dan waktu pengingat tiba
- **THEN** pengiriman tetap dievaluasi pada tick berikutnya dan memakai jalur tampil yang diizinkan `DeviceBridge.canPresent`

### Requirement: Penjaga pengiriman tunggal
Setiap kartu atau ucapan proaktif SHALL melewati satu `DeliveryGate` yang menerapkan berurutan: (1) Jam Tenang (`QuietGate` v1: ditolak kecuali dalam jendela 120 detik setelah interaksi pemilik), (2) Mode Tamu untuk konten `private`, (3) batas frekuensi, (4) tidak menimpa overlay Listening/Speaking/Thinking yang sedang aktif. Hasil gerbang SHALL salah satu dari: kirim, tunda (dengan waktu ulang), atau buang (dengan alasan tercatat). Tidak ada jalur proaktif yang bersuara atau menampilkan kartu tanpa melewati gerbang ini, kecuali timer yang disetel pemilik.

#### Scenario: Ditolak Jam Tenang
- **WHEN** Jam Tenang aktif, tanpa interaksi 120 detik terakhir, dan pengingat tagihan jatuh tempo
- **THEN** tidak ada suara/kartu; pengiriman ditunda sampai Jam Tenang berakhir atau `expires` terlampaui

#### Scenario: Jendela 120 detik
- **WHEN** Jam Tenang aktif dan pemilik mengetuk layar 30 detik lalu
- **THEN** pengiriman yang tertunda boleh tampil dan diucapkan

#### Scenario: Overlay aktif
- **WHEN** overlay Listening sedang tampil saat pengiriman jatuh tempo
- **THEN** pengiriman ditunda ≥ 15 detik dan tidak memotong sesi mic

### Requirement: Batas frekuensi
Total pengiriman proaktif SHALL ≤ 6 per hari kalender lokal, dengan jeda ≥ 10 menit antara dua pengiriman, dan setiap pasangan (jenis, `id`, offset) SHALL dikirim paling banyak sekali (dicatat di ledger lokal `filesDir/asta-state/proactive-ledger.json`, di luar workspace). Ledger SHALL bertahan setelah restart proses dan SHALL dibersihkan dari entri berumur > 14 hari. Setelah Jam Tenang berakhir, pengiriman yang tertunda SHALL digabung menjadi paling banyak satu kartu ringkasan (bukan banjir kartu).

#### Scenario: Batas harian
- **WHEN** 6 pengiriman sudah terjadi hari ini dan pengingat ke-7 jatuh tempo
- **THEN** ditunda ke hari berikutnya bila belum kedaluwarsa, jika tidak dibuang dengan alasan `daily_cap`

#### Scenario: Tidak diulang setelah restart
- **WHEN** briefing `id:"2026-12-05"` sudah dikirim lalu proses dimulai ulang
- **THEN** briefing itu tidak dikirim lagi

#### Scenario: Ringkasan setelah Jam Tenang
- **WHEN** tiga pengingat tertahan semalaman dan Jam Tenang berakhir
- **THEN** tepat satu kartu ringkasan berisi ketiganya tampil

### Requirement: Briefing pagi adaptif
Briefing SHALL dipicu oleh "bangun", yaitu yang lebih dulu terjadi dari: (a) interaksi pemilik pertama (sentuhan, ketuk avatar, atau tap mic) sejak Jam Tenang/Mode Malam berakhir atau, bila Jam Tenang tidak aktif sepanjang hari itu, sejak 04:00 lokal; (b) berakhirnya Jam Tenang. Briefing hanya dikirim bila `briefing.json` valid, `expires_at` belum lewat, `updated_at` ≤ 18 jam, dan `id`-nya belum ada di ledger. Kontrak: `version` (1), `id` (string ≤ 40, wajib), `updated_at` (ISO-8601 dengan offset), `expires_at` (ISO-8601 dengan offset, wajib), `title` (≤ 40), `lines` (larik 1–5 objek `{text ≤ 80, icon?}`), `speech` (opsional, ≤ 400 karakter), `private` (opsional boolean; default `false`). Berkas > 8 KiB atau tak valid SHALL diabaikan. Tampilan SHALL berupa kartu bertema (v1 `CardOverlay`); ucapan `speech` SHALL hanya diputar bila pemicunya adalah (a) (pemilik hadir) dan tidak ada overlay aktif; pemicu (b) saja menampilkan kartu tanpa suara.

#### Scenario: Bangun lewat sentuhan
- **WHEN** Jam Tenang berakhir 07:00, pemilik menyentuh layar 07:40, `briefing.json` valid tanpa `private`
- **THEN** kartu briefing tampil dan `speech` diucapkan dalam bahasa Indonesia

#### Scenario: Tanpa interaksi
- **WHEN** Jam Tenang berakhir 07:00 dan tidak ada sentuhan
- **THEN** kartu briefing tampil tanpa suara pada 07:00 ± 30 detik

#### Scenario: Briefing basi
- **WHEN** `updated_at` berumur 20 jam
- **THEN** tidak ada briefing

#### Scenario: Briefing privat saat Mode Tamu
- **WHEN** `briefing.json.private` bernilai `true` dan Mode Tamu aktif
- **THEN** briefing ditunda sampai Mode Tamu mati atau kedaluwarsa

### Requirement: Wind-down tidur
Wind-down SHALL dimulai `lead_min` menit (10–120, default 30) sebelum waktu tidur target. Waktu target SHALL berasal dari `winddown.json.bedtime` (ISO-8601 dengan offset) bila valid dan belum kedaluwarsa; jika tidak, dari awal jendela Jam Tenang dinamis berikutnya (`quiet-hours.json`); jika tidak ada, dari awal rentang manual berikutnya. Tindakan: (1) Mode Malam diterapkan lebih awal (layar meredup bertahap sesuai v1, tanpa menunggu 5 menit), (2) satu kartu "waktunya tidur?" dengan tombol "Ya, tidur" dan "Nanti 15 menit" (maks 2 kali tunda), dan (3) bila `winddown.json.message` ada, ucapan sekali di awal (hanya bila belum Jam Tenang). "Ya, tidur" SHALL mengaktifkan Mode Malam penuh dan mengemit `winddown.accepted` (notify). Kontrak `winddown.json`: `version` (1), `id` (≤ 40, wajib), `updated_at`, `expires_at` (wajib), `bedtime` (opsional), `lead_min` (opsional), `message` (opsional, ≤ 120). Wind-down SHALL berhenti saat Jam Tenang mulai.

#### Scenario: Mengikuti jendela dinamis
- **WHEN** tak ada `winddown.json`, jendela dinamis berikutnya mulai 01:30 dan `lead_min` default
- **THEN** wind-down dimulai 01:00 (± 30 detik)

#### Scenario: Tunda
- **WHEN** pemilik menekan "Nanti 15 menit"
- **THEN** kartu muncul lagi 15 menit kemudian (maks dua kali) lalu berhenti tanpa memaksa

#### Scenario: Sudah Jam Tenang
- **WHEN** Jam Tenang sudah aktif saat jendela wind-down seharusnya dimulai
- **THEN** wind-down dilewati dan dicatat `skipped_quiet`

#### Scenario: Jam tidur berubah
- **WHEN** Muse menulis `winddown.json` baru dengan `bedtime` lebih lambat 2 jam sebelum lead berjalan
- **THEN** wind-down dijadwalkan ulang ke waktu baru dalam ≤ 30 detik

### Requirement: Pengingat tagihan & langganan
Pengingat SHALL dibaca dari `reminders.json`: `version` (1), `updated_at`, `items` (larik ≤ 30) dengan tiap item `{id (≤ 40, wajib), kind ("bill"|"subscription", wajib), title (≤ 40, wajib), amount_text (≤ 20, opsional), due (tanggal YYYY-MM-DD, wajib), remind_days_before (larik bilangan 0–14, default [1,0]), remind_at (HH:MM lokal, default 10:00)}`. Berkas > 8 KiB atau tak valid SHALL diabaikan; item tak valid diabaikan, lainnya dipakai. Pada tiap `due − n hari` pukul `remind_at`, engine SHALL mengirim satu kartu (judul, jatuh tempo, nominal) dan, bila bukan Jam Tenang, satu kalimat ucapan; beberapa item di slot yang sama SHALL digabung dalam satu kartu. Konten pengingat SHALL selalu dianggap `private`. Item dengan `due` yang sudah lewat > 2 hari SHALL dibuang.

#### Scenario: H-1 dan hari-H
- **WHEN** item `due` 2026-12-10 dengan default
- **THEN** kartu muncul 9 Des 10:00 dan 10 Des 10:00, masing-masing sekali

#### Scenario: Mode Tamu
- **WHEN** Mode Tamu aktif saat pengingat jatuh tempo
- **THEN** tidak ada kartu/suara (konten tidak tampil sama sekali); pengiriman ditunda sampai mode mati atau jendela hari itu lewat

#### Scenario: Gabungan
- **WHEN** dua tagihan jatuh pada slot yang sama
- **THEN** satu kartu menampilkan dua baris

#### Scenario: Item rusak
- **WHEN** satu item tak memiliki `due`
- **THEN** item itu diabaikan dan item lain tetap dikirim

### Requirement: Mode Tamu
Pengaturan → Privasi SHALL memiliki saklar "Mode Tamu" (default mati) yang tersimpan setelah restart. Saat aktif, bar status SHALL menampilkan chip Mode Tamu, dan konten `private` (pengingat tagihan, briefing/glance/notifikasi bertanda privat) SHALL tidak ditampilkan maupun diucapkan; pengiriman ditunda, bukan dibuang. Mode Tamu SHALL tidak memengaruhi timer, catatan lokal pemilik yang dibuka manual, dan jam.

#### Scenario: Aktif
- **WHEN** Mode Tamu diaktifkan
- **THEN** chip tampil dalam ≤ 1 detik dan kartu glance privat hilang

#### Scenario: Persisten
- **WHEN** aplikasi dimulai ulang saat Mode Tamu aktif
- **THEN** Mode Tamu tetap aktif

### Requirement: Kontrak berkas tahan gangguan
Pembaca `briefing.json`, `winddown.json`, `reminders.json` SHALL memakai pola v1 (isi valid terakhir dipertahankan, atomik, batas ukuran, kedaluwarsa dari jam sistem, ekspirasi dievaluasi tiap tick). Perubahan berkas SHALL berlaku dalam ≤ 30 detik.

#### Scenario: Tulis setengah jalan
- **WHEN** `reminders.json` berubah menjadi JSON tidak valid
- **THEN** pengingat yang sudah dijadwalkan tetap terkirim sesuai isi valid terakhir
