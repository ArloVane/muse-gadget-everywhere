## 1. Spike kelayakan (gerbang — kerjakan PERTAMA, hasil menentukan spec)

Semua butir di bagian ini butuh device (Pocophone F1) dan tidak boleh melewatkan CI/lint; kode spike hidup di cabang/aplikasi uji terpisah dan tidak masuk `main`.

- [ ] 1.1 S1: siapkan APK uji `NotificationListenerService` minimal (log saja) dan pasang di device target tanpa root
- [ ] 1.2 S1: izin "Akses notifikasi" untuk APK sideload — catat langkah "restricted settings" Android 15/LineageOS 22.2
- [ ] 1.3 S1: uji ≥ 3 sumber (app pihak ketiga nyata, kalender, notifikasi uji), ukur latensi terima ≤ 2 dtk dan kolom `packageName`/judul/teks
- [ ] 1.4 S1: uji bertahan setelah reboot dan setelah pembaruan app (`onListenerConnected`, `requestRebind`)
- [ ] 1.5 S1: catat perilaku redaksi konten sensitif Android 15 (mis. OTP) apa adanya
- [ ] 1.6 S1: jalankan ≥ 24 jam dengan pengecualian baterai; catat putus/sambung
- [ ] 1.7 S2: tambah `text-recognition-japanese` di cabang spike; kumpulkan ≥ 20 foto nyata dari pemilik + transkripsi acuan
- [ ] 1.8 S2: ukur CER (Jepang vs Tionghoa), waktu p50/p95 pada 2048 px, ukuran APK, dan mode pesawat
- [ ] 1.9 Putusan gerbang: tulis `docs/.sdd-v2/spike-s1.md` dan `spike-s2.md` (LOLOS/GAGAL + bukti); bila GAGAL, coret bagian bersyarat di tasks/spec/PRD §12 dan jalankan `openspec validate v2-power`
- [x] 1.10 Probe pendamping (bukan gerbang scope): daftarkan satu perintah uji tanpa titik di katalog dan konfirmasi cloud Muse menerimanya; bila ditolak, putuskan konstanta awalan `asta.` sebelum bagian 3
- [x] 1.11 S3 (STT cloud): siapkan model faster-whisper Large v3 Turbo di mesin Muse (sisi Muse), uji menerima berkas OGG/Opus mono 16 kHz, dan verifikasi cara `file.read` memberi data biner + batas ukurannya
- [ ] 1.12 S3 (SEBAGIAN 6 Des 2026: 1 kalimat terukur ujung-ke-ujung, WER kasar ±18%, lihat docs/.sdd-v2/spike-s3.md; korpus ≥30 kalimat masih terbuka): rekam ≥ 30 kalimat Indonesia di F1 (pendek/panjang, angka, nama, campuran Inggris/Jepang; ruang tenang dan agak bising) dengan perekam prototipe; ukur waktu kirim + transkrip ujung-ke-ujung (p50/p95, dengan rincian waktu transkrip dari sisi Muse) dan WER kasar vs WhisperIME Small sebagai baseline pada kalimat yang sama
- [x] 1.13 S3 (SELESAI 6 Des 2026 — budget diisi dari keputusan owner menerima model hangat ±34 dtk; korpus 30 kalimat 1.12 tetap terbuka sebagai pelengkap, bukan gerbang): spike-s3.md ditulis dan latensi terukur dicatat di spec; budget resmi TIDAK diisi — dieskalasi ke owner karena transkrip 34 dtk di CPU VM, lihat spike-s3.md): tulis `docs/.sdd-v2/spike-s3.md` (data, WER, latensi) dan isi angka budget latensi cloud + ambang hening ke `specs/voice-loop/spec.md` dan PRD §12 (cabut tanda **[MENUNGGU SPIKE S3]**); bila budget tak dapat dipenuhi, eskalasi ke Asta dengan data (jangan melonggarkan sendiri)

## 2. Infrastruktur & perbaikan v1.1

- [x] 2.1 Manifest `HomeActivity`: tambah filter MAIN + category HOME + DEFAULT (spec `home-launcher`); tes lint manifest
- [x] 2.2 `AstaSettings`: kunci baru `ttsLanguage` (default `id-ID`), `guest`, `proactive.*` + uji default dan pemulihan setelah restart
- [x] 2.3 `NativeMedia.speak`: bahasa bawaan dari `AstaSettings.ttsLanguage`, `language_fallback`, `speech.status` melapor bahasa terpakai + uji
- [x] 2.4 Kerangka `AstaCommands` (fasad) + satu cabang di `DeviceBridge.dispatch` + daftar `NAMES`
- [x] 2.5 `commands.py`: pola entri `SPECS` untuk perintah custom + tes Python validasi/katalog di `tests/`
- [x] 2.6 Utilitas `AtomicJsonFile` (tulis atomik + `.bak` + batas ukuran + pagar `workspaceFile`) dipakai semua berkas baru + uji
- [x] 2.7 Tambah tes JVM/Python baru ke CI bila belum tercakup; CI hijau (matrix universal + modern) — run e4bd1e4 sukses penuh 4 Des 2026, termasuk jalur signing kunci stabil

## 3. Perintah custom (custom-commands)

- [x] 3.1 `glance.set`: parser/validator murni + penulisan `glance.json` atomik + entri `SPECS` + uji batas (80/60/ttl)
- [x] 3.2 Kolom `private` pada `GlanceFile.parse` + `GlanceSelector` menghormati Mode Tamu + uji (tes v1 tidak diubah)
- [x] 3.3 `TimerStore` murni (set/ganti id/cancel/status, batas 5, kedaluwarsa) + `timers.json` + uji
- [x] 3.4 Aturan pemulihan timer (lewat ≤ 10 mnt bunyi sekali "terlambat"; > 10 mnt senyap) + uji
- [x] 3.5 Pelaksana timer: `Handler` tepat waktu + tick engine, hitung mundur di kartu glance, uji ±1 dtk
- [x] 3.6 Bunyi selesai: `RingtoneManager.TYPE_ALARM` + `USAGE_ALARM`, berhenti saat disentuh/60 dtk, ucapan "Timer <label> selesai", event `timer.done`
- [x] 3.7 Pengecualian timer dari `QuietGate` tanpa menimpa overlay Listening + uji
- [x] 3.8 Entri `SPECS` `timer` (+ `action`) dan cabang `AstaCommands`
- [x] 3.9 `NoteStore` murni (add/list/delete/clear, 20 catatan, 280 karakter, `.bak` saat rusak) + `notes.json` + uji
- [x] 3.10 Entri `SPECS` `note` + kartu "Catatan disimpan" 6 dtk
- [x] 3.11 `QuickActionsFile` parse/validasi (≤ 4, id unik, ikon dikenal) + `quick-actions.json` + uji
- [x] 3.12 Entri `SPECS` `quick_actions` + cabang `AstaCommands`
- [x] 3.13 Layar E (Alat): tombol besar dari berkas, tombol tetap "Catatan", keadaan kosong v1 dipertahankan, landscape + portrait
- [x] 3.14 Ketuk quick action → `quick_action.tapped` (notify) + kartu "Terkirim"
- [x] 3.15 Daftar catatan di E → Catatan (terbaru-dulu, hapus per item), auto-kembali 30 dtk v1
- [x] 3.16 `MoodMapper` murni (nama→pose, ttl 5–3600, `clear`) + uji
- [x] 3.17 `AvatarStateMachine`: event `MoodOverride` + matriks (tak menimpa LISTENING/SPEAKING/THINKING, tak membangunkan dari `sleep` Jam Tenang) — uji tambahan, tes v1 tidak diubah
- [x] 3.18 Entri `SPECS` `mood` + cabang `AstaCommands`
- [ ] 3.19 Tes instrumentasi: lima perintah lewat `LocalClient` di device (bukan hanya JVM)
- [ ] 3.20 Verifikasi nyata: kelima perintah dipanggil dari Muse cloud sekali per perintah, hasil dicatat

## 4. Proactive Engine (proactive-engine)

- [x] 4.1 `ProactiveInputs` + parser murni `briefing.json`, `winddown.json`, `reminders.json` (valid/rusak/kedaluwarsa/oversize/item rusak) + uji
- [x] 4.2 `Ledger` (berkas `filesDir/asta-state/proactive-ledger.json`, pembersihan 14 hari, tahan restart) + uji
- [x] 4.3 `DeliveryGate` murni (Jam Tenang, Mode Tamu, batas harian 6, jeda 10 mnt, per-id sekali, overlay aktif) + uji matriks
- [x] 4.4 `ProactivePlanner.plan` murni: briefing (pemicu bangun a/b, umur ≤ 18 j), wind-down (target & lead & tunda 2×), pengingat (H-n, slot, gabung, buang > 2 hari) + uji
- [x] 4.5 Penggabungan setelah Jam Tenang menjadi satu kartu ringkasan + uji
- [x] 4.6 `ProactiveEngine` (single-thread, tick 30 dtk) dimulai/dihentikan di `GadgetService` + `WorkspaceWatcher` di luar siklus Home
- [x] 4.7 `DeliveryExecutor`: kartu via `CardOverlay`, ucapan via `NativeMedia.speak`, redup via `NightController`, tombol → event
- [x] 4.8 Mode Tamu: saklar Pengaturan → Privasi, chip bar status, persisten, penyaring konten `private` + uji
- [x] 4.9 Briefing pagi: sinyal "bangun" dari `AstaSession` (sentuhan pertama sejak akhir Jam Tenang / 04:00) + kartu + ucapan bersyarat
- [x] 4.10 Wind-down: mengikuti jendela dinamis/`winddown.json`, Mode Malam lebih awal, kartu "Ya, tidur"/"Nanti 15 menit", event `winddown.accepted`
- [x] 4.11 Pengingat tagihan & langganan: kartu + satu kalimat ucapan (bukan Jam Tenang), penanda privat
- [x] 4.12 Kontrak berkas didokumentasikan untuk penulis Muse (`docs/` contoh JSON valid untuk tiga berkas)
- [ ] 4.13 Tes instrumentasi: engine hidup saat Home berhenti; jam sistem/zona berubah memicu evaluasi ulang
- [ ] 4.14 Verifikasi di device: tick bertahan di balik Doze/optimasi baterai (cadangan `AlarmManager` bila perlu)

## 5. Voice loop Indonesia — STT cloud untuk semua suara (voice-loop, diamendemen D17)

Catatan amendemen: router hybrid lokal/cloud dibatalkan (tidak ada task router; versi lama tidak punya task router terpisah, dan 5.1–5.9 lama yang berbasis STT lokal diganti pipeline rekam→cloud). Hasil spike S3 (1.11–1.13) harus ada sebelum 5.9.

- [x] 5.1 `LatencyTrace` murni (penanda T0–T5, kolom `mode` cloud|lokal, selisih, baris CSV, batas 500 baris, tanpa transkrip/path) + uji
- [x] 5.2 `VoiceRecorder`: Opus/OGG mono 16 kHz, `max_seconds` 1–30, berkas di `workspace/voice/`, metadata (durasi, ukuran), retensi 10 menit/maks 3 berkas, batal/selesai + uji bagian murni (batas, penamaan, retensi, metadata)
- [x] 5.3 Perintah `voice.record`: entri `SPECS` (validasi `max_seconds`) + cabang `AstaCommands`; indikator rekam K9 pada frame pertama; penolakan (izin, sedang merekam, mic dipakai, Jam Tenang tanpa interaksi) + uji
- [x] 5.4 Putaran percakapan: ketuk avatar/mic → rekam → event `voice.audio` (`notify:true`, hanya path+metadata) → overlay Thinking sampai `speech.say` pertama → SPEAKING; galat jujur (tanpa koneksi Muse, izin ditolak, rekaman kosong/<300 ms, jawaban 30 dtk) + tombol "ulang" + uji
- [x] 5.5 Pasang penanda: `VoiceRecorder` (T0, T1), emit `voice.audio` (T2), deteksi `file.read` pertama atas path rekaman (T3, opsional), `DeviceBridge speech.say` (T4), `NativeMedia onStart` (T5); penanda mode lokal sesuai definisi v1
- [x] 5.6 Ambil berkas CSV lewat `adb`/Panel Kontrol; skrip ringkas p50/p95 per tahap dan per mode (`scripts/voice_latency_summary.py`) — sesi F: skrip + petunjuk `adb` di docstring; ambil lewat Panel Kontrol tidak dibangun
- [x] 5.7 Pengaturan → Suara: bahasa TTS (default id-ID); status baca-saja (SherpaTTS, koneksi Muse, izin mic, WhisperIME opsional)
- [x] 5.8 Saklar cadangan WhisperIME di Pengaturan → Suara: toggle (default mati, persisten) + label cadangan manual + satu percabangan ke jalur v1 (`SpeechListener` → `voice.text`, `mode=lokal`); tanpa router otomatis + uji
- [ ] 5.9 (SEBAGIAN 6 Des: 4/20 percakapan langsung Groq, transkrip 1,08–1,34 dtk — bukti di docs/.sdd-v2/spike-s3.md) Pengukuran baseline cloud ≥ 20 percakapan terhadap budget hasil spike; putuskan: lanjut / eskalasi bila di luar budget
- [ ] 5.10 Penyetelan terukur (ambang hening, bitrate/ukuran berkas, kalimat pertama lebih dulu, pra-pemanasan TTS) hanya atas dasar data baseline
- [ ] 5.11 (SEBAGIAN 6 Des: 4/10 percobaan berturut-turut sukses) Uji keberhasilan: 10 percobaan berturut-turut (≥ 9 sukses), 20 percakapan cloud terhadap budget spike, dan 20 pengumuman lokal (p50 ≤ 4000 ms); hasil dicatat
- [ ] 5.12 Uji tanpa internet: percakapan ditolak jujur tanpa merekam, saklar cadangan tidak memulihkan percakapan, dan perilaku lokal (jam/Home, Mode Malam, timer lokal, kartu berkas tersinkron, TTS offline) tetap hidup
- [x] 5.13 Dokumen prasyarat setup (internet + Muse, model faster-whisper Large v3 Turbo di sisi Muse, SherpaTTS id_ID, izin mic, pengecualian baterai, WhisperIME opsional, langkah ganti launcher default)

## 6. Jembatan Notifikasi (BERSYARAT — hanya bila S1 lolos; jika GAGAL, hapus bagian ini di 1.9)

- [ ] 6.1 `NotificationFilter` murni (allowlist, ongoing/grup/diri-sendiri, dedupe 10 mnt) + uji
- [ ] 6.2 `NotificationListenerService` + manifest (izin sistem, tanpa penyimpanan permanen) + `requestRebind`
- [ ] 6.3 Event `notification.posted` (isi hanya bila "Sertakan isi") ke `events.emit` notify
- [ ] 6.4 Pengaturan → Privasi → Notifikasi: saklar utama (default mati), allowlist, "Sertakan isi", "Penting", status koneksi, tombol buka akses sistem
- [ ] 6.5 Event proaktif ke-4: kartu app+judul lewat `DeliveryGate` (maks 3/jam, privat) + uji
- [ ] 6.6 Tes instrumentasi dan uji manual: allowlist kosong → nol event, saklar mati → nol event
- [ ] 6.7 Verifikasi di device pada akhir; catat perilaku redaksi Android 15

## 7. Vision Lens (BERSYARAT — hanya bila S2 lolos; jika GAGAL, hapus bagian ini di 1.9)

- [ ] 7.1 `vision.analyze`: parameter `script` (`ja|zh|latin`, default `ja`) di `SPECS` + Kotlin; recognizer Jepang; uji penolakan nilai lain
- [ ] 7.2 Tile "Lens" di E + alur kamera → OCR → kartu hasil (+ "Tanya Asta" → `vision.text`)
- [ ] 7.3 Keadaan kosong/izin ditolak jujur + uji
- [ ] 7.4 Verifikasi di device dengan set foto S2 dan mode pesawat

## 8. Verifikasi, stabilitas, dan soak

- [ ] 8.1 Seluruh uji JVM + Python hijau di CI (universal + modern), lint bersih
- [ ] 8.2 Tes instrumentasi v2 dijalankan di device; hasil dicatat
- [ ] 8.3 Soak 24 jam dengan engine aktif, timer, dan percakapan sesekali: nol crash/ANR, memori tidak naik terus (`scripts/soak_sample.sh`)
- [ ] 8.4 Cek `dumpsys dropbox` untuk FATAL/ANR setelah soak (celah skrip soak v1)
- [ ] 8.5 Uji skenario Jam Tenang dari awal ke akhir: wind-down → Jam Tenang → briefing pagi dengan Mode Tamu mati dan hidup
- [ ] 8.6 Uji Mode Tamu: tak ada konten keuangan tampil/terucap saat aktif
- [ ] 8.7 Uji rotasi 100× dengan timer berjalan dan kartu proaktif tampil (tak ada kebocoran/penghentian engine)
- [ ] 8.8 Pasang berdampingan dengan versi resmi; pairing resmi utuh; vendor diff kosong

## 9. Penutup

- [ ] 9.1 Audit titik sentuh upstream (`DeviceBridge`, `NativeMedia`, `GadgetService`, `commands.py`, manifest) sesuai D16; `git diff -- vendor/muse-gadget-sdk` kosong
- [ ] 9.2 Audit string pengguna (tanpa "Muse" generik) untuk teks v2 + `scripts/audit_strings.py`
- [ ] 9.3 Review `code-reviewer` seluruh cabang; perbaiki temuan serius
- [ ] 9.4 Perbarui PRD §12 (kriteria tercentang), `HANDOVER.md`, arsipkan change bila disetujui Asta
- [ ] 9.5 Laporan akhir v2 (hasil spike, latensi, soak, hal yang tidak lolos)
