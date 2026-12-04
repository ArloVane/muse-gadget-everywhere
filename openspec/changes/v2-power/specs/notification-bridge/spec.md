## ADDED Requirements

### Requirement: Spike S1 sebagai gerbang
Sebelum kode fitur apa pun dibangun, tim SHALL menjalankan spike S1 pada Pocophone F1 (LineageOS 22.2 / Android 15), tanpa root, dengan APK yang di-sideload (bukan dari toko). Spike SHALL membuktikan, dan hasilnya SHALL dicatat di `docs/.sdd-v2/spike-s1.md` dengan bukti (log/tangkapan): (a) izin "Akses notifikasi" dapat diberikan, termasuk langkah "restricted settings" bila diperlukan; (b) `onListenerConnected` aktif setelah reboot dan setelah pembaruan app (dengan `requestRebind` bila perlu); (c) notifikasi dari ≥ 3 sumber berbeda (minimal satu app pihak ketiga nyata, satu kalender, satu notifikasi uji) diterima ≤ 2 detik dengan `packageName`, judul, dan teks; (d) perilaku redaksi konten sensitif Android 15 (mis. OTP) tercatat apa adanya; (e) koneksi bertahan ≥ 24 jam dengan pengecualian baterai, tanpa terputus; (f) tanpa root dan tanpa mengubah `vendor/`. Spike LOLOS bila (a)–(c), (e), dan (f) terpenuhi (d hanya dicatat). Spike GAGAL bila salah satu dari (a)–(c), (e), atau (f) tidak terpenuhi dan tidak ada jalan tanpa root.

#### Scenario: Lolos
- **WHEN** (a)–(c), (e), (f) terpenuhi
- **THEN** `spike-s1.md` menyatakan LOLOS dan bagian bersyarat di bawah berlaku

#### Scenario: Gagal
- **WHEN** izin tidak dapat diberikan tanpa root pada APK sideload
- **THEN** `spike-s1.md` menyatakan GAGAL, event proaktif ke-4 dan seluruh requirement bersyarat di spec ini dicoret lewat revisi tasks/spec, dan PRD §12 mencatat alasannya

### Requirement: Jembatan Notifikasi dengan allowlist (bersyarat S1 lolos)
Bila S1 LOLOS, aplikasi SHALL menyediakan `NotificationListenerService` yang hanya memproses notifikasi dari paket yang ada di allowlist Pengaturan → Privasi → Notifikasi (default kosong; tidak ada yang diteruskan sebelum pemilik menambahkan paket). Untuk paket di allowlist, layanan SHALL mengemit event lokal `notification.posted {pkg, app, title, key}` dengan `notify:true`; isi `text` hanya disertakan bila pemilik mengaktifkan "Sertakan isi" untuk paket itu. Layanan SHALL tidak menyimpan judul/isi ke penyimpanan permanen, SHALL tidak memproses notifikasi `ongoing`, grup ringkasan, atau milik aplikasi sendiri, dan SHALL menghapus dedupe per `key` setelah 10 menit. Notifikasi yang kontennya disamarkan sistem SHALL diteruskan seperti adanya (tanpa mencoba menebak isi).

#### Scenario: Paket di allowlist
- **WHEN** LINE ada di allowlist dan sebuah pesan masuk
- **THEN** `notification.posted` dikemit dengan paket dan judul; isi hanya bila "Sertakan isi" aktif

#### Scenario: Bukan allowlist
- **WHEN** notifikasi datang dari paket yang tidak ada di allowlist
- **THEN** tidak ada event dan tidak ada log isi

#### Scenario: Allowlist kosong
- **WHEN** pemilik baru memberi akses notifikasi dan belum memilih paket
- **THEN** tidak ada yang diteruskan

### Requirement: Event proaktif ke-4 "notif penting" (bersyarat S1 lolos)
Bila S1 LOLOS, engine SHALL mendukung event ke-4: untuk notifikasi dari paket allowlist yang bertanda "Penting" di Pengaturan, engine SHALL menampilkan satu kartu berisi nama aplikasi dan judul (tanpa isi) melewati `DeliveryGate` yang sama (Jam Tenang, Mode Tamu — konten notifikasi dianggap `private`, batas frekuensi), maks 3 kartu per jam. Tidak ada ucapan otomatis.

#### Scenario: Penting dan terlihat
- **WHEN** notifikasi dari paket bertanda Penting masuk, bukan Jam Tenang, Mode Tamu mati
- **THEN** kartu app+judul tampil ≤ 5 detik dan tidak diucapkan

#### Scenario: Mode Tamu
- **WHEN** Mode Tamu aktif
- **THEN** kartu ditunda; event `notification.posted` ke Muse tetap mengikuti allowlist

### Requirement: Saklar dan pencabutan
Pengaturan SHALL menyediakan saklar utama "Jembatan Notifikasi" (default mati) yang menghentikan semua pemrosesan seketika, dan tombol yang membuka halaman sistem Akses Notifikasi untuk mencabut izin. Layar SHALL menampilkan status koneksi layanan secara jujur (terhubung/tidak).

#### Scenario: Saklar mati
- **WHEN** saklar dimatikan
- **THEN** tidak ada event notifikasi dikemit meskipun izin sistem masih ada
