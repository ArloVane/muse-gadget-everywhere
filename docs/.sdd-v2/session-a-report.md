# Laporan Sesi A — v2 Power: PRD + OpenSpec + Rencana (4 Des 2026)

## Hasil
- Langkah 0 (probe izin): **lolos** — `docs/.sdd-v2/probe.txt` ditulis (Write) lalu dihapus (`rm`); folder kosong sesudahnya. Catatan: percobaan pertama membuat `probe.txt` lewat redirect shell (`echo > probe.txt` di root) ditolak (butuh persetujuan); jalur yang dipakai brief (Write + rm) berhasil.
- Dokumen dibuat/diubah (tanpa menyentuh `vendor/` atau `app/src/main`):
  - `PRD.md` — §12 baru (scope terkunci, kriteria terukur per fitur, non-goals, risiko); §5 v2 menunjuk ke §12 dan target latensi ditetapkan; §10 no. 4 dijawab.
  - `openspec/changes/v2-power/` — `proposal.md`, `design.md` (D1–D16), `tasks.md`, dan 6 spec: `custom-commands`, `proactive-engine`, `voice-loop`, `notification-bridge`, `vision-lens`, `home-launcher`.
  - `docs/IMPLEMENTATION-PLAN-v2.md` — sesi A–L, risiko, daftar verifikasi device.
- **Tasks: 84** (seksi 1 spike 10 · 2 infrastruktur 7 · 3 perintah custom 20 · 4 proactive engine 14 · 5 voice loop 9 · 6 notifikasi [bersyarat] 7 · 7 Vision Lens [bersyarat] 4 · 8 verifikasi/soak 8 · 9 penutup 5). Inti tanpa bersyarat = 73. Estimasi 9–11 sesi kerja + waktu tunggu (S1 ≥ 24 jam, soak ≥ 24 jam, foto dari pemilik). Pembanding: v1 = 62 tugas.
- **`openspec validate v2-power` TIDAK bisa dijalankan**: CLI `openspec` tidak terpasang, dan `npx @fission-ai/openspec` ditolak izin (perlu persetujuan; sesi non-interaktif). Sebagai pengganti saya cek struktur dengan grep: setiap spec punya `## ADDED Requirements`, 28 `### Requirement:` dengan 76 `#### Scenario:` (≥ 1 per requirement), dan kata SHALL di tiap requirement (ditulis begitu). Ini **bukan** pengganti validator resmi — jalankan `openspec validate v2-power` di mesin yang punya CLI-nya dan perbaiki bila ada keluhan.

## Keputusan arsitektur
- **PRD v2 di `PRD.md` §12, bukan `docs/PRD-v2.md`**: aturan project menetapkan PRD sebagai satu-satunya dokumen "apa & kenapa"; file kedua menggandakan sumber kebenaran.
- **Proactive Engine hybrid (design D3–D6)**:
  - *Muse = konten*, lewat tiga berkas kontrak di `workspace/asta/` (`briefing.json`, `winddown.json`, `reminders.json`), pola persis `quiet-hours.json` (atomik, isi valid terakhir, batas ukuran, kedaluwarsa).
  - *App = waktu & perilaku*: `ProactivePlanner` murni-JVM + `ProactiveEngine` (tick 30 dtk) yang hidup di `GadgetService` (bukan di Home — di v1 watcher berhenti saat Home berhenti). Satu pintu `DeliveryGate` = `QuietGate` v1 (jendela 120 dtk) + Mode Tamu + batas frekuensi (6/hari, jeda 10 mnt, per-id sekali, ledger di luar workspace) + tidak menimpa overlay mikrofon.
  - Ditolak: `automation.put` (tak sadar Mode Tamu/ledger) dan dorongan langsung dari Muse (tanpa penjaga, gagal saat cloud putus).
- **Perintah custom**: spesifikasi di `commands.py::SPECS` (validasi + katalog), perilaku di Kotlin lewat satu fasad `AstaCommands` dengan **satu** cabang di `DeviceBridge.dispatch`. `runtime._run` tidak perlu diubah (`command in SPECS` → native). Ini berarti **overlay Python kini diubah** (v1 menyatakan tidak) — dicatat sebagai BREAKING internal.
- State perintah disimpan sebagai berkas workspace (`timers.json`, `notes.json`, `quick-actions.json`) agar Muse bisa membacanya dan pulih setelah restart; `mood` sengaja tidak dipersistenkan.
- **Voice loop**: tidak ada loop baru — v1 sudah punya tap → `voice.text` → `speech.say`. v2 menambah instrumentasi latensi T0–T4 (CSV tanpa transkrip), bahasa TTS bawaan id-ID (fallback jujur `language_fallback`), dan aturan eskalasi bila waktu cloud (`T3−T2`) sendiri > 2,5 dtk.
- **Dua spike sebagai gerbang** dengan ambang angka tertulis (S1: izin tanpa root, reboot/update, ≥ 3 sumber ≤ 2 dtk, 24 jam; S2: CER ≤ 15%, p95 ≤ 5 dtk, APK ≤ +25 MB, offline). Bagian bersyarat (tasks 6.x dan 7.x) dicoret bila gagal.

## Masih ❓ / perlu verifikasi di device
Daftar lengkap ada di `docs/IMPLEMENTATION-PLAN-v2.md`. Ringkas: cloud menerima nama perintah baru & tanpa titik; izin Akses Notifikasi pada APK sideload (restricted settings) dan redaksi OTP Android 15; OCR Jepang offline; tick 30 dtk bertahan di balik Doze; `USAGE_ALARM` vs DND/volume 0; dialog launcher default & tombol Home; kebenaran penanda latensi T0–T4; bahasa yang dilaporkan `speech.status` pada SherpaTTS. context7 belum terotorisasi, jadi tidak ada API Android yang diverifikasi dari dokumentasi resmi.

## Hal yang scope-nya ambigu / keputusan yang saya ambil (ubah bila tidak cocok)
1. **Mode Tamu masuk scope** padahal tidak ada di daftar brief: K9 mewajibkan mode tamu sebelum konten keuangan tampil, dan pengingat tagihan adalah event #3 — jadi saya masukkan versi minimal (saklar + chip, tanpa QR Wi-Fi). Kalau tidak diinginkan, event #3 harus ditunda.
2. **Nama perintah mengikuti K7 apa adanya** (`timer`, `note`, `mood`, `quick_actions` tanpa titik, `glance.set` berbintik) — tidak seragam dengan konvensi katalog (`screen.show`, dst.) dan belum terbukti diterima cloud (probe 1.10; cadangan awalan `asta.`).
3. **`mood` hanya 5 ekspresi** dari 12 aset P1 (calm/focus/alert/sleepy/uneasy). Ekspresi "senang/bangga/khawatir" butuh aset P2 lewat alur PRD §7.
4. **Layar E**: berisi ≤ 4 tombol dari Muse + tombol tetap "Catatan" (+ "Lens" bila S2 lolos), total ≤ 6; ini cara saya memberi `note` tempat "tampil" tanpa layar baru.
5. **Kolom `private` pada `glance.json`** (revisi kecil kontrak v1, kompatibel) agar Mode Tamu bisa menyembunyikan glance sensitif.
6. **"Bangun" pada briefing** = sentuhan pertama setelah Jam Tenang berakhir, atau akhir Jam Tenang; sinyal sensor/Fitbit tidak dipakai. Suara hanya bila pemilik hadir.
7. **Angka default produk** (tick 30 dtk, 6 pengiriman/hari, jeda 10 mnt, pengingat 10:00, lead wind-down 30 mnt, TTL mood 120 dtk, 5 timer, 20 catatan) — usulan saya, semuanya konstanta.
8. **Kunci debug CI berubah tiap run** (update APK = uninstall + pairing ulang + workspace hilang): mitigasi batching ditulis; usulan kunci debug stabil dari rahasia CI **butuh keputusan Asta** (menyentuh CI/rahasia, di luar sesi ini).
9. Definisi latensi: `T4 − T0` = dari `onEndOfSpeech` sampai TTS `onStart` jawaban; overlay Thinking tidak dihitung. Waktu cloud ikut terhitung — jika cloud sendiri > 2,5 dtk target ≤ 4 dtk tidak realistis dan harus dieskalasi.
10. Status `openspec validate`: belum dijalankan (lihat Hasil) — validasi resmi masih harus dilakukan.
