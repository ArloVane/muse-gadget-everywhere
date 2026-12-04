# HANDOVER — Asta v1 "Karakter"

Status: **v1 selesai dibangun, CI hijau, terpasang, dan terverifikasi di device** (4 Des 2026).
Device: Pocophone F1 (beryllium), LineageOS 22.2 (Android 15, SDK 35), display 1080×2246 @440 dpi.
App: `ai.asta.gadget`, nama launcher "Asta", terdaftar di Muse sebagai device `homelink-b4c73c` (37 perintah, termasuk `system.run` saat trusted developer mode aktif).

## Hasil verifikasi di device (4 Des 2026, dari screenshot asli)

- **Home portrait**: pose idle, jam Inter, tanggal, kartu glance tampil dari `asta/glance.json`.
- **Home landscape**: avatar KIRI, jam + kartu glance KANAN, sesuai DESIGN-BRIEF.
- **Pose SPEAKING**: layout berbicara dengan caption langsung kalimat yang diucapkan; frame mulut tertutup tertangkap kamera (frame mulut terbuka dari siklus flap tidak tertangkap — pose, layout, dan caption terverifikasi).
- **Pengaturan**: daftar portrait + dua panel landscape terverifikasi, termasuk seksi Jam Tenang dan panel Tampilan (3 opsi Orientasi).
- **Mode Malam penuh**: jam raksasa merah bertumpuk + Asta tidur kecil dengan filter merah, dipicu file `quiet-hours.json` dinamis; pemulihan ke mode siang terverifikasi setelah file diganti jendela lampau.
- **QuietGate terbukti**: `speech.say` proaktif ditolak dengan error `quiet_hours` saat jam tenang aktif (dengan pengecualian 120 detik setelah interaksi owner).
- **Orientasi dikembalikan ke Otomatis** lewat UI Pengaturan sendiri (`settings.xml`: `"orientation":"auto"`, `"developer":true` utuh).
- **CI hijau** (run 47226642582): compile + lint + JVM unit test lulus di matrix universal & modern. `git diff vendor/` kosong.
- App resmi (Everywhere) sudah **diputus sendiri oleh owner**; fork berdiri mandiri penuh, root jalan lewat app Asta sendiri (Magisk grant UID 10239 + trusted developer mode di Panel Kontrol).

## Prasyarat setup (jangan diubah sembarangan)

- **SherpaTTS** (Piper `id_ID-news_tts-medium`) harus tetap terpasang & jadi mesin TTS default. Halaman Settings TTS LineageOS crash (bug LOS) — pengaturan default dilakukan via ADB: `settings put secure tts_default_synth org.woheller69.ttsengine`.
- **WhisperIME** harus tetap terpasang & jadi RecognitionService default (model offline ±435 MB).
- **Pemanggil TTS wajib mengirim `language: "id-ID"` secara eksplisit** — tanpa itu `speech.say` gagal ("requested TTS language is unavailable") karena locale sistem bukan Indonesia dan SherpaTTS hanya punya suara id. Perbaikan default bahasa di app masuk scope v2.
- Pengecualian baterai (battery exemption) untuk app Asta agar service tidak dibunuh sistem.
- Magisk: OTA LineageOS menimpa boot image → root hilang; patch + flash ulang boot.img setelah OTA.

## Kontrak file workspace app (dipakai Muse dari luar)

- `asta/glance.json` — `{version:1, text≤80 (wajib), meta≤60, icon, urgency U0/U1/U2/SUCCESS, progress 0..1, expires_at ISO}`.
- `asta/quiet-hours.json` — `{version:1, updated_at ISO+offset, windows:[{start,end}]}`; berlaku bila `updated_at ≤ now < akhir jendela terakhir` dan umur file ≤7 hari, selain itu jatuh ke rentang manual (default 23:00–07:00).
- **`file.write` ke device bersifat chunked: tulis WAJIB diakhiri `final: true`** di chunk terakhir, kalau tidak file TIDAK ter-commit (respons tetap `ok` tapi `complete: false` dan isi lama bertahan). Ini akar dua "kegagalan" Mode Malam saat verifikasi — bukan bug app.

## Keterbatasan & temuan v1.1

1. **Manifest HomeActivity TIDAK punya category HOME** → Asta belum bisa jadi launcher default (bukti: `dumpsys package` count category.HOME = 0; tombol HOME membuka Trebuchet). Perbaikan 1 baris, dilipat ke v2. Workaround: `am start -n ai.asta.gadget/ai.muse.gadgeteverywhere.asta.ui.HomeActivity`.
2. **Kunci signing debug CI berubah tiap run** → update APK tidak bisa `pm install -r`; harus uninstall + pairing ulang (atau keystore stabil — kandidat v1.1/v2).
3. Warna merah Mode Malam hanya di layar Home (sesuai spec); layar lain hanya brightness malam.
4. Orientasi AUTO = FULL_SENSOR: HP tergeletak datar di meja tidak auto-rotate (sesuai desain).
5. Sisa verifikasi yang belum dilakukan: 10.2 instrumentasi di device (butuh F1 terhubung ke mesin bersdk Android — CI hanya meng-compile), 10.4 stabilitas 60 menit/PSS, 10.5 rotasi 100× (baru tercakup sebagian: RotationTest JVM + screenshot portrait/landscape), 10.6 putar HP saat Listening/Speaking (perlu fisik), 10.7 navigasi gestur, 10.9 soak 24 jam — soak digantikan siklus verifikasi v2.
6. Noda magenta tipis di bawah ujung jubah `asta_sleep` (sisa chroma-key) — bersihkan saat integrasi aset berikutnya.

## Lanjut ke v2

Scope v2 "Power" terkunci di `docs/FEATURE-PROPOSAL.md` + keputusan K6–K10: 5 perintah custom (`glance.set`, `timer`, `note`, `quick_actions`, `mood`), Proactive Engine (briefing pagi adaptif, wind-down tidur, pengingat tagihan & langganan), voice loop Indonesia, Notification Bridge & Vision Lens (setelah spike kelayakan), perbaikan HOME category & default TTS id-ID di atas.
