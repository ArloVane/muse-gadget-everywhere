## Why

v1 Karakter selesai: layar idle Asta hidup, Jam Tenang dinamis, Pengaturan, dan layar B/C/D/E yang masih berupa keadaan kosong jujur. PRD §5 menetapkan v2 Power: perintah custom, event proaktif, dan loop suara (K7, K9). Pemilik memakai gadget ini di kamar, 24/7, dengan jadwal tidur tak teratur — nilai v2 ada pada gadget yang **berinisiatif tanpa mengganggu** dan **menjawab suara Indonesia dengan cepat**. Gelombang pertama ini mengunci scope yang disetujui (FEATURE-PROPOSAL, K6–K10) dan menjadikan dua pertanyaan kelayakan (jembatan notifikasi, OCR Jepang) sebagai gerbang di awal supaya scope tidak dijanjikan sebelum terbukti.

## What Changes

- **Gerbang kelayakan (tugas paling awal)**: S1 `NotificationListenerService` di LineageOS 22.2; S2 OCR aksara Jepang lewat `vision.analyze`. Hasilnya menentukan apakah event proaktif ke-4 dan Vision Lens masuk scope.
- **Lima perintah custom** di `DeviceBridge` (dispatch native) + katalog `SPECS` overlay Python: `glance.set`, `timer`, `note`, `quick_actions`, `mood`. Layar E (Alat) terisi oleh `quick_actions`.
- **Proactive Engine hybrid**: penjadwalan, penjaga frekuensi, dan perilaku di app (Kotlin, murni-JVM di inti); **konten** dari Muse lewat tiga berkas kontrak JSON di `workspace/asta/` (`briefing.json`, `winddown.json`, `reminders.json`), pola yang sama dengan `quiet-hours.json`. Tiga event: briefing pagi adaptif, wind-down tidur, pengingat tagihan & langganan. Menghormati `QuietGate` (D8, jendela 120 detik).
- **Mode Tamu minimal** (diturunkan dari K9): prasyarat sebelum konten keuangan tampil; tanpa QR Wi-Fi.
- **Voice loop Indonesia (diamendemen sesi B)**: rekam (`voice.record`) → Muse transkrip dengan STT cloud (Whisper Large v3 Turbo) → jawab → bicara (SherpaTTS `id_ID`); WhisperIME hanya saklar cadangan manual; instrumentasi latensi per tahap; ≤ 4 detik hanya untuk pengumuman lokal, budget cloud menunggu spike S3. Tanpa internet percakapan suara mati total (thin client). Perbaikan v1.1: bahasa TTS bawaan `id-ID`.
- **Perbaikan v1.1 yang dilipat**: `HomeActivity` mendapat category `HOME` + `DEFAULT` agar Asta bisa jadi launcher default.
- **Bersyarat pada gerbang**: Jembatan Notifikasi (event ke-4 "notif penting") hanya bila S1 lolos; Vision Lens (OCR Jepang) hanya bila S2 lolos.
- **BREAKING (internal)**: `commands.py` (overlay Python) kini diubah — v1 menyatakan overlay tidak diubah; v2 menambah entri katalog (lihat design D1). Titik sentuh baru di `DeviceBridge` (satu cabang delegasi) dan `NativeMedia.speak` (bahasa bawaan).

## Capabilities

### New Capabilities

- `custom-commands`: lima perintah, kontrak berkas state (`timers.json`, `notes.json`, `quick-actions.json`), layar Alat (E), mood.
- `proactive-engine`: arsitektur hybrid, tiga event, penjaga frekuensi, ledger, kontrak `briefing.json` / `winddown.json` / `reminders.json`, Mode Tamu.
- `voice-loop`: arsitektur thin client, `voice.record`, putaran rekam→cloud→bicara, saklar cadangan WhisperIME, instrumentasi latensi, target latensi (lokal ≤ 4 detik; cloud menunggu S3), bahasa TTS bawaan id-ID, prasyarat Muse/Sherpa.
- `notification-bridge`: spike S1 + (bersyarat) jembatan allowlist dan event ke-4.
- `vision-lens`: spike S2 + (bersyarat) OCR Jepang dan tile Lens.
- `home-launcher`: category HOME/DEFAULT agar bisa jadi launcher default.

### Modified Capabilities

(tidak ada — `openspec/specs/` masih kosong; v1-karakter belum diarsipkan. Perubahan atas perilaku v1 dicatat di design D12: `glance.json` mendapat kolom opsional `private`, dan ucapan/kartu timer dikecualikan dari `QuietGate` sesuai spec v1 `quiet-hours`.)

## Impact

- **Kotlin**: paket baru `asta/commands/`, `asta/proactive/`, `asta/voice/` (+ `asta/notify/`, `asta/lens/` bersyarat); `DeviceBridge.kt` (satu cabang delegasi), `NativeMedia.kt` (bahasa bawaan, penanda waktu latensi), `GadgetService.kt` (tick penjadwal), `AndroidManifest.xml` (HOME/DEFAULT; listener bersyarat), layar E/Pengaturan di `ui/`.
- **Overlay Python**: `commands.py` (+5 entri `SPECS`, bersyarat `vision.analyze` param), tes `tests/`.
- **`vendor/muse-gadget-sdk`**: tidak disentuh.
- **Dependensi**: `text-recognition-japanese` hanya bila S2 lolos (ukuran APK diukur di spike).
- **CI**: APK debug bertanda tangan kunci yang berubah tiap run → pembaruan di device = uninstall + pairing ulang (risiko dikelola di `docs/IMPLEMENTATION-PLAN-v2.md`).
- **Aset**: tidak ada aset baru. `mood` hanya memakai 12 PNG P1; ikon quick action hanya dari 39 ikon yang ada. Ekspresi baru = permintaan aset P2 lewat alur PRD §7.
- **Di luar scope (non-goals)**: Tangan Muse (F-3, bonus terakhir), Gym Companion (V2-9), Mode Mandiri (V2-13), Penjaga Gadget (V2-14), wake word, Frame slideshow, Now Playing/K-pop, Inbox B/Hari Ini C berisi data, layar tamu QR Wi-Fi, notifikasi bridge tanpa allowlist.
