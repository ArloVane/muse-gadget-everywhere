# Laporan Sesi F — v2 gelombang 4: Voice loop cloud (seksi 5)

_6 Des 2026. Ruang lingkup sesuai brief: 5.1–5.8 (5.6 skripnya saja) + 5.13. Task 5.9–5.12
(fase operator/device, butuh spike S3) tidak dikerjakan dan tidak dicentang._

## Task selesai (dicentang di `tasks.md`)

| Task | Isi | Bukti |
|------|-----|-------|
| 5.1 | `LatencyTrace` murni: penanda T0–T5 (hanya nilai pertama yang dihitung), `mode` cloud/lokal, baris CSV `waktu_epoch,mode,T1-T0,…,sukses`, batas 500 baris + header, isi hanya angka | `LatencyTraceTest` (10 tes) |
| 5.2 | `VoiceRecorder` (MediaRecorder, OGG/Opus, mono, 16 kHz, 24 kbps) + aturan murni `VoiceRecordPolicy`: `max_seconds` 1–30 (default 15), nama netral `rec-<epoch>-<seq>.ogg` di `workspace/voice/`, retensi 10 menit / maks 3 berkas, metadata, deteksi rekaman kosong | `VoiceRecordPolicyTest` |
| 5.3 | Perintah `voice.record`: entri katalog Python (`VOICE_SPECS`) + handler Kotlin; indikator rekam tampil dulu, mic baru dibuka setelah frame itu tergambar (K9); penolakan: izin, rekaman lain berjalan, mic dipakai app lain, Jam Tenang tanpa interaksi 120 dtk (aturan sama dengan QuietGate), Home tidak tampil | `VoiceRecordPolicyTest` (urutan penolakan + `QuietGate.checkRecording`), `test_voice_loop.py` |
| 5.4 | Putaran percakapan: ketuk avatar → rekam (Listening + Selesai/Batal + lencana merah + penghitung) → event `voice.audio` (`notify:true`, hanya `path`/`duration_ms`/`size_bytes`) → Thinking sampai `speech.say` → SPEAKING. Galat jujur + tombol "Ulang": tanpa koneksi Muse (tidak merekam), izin ditolak, rekaman kosong/<300 ms/tanpa energi (tanpa `voice.audio`), galat perekam, tanpa jawaban 30 dtk | `VoiceLoopSessionTest` |
| 5.5 | Penanda terpasang: T0/T1 di perekam, T2 setelah emit `voice.audio`, T3 saat `file.read` pertama atas path rekaman (kait Python → Kotlin, opsional), T4 di `DeviceBridge` `speech.say`, T5 di `NativeMedia` `onStart`; mode lokal: T0 `onEndOfSpeech`, T1 `onResults`, T2 `voice.text` terkirim | review statis |
| 5.6 | `scripts/voice_latency_summary.py`: p50/p95 per tahap dan per mode + kolom gabungan T4−T2 bila T3 tak terdeteksi; cara ambil CSV via `adb` (root `su` / `run-as`) di docstring | uji asap dengan CSV contoh (hasil benar) |
| 5.7 | Pengaturan → Suara: pilihan bahasa TTS (id-ID default, en-US, ja-JP) + status baca-saja (mesin TTS/SherpaTTS, bahasa terpakai + fallback, koneksi Muse, izin mic, WhisperIME opsional) | `VoiceStatusTest` |
| 5.8 | Saklar "Pengenal suara lokal (cadangan)" (default mati, persisten di `AstaSettings.voiceBackup`, label spec persis) + satu percabangan di `HomeController.talk()` lewat `VoicePipeline.choose`; tanpa router; RecognitionService tak ada → "Pengenal suara tidak tersedia" | `VoiceLoopSessionTest` |
| 5.13 | `docs/VOICE-SETUP.md`: prasyarat (internet + Muse, penerusan event, faster-whisper Large v3 Turbo sisi Muse [MENUNGGU SPIKE S3], SherpaTTS id_ID, izin mic, baterai, launcher default, WhisperIME opsional) + alur yang diharapkan dari Muse | `check_docs.py`, `check_public.py` lolos |

## File

**Baru**
- `app/src/main/java/ai/muse/gadgeteverywhere/asta/voice/`: `LatencyTrace.kt`, `VoiceRecordPolicy.kt`, `VoiceRecorder.kt`, `VoicePipeline.kt` (+ `VoiceError`), `VoiceTurns.kt` (koordinator)
- `app/src/main/java/ai/muse/gadgeteverywhere/asta/ui/settings/VoiceStatus.kt`
- `app/src/main/python/androidtv/voice.py`
- Tes: `LatencyTraceTest.kt`, `VoiceRecordPolicyTest.kt`, `VoiceLoopSessionTest.kt`, `VoiceStatusTest.kt`, `androidtv/tests/test_voice_loop.py`
- `scripts/voice_latency_summary.py`, `docs/VOICE-SETUP.md`, laporan ini

**Diubah**
- Titik sentuh upstream: `DeviceBridge.kt` (1 cabang `WORKER_NAMES` di `invoke` + 1 baris penanda T4), `NativeMedia.kt` (1 panggilan penanda T5), `commands.py` (`VOICE_SPECS`), `runtime.py` (kait T3 pada `file.read`, tidak pernah melempar galat)
- Kode Asta: `AstaSession.kt` (`voiceError`, `failVoice`, `dismissError`, `beginRecording`/`endRecording`, `level`, `timeoutHold` + cek ulang 1 dtk), `QuietGate.kt` (`checkRecording`), `AstaSettings.kt` (`voiceBackup`), `AstaCommands.kt` (`WORKER_NAMES`/`dispatchWorker`), `AndroidSpeechEngine.kt` (penanda T0 lokal), `HomeController.kt`, `HomeViews.kt`, `PrivacyIndicator.kt`, `AstaText.kt`, `SettingsSections.kt`
- `openspec/changes/v2-power/tasks.md` (centang)
- `vendor/` dan `.github/` **tidak disentuh** (`git diff -- vendor` kosong). Tes lama tidak diubah.

## Keputusan kecil

1. **`voice.record` jalan di thread pekerja**, bukan di `DeviceBridge.dispatch` (jatah main thread 8 dtk tak cukup untuk rekaman 30 dtk). Konsekuensinya ada satu cabang tambahan di `DeviceBridge.invoke` — dicatat untuk audit D16 (task 9.1). Timeout katalog 50 dtk.
2. **`voice.record` dipisah ke `VOICE_SPECS`**, bukan `CUSTOM_SPECS`, karena tes lama mengunci `CUSTOM_SPECS` = 5 perintah v2.
3. **Tanpa layar Home tampil, tidak ada rekaman** (indikator K9 tak bisa ditampilkan). Saat merekam, kartu yang terbuka ditutup dan layar kembali ke Home; overlay Listening tetap tampil walau sisi malam. Home di-pause → rekaman dibatalkan.
4. **Lencana mic merah** (`accentRed`) + penghitung `0:00` hanya untuk rekaman cloud; pengenal v1 tetap memakai warna privasi v1. Token tema tidak diubah.
5. **Galat suara memakai `VoiceError` terpisah** dari `ErrorCause` v1 (kalimat "Tidak ada koneksi ke Muse — …" mengandung "Muse", yang dilarang tes v1 untuk `ErrorCause`). Ditambah satu galat jujur di luar daftar spec: penerusan event ke Muse (`notify_muse`) mati → percakapan ditolak sebelum merekam, karena `voice.audio` tak akan sampai.
6. **Rekaman lewat perintah** tidak menghasilkan baris latensi dan avatar kembali idle setelah selesai (Muse menerima hasilnya langsung); hanya putaran ketuk yang dihitung sebagai percakapan.
7. **Timeout mesin yang "ditahan"** (Listening saat merekam, Thinking saat menunggu jawaban) dicek ulang tiap 1 dtk, tidak dibuang — avatar tak bisa macet.
8. **Tanpa T3**, kolom `T3-T2` dan `T4-T3` dibiarkan kosong (jujur); skrip menurunkan T4−T2 dari total.
9. **Kolom negatif tidak pernah ditulis** (dikosongkan). Penulisan CSV di thread I/O terpisah, tulis-ke-`.tmp` lalu rename (bukan `AtomicJsonFile`, karena berkasnya CSV).
10. Bentuk event `voice.audio` mengikuti kontrak terkunci: tidak ada base64/audio/teks di event; Muse mengambil berkas sendiri lewat `file.read`.

## Verifikasi — apa adanya

- **Python**: pytest tidak terpasang dan instal paket ditolak di mesin ini, jadi tes dijalankan lewat stub `pytest` minimal: `test_voice_loop` (22 kasus), `test_v2_commands` (24) dan `test_custom_commands` (25) **lolos**. `runtime.py` dapat diimpor. `test_runtime.py` (butuh fixture pytest asli) **belum dijalankan** → menunggu CI.
- **Skrip repo**: `check_docs.py`, `check_public.py`, `audit_strings.py` lolos; skrip ringkasan diuji asap dengan CSV contoh (p50/p95 dan kolom gabungan benar).
- **Kotlin**: tidak ada Android SDK/JDK/kotlinc di mesin ini → **belum dikompilasi dan tes JVM belum dijalankan**. Hanya review statis manual. Yang baru bisa dibuktikan CI: kompilasi, lint (termasuk `NewApi`/`InlinedApi` di `VoiceRecorder`), dan 4 berkas tes JVM baru.
- **Device**: belum ada. Yang baru bisa dibuktikan di F1: OGG/Opus benar-benar terbentuk dan terbaca `file.read`, indikator tampil sebelum mic menyala, deteksi "mic dipakai app lain", alur penuh dengan Muse, penanda T3 lewat Chaquopy.
- **Review `code-reviewer`**: belum dijalankan di sesi ini; dijadwalkan di task 9.3 (review seluruh cabang).

## Masih ❓

- **Ambang energi** "rekaman kosong" (`MIN_PEAK_AMPLITUDE` = 600) adalah nilai awal konservatif, belum diukur — perlu disetel dari data S3/baseline.
- **Pemenggalan karena hening** sengaja tidak diaktifkan (spec: [MENUNGGU SPIKE S3]).
- **Deteksi mic sibuk** memakai `AudioManager.activeRecordingConfigurations` — perlu dicek di LineageOS apakah layanan sistem (mis. hotword) memicu positif palsu.
- **Pengiriman event ke Muse** di `service.py` berjarak minimal 5 dtk antar event dan hanya jalan bila `notify_muse` menyala; ini bisa menambah latensi T2→T3. Perlu dilihat di baseline (5.9) sebelum menyetel apa pun.
- **Batas ukuran dan cara baca biner `file.read`** untuk berkas OGG masih menunggu spike S3 (1.11).
- **Ambil CSV lewat Panel Kontrol** belum dibangun (hanya `adb`); bila memang dibutuhkan, jadi tugas terpisah.
- Pada sisi malam, overlay Listening saat merekam memakai warna normal (bukan merah-saja) demi K9 — perlu konfirmasi desain bila mengganggu.
