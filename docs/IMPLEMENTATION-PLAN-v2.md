# v2 Power — Rencana Implementasi (gelombang pertama)

> **Untuk agen pelaksana:** WAJIB pakai `superpowers:subagent-driven-development` (disarankan) atau `superpowers:executing-plans`. TDD wajib: tes ditulis dan terbukti GAGAL dulu; **dilarang mengubah tes agar cocok dengan implementasi** (kecuali Asta memintanya). Dokumen ini hanya **urutan dan risiko**; spec teknis satu-satunya ada di `openspec/changes/v2-power/` (proposal, design, tasks, `specs/*/spec.md`). Nomor "tasks x.y" mengacu ke `tasks.md` di sana. Kriteria sukses: `PRD.md` §12.

**Tujuan:** lima perintah custom, Proactive Engine hybrid dengan tiga event, Mode Tamu minimal, voice loop Indonesia (STT cloud untuk semua suara; ≤ 4 dtk hanya pengumuman lokal, budget cloud dari spike S3), perbaikan v1.1 (launcher default, TTS id-ID), dan — bila gerbang lolos — Jembatan Notifikasi (event ke-4) serta Vision Lens OCR Jepang.

## Global constraints

- `vendor/muse-gadget-sdk` tidak diubah: `git diff -- vendor/muse-gadget-sdk` kosong di akhir tiap sesi.
- Kode baru di subpaket `asta/commands/`, `asta/proactive/`, `asta/voice/` (+ `asta/notify/`, `asta/lens/` bersyarat). Titik sentuh upstream hanya: `DeviceBridge` (1 cabang), `NativeMedia`, `GadgetService`, `commands.py`, manifest (design D16).
- Tanpa root; tanpa aset baru (mood = 12 PNG P1, ikon = 39 yang ada); tanpa "Muse" generik di teks pengguna; Jam Tenang dan Mode Tamu dihormati oleh semua jalur proaktif.
- Perilaku API Android yang belum pasti ditandai **[verifikasi di device]** — dicatat hasilnya di `docs/.sdd-v2/progress.md` dan tidak dianggap benar sebelum diuji.
- Model: Sonnet default; Opus hanya arsitektur tersulit; Fable dilarang. Commit/push hanya bila Asta meminta.
- Verifikasi tidak bisa dilewati: test/build/lint (CI) + cek nyata di device + review `code-reviewer`.
- Lingkungan: Gradle/Java tidak tersedia di sesi lokal (pelajaran v1) → RED/GREEN JVM pertama kali di CI; centang tasks hanya bila kode+tes ada dan cek silang statis lolos, butir device-only tetap `[ ]`.

## Urutan bangun, sesi per sesi

Satu "sesi" = satu sesi kerja Claude dengan Asta; estimasi realistis, bukan janji. Butuh-device ditandai 📱.

| Sesi | Isi | tasks | Keluaran / gerbang |
|---|---|---|---|
| **A** (selesai) | PRD §12 + OpenSpec v2-power + rencana ini | — | dokumen |
| **B** 📱 | **Spike S1 + S2 + S3 + probe katalog.** Kerjakan paling awal; boleh beberapa sub-sesi (S1 butuh 24 jam menunggu, S2 butuh foto dari pemilik, **S3 butuh model faster-whisper Large v3 Turbo siap di mesin Muse** dan perekaman kalimat Indonesia di F1) | 1.1–1.13 | `spike-s1.md`, `spike-s2.md`, `spike-s3.md` (budget latensi cloud + WER); putusan LOLOS/GAGAL; spec/tasks dicoret sesuai hasil; `openspec validate` |
| **C** | Infrastruktur + perintah ringan: manifest HOME, `AstaSettings` baru, TTS id-ID, fasad `AstaCommands`, `AtomicJsonFile`, `glance.set`, `mood`, `quick_actions` (parser+perintah) | 2.1–2.7, 3.1–3.2, 3.11–3.12, 3.16–3.18 | CI hijau; perintah lewat klien lokal |
| **D** | `timer` + `note` + layar E (Alat) + Catatan | 3.3–3.10, 3.13–3.15 | 📱 uji bunyi/pemulihan di sesi H |
| **E** | Inti Proactive Engine: parser, ledger, `DeliveryGate`, `ProactivePlanner`, `ProactiveEngine` di `GadgetService`, Mode Tamu | 4.1–4.8 | JVM hijau di CI (inti murni) |
| **F** | Tiga event + executor + dokumen kontrak untuk Muse | 4.9–4.13 | kartu/ucapan di device (📱 di H) |
| **G** | Voice loop (satu pipeline cloud): `LatencyTrace`, `VoiceRecorder` + `voice.record`, putaran rekam→Muse→bicara + galat jujur, penanda, Pengaturan → Suara + saklar cadangan WhisperIME, dokumen prasyarat. **Bergantung pada `spike-s3.md` (sesi B)** untuk angka budget dan ambang hening | 5.1–5.8, 5.12–5.13 | siap diukur |
| **H** 📱 | **Verifikasi device gelombang inti**: pasang APK CI (batch!), uji 3.19–3.20, 4.14, baseline suara cloud 5.9–5.11 dan uji tanpa internet 5.12 | 3.19–3.20, 4.14, 5.9–5.12 | catatan hasil; eskalasi latensi bila perlu |
| **I** (bersyarat S1) | Jembatan Notifikasi + event ke-4 | 6.1–6.7 | hanya bila S1 LOLOS |
| **J** (bersyarat S2) | Vision Lens | 7.1–7.4 | hanya bila S2 LOLOS |
| **K** 📱 | Soak 24 jam, rotasi 100× dengan timer/kartu, skenario Jam Tenang penuh, Mode Tamu, berdampingan | 8.1–8.8 | soak bersih |
| **L** | Penutup: audit titik sentuh, audit string, review `code-reviewer`, PRD §12 dicentang, `HANDOVER.md` | 9.1–9.5 | v2 gelombang pertama selesai |

**Ringkasan jumlah:** 91 tugas di `tasks.md` (11 di antaranya bersyarat: 6.x dan 7.x; inti 80). Amendemen sesi B menambah 7 tugas (spike S3 1.11–1.13, +4 di seksi voice-loop). Perkiraan realistis: 9–11 sesi kerja bila kedua spike lolos (A–L tanpa I/J ≈ 9, dengan I/J ≈ 11), ditambah waktu tunggu: S1 ≥ 24 jam, soak ≥ 24 jam, dan foto/tes nyata dari pemilik.

**Alasan urutan:** spike dulu karena hasilnya menentukan isi spec (aturan brief); perintah ringan dan infrastruktur sebelum timer/E; inti engine murni-JVM sebelum event (supaya event hanya merakit); pengukuran latensi sebelum menyetel apa pun; verifikasi device digabung agar jumlah pemasangan APK minimal (lihat risiko 1). Sesi G (instrumentasi suara) sengaja sebelum H agar baseline bisa diambil dalam sekali pasang.

## Review focus (yang paling mungkin menggigit)

1. **Berkas kontrak setengah jalan/rusak/kedaluwarsa/oversize** (briefing, winddown, reminders, timers, notes, quick-actions) → tidak crash, tidak berkedip, isi valid terakhir dipertahankan, berkas rusak tidak ditimpa diam-diam.
2. **Proaktif bocor ke Jam Tenang atau Mode Tamu** lewat jalur sampingan → semua lewat `DeliveryGate`; tes matriks.
3. **Jam/zona waktu berubah, tengah malam, DST tidak ada tetapi zona perangkat bisa diganti** → tick evaluasi ulang; uji dengan jam berubah.
4. **Restart proses** saat timer berjalan / briefing sudah terkirim → pulih dari berkas/ledger, tidak dobel.
5. **Rotasi dan Home berhenti** saat engine mengirim → tidak menimpa overlay Listening, tidak menghentikan engine.
6. **Latensi yang diklaim tanpa data** → hanya angka dari `voice-latency.csv`.

## Risiko & mitigasi (urut dampak)

| # | Risiko | Dampak | Mitigasi |
|---|---|---|---|
| 1 | **Kunci debug CI berubah tiap run** (APK debug ditandatangani kunci yang dibuat baru di tiap run CI) | Update `adb install -r` gagal `INSTALL_FAILED_UPDATE_INCOMPATIBLE`; solusi hanya **uninstall + pairing ulang**, dan berkas `workspace/asta/*` (timer, catatan, kontrak) ikut hilang | (a) **Batching**: kumpulkan banyak sesi kode sebelum memasang di device; sesi 📱 B, H, K adalah satu-satunya titik pasang yang direncanakan; (b) simpan salinan berkas workspace penting lewat `adb pull` sebelum uninstall; (c) catat pairing ulang di tiap sesi 📱 (waktu ± beberapa menit, perlu pemilik); (d) **usulan ke Asta**: kunci debug stabil dari rahasia GitHub Actions (atau keystore tetap di CI) agar update berjalan tanpa re-pair — butuh persetujuan karena menyentuh CI/rahasia; (e) build lokal tidak mungkin (tanpa Gradle/Java), jadi tidak ada jalan pintas |
| 2 | Cloud Muse menolak nama perintah baru / nama tanpa titik (`timer`, `note`, `mood`) | Lima perintah tidak terpanggil dari Muse | Probe 1.10 sebelum membangun; satu konstanta awalan `asta.`; spec direvisi bukan diam-diam |
| 3 | Latensi STT cloud (kirim + transkrip + jawab di Muse) melebihi budget hasil spike S3, atau WER Large v3 Turbo tidak lebih baik dari WhisperIME Small di F1 | Kriteria suara gagal / alasan keputusan owner goyah | Spike S3 (1.11–1.13) mengisi budget dan WER lebih dulu; ukur per tahap (5.9); eskalasi ke Asta dengan data; tidak melonggarkan budget sendiri; **tidak ada router hybrid** (dibatalkan) |
| 4 | `NotificationListenerService` diblokir (restricted settings, OEM) atau kontennya disamarkan Android 15 | Event ke-4 gugur | Spike S1 gerbang; dicoret bila gagal; dicatat sebagai Masa Depan |
| 5 | OCR Jepang kurang akurat / APK membengkak | Vision Lens gugur | Spike S2 gerbang dengan ambang angka; dicoret bila gagal |
| 6 | Tick proaktif mati di balik Doze/optimasi baterai | Briefing/wind-down tidak terpicu | **[verifikasi di device]** 4.14; cadangan `AlarmManager.setExactAndAllowWhileIdle` (izin exact alarm Android 14+); pengecualian baterai di prasyarat setup |
| 7 | Proaktif terlalu cerewet (kuota Muse, pemilik mematikan gadget) | Fitur tak dipakai | Batas 6/hari, jeda 10 mnt, per-id sekali, Jam Tenang, ringkasan tunggal |
| 8 | Konten keuangan terlihat tamu | Privasi (K9) | Mode Tamu menunda konten `private`; uji 8.6 |
| 9 | `USAGE_ALARM` tidak menembus DND/volume 0 di LineageOS | Timer tak terdengar | **[verifikasi di device]** 3.6/8.x; catat; fallback visual selalu tampil |
| 10 | Dialog launcher default LineageOS atau tombol Home berperilaku tak terduga | Pengguna terkunci keluar | **[verifikasi di device]** 2.1; langkah rollback di dokumen setup (`ControlActivity` tetap terjangkau) |
| 11 | SherpaTTS tidak dipilih sebagai default setelah reboot/pembaruan, atau koneksi Muse putus | Suara mati diam-diam / percakapan mati total (thin client: tanpa internet tak ada percakapan di mode apa pun) | Status baca-saja di Pengaturan → Suara (TTS, koneksi Muse, izin mic); pesan galat jujur; WhisperIME hanya saklar cadangan manual, bukan jalur offline |
| 12 | Merge upstream bentrok | Biaya merge naik | Isolasi subpaket + daftar titik sentuh D16 (cek di 9.1) |

## Daftar "verifikasi di device" yang dibawa dari spec

Tiap butir harus dicatat hasilnya di `docs/.sdd-v2/progress.md` pada sesi 📱:

- Cloud menerima nama perintah baru dan tanpa titik (1.10).
- Izin Akses Notifikasi untuk APK sideload, ketahanan reboot/pembaruan, redaksi OTP Android 15, 24 jam (S1).
- Akurasi/waktu/ukuran APK OCR Jepang, offline (S2).
- Tick 30 dtk bertahan di balik Doze/optimasi baterai pada HP tercolok layar menyala (4.14).
- `USAGE_ALARM` mengalahkan volume media 0 dan DND (3.6).
- Dialog pemilih launcher dan tombol Home saat Asta default (2.1).
- Pasangan T0–T5 latensi akurat; perekam `voice.record` (OGG/Opus mono 16 kHz) tidak terputus saat rotasi dan mic dilepas bersih; `file.read` memberi berkas biner utuh ke Muse; Muse menerima OGG/Opus dan Large v3 Turbo siap (spike S3, 1.11–1.13; 5.x).
- Bentuk `speech.status` melaporkan bahasa terpakai pada SherpaTTS (2.3).
- Perilaku `FULL_SENSOR`/portrait terbalik dari v1 (tugas 10.x v1) tetap berlaku untuk kartu proaktif saat rotasi.

## Pemeriksaan mandiri rencana

- Tiap sesi punya rentang tasks dan keluaran; semua 91 tugas tercakup (A=dokumen; B 1.x; C/D 2.x–3.x; E/F 4.x; G/H 5.x+verif; I 6.x; J 7.x; K 8.x; L 9.x).
- Gerbang di depan: tidak ada kode fitur bersyarat dibangun sebelum 1.9.
- Tidak ada penyentuhan `vendor/`, tidak ada aset baru, tidak ada fitur di luar scope (non-goals di `proposal.md`).
