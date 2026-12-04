# Sesi A — v2 Power: PRD + OpenSpec + Rencana (Fase 1, 3, 4)

Kamu bekerja di repo fork muse-gadget-everywhere (app Android "Asta", applicationId ai.asta.gadget). v1 Karakter SELESAI: kode lengkap, CI hijau, terpasang & terverifikasi di device Pocophone F1 (LineageOS 22.2). Sekarang mulai **v2 Power**.

## Langkah 0 — probe izin (WAJIB, kecil dulu)
Sebelum kerja besar: buat file `docs/.sdd-v2/probe.txt` berisi "ok", lalu hapus lagi. Kalau penulisan ditolak, BERHENTI dan laporkan persis itu. Jangan cd ke subfolder selama sesi (tetap di root repo) supaya aturan path izin tidak rusak.

## Sumber kebenaran (baca dulu)
- `PRD.md` — keputusan K1–K11 terkunci. Kriteria sukses v2: ≥3 perintah custom (target kita 5), 3 event proaktif, percakapan suara Indonesia dengan jawaban mulai ≤4 detik (p50).
- `docs/FEATURE-PROPOSAL.md` — scope v2 yang sudah disetujui owner (keputusan K6–K10): 16 fitur v2, tapi sesi ini hanya mengunci gelombang pertama di bawah.
- `docs/DESIGN-BRIEF.md` — design system "Black Bulls" yang berlaku; layar B/C/D/E v1 adalah empty state jujur yang v2 isi.
- `openspec/changes/v1-karakter/` — pola struktur change yang harus diikuti.
- `docs/.sdd-v1/progress.md` (ekor file) — putusan-putusan build v1 yang masih berlaku.
- Kode yang ada: `app/src/main/java/ai/muse/gadgeteverywhere/DeviceBridge.kt` (dispatch perintah), folder `asta/` (Home, QuietGate, kontrak file JSON di workspace app: `asta/glance.json`, `asta/quiet-hours.json`).

## Scope gelombang v2 ini (terkunci, jangan diperluas)
1. **Lima perintah custom baru** di DeviceBridge: `glance.set` (tulis glance tanpa file.write manual), `timer` (atur/hitung mundur, tampil di layar + bunyi/ucapan saat selesai), `note` (simpan & tampilkan catatan singkat), `quick_actions` (isi layar Alat/Tools yang di v1 masih empty state), `mood` (atur mood/ekspresi Asta).
2. **Proactive Engine + 3 event pertama**: briefing pagi adaptif (isi dari sisi Muse lewat pola file kontrak seperti quiet-hours), wind-down tidur (mengikuti Jam Tenang dinamis), pengingat tagihan & langganan (data dari sisi Muse). Rancang arsitektur hybrid: penjadwalan & perilaku lokal di app, konten dari Muse lewat file kontrak JSON di workspace app. Hormati QuietGate yang sudah ada (D8: exception 120 detik setelah interaksi owner).
3. **Voice loop Indonesia**: dengar (WhisperIME) → jawab → bicara (SherpaTTS id-ID), target jawaban mulai ≤4 detik. Termasuk perbaikan v1.1: default bahasa TTS di app = id-ID supaya pemanggil tidak wajib selalu mengirim language.
4. **Dua spike kelayakan sebagai gerbang** (tugas paling awal, hasilnya menentukan spec): (a) NotificationListenerService di LineageOS 22.2 untuk Notification Bridge — event ke-4 "notif penting" HANYA masuk scope bila spike lolos; (b) OCR Jepang oleh `vision.analyze` untuk Vision Lens.
5. **Perbaikan v1.1 yang dilipat ke v2**: manifest HomeActivity tambah category HOME + DEFAULT supaya Asta bisa jadi launcher default.

Di luar scope sesi ini: Tangan Muse (bonus paling akhir), Gym Companion, Mode Mandiri, Penjaga Gadget — sebutkan sebagai non-goals di proposal.

## Deliverable sesi ini (hanya dokumen, TANPA kode fitur)
1. `PRD.md`: tambahkan bagian v2 (atau file `docs/PRD-v2.md` bila lebih bersih menurut pola repo — putuskan dan sebutkan alasannya di laporan) berisi scope di atas, kriteria sukses terukur per fitur, dan non-goals.
2. `openspec/changes/v2-power/`: `proposal.md`, `design.md`, `tasks.md`, dan spec per kapabilitas (custom-commands, proactive-engine, voice-loop, notification-bridge, vision-lens — sesuaikan dengan pola 11 spec v1). tasks.md: spike kelayakan = seksi pertama; perkiraan total task realistis.
3. `docs/IMPLEMENTATION-PLAN-v2.md`: urutan bangun, sesi per sesi, risiko & mitigasi (termasuk: kunci signing debug CI berubah tiap run → update APK = uninstall + pairing ulang; API Android yang belum pasti tandai "verifikasi di device" seperti kebiasaan v1).
4. Jalankan `openspec validate v2-power` dan perbaiki sampai lolos.
5. Tulis laporan akhir sesi ke `docs/.sdd-v2/session-a-report.md`: ringkasan keputusan arsitektur (khususnya proactive engine hybrid), jumlah task, hal yang masih ❓/perlu verifikasi device, dan apa pun yang menurutmu scope-nya ambigu.

Aturan main: jangan sentuh `vendor/`; jangan ubah kode di `app/src/main` pada sesi ini; ikuti gaya dokumen v1 (Bahasa Indonesia untuk dokumen proyek ini seperti PRD/FEATURE-PROPOSAL). Selesai → ringkas hasilmu dalam jawaban akhir.
