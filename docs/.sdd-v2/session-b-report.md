# Laporan Sesi B — Amendemen spec v2: STT cloud untuk semua suara (4 Des 2026)

Hanya dokumen yang diubah. `app/src/main` dan `vendor/` tidak disentuh (`git status --short vendor` kosong).

## File yang diubah
- `openspec/changes/v2-power/specs/voice-loop/spec.md` — ditulis ulang. 8 requirement: arsitektur thin client (baru), `voice.record` (baru), alur putaran rekam→cloud→bicara (ganti), saklar cadangan WhisperIME (baru), bahasa TTS id-ID (tetap), instrumentasi latensi (T0–T5 + kolom `mode`), target latensi (dipisah lokal/cloud), prasyarat setup (Muse + WhisperIME opsional).
- `openspec/changes/v2-power/design.md` — D17 baru (3 keputusan owner + konsekuensi); D10 diberi catatan "diamendemen D17" dan alternatif "STT cloud ditolak" ditandai dibalik; konteks Suara ditandai kondisi v1; 3 risiko baru, 1 risiko latensi diganti.
- `openspec/changes/v2-power/tasks.md` — spike S3 (1.11–1.13) dan seksi 5 ditulis ulang (13 task).
- `openspec/changes/v2-power/proposal.md` — dua baris voice loop disesuaikan (tidak diminta eksplisit, tetapi sebelumnya bertentangan dengan D17).
- `PRD.md` — §5 v2 (dua kriteria suara), §12.1 butir 4–5, §12.2 baris Voice loop, §12.3, §12.5 (risiko), dan risiko Whisper di HP lama.
- `docs/IMPLEMENTATION-PLAN-v2.md` — tujuan, sesi B (tambah S3) dan G, sesi H, ringkasan jumlah, risiko 3 dan 11, daftar verifikasi device, bagian baru "Kebutuhan sisi Muse".
- `docs/.sdd-v2/session-b-report.md` — file ini.

## Delta jumlah task
| | Sebelum | Sesudah | Delta |
|---|---|---|---|
| Seksi 1 (spike) | 10 | 13 | +3 (1.11–1.13 spike S3) |
| Seksi 5 (voice loop) | 9 | 13 | +4 |
| **Total** | **84** | **91** | **+7** |
| Inti (tanpa 6.x/7.x) | 73 | 80 | +7 |

Task router hybrid: tidak ada di tasks sebelumnya, jadi tidak ada yang dihapus; catatan pembatalan ditulis di kepala seksi 5. Task lama 5.1–5.9 berbasis STT lokal diganti: `voice.record` (5.2–5.3), putaran (5.4), saklar cadangan (5.8), uji tanpa internet (5.12) adalah yang baru.

## Bunyi final kriteria latensi cloud
> Target latensi ≤ 4000 ms (p50) berlaku **hanya untuk pengumuman lokal**. Mode cloud memiliki **budget latensi sendiri** untuk `T5 − T0` (p50 dan p95) beserta anggaran per tahap, dengan angka **[MENUNGGU SPIKE S3]**: nilai diisi dari hasil spike (tasks 1.11–1.13), tidak ada angka tebakan, dan tidak ada klaim "target latensi cloud tercapai" sampai terisi.

Di PRD §12.2 bunyinya setara ("budget hasil spike S3 — belum berangka"). Ambang hening perekam juga menunggu spike.

## Validasi struktur manual (validator CLI tidak terpasang)
Skrip Python memeriksa semua spec: tiap file punya `## ADDED Requirements`, tiap requirement memuat SHALL dan ≥ 1 skenario.

| Spec | Requirement | Skenario | Lolos |
|---|---|---|---|
| custom-commands | 7 | 22 | ya |
| home-launcher | 1 | 4 | ya |
| notification-bridge | 4 | 8 | ya |
| proactive-engine | 8 | 24 | ya |
| vision-lens | 3 | 7 | ya |
| voice-loop | 8 | 30 | ya |

Ini bukan pengganti `openspec validate v2-power`; jalankan di mesin yang punya CLI-nya.

## Keputusan saya di dalam amendemen (ubah bila tidak cocok)
- Parameter `voice.record`: `max_seconds` 1–30 (default 15); retensi berkas 10 menit / maks 3; ditolak saat Jam Tenang tanpa interaksi 120 dtk, mengikuti `QuietGate` v1. Ini turunan K9, bukan keputusan owner.
- Rekam mandiri dari ketukan avatar memakai pelaksana yang sama dan memberi tahu Muse lewat event `voice.audio` (hanya path + metadata); nama event dan bentuknya usulan saya.
- Penanda latensi bertambah menjadi T0–T5 (T3 = `file.read` pertama oleh Muse, opsional).
- Spike diberi nama S3 dan ditaruh di seksi 1 (bukan gerbang scope, melainkan pengisi budget); sesi G bergantung pada `spike-s3.md`.

## Belum diverifikasi
Cara `file.read` memberi data biner dan batas ukurannya (dugaan: base64), apakah Muse menerima OGG/Opus, dan cara Muse bereaksi pada event `voice.audio` — semuanya dicek di spike S3 (1.11).
