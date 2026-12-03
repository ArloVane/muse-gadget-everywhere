## Why

Versi resmi tampil generik dan layar idle-nya bukan milik pemilik. PRD v1 ("Karakter") menetapkan layar idle yang hidup dengan karakter Asta, nama/tema custom, Jam Tenang, glance line, dan Pengaturan dasar (PRD §5, K6, K8, K11) untuk HP yang didock menyala 24/7 di kamar. Aset P1 (12 PNG) dan design system (`docs/DESIGN-BRIEF.md`) sudah siap, jadi spec teknis bisa dikunci sekarang.

## What Changes

- **Avatar hidup**: state machine `boot / idle / listening / thinking / speaking / error / sleep` dari 12 aset P1, kedip, napas, transisi ≤ 500 ms, anggaran FPS, pixel shift, cache bitmap ≤ 16 MB.
- **Layar Avatar Home (A)** landscape + portrait: avatar, jam, tanggal, kartu glance, bar status, edge hint.
- **Glance line v1** dibaca dari berkas kontrak `workspace/asta/glance.json` (selain kolom Pengaturan).
- **Jam Tenang dinamis** dari `workspace/asta/quiet-hours.json` (kedaluwarsa 7 hari, jatuh ke rentang manual) + **Mode Malam (A′)** + anti burn-in.
- **Navigasi** swipe 4 arah ke B/C/D/E dan F, auto-kembali per layar (B 30, C 60, D 60, E 30, F 120 dtk). Layar B/C/D/E v1 = keadaan kosong yang jujur. Layar Frame (A″) v1 = cangkang dengan keadaan kosong yang jujur.
- **Overlay** v1: Listening, Thinking, Speaking (caption), kartu `screen.show` bertema, Error, Offline.
- **Pengaturan (F)**: Jam Tenang, Orientasi (Otomatis / Kunci landscape / Kunci portrait), kecerahan, Mode Malam, nama, aksen, format jam, pratinjau avatar, Kesehatan (baca saja).
- **Rotasi** empat arah tanpa memutus sesi mic/TTS/koneksi, tanpa kebocoran memori.
- **Token desain** brief (warna, tipografi Inter, grid, gerak, ikon Material Symbols Rounded) dan penghapusan string "Muse" generik di teks yang dilihat pengguna.
- **Kriteria PRD terukur**: stabil ≥ 60 menit tanpa lonjakan memori, uji rotasi 100×, soak 24 jam.
- **BREAKING (internal)**: peluncur (launcher) berpindah dari panel kontrol lama ke layar Avatar Home; panel kontrol lama (pairing, layanan, probe) tetap ada dan dibuka dari Pengaturan.
- Pembaruan PRD §10 no. 3 (pertanyaan terbuka rentang Jam Tenang) agar menunjuk kontrak dinamis `quiet-hours.json`.

## Capabilities

### New Capabilities

- `design-tokens`: token warna, tipografi, grid, gerak, ikon, dan aturan string/identitas visual.
- `avatar-state-machine`: state avatar, transisi, perilaku idle, anggaran FPS/memori bitmap.
- `home-screen`: layar A (landscape + portrait), jam, tanggal, bar status, edge hint, indikator privasi.
- `glance-line`: kontrak `glance.json` dan tampilan kartu glance.
- `quiet-hours`: kontrak `quiet-hours.json`, resolusi jendela dinamis vs manual, efek Jam Tenang.
- `night-mode`: Mode Malam (A′), kecerahan, peredupan bertahap, pixel shift, jam mati/sentuh-untuk-lihat.
- `screen-navigation`: swipe 4 arah, zona gestur, auto-kembali, keadaan kosong B/C/D/E, layar Frame (A″).
- `overlays`: Listening, Thinking, Speaking, kartu, Error, Offline.
- `settings`: layar Pengaturan, nama/aksen/format jam, Kesehatan, pratinjau avatar.
- `orientation-rotation`: mode Orientasi (K11) dan perilaku rotasi.
- `runtime-stability`: kriteria terukur memori, rotasi 100×, soak, panas/FPS.

### Modified Capabilities

(tidak ada — `openspec/specs/` masih kosong)

## Impact

- **Kotlin (`app/src/main/java/`)**: berkas baru untuk tema, avatar, jam tenang, layar, navigasi, overlay, pengaturan; `AppSettings`, `GadgetApplication`, `NativeMedia`, `DisplayActivity`, `AndroidManifest.xml`, `strings.xml`, `colors.xml` diubah. Rincian di `design.md` dan `docs/IMPLEMENTATION-PLAN-v1.md`.
- **Overlay Python**: **tidak diubah** di v1 (pengisi kontrak `glance.json`/`quiet-hours.json` adalah perintah custom v2; v1 hanya pembaca berkas).
- **`vendor/muse-gadget-sdk`**: tidak disentuh (aturan keras).
- **Dependensi/aset**: font Inter (SIL OFL 1.1) dan ikon Material Symbols Rounded (Apache 2.0) diunduh dari sumber resmi; aset P1 sudah di `app/src/main/assets/asta/`. Ikon launcher N1 = tugas operator, tidak memblokir.
- **Risiko utama** (diuji eksplisit): memori bitmap 24/7, putusnya sesi mic saat rotasi, panas SoC 845, gestur tepi vs gestur sistem.
- **Di luar cakupan v1**: perintah custom, event proaktif, loop suara penuh, alarm/timer/konfirmasi (K10), Now Playing dengan lirik, slideshow foto Frame, aset P2/P3, tombol tahan-untuk-konfirmasi.
