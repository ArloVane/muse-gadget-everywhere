# Sesi E — Bangun v2 gelombang 3: Proactive Engine (tasks.md seksi 4, task 4.1–4.12)

Kamu user langsung di sesi ini. Kerjakan **seksi 4 task 4.1–4.12** dari `openspec/changes/v2-power/tasks.md`, mengikuti spec `openspec/changes/v2-power/specs/proactive-engine/spec.md`, design.md v2 (arsitektur hybrid: Muse = konten lewat `briefing.json`/`winddown.json`/`reminders.json`, app = waktu & perilaku), dan pola kode v1 + sesi C/D (QuietGate D8, `AtomicJsonFile`, `CardOverlay`, `NativeMedia.speak`, `NightController`, saklar `proactive.*` & `guest` di `AstaSettings` — sudah ada dari sesi C).

Inti gelombang ini: parser input murni, `Ledger` tahan restart, `DeliveryGate` murni (Jam Tenang + Mode Tamu + batas 6/hari + jeda 10 menit + per-id sekali + overlay aktif), `ProactivePlanner` murni, penggabungan pasca-Jam-Tenang, `ProactiveEngine` tick 30 detik di `GadgetService`, `DeliveryExecutor`, Mode Tamu end-to-end (saklar Privasi + chip + penyaring `private`), briefing pagi, wind-down, pengingat tagihan, dan dokumentasi kontrak berkas untuk penulis Muse (4.12, contoh JSON valid di `docs/`).

## Aturan sesi
- Komponen murni (parser, Ledger, Gate, Planner) wajib terpisah dari efek samping Android persis seperti pola v1 — itu yang membuat matriks ujinya mungkin.
- Tetap di root repo. `vendor/` dan `.github/workflows/` TIDAK disentuh. Tes v1 & sesi C/D tidak diubah; tes baru ditambah.
- Task 4.13 (instrumentasi) dan 4.14 (verifikasi Doze di device) adalah fase operator — JANGAN dikerjakan, jangan dicentang.
- Centang kotak task yang selesai di tasks.md.
- Tidak ada Android SDK di mesin ini: jangan jalankan gradle; verifikasi statis saja, tulis jujur di laporan apa yang baru bisa dibuktikan CI/device.
- Hormati kontrak yang sudah terkunci: pengecualian QuietGate 120 detik setelah interaksi owner; timer (sesi D) adalah satu-satunya pengecualian bunyi di Jam Tenang — pengiriman proaktif TIDAK boleh meniru pengecualian timer.
- Tulis laporan ke `docs/.sdd-v2/session-e-report.md`: task selesai per nomor, file diubah/dibuat, keputusan kecil, yang masih ❓.
- Jawaban akhir = ringkasan laporan itu.
