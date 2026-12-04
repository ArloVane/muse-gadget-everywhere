# Sesi B — Amendemen spec v2: STT cloud untuk SEMUA suara

Konteks: sesi A sudah menghasilkan `PRD.md` §12, `openspec/changes/v2-power/` (proposal, design, tasks, 6 spec), dan `docs/IMPLEMENTATION-PLAN-v2.md`. Owner baru saja mengambil keputusan yang mengubah spec `voice-loop`. Sesi ini HANYA mengamendemen dokumen — jangan sentuh kode `app/src/main` dan jangan sentuh `vendor/`.

## Keputusan owner (final, jangan diperdebatkan di dokumen)
1. **Semua percakapan suara memakai STT cloud lewat Muse**: app merekam audio → Muse mengambil file-nya → Muse mentranskrip dengan model besar (Whisper Large v3 Turbo, faster-whisper di mesin Muse) → Muse menjawab → app bicara via TTS. Alasan: akurasi model besar jauh di atas Whisper Small lokal untuk Bahasa Indonesia.
2. **Router hybrid lokal/cloud DIBATALKAN.** WhisperIME turun status jadi **saklar cadangan manual di Pengaturan** (sudah terpasang, tidak dibangun apa-apa selain toggle + label) — bukan jalur otomatis.
3. **Fakta arsitektur yang harus tertulis jujur di spec**: gadget ini thin client — tanpa internet, Muse tidak terhubung sama sekali, jadi percakapan suara mati total di mode apa pun. Yang tetap hidup offline hanya perilaku lokal app: jam/Home, Mode Malam, timer lokal, kartu dari file terakhir yang tersinkron, pengumuman TTS offline. Jangan lagi ada klaim "fallback offline untuk percakapan".

## Yang diubah
- **`openspec/changes/v2-power/specs/voice-loop/spec.md`**: tulis ulang requirement seputar keputusan di atas. Tambahkan requirement perintah baru **`voice.record`**: rekam mikrofon ke file audio terkompresi (Opus/OGG, mono 16 kHz, durasi maksimum & indikator rekam yang jelas mengikuti prinsip privasi K9: mic hanya saat dipanggil + indikator) di workspace app, kembalikan path + metadata (durasi, ukuran). Definisikan kontrak putaran percakapan: record → ambil file → transkrip → jawab → `speech.say`. Target latensi ≤4 detik HANYA berlaku untuk pengumuman lokal; mode cloud dapat **budget latensi sendiri yang angkanya diisi dari hasil spike pengukuran** (tandai sebagai nilai yang menunggu spike, jangan mengarang angka final). Tambahkan requirement saklar cadangan WhisperIME di Pengaturan.
- **`openspec/changes/v2-power/design.md`**: tambahkan keputusan amendemen (nomor lanjutan dari 16 keputusan sesi A) yang merangkum 3 poin di atas + konsekuensi: satu pipeline suara tunggal yang dibangun & diuji.
- **`openspec/changes/v2-power/tasks.md`**: sesuaikan seksi voice-loop — hapus/tandai batal task router hybrid bila ada, tambahkan task `voice.record`, task saklar cadangan, dan pastikan ada **task spike pengukuran latensi & akurasi STT cloud** (rekam contoh kalimat Indonesia di F1 → ukur waktu kirim+transkrip ujung-ke-ujung dan WER kasar vs WhisperIME Small sebagai baseline). Perbarui hitungan total task.
- **`PRD.md` §12**: sesuaikan kriteria sukses voice-loop (cloud untuk semua suara; target 4 detik dicabut dari mode cloud dan diganti rujukan ke budget hasil spike; WhisperIME = cadangan manual).
- **`docs/IMPLEMENTATION-PLAN-v2.md`**: sesuaikan urutan sesi voice-loop + catat kebutuhan sisi Muse: model faster-whisper Large v3 Turbo disiapkan di mesin Muse sebagai bagian spike.
- Jalankan validasi struktur manual seperti sesi A (validator CLI tidak terpasang di mesin ini; cek header `ADDED Requirements`, SHALL, skenario) dan tulis laporan ke `docs/.sdd-v2/session-b-report.md`: file yang diubah, delta jumlah task, dan bunyi final kriteria latensi cloud.

Aturan main sama seperti sesi A: tetap di root repo, dokumen Bahasa Indonesia, `vendor/` tidak disentuh. Jawaban akhir = ringkasan perubahan.
