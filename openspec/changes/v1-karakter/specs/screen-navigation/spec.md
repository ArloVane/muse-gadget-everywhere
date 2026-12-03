## ADDED Requirements

### Requirement: Peta layar dan gestur
Dari Avatar Home (A) navigasi SHALL berupa: tarik ke bawah dari pita hint Inbox → B (Inbox & Percakapan); geser ke kanan (konten bergerak ke kanan) → C (Hari Ini); geser ke kiri → D (Rumah & Media); geser ke atas dari pita hint bawah → E (Alat); tekan lama avatar (≥ 600 ms) atau ketuk ikon ⚙ → F (Pengaturan). Dari B–E hanya dapat kembali ke A (tanpa pindah samping). Transisi layar SHALL 280 ms dengan easing decelerate `cubic-bezier(0, 0, 0, 1)`; pada Mode Malam SHALL berupa potong langsung.

#### Scenario: Geser kiri
- **WHEN** pengguna menggeser horizontal ke kiri di Home dari dalam konten
- **THEN** layar D tampil dalam ≤ 600 ms

#### Scenario: Tanpa jalur samping
- **WHEN** pengguna berada di C dan menggeser ke kiri
- **THEN** layar kembali ke A dan bukan membuka D

### Requirement: Zona gestur dan konflik gestur sistem
Gestur app SHALL dimulai hanya dari dalam konten atau dari pita hint, dan SHALL mengabaikan sentuhan yang dimulai dalam inset gestur sistem. Geser horizontal SHALL dimulai ≥ 32 dp dari tepi layar; tarik-bawah SHALL dimulai dari pita hint Inbox di bar (bukan dari tepi layar); geser-atas SHALL dimulai dari pita hint bawah yang berada di atas inset gestur sistem. Tidak ada gulir horizontal di layar mana pun. Daftar yang dapat digulir secara vertikal SHALL mengungguli gestur tarik/geser vertikal app selama gulir berlangsung.

#### Scenario: Gestur Kembali sistem tetap berfungsi
- **WHEN** pengguna menggeser dari tepi kiri layar (dalam inset gestur sistem) di portrait
- **THEN** gestur diserahkan ke sistem dan app tidak berpindah layar

#### Scenario: Daftar digulir
- **WHEN** pengguna menggulir daftar vertikal di Pengaturan
- **THEN** gulir bekerja dan tidak memicu perpindahan layar

### Requirement: Auto-kembali ke Home
Layar non-Home SHALL kembali ke A secara otomatis setelah tidak ada interaksi: B 30 detik, C 60 detik, D 60 detik, E 30 detik, F 120 detik. Setiap sentuhan di layar tersebut SHALL mengatur ulang hitungan. Rotasi SHALL NOT mengatur ulang hitungan. Pengecualian: layar Now Playing aktif, alarm, dan kartu konfirmasi tidak ditutup otomatis (di luar cakupan v1; tidak ada di v1).

#### Scenario: Waktu habis di C
- **WHEN** pengguna berada di C tanpa interaksi selama 60 detik
- **THEN** layar kembali ke A

#### Scenario: Sentuhan mengatur ulang
- **WHEN** pengguna berada di E dan menyentuh layar pada detik ke-25
- **THEN** layar E tetap tampil setidaknya hingga 30 detik setelah sentuhan itu

#### Scenario: Rotasi tidak mengatur ulang
- **WHEN** pengguna berada di F dan memutar HP pada detik ke-100 tanpa menyentuh
- **THEN** layar kembali ke A pada detik ke-120 sejak sentuhan terakhir (bukan sejak rotasi)

### Requirement: Keadaan kosong yang jujur untuk B, C, D, E
Pada v1, layar B (Inbox & Percakapan), C (Hari Ini), D (Rumah & Media), dan E (Alat) SHALL menampilkan keadaan kosong yang jujur: judul layar, satu kalimat penjelasan bahwa fitur tersedia di versi berikutnya (tanpa menjanjikan tanggal), ikon, dan satu tombol kembali berukuran ≥ 64 dp. Layar-layar ini SHALL NOT menampilkan data contoh atau data karangan.

#### Scenario: Inbox kosong
- **WHEN** pengguna membuka B pada v1
- **THEN** layar menampilkan judul "Inbox", kalimat bahwa Inbox belum tersedia, dan tombol kembali; tidak ada kartu contoh

#### Scenario: Tanpa data karangan
- **WHEN** layar C, D, dan E diperiksa
- **THEN** tidak ada jam acara, angka cuaca, nama perangkat rumah, atau tombol alat yang tampil

### Requirement: Layar Frame (A″) sebagai cangkang
Layar Frame SHALL tersedia pada v1 sebagai cangkang yang dibuka dari Pengaturan (baris "Layar Frame"), menampilkan jam kecil (56 sp, kiri-bawah) dan keadaan kosong yang jujur ("Belum ada foto") bila folder `workspace/asta/frame/` tidak berisi foto. Pada v1 layar ini SHALL tidak menampilkan slideshow, tidak memunculkan Asta mengintip, dan keluar dengan sekali ketuk atau gestur kembali. Layar Frame SHALL mengikuti semua aturan rotasi, Mode Malam, dan pixel shift.

#### Scenario: Frame kosong
- **WHEN** pengguna membuka Layar Frame dan folder foto kosong atau tidak ada
- **THEN** tampil jam kecil dan teks "Belum ada foto", tanpa gambar karangan

#### Scenario: Keluar
- **WHEN** pengguna mengetuk Layar Frame
- **THEN** layar kembali ke Pengaturan
