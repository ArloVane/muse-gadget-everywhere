# Sesi F — Bangun v2 gelombang 4: Voice loop cloud (tasks.md seksi 5, task 5.1–5.8, 5.6, 5.13)

Kamu user langsung di sesi ini. Kerjakan dari `openspec/changes/v2-power/tasks.md` seksi 5: **5.1, 5.2, 5.3, 5.4, 5.5, 5.6 (skripnya saja), 5.7, 5.8, 5.13**. Ikuti spec `openspec/changes/v2-power/specs/voice-loop/spec.md` (sudah diamendemen D17: STT cloud untuk semua suara, router hybrid DIBATALKAN), design.md v2, dan pola kode v1 + sesi C/D/E (kerangka `AstaCommands`, entri `SPECS` di `commands.py`, `AtomicJsonFile`, QuietGate D8, overlay avatar).

Isi gelombang ini: `LatencyTrace` murni (T0–T5, mode cloud|lokal, CSV maks 500 baris, tanpa transkrip/path), `VoiceRecorder` (Opus/OGG mono 16 kHz, max 30 dtk, `workspace/voice/`, retensi 10 menit/maks 3 berkas), perintah `voice.record` (indikator rekam K9 dari frame pertama, penolakan jujur: izin/Jam Tenang/mic sibuk), putaran percakapan penuh (ketuk → rekam → event `voice.audio` → Thinking → `speech.say` → SPEAKING, galat jujur + tombol ulang), pemasangan penanda latensi T0–T5, skrip `scripts/voice_latency_summary.py`, Pengaturan → Suara (bahasa TTS + status baca-saja), saklar cadangan WhisperIME manual (default mati, satu percabangan ke jalur v1, TANPA router otomatis), dan dokumen prasyarat setup (5.13).

## Aturan sesi
- Task 5.9, 5.10, 5.11, 5.12 adalah fase operator/device (pengukuran baseline butuh spike S3 dan percakapan nyata di device) — JANGAN dikerjakan, jangan dicentang.
- Tetap di root repo. `vendor/` dan `.github/workflows/` TIDAK disentuh. Tes yang sudah ada tidak diubah; tes baru ditambah untuk bagian murni (LatencyTrace, batas/retensi VoiceRecorder, validasi voice.record, percabangan saklar WhisperIME).
- Centang kotak task yang selesai di tasks.md.
- Tidak ada Android SDK di mesin ini: jangan jalankan gradle; verifikasi statis saja, tulis jujur di laporan apa yang baru bisa dibuktikan CI/device.
- Kontrak terkunci: rekaman TIDAK PERNAH dikirim sebagai base64 di dalam event — event `voice.audio` hanya membawa path + metadata; Muse mengambil berkasnya sendiri lewat `file.read`. Indikator rekam wajib tampil dari frame pertama (K9). Penolakan saat Jam Tenang mengikuti pengecualian interaksi owner 120 detik yang sama seperti QuietGate.
- Tulis laporan ke `docs/.sdd-v2/session-f-report.md`: task selesai per nomor, file diubah/dibuat, keputusan kecil, yang masih ❓.
- Jawaban akhir = ringkasan laporan itu.
