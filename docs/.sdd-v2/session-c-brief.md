# Sesi C — Bangun v2 gelombang 1: Infrastruktur & perbaikan v1.1 (tasks.md seksi 2)

Kamu user langsung di sesi ini. Kerjakan **seksi 2 (task 2.1–2.6)** dari `openspec/changes/v2-power/tasks.md` di repo ini, mengikuti spec di `openspec/changes/v2-power/specs/` (terutama `home-launcher` dan bagian terkait di spec lain) dan pola kode v1 yang sudah ada. Baca dulu tasks.md seksi 2, design.md v2, dan kode terkait (`DeviceBridge.kt`, `AstaSettings`, `NativeMedia`, overlay `commands.py`).

## Tambahan di luar seksi 2: konfigurasi signing stabil di `app/build.gradle.kts`
Owner memutuskan memakai kunci debug stabil dari CI secret. Tambahkan signing config untuk build debug yang:
- Membaca env var `ASTA_KEYSTORE_FILE`, `ASTA_KEYSTORE_PASSWORD`, `ASTA_KEY_ALIAS`, `ASTA_KEY_PASSWORD` (storeType `PKCS12`).
- Bila `ASTA_KEYSTORE_FILE` tidak diset/kosong → jatuh ke perilaku default sekarang (debug key bawaan Gradle), supaya build lokal & CI tanpa secret tetap jalan persis seperti sebelumnya.
- Bila diset → debug ditandatangani kunci itu.
Jangan ubah `.github/workflows/ci.yml` (itu wilayah operator) dan jangan buat file keystore apa pun di repo.

## Aturan sesi
- Tetap di root repo (jangan cd ke subfolder — izin path sensitif soal itu).
- `vendor/` TIDAK disentuh. `.github/workflows/` tidak disentuh.
- Ikuti pola uji v1: tiap task yang menyebut uji harus ada tesnya dan tes lama tidak diubah kecuali spec memerintahkan.
- Sesudah tiap task selesai, centang kotaknya di tasks.md.
- `commands.py` (overlay Python) memang masuk scope v2 (keputusan sesi A) — task 2.5 termasuk tes Python-nya.
- Berhenti sesudah 2.6 + signing config; task 2.7 (CI hijau) diverifikasi operator sesudah push, bukan olehmu. Jangan menjalankan gradle (tidak ada Android SDK di mesin ini) — verifikasi sebatas struktur, konsistensi, dan tes yang bisa diperiksa statis; tandai dengan jujur di laporan apa yang belum bisa dibuktikan tanpa CI.
- Tulis laporan ke `docs/.sdd-v2/session-c-report.md`: task yang selesai per nomor, file yang diubah/dibuat, keputusan kecil yang kamu ambil, dan hal yang masih ❓.
- Jawaban akhir = ringkasan laporan itu.
