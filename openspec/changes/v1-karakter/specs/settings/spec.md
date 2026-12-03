## ADDED Requirements

### Requirement: Struktur Pengaturan
Layar Pengaturan (F) SHALL memiliki bagian: Asta (nama, aksen, format jam, teks glance, Layar Frame, Tentang, Panel Kontrol), Tampilan (kecerahan siang/malam, Mode Malam, Jam mati malam, FPS idle, Orientasi, pratinjau avatar), Jam Tenang, Suara, Privasi, Kesehatan. Landscape SHALL menampilkan master-detail (daftar kolom 1–4, detail kolom 5–12); portrait SHALL menampilkan daftar lalu detail dengan geser dari kanan 280 ms. Baris SHALL 72 dp dengan label 22 sp; auto-kembali 120 detik. Bagian Suara dan Privasi pada v1 SHALL berupa keadaan kosong yang jujur (tanpa kontrol karangan).

#### Scenario: Master-detail landscape
- **WHEN** F dibuka landscape
- **THEN** daftar bagian di kiri dan detail bagian terpilih di kanan tampil bersamaan

#### Scenario: Daftar lalu detail di portrait
- **WHEN** pengguna mengetuk "Tampilan" di portrait
- **THEN** detail Tampilan masuk dari kanan dengan tombol ← ke daftar

### Requirement: Pengaturan tersimpan dan berlaku seketika
Setiap perubahan Pengaturan SHALL tersimpan permanen dan berlaku di layar yang sedang tampil dalam ≤ 1 detik tanpa memulai ulang aplikasi, serta bertahan setelah aplikasi dimulai ulang dan setelah HP dinyalakan ulang. Penyimpanan SHALL memakai wadah pengaturan lokal yang ada tanpa merusak kunci milik fitur lain.

#### Scenario: Bertahan setelah restart
- **WHEN** pengguna mengubah kecerahan malam ke 20% dan aplikasi dimatikan paksa lalu dibuka lagi
- **THEN** kecerahan malam tetap 20%

### Requirement: Pengaturan Orientasi (K11)
Bagian Tampilan SHALL memiliki baris Orientasi dengan tepat tiga pilihan: Otomatis (default), Kunci landscape, Kunci portrait. Pilihan SHALL berlaku seketika dan tersimpan. Perilaku rotasi diatur di capability `orientation-rotation`.

#### Scenario: Pilih Kunci portrait
- **WHEN** pengguna memilih "Kunci portrait" saat HP landscape
- **THEN** layar berpindah ke portrait dalam ≤ 1 detik dan tidak berputar lagi ke landscape ketika HP diputar

### Requirement: Jam Tenang di Pengaturan
Bagian Jam Tenang SHALL memuat: saklar "Ikuti jadwal dinamis" (default aktif), jam mulai dan jam akhir manual (default 23:00 dan 07:00), pil hari Sen–Min, dan baris status baca-saja yang menyatakan sumber yang sedang berlaku ("Dinamis, berlaku hingga <tanggal>" atau "Manual") serta apakah Jam Tenang aktif sekarang. Perubahan SHALL berlaku sesuai capability `quiet-hours`.

#### Scenario: Status sumber
- **WHEN** berkas dinamis valid dan saklar aktif
- **THEN** baris status menyatakan "Dinamis" beserta batas cakupannya

#### Scenario: Status manual
- **WHEN** berkas dinamis tidak ada
- **THEN** baris status menyatakan "Manual"

### Requirement: Kecerahan dan Mode Malam di Pengaturan
Bagian Tampilan SHALL memiliki slider kecerahan siang (default 60%) dan malam (default 10%), pilihan Mode Malam (Otomatis/Selalu/Mati), saklar "Jam mati saat malam" (default mati), dan pilihan FPS idle 15 (default) atau 30. Label slider SHALL berada di atas slider pada portrait. Gestur app SHALL tidak mengganggu slider (pengecualian gestur tepi hanya untuk slider).

#### Scenario: Geser slider
- **WHEN** pengguna menggeser slider kecerahan siang ke 40%
- **THEN** kecerahan jendela berubah ke 40% secara langsung saat siang hari

### Requirement: Nama, aksen, dan format jam
Bagian Asta SHALL memungkinkan mengubah Nama panggilan (default "Asta", 1–16 karakter, dipakai di caption, label overlay, kartu, dan judul), warna aksen (emas default, hijau, atau merah dari palet; hanya mengganti `accent.*` utama) dan format jam 12/24 jam. Nama kosong atau hanya spasi SHALL ditolak dan nilai sebelumnya dipertahankan.

#### Scenario: Nama baru
- **WHEN** nama diubah menjadi "Bintang"
- **THEN** label thinking menjadi "Bintang mikir…" dan judul/label lain memakai "Bintang" tanpa kata "Asta" tersisa pada teks dinamis

#### Scenario: Nama kosong
- **WHEN** pengguna menyimpan nama kosong
- **THEN** perubahan ditolak dengan pesan dan nama lama tetap

### Requirement: Teks glance manual
Bagian Asta SHALL memuat satu kolom teks glance manual (≤ 80 karakter). Teks itu SHALL menjadi isi glance sesuai prioritas di capability `glance-line` dan SHALL dapat dikosongkan.

#### Scenario: Mengosongkan
- **WHEN** teks manual dikosongkan dan `glance.json` tidak ada
- **THEN** kartu glance hilang dari Home

### Requirement: Pratinjau avatar
Bagian Tampilan SHALL memuat pratinjau yang memperagakan ketujuh state avatar secara berurutan (tombol "Putar" untuk tiap state) tanpa memicu mikrofon, TTS, atau event nyata, dan memakai batas memori cache yang sama dengan Home.

#### Scenario: Pratinjau thinking
- **WHEN** pengguna memilih state "thinking" di pratinjau
- **THEN** pose think dan busur emas tampil, mikrofon tidak aktif, dan cache bitmap tetap ≤ 16 MB

### Requirement: Kesehatan Gadget baca-saja
Bagian Kesehatan SHALL menampilkan baris baca-saja: baterai (% dan status mengisi), suhu baterai (°C), status Wi-Fi, status koneksi layanan, dan uptime aplikasi, diperbarui tiap 5 detik hanya saat bagian itu tampil. Nilai yang tidak tersedia SHALL tampil "tidak tersedia", bukan nol.

#### Scenario: Suhu tak tersedia
- **WHEN** perangkat tidak melaporkan suhu baterai
- **THEN** baris suhu menampilkan "tidak tersedia"

### Requirement: Akses ke panel kontrol lama
Fungsi pairing, start/stop layanan, dan probe yang ada SHALL tetap dapat dijangkau lewat baris "Panel Kontrol" di Pengaturan, dengan perilaku tidak berubah.

#### Scenario: Membuka panel kontrol
- **WHEN** pengguna mengetuk "Panel Kontrol"
- **THEN** panel kontrol yang ada terbuka dan alur pairing berjalan seperti sebelumnya
