## ADDED Requirements

### Requirement: Mode Malam
Pengaturan Mode Malam SHALL memiliki tiga nilai: Otomatis (aktif selama Jam Tenang aktif; default), Selalu, Mati. Saat aktif, layar SHALL menampilkan layout A′: latar `#000000`, jam `clock.night` (168 sp) warna `night.clock` di tengah, chip alarm berikutnya hanya bila ada alarm ≤ 12 jam lagi, avatar `asta_sleep` 120 dp berfilter merah di pojok kanan-bawah tanpa animasi; tanpa edge hint, badge, glance, dan warna selain merah. Peralihan siang → malam SHALL berupa fade 3 detik (warna dan kecerahan, linear); jika layar baru menyala atau aplikasi baru tampil, peralihan SHALL langsung.

#### Scenario: Layout malam
- **WHEN** Mode Malam aktif
- **THEN** hanya jam merah, avatar tidur berfilter, dan (bila berlaku) chip alarm yang tampil di atas latar hitam

#### Scenario: Mati
- **WHEN** Mode Malam bernilai Mati dan Jam Tenang aktif
- **THEN** layar tetap memakai tema siang (efek suara/overlay Jam Tenang tetap berlaku)

### Requirement: Layout jam portrait malam
Pada portrait, jam malam SHALL ditumpuk jam di atas menit pada 168 sp, keduanya `night.clock`, tanpa trik opasitas, di sekitar 35–40% tinggi layar, dan SHALL tidak terpotong pada lebar 393 dp.

#### Scenario: Jam tidak terpotong
- **WHEN** Mode Malam aktif di portrait dengan jam "23:59"
- **THEN** kedua baris jam berada seluruhnya dalam area aman dan tidak terpotong

### Requirement: Kecerahan
Kecerahan jendela SHALL dapat diatur terpisah untuk siang (default 60%) dan malam (default 10%) lewat atribut kecerahan jendela tanpa akses root. Bila kecerahan malam di bawah batas minimum yang dicapai sistem, aplikasi SHALL menambahkan lapisan hitam perangkat lunak dengan opasitas 0–50% untuk mencapai kecerahan efektif yang diminta. Layar SHALL tetap menyala selama aplikasi tampil.

#### Scenario: Kecerahan malam
- **WHEN** Mode Malam aktif dan kecerahan malam diatur 10%
- **THEN** kecerahan efektif layar sebesar 10% dari kecerahan siang-maksimum yang dapat dicapai, memakai lapisan hitam bila perlu

### Requirement: Peredupan bertahap
Setelah 5 menit tanpa interaksi pada siang hari, kecerahan SHALL turun ke 40% dari nilai siang. Sentuhan atau suara SHALL mengembalikannya dalam ≤ 400 ms.

#### Scenario: Pemulihan
- **WHEN** layar telah diredupkan dan pengguna menyentuh layar
- **THEN** kecerahan kembali ke nilai siang dalam ≤ 400 ms

### Requirement: Pixel shift
Seluruh lapisan konten (termasuk jam, avatar, bar status, dan indikator privasi) SHALL bergeser ±6 dp dengan pola 3×3 (9 posisi) setiap 3 menit, termasuk pada Mode Malam. Posisi pola dan hitungan 3 menit SHALL tidak di-reset oleh rotasi atau pergantian layar. Pergeseran SHALL tidak pernah menaruh konten di pita poni.

#### Scenario: Siklus berlanjut saat rotasi
- **WHEN** pola berada di posisi ke-4 dan HP diputar
- **THEN** posisi tetap ke-4 setelah rotasi dan berlanjut ke posisi ke-5 pada interval berikutnya

#### Scenario: Sembilan posisi
- **WHEN** 27 menit berlalu
- **THEN** seluruh 9 posisi pola telah dipakai tepat sekali

### Requirement: Jam mati, sentuh untuk lihat
Opsi "Jam mati saat malam" (default mati) bila aktif SHALL membuat layar hitam total pada Mode Malam; sentuhan SHALL menampilkan jam dalam kecerahan redup selama 10 detik lalu memadamkannya kembali. Pada Mode Malam yang aktif, sentuhan tanpa opsi ini SHALL membangunkan layar ke kecerahan redup (bukan terang penuh) selama 10 detik.

#### Scenario: Sentuh untuk lihat
- **WHEN** opsi aktif, layar hitam, dan pengguna menyentuh layar
- **THEN** jam tampil redup 10 detik lalu layar kembali hitam

### Requirement: Nol animasi berulang saat malam
Pada Mode Malam aplikasi SHALL NOT menjalankan animasi berulang (0 fps terus-menerus). Hanya pergantian menit (1×/menit), pixel shift (1×/3 menit), dan sentuh-untuk-lihat yang SHALL diizinkan menggambar ulang layar.

#### Scenario: Pengukuran frame
- **WHEN** Mode Malam diukur selama 5 menit tanpa interaksi
- **THEN** jumlah penggambaran ulang layar ≤ 8 (5 pergantian menit + 2 pixel shift + margin 1) dan tidak ada animator aktif
