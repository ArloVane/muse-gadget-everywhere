# Prasyarat setup voice loop (v2, STT cloud)

Dokumen ini memenuhi requirement **Prasyarat setup** di spec `voice-loop` (change `v2-power`,
amendemen D17). Asta adalah *thin client* untuk percakapan suara: suara direkam di HP, lalu
Muse yang mentranskrip dan menjawab. **Tanpa internet atau tanpa koneksi ke Muse, percakapan
suara tidak berfungsi sama sekali** — termasuk saat saklar cadangan WhisperIME menyala, karena
jawaban tetap datang dari Muse. Tidak ada "mode offline" untuk percakapan.

Yang tetap hidup tanpa internet: jam/Home, Mode Malam, Jam Tenang, timer lokal, kartu dari
berkas terakhir yang tersinkron (dengan aturan kedaluwarsanya), dan pengumuman TTS offline
(SherpaTTS).

## Daftar prasyarat

| # | Prasyarat | Wajib? | Dicek di |
|---|-----------|--------|----------|
| 1 | Internet stabil + Muse terhubung (pairing resmi selesai) | Wajib | Pengaturan → Suara → "Koneksi Muse" |
| 2 | Penerusan event ke Muse menyala | Wajib | Panel Kontrol → Settings → "Forward device events and queued voice messages to the cloud" |
| 3 | Sisi Muse: faster-whisper model **Large v3 Turbo** siap dan menerima berkas OGG/Opus | Wajib | Spike S3 (task 1.11) |
| 4 | SherpaTTS + voice Piper bahasa Indonesia (`id_ID`), dipilih sebagai mesin TTS bawaan | Wajib | Pengaturan → Suara → "Mesin suara" & "Bahasa terpakai" |
| 5 | Izin mikrofon untuk Asta | Wajib | Pengaturan → Suara → "Izin mikrofon" |
| 6 | Pengecualian optimasi baterai untuk Asta | Wajib | Pengaturan Android (lihat langkah) |
| 7 | Asta sebagai launcher (Home) bawaan | Disarankan | Pengaturan Android (lihat langkah) |
| 8 | WhisperIME (`org.woheller69.whisper`) | **Opsional** — hanya untuk saklar cadangan manual | Pengaturan → Suara → "WhisperIME" |

## Langkah di HP (Pocophone F1, LineageOS 22.2)

1. **SherpaTTS** (`org.woheller69.ttsengine`): pasang, buka sekali, unduh voice Piper bahasa
   Indonesia (`id_ID`). Lalu *Pengaturan Android → Sistem → Bahasa → Output text-to-speech →
   Mesin pilihan → SherpaTTS*. Bahasa bawaan Asta sudah `id-ID` (bisa diganti di
   Pengaturan → Suara → "Bahasa suara bawaan"). Bila voice `id_ID` tidak ada, Asta memakai
   bahasa sistem dan Pengaturan → Suara menandainya.
2. **Izin mikrofon**: diminta otomatis saat avatar diketuk pertama kali. Bila pernah ditolak:
   *Pengaturan Android → Aplikasi → Asta → Izin → Mikrofon → Izinkan hanya saat aplikasi
   digunakan*.
3. **Baterai**: *Pengaturan Android → Aplikasi → Asta → Penggunaan baterai aplikasi →
   Tidak dibatasi*.
4. **Launcher bawaan**: *Pengaturan Android → Aplikasi → Aplikasi bawaan → Aplikasi layar
   utama → Asta*. (Atau tekan tombol Home lalu pilih Asta → "Selalu".)
5. **Penerusan event**: Pengaturan Asta → Asta → Panel Kontrol → Settings, lalu nyalakan
   "Forward device events and queued voice messages to the cloud". Tanpa ini Asta
   menolak percakapan dengan pesan jujur, karena event `voice.audio` tidak akan sampai ke Muse.
6. **WhisperIME (opsional)**: hanya bila ingin saklar *Pengenal suara lokal (cadangan)*.
   Saklar itu default **mati**, hanya diubah pemilik, dan tidak pernah dinyalakan otomatis.
   Akurasinya lebih rendah dan Muse tetap diperlukan untuk menjawab.

## Sisi Muse (disiapkan pada spike S3)

- Model faster-whisper **Large v3 Turbo** terpasang di mesin Muse dan bisa mentranskrip berkas
  OGG/Opus mono 16 kHz. Detail instalasi, batas ukuran, dan angka latensi dicatat di
  `docs/.sdd-v2/spike-s3.md` setelah spike selesai — **[MENUNGGU SPIKE S3]**.
- Alur yang diharapkan dari Muse untuk setiap event `voice.audio`:
  1. Event berisi **hanya** `path`, `duration_ms`, `size_bytes` (tanpa audio, tanpa teks).
  2. Muse membaca berkas lewat `file.read` (`path` dari event; bagian per 64 KiB dengan
     `offset`/`limit` sampai `eof`).
  3. Muse mentranskrip, menyusun jawaban, lalu memanggil `speech.say` (tanpa `language` →
     bahasa bawaan Asta).
- Muse juga boleh merekam sendiri lewat perintah `voice.record` (`max_seconds` 1–30, default
  15). Perintah ditolak bila izin mikrofon belum ada, rekaman lain berjalan, mikrofon dipakai
  aplikasi lain, layar Home Asta tidak tampil (indikator rekam wajib terlihat), atau Jam Tenang
  aktif tanpa interaksi pemilik dalam 120 detik terakhir.
- Berkas rekaman ada di `voice/` di workspace, dihapus otomatis setelah 10 menit atau bila lebih
  dari 3 berkas (terlama dibuang). Asta sendiri tidak pernah mengirim berkas ke mana pun.

## Pengukuran latensi

Setiap percakapan menulis satu baris angka (tanpa transkrip, teks jawaban, atau path) ke
`files/asta-state/voice-latency.csv` (maks 500 baris). Cara mengambil dan meringkas (p50/p95 per
tahap dan per mode): lihat docstring `scripts/voice_latency_summary.py`. Target ≤ 4 detik hanya
berlaku untuk **pengumuman lokal**; budget mode cloud menunggu angka spike S3.
