# Sesi D — Bangun v2 gelombang 2: Perintah custom (tasks.md seksi 3, task 3.1–3.18)

Kamu user langsung di sesi ini. Kerjakan **seksi 3 task 3.1–3.18** dari `openspec/changes/v2-power/tasks.md`, mengikuti spec `openspec/changes/v2-power/specs/custom-commands/spec.md`, design.md v2, DESIGN-BRIEF (sistem "Black Bulls"), dan pola kode v1 + hasil sesi C (kerangka `AstaCommands`, `AtomicJsonFile`, pola entri `SPECS` di `commands.py` — semua sudah ada dan CI hijau).

Isi gelombang ini: `glance.set` (+ kolom `private` & Mode Tamu), `timer` (store, pemulihan, pelaksana, bunyi + ucapan selesai, event `timer.done`, pengecualian QuietGate), `note` (store + kartu + daftar di layar Alat), `quick_actions` (file, SPECS, layar E Alat: tombol besar + tombol tetap Catatan + daftar catatan, landscape & portrait), `mood` (MoodMapper + event `MoodOverride` di AvatarStateMachine sesuai matriks spec).

## Aturan sesi
- Ini pekerjaan UI juga (layar E, kartu) → patuhi DESIGN-BRIEF: avatar & token warna yang ada, jangan mengarang gaya baru. Baca ulang bagian layar E di design.md v2 + DESIGN-BRIEF sebelum menulis UI.
- Tetap di root repo. `vendor/` dan `.github/workflows/` TIDAK disentuh.
- Tes v1 TIDAK diubah; tes baru ditambah. Tiap task yang menyebut uji harus ada tesnya.
- Task 3.19 (instrumentasi di device) dan 3.20 (verifikasi dari Muse cloud) adalah fase operator — JANGAN dikerjakan, jangan dicentang.
- Centang kotak task yang selesai di tasks.md.
- Tidak ada Android SDK di mesin ini: jangan jalankan gradle; verifikasi statis saja dan tulis jujur di laporan apa yang baru bisa dibuktikan CI.
- Tulis laporan ke `docs/.sdd-v2/session-d-report.md`: task selesai per nomor, file diubah/dibuat, keputusan kecil, yang masih ❓.
- Jawaban akhir = ringkasan laporan itu.
