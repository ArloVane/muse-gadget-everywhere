## ADDED Requirements

### Requirement: Susunan Avatar Home landscape
Layar A dalam landscape SHALL menampilkan panggung avatar di kolom 1–7 (avatar ±300 dp, kaki ditambatkan 24 dp dari dasar, tengah horizontal stage) dan rail di kolom 8–12 berisi jam (`clock.home`), tanggal (`meta`/22 sp), dan kartu glance, serta bar status 32 dp di atas dan edge hint di tepi. Avatar SHALL menjadi area terbesar, jam teks terbesar, dan glance satu baris.

#### Scenario: Hierarki landscape
- **WHEN** Home ditampilkan landscape pada siang hari
- **THEN** avatar menempati kolom 1–7, jam dan tanggal di rail, dan tidak ada elemen lain selain bar status, kartu glance (bila ada), dan edge hint

### Requirement: Susunan Avatar Home portrait
Layar A dalam portrait SHALL berupa tumpukan vertikal dari atas ke bawah: pita poni + margin (kosong), bar 32 dp, stage dengan kotak avatar 320 × 320 dp (kaki 16 dp di atas dasar stage), jam 104 sp, tanggal 22 sp, kartu glance selebar 4 kolom, ruang lentur, edge hint bawah. Ketika kartu glance muncul atau hilang, posisi avatar SHALL tidak bergeser.

#### Scenario: Avatar tidak melompat
- **WHEN** isi glance berubah dari kosong ke berisi saat portrait
- **THEN** koordinat avatar identik sebelum dan sesudah, dan jam serta tanggal tidak berpindah

#### Scenario: Tidak ada konten di pita poni
- **WHEN** Home portrait ditampilkan pada device dengan poni di sisi atas
- **THEN** tidak ada elemen (termasuk indikator privasi) yang menimpa inset cutout

### Requirement: Jam dan tanggal
Jam SHALL tampil dengan `clock.home`, angka tabular, 24 jam secara default atau 12 jam sesuai pengaturan, dan diperbarui dalam ≤ 1 detik setelah pergantian menit. Tanggal SHALL tampil dalam bahasa Indonesia (mis. "Kamis, 4 Des").

#### Scenario: Pergantian menit
- **WHEN** waktu sistem berubah dari 07:45:59 ke 07:46:00
- **THEN** jam tampil "07:46" dalam ≤ 1 detik

### Requirement: Bar status dan indikator privasi
Bar status SHALL berisi indikator state (titik 10 dp + label 16 sp: hijau = mendengar, emas = memproses, amber = offline, merah = error) di kiri, edge hint Inbox di tengah, dan ikon ⚙ di kanan. Selama mikrofon aktif, indikator mic (titik `accent.green` + ikon) SHALL tampil di pojok kiri-atas area aman dan SHALL NOT dapat disembunyikan, termasuk pada Mode Malam, overlay, dan saat rotasi.

#### Scenario: Mic aktif
- **WHEN** pengenal suara mulai merekam
- **THEN** indikator mic tampil di pojok kiri-atas area aman dalam ≤ 200 ms dan tetap tampil hingga rekaman berhenti

#### Scenario: Indikator selama rotasi
- **WHEN** HP diputar saat mic aktif
- **THEN** indikator tampil pada frame pertama layout baru dan tidak pernah absen lebih dari satu frame

### Requirement: Edge hint
Edge hint (chevron 20 dp + label 16 sp, opasitas 40%) SHALL muncul di empat tepi Home dan menghilang setelah 10 detik tanpa interaksi, lalu muncul lagi saat layar disentuh. Hint atas SHALL membawa badge angka Inbox (lingkaran emas 20 dp) hanya bila angkanya > 0; pada v1 jumlah Inbox selalu 0, sehingga badge SHALL tidak tampil.

#### Scenario: Hint memudar
- **WHEN** 10 detik berlalu tanpa sentuhan di Home
- **THEN** semua edge hint tidak terlihat

#### Scenario: Tanpa badge kosong
- **WHEN** Inbox tidak memiliki item
- **THEN** hint atas tampil tanpa badge angka

### Requirement: Ketuk dan tekan lama avatar
Mengetuk avatar SHALL memulai alur mendengar (state `listening`). Menekan lama avatar ≥ 600 ms SHALL membuka layar Pengaturan (F), dan ketukan SHALL NOT terdaftar bersamaan dengan tekan lama.

#### Scenario: Tekan lama
- **WHEN** pengguna menahan avatar selama 650 ms
- **THEN** Pengaturan terbuka dan mikrofon tidak aktif
