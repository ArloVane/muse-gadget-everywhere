## ADDED Requirements

### Requirement: Mode orientasi
Pada mode Otomatis, aplikasi SHALL mengikuti sensor ke empat arah (landscape, landscape terbalik, portrait, portrait terbalik) sejauh yang diizinkan sistem; Kunci landscape SHALL hanya mengizinkan dua arah landscape; Kunci portrait SHALL hanya mengizinkan dua arah portrait. Perubahan pilihan SHALL berlaku seketika dan tersimpan. Perilaku nyata orientasi sensor penuh (termasuk portrait terbalik dan interaksinya dengan kunci rotasi sistem) SHALL diverifikasi di device dan hasilnya dicatat.

#### Scenario: Kunci landscape
- **WHEN** mode Kunci landscape dan HP diputar ke posisi tegak
- **THEN** layar tetap landscape

#### Scenario: Otomatis ke portrait terbalik
- **WHEN** mode Otomatis dan sistem melaporkan portrait terbalik
- **THEN** layout portrait dipakai dengan inset poni di sisi bawah

### Requirement: Pemilihan layout dari rasio layar
Layout SHALL dipilih dari rasio layar saat ini (tinggi > lebar → portrait, selain itu landscape), bukan dari nama orientasi, dan hanya berganti ketika sistem menyatakan perubahan konfigurasi (bukan dari pembacaan sensor sendiri).

#### Scenario: Konfigurasi berubah
- **WHEN** sistem melaporkan perubahan ukuran layar dari 817×393 dp ke 393×817 dp
- **THEN** layout portrait dibangun dan layout landscape dilepas

### Requirement: Rotasi tanpa memutus sesi
Rotasi SHALL NOT menghancurkan dan membuat ulang activity utama dan SHALL NOT memutus sesi mikrofon, ujaran TTS, koneksi layanan, maupun timer auto-kembali. Pada rotasi saat state `listening`, mikrofon SHALL tetap merekam tanpa jeda yang terdengar dan hasil ucapan SHALL tetap diterima; pada `speaking`, TTS SHALL berlanjut tanpa mengulang ujaran dan caption tidak diulang. Bila activity ternyata dibuat ulang oleh sistem untuk alasan lain, sesi mikrofon dan TTS SHALL tetap dimiliki objek yang hidup lebih lama dari view sehingga tidak terputus.

#### Scenario: Putar saat Listening
- **WHEN** HP diputar dari landscape ke portrait saat state `listening` dan pengguna melanjutkan berbicara
- **THEN** pengenal tidak melaporkan galat, indikator mic tidak hilang lebih dari satu frame, dan teks ucapan diterima di akhir

#### Scenario: Putar saat Speaking
- **WHEN** HP diputar saat TTS mengucapkan kalimat 20 detik
- **THEN** ujaran selesai sekali tanpa mengulang atau terpotong dan caption tidak dimulai ulang

#### Scenario: Koneksi tetap
- **WHEN** HP diputar 10 kali berturut-turut saat layanan tersambung
- **THEN** status koneksi tidak pernah berubah menjadi terputus

### Requirement: Keadaan dipertahankan saat rotasi
Rotasi SHALL mempertahankan: layar yang terbuka (A–F), overlay aktif, pose dan fase napas avatar, posisi gulir (per item), isi kolom yang sedang diedit, state pixel shift, dan hitungan auto-kembali.

#### Scenario: Pengaturan tetap terbuka
- **WHEN** HP diputar saat bagian Tampilan di F terbuka
- **THEN** bagian Tampilan tetap terbuka dengan nilai slider sama

### Requirement: Transisi rotasi
Pada siang hari, rotasi SHALL memakai crossfade (bukan putaran dengan pojok hitam), dan setelah layout baru tampil avatar melakukan satu "loncat" kecil pergantian state; total ≤ 600 ms. Pada Mode Malam/Jam Tenang rotasi SHALL berupa potong langsung tanpa membangunkan layar, tanpa perubahan kecerahan, dan tanpa loncatan avatar. Rotasi SHALL NOT dianggap sebagai reaksi "HP dibalik".

#### Scenario: Malam
- **WHEN** HP diputar saat Mode Malam aktif
- **THEN** layout baru tampil seketika tanpa animasi dan kecerahan tidak berubah

### Requirement: Pelepasan sumber daya layout lama
Sebelum membangun layout baru, semua animator, handler, dan listener milik pohon view lama SHALL dihentikan dan dilepas, sehingga pohon view lama dapat dikumpulkan oleh GC.

#### Scenario: Tanpa pohon view yatim
- **WHEN** HP diputar 10 kali dan GC dipicu
- **THEN** jumlah objek view dan activity pada `dumpsys meminfo` kembali ke angka awal (±5 view)
