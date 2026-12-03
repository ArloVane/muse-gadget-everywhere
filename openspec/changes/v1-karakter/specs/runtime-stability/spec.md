## ADDED Requirements

### Requirement: Stabilitas 60 menit
Dengan Home idle siang menyala tanpa interaksi, aplikasi SHALL berjalan ≥ 60 menit tanpa crash dan tanpa ANR, dan Total PSS dari `dumpsys meminfo` yang disampel tiap 5 menit SHALL tidak naik terus-menerus: selisih antara nilai maksimum dan minimum pada menit 10–60 SHALL ≤ 15 MB dan nilai pada menit 60 SHALL ≤ nilai menit 10 + 10 MB.

#### Scenario: Lulus 60 menit
- **WHEN** aplikasi dibiarkan idle siang 60 menit dengan sampel PSS tiap 5 menit
- **THEN** semua batas di atas terpenuhi dan log tidak memuat `FATAL EXCEPTION` maupun `ANR`

#### Scenario: Gagal bila naik terus
- **WHEN** PSS naik pada setiap sampel berturut-turut selama 30 menit melebihi 10 MB total
- **THEN** uji dinyatakan gagal dan penyebab diselidiki sebelum rilis

### Requirement: Uji rotasi 100×
Setelah 100 rotasi berturut-turut (bergantian landscape dan portrait, jeda 2 detik) dan satu GC paksa, Total PSS SHALL ≤ baseline + 10 MB, jumlah `Activities` SHALL sama dengan baseline, jumlah `Views` SHALL ≤ baseline + 50, jumlah bitmap avatar di cache SHALL sesuai batas 16 MB, dan aplikasi SHALL tidak crash. Baseline diambil setelah 3 rotasi pemanasan.

#### Scenario: Lulus 100 rotasi
- **WHEN** 100 rotasi dijalankan dan `dumpsys meminfo` dibandingkan dengan baseline
- **THEN** semua batas terpenuhi

#### Scenario: Rotasi saat sesi mic
- **WHEN** 20 rotasi dilakukan saat state `listening` dan `speaking` bergantian
- **THEN** tidak ada galat pengenal yang disebabkan rotasi dan tidak ada ujaran terpotong

### Requirement: Soak 24 jam
Dengan HP di dock, layanan tersambung, Home idle, dan siklus siang/malam normal, aplikasi SHALL berjalan 24 jam dengan nol crash dan nol ANR (tidak ada `FATAL EXCEPTION`, tidak ada ANR di `dumpsys dropbox`), tetap responsif di akhir (ketuk avatar membuka Listening dalam ≤ 1 detik), Total PSS akhir ≤ PSS jam ke-1 + 25 MB, dan proses/layanan tidak dimatikan sistem.

#### Scenario: Lulus soak
- **WHEN** soak 24 jam selesai
- **THEN** semua batas terpenuhi dan hasil (grafik PSS, suhu, log) dilampirkan di catatan verifikasi

### Requirement: Panas dan anggaran frame saat soak
Selama soak, suhu baterai SHALL dicatat tiap 5 menit dan ambang peringatan 42 °C SHALL ditandai; bila terlampaui secara berkelanjutan > 30 menit pada kecerahan siang, FPS idle dan kecerahan SHALL ditinjau ulang sebelum rilis. Rata-rata frame animasi idle SHALL ≤ 15 fps dan Mode Malam SHALL 0 fps berulang.

#### Scenario: Suhu dicatat
- **WHEN** soak berjalan
- **THEN** berkas log suhu dengan sampel tiap 5 menit tersedia dan puncaknya dilaporkan

### Requirement: Layanan latar tetap hidup
Layanan latar aplikasi SHALL tetap berjalan melewati optimalisasi baterai sistem selama soak dengan pengecualian baterai yang terdokumentasi sebagai prasyarat setup. Bila layanan dimatikan, Home SHALL menampilkan chip "Offline" dan tidak crash.

#### Scenario: Layanan mati
- **WHEN** layanan latar dihentikan paksa saat Home tampil
- **THEN** chip Offline tampil dan jam tetap berjalan tanpa crash

### Requirement: Berdampingan dengan aplikasi resmi
Aplikasi SHALL terpasang berdampingan dengan versi resmi, dan pairing versi resmi SHALL tetap utuh setelah v1 dipasang. `git diff` terhadap `vendor/muse-gadget-sdk` SHALL kosong.

#### Scenario: Dua aplikasi
- **WHEN** v1 dipasang di HP yang memiliki versi resmi
- **THEN** keduanya muncul di launcher dengan nama berbeda dan versi resmi tetap terhubung tanpa pairing ulang

#### Scenario: Vendor utuh
- **WHEN** `git diff -- vendor/muse-gadget-sdk` dijalankan
- **THEN** keluaran kosong
