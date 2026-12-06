## ADDED Requirements

> **Amendemen sesi B (4 Des 2026, keputusan owner, design D17):** semua percakapan suara memakai STT cloud lewat Muse (Whisper Large v3 Turbo, faster-whisper di mesin Muse). Router hybrid lokal/cloud dibatalkan. WhisperIME turun menjadi saklar cadangan manual. Nilai yang bertanda **[MENUNGGU SPIKE S3]** sengaja belum berangka dan diisi dari hasil pengukuran (tasks 1.11–1.13), bukan dikarang.

### Requirement: Arsitektur thin client — tanpa internet, tanpa percakapan suara
Gadget SHALL diperlakukan sebagai thin client untuk percakapan suara: transkripsi dan jawaban dikerjakan Muse. Tanpa internet (atau Muse tidak terhubung), percakapan suara SHALL tidak berfungsi sama sekali di mode apa pun, termasuk saat saklar cadangan WhisperIME aktif (karena jawaban tetap datang dari Muse). Dokumen, string pengguna, dan spec ini SHALL tidak mengklaim ada "fallback offline untuk percakapan". Yang tetap hidup tanpa internet hanyalah perilaku lokal app: jam/Home, Mode Malam, Jam Tenang, timer lokal, kartu dari berkas terakhir yang tersinkron (dengan aturan kedaluwarsa masing-masing), dan pengumuman TTS offline (SherpaTTS). Saat percakapan dimulai tanpa koneksi ke Muse, app SHALL menampilkan pose galat dan kalimat jujur "Tidak ada koneksi ke Muse — percakapan suara butuh internet" dan SHALL tidak merekam.

#### Scenario: Tanpa internet
- **WHEN** pemilik mengetuk avatar saat gadget tidak terhubung ke Muse
- **THEN** tidak ada rekaman dimulai, avatar menampilkan pose error dengan kalimat jujur, dan tidak ada tawaran "mode offline" untuk percakapan

#### Scenario: Perilaku lokal tetap hidup
- **WHEN** internet putus
- **THEN** jam/Home, Mode Malam, timer lokal, kartu dari berkas tersinkron yang belum kedaluwarsa, dan pengumuman TTS offline tetap berjalan

#### Scenario: Saklar cadangan tidak memulihkan offline
- **WHEN** saklar cadangan WhisperIME aktif dan internet putus
- **THEN** transkrip lokal mungkin terbentuk, tetapi tidak ada jawaban karena Muse tidak terjangkau, dan app melaporkan galat jujur yang sama

### Requirement: Perintah voice.record
Katalog perintah SHALL memuat `voice.record` (entri `SPECS` + cabang `AstaCommands`). Perintah merekam mikrofon ke satu berkas audio terkompresi Opus dalam wadah OGG, mono, 16 kHz, di folder workspace app (`voice/`), dan SHALL mengembalikan `{"ok":true,"path":<relatif workspace>,"duration_ms":<int>,"size_bytes":<int>,"format":"ogg/opus","sample_rate":16000,"channels":1}`. Parameter opsional `max_seconds` (integer 1–30, default 15); nilai di luar rentang atau bukan integer SHALL ditolak. Rekaman SHALL berhenti paling lambat saat `max_seconds` tercapai, saat pemilik mengetuk "Selesai", atau saat pemilik mengetuk "Batal" (batal → tidak ada berkas, galat `recording cancelled`). Pemenggalan karena hening **[MENUNGGU SPIKE S3]**: ambang dan lama hening ditentukan dari data spike, dan tidak diaktifkan sebelum ada angkanya.

Sesuai prinsip privasi K9: mikrofon SHALL hanya aktif selama `voice.record` berjalan; indikator rekam SHALL tampil pada frame pertama dan tetap tampil selama merekam (lencana mic merah, penghitung durasi, tombol Selesai dan Batal); tidak ada rekaman latar. `voice.record` SHALL ditolak dengan galat jelas bila: izin mikrofon belum diberikan; rekaman lain sedang berjalan (`recording in progress`); mikrofon dipakai aplikasi lain; atau Jam Tenang aktif dan tidak ada interaksi pemilik dalam 120 detik terakhir (aturan `QuietGate` v1). Berkas rekaman SHALL dihapus otomatis setelah 10 menit atau bila ada > 3 berkas rekaman (terlama dibuang), dan SHALL tidak pernah dikirim ke tujuan mana pun oleh app sendiri — hanya Muse yang mengambilnya lewat `file.read`. Nama berkas SHALL tidak memuat teks ucapan. Batas ukuran dan cara baca `file.read` untuk berkas biner SHALL diverifikasi pada spike S3 **[MENUNGGU SPIKE S3]**.

#### Scenario: Rekam sukses
- **WHEN** `voice.record {"max_seconds":10}` dipanggil, izin mic diberikan, dan pemilik berbicara 4 detik lalu mengetuk Selesai
- **THEN** respons memuat `path` di bawah `voice/`, `duration_ms` ≈ 4000, `size_bytes` > 0, `format:"ogg/opus"`, `sample_rate:16000`, `channels:1`, dan berkas dapat dibaca lewat `file.read`

#### Scenario: Indikator pada frame pertama
- **WHEN** rekaman dimulai
- **THEN** lencana mic dan penghitung durasi sudah tampil sebelum audio pertama direkam dan hilang segera setelah rekaman berhenti

#### Scenario: Durasi maksimum
- **WHEN** pemilik tidak mengetuk apa pun dan `max_seconds` = 8
- **THEN** rekaman berhenti pada 8 detik dan respons dikembalikan dengan `duration_ms` ≤ 8000 + 200

#### Scenario: Parameter tidak valid
- **WHEN** `voice.record {"max_seconds":0}` atau `{"max_seconds":31}` atau `{"max_seconds":"10"}`
- **THEN** ditolak oleh validasi dan mikrofon tidak aktif

#### Scenario: Izin ditolak atau sedang merekam
- **WHEN** izin mic belum diberikan, atau rekaman lain sedang berjalan
- **THEN** respons `ok:false` dengan pesan jujur dan tidak ada indikator tersisa

#### Scenario: Jam Tenang tanpa interaksi
- **WHEN** Muse memanggil `voice.record` saat Jam Tenang dan tidak ada interaksi pemilik dalam 120 detik terakhir
- **THEN** ditolak dan mikrofon tidak pernah aktif

#### Scenario: Pembersihan
- **WHEN** berkas rekaman berumur > 10 menit atau jumlah berkas > 3
- **THEN** berkas terlama dihapus tanpa menyentuh berkas lain di workspace

### Requirement: Alur putaran percakapan suara (STT cloud)
Putaran percakapan SHALL berurutan: (1) pemilik mengetuk avatar atau tombol mic; (2) app merekam memakai pelaksana yang sama dengan `voice.record` (indikator K9 pada frame pertama); (3) setelah rekaman selesai, app meletakkan berkas di workspace dan mengirim event lokal `voice.audio` (`notify:true`) berisi **hanya** `path`, `duration_ms`, `size_bytes`; (4) Muse mengambil berkas lewat `file.read`; (5) Muse mentranskrip dengan Whisper Large v3 Turbo (faster-whisper, di mesin Muse); (6) Muse menjawab dengan `speech.say`; (7) app berbicara lewat `NativeMedia.speak` (SherpaTTS) dengan caption dan animasi SPEAKING (v1). Overlay Listening v1 SHALL dipakai selama merekam dan overlay Thinking SHALL tampil sejak event `voice.audio` terkirim sampai `speech.say` pertama diterima. Event `voice.audio` SHALL tidak membawa transkrip atau teks apa pun, dan app SHALL tidak mencatat isi audio di log mana pun. Rekaman kosong atau terlalu pendek (< 300 ms atau tanpa energi suara), izin ditolak, tak ada koneksi Muse, galat perekam, atau tidak ada `speech.say` dalam 30 detik SHALL berakhir pada pose dan pesan galat jujur v1 (bukan diam) serta tombol "ulang". Tidak ada jalur kedua yang memilih STT lokal atau cloud secara otomatis; hanya ada satu pipeline suara.

#### Scenario: Percakapan sukses
- **WHEN** pemilik mengetuk avatar dan berkata kalimat bahasa Indonesia di ruangan tenang, dengan internet tersedia
- **THEN** indikator rekam tampil, `voice.audio` terkirim dengan path dan metadata, Muse menjawab dengan `speech.say`, dan jawaban diucapkan dalam suara id-ID dengan caption

#### Scenario: Rekaman kosong
- **WHEN** pemilik mengetuk avatar lalu diam dan mengetuk Selesai
- **THEN** tidak ada `voice.audio` dikirim, pesan jujur tampil, dan avatar kembali idle

#### Scenario: Muse tidak menjawab
- **WHEN** `voice.audio` terkirim tetapi tidak ada `speech.say` dalam 30 detik
- **THEN** overlay Thinking berakhir, pose error dengan tombol "ulang" tampil, dan baris latensi dicatat `sukses=0`

#### Scenario: Satu pipeline
- **WHEN** saklar cadangan mati (default)
- **THEN** setiap ketukan avatar mengikuti pipeline rekam-lalu-cloud di atas tanpa percabangan otomatis berdasarkan kualitas jaringan atau akurasi

### Requirement: Saklar cadangan manual WhisperIME
Pengaturan → Suara SHALL memuat satu saklar "Pengenal suara lokal (cadangan)", default **mati**, tersimpan di `AstaSettings` dan bertahan setelah restart, dengan label tetap yang menyatakan: "Cadangan manual. Akurasi lebih rendah dari mode biasa, dan Muse tetap diperlukan untuk menjawab." Saat aktif, ketukan avatar SHALL memakai jalur v1 (`SpeechListener` dengan WhisperIME → event `voice.text`) tanpa membangun fitur baru selain pencabangan satu titik itu. Saklar SHALL hanya berubah oleh pemilik; app SHALL tidak pernah menyalakannya otomatis (tidak ada router). Bila tidak ada `RecognitionService` terpasang saat saklar aktif, app SHALL menampilkan pose error dan kalimat jujur "Pengenal suara tidak tersedia". Mode ini SHALL tidak dihitung dalam target latensi cloud.

#### Scenario: Default mati
- **WHEN** app dipasang baru
- **THEN** saklar cadangan mati dan label cadangan manual tampil

#### Scenario: Saklar aktif
- **WHEN** pemilik menyalakan saklar lalu mengetuk avatar
- **THEN** overlay Listening v1 memakai `SpeechRecognizer`, hasil dikirim sebagai `voice.text`, dan baris latensi bertanda `mode=lokal`

#### Scenario: Tidak ada router
- **WHEN** koneksi lambat atau Muse gagal menjawab saat saklar mati
- **THEN** app tidak berpindah ke pengenal lokal; pesan galat jujur tampil dan pemilik memutuskan sendiri

#### Scenario: Pengenal tidak terpasang
- **WHEN** saklar aktif dan tidak ada `RecognitionService`
- **THEN** pose error dan "Pengenal suara tidak tersedia" tampil tanpa crash

### Requirement: Bahasa TTS bawaan id-ID
`speech.say` tanpa parameter `language` SHALL memakai `AstaSettings.ttsLanguage` (default `id-ID`, dapat diubah di Pengaturan → Suara). `language` eksplisit yang tidak tersedia SHALL tetap ditolak (`requested TTS language is unavailable`). Bila bahasa bawaan id-ID tidak tersedia di device, `speech.say` SHALL jatuh ke `Locale.getDefault()` dan hasilnya SHALL memuat `"language_fallback": true`. Respons `speech.status` SHALL melaporkan bahasa yang benar-benar dipakai.

#### Scenario: Tanpa language
- **WHEN** `speech.say {"text":"Halo Asta"}` dipanggil dan SherpaTTS `id_ID` terpasang
- **THEN** suara memakai id-ID tanpa pemanggil mengirim `language`

#### Scenario: Eksplisit tak tersedia
- **WHEN** `speech.say {"text":"hi","language":"xx-YY"}`
- **THEN** ditolak seperti perilaku v1

#### Scenario: Id-ID tak terpasang
- **WHEN** id-ID tidak tersedia dan `language` tidak diberikan
- **THEN** suara memakai bahasa sistem dan respons memuat `language_fallback:true`

### Requirement: Instrumentasi latensi
Aplikasi SHALL mencatat penanda waktu monoton per percakapan mode cloud: `T0` rekaman berhenti (ketuk Selesai, batas durasi, atau akhir ucapan), `T1` berkas audio final siap di workspace, `T2` event `voice.audio` selesai dikirim lokal, `T3` `file.read` pertama atas path rekaman itu terdeteksi (bila terdeteksi; bila tidak, kolom kosong), `T4` `speech.say` pertama diterima setelah `T2`, `T5` TTS `onStart` pertama. Untuk mode lokal (saklar cadangan) penanda memakai definisi v1 (`T0` `onEndOfSpeech`, `T1` `onResults`, `T2` `voice.text` terkirim, `T4` `speech.say` diterima, `T5` TTS `onStart`). Setiap percakapan SHALL menghasilkan satu baris CSV di `filesDir/asta-state/voice-latency.csv` berisi hanya `waktu_epoch,mode,T1-T0,T2-T1,T3-T2,T4-T3,T5-T4,T5-T0,sukses` (milidetik; `mode` ∈ `cloud|lokal`). Berkas SHALL tidak memuat transkrip, teks jawaban, path rekaman, atau data pribadi, dibatasi ≤ 500 baris (terlama dibuang), dan SHALL dapat diambil lewat `adb`/Panel Kontrol. Pencatatan SHALL menambah ≤ 5 ms per tahap dan tidak mengubah perilaku. Waktu transkripsi di dalam Muse tidak terlihat oleh app; spike S3 SHALL mengukurnya dari sisi Muse supaya `T4−T3` dapat dirinci.

#### Scenario: Baris tercatat
- **WHEN** satu percakapan cloud sukses selesai
- **THEN** satu baris baru bermode `cloud` ada dengan semua selisih tahap non-negatif dan `T5-T0` = jumlah tahapnya ± 5 ms

#### Scenario: Tanpa jawaban
- **WHEN** Muse tidak menjawab dalam 30 detik
- **THEN** baris dicatat dengan `sukses=0` dan tanpa `T4/T5`

#### Scenario: Tanpa data pribadi
- **WHEN** berkas CSV diperiksa setelah percakapan
- **THEN** isinya hanya angka dan `mode`; tidak ada path, transkrip, atau teks jawaban

### Requirement: Target latensi dan keberhasilan
Target latensi ≤ 4000 ms (p50) SHALL berlaku **hanya untuk pengumuman lokal**: selang dari pemicu lokal (timer selesai atau keputusan `DeliveryExecutor`) sampai TTS `onStart`, pada ≥ 20 pengumuman berturut-turut, tanpa melibatkan Muse. Mode cloud SHALL memiliki **budget latensi sendiri** untuk `T5 − T0` (p50 dan p95) beserta anggaran per tahap, dengan angka hasil spike S3 (pengukuran pertama 6 Des 2026, `docs/.sdd-v2/spike-s3.md`): tahap `T4−T3` (transkrip di mesin Muse) terukur **34,3 dtk** untuk audio 11,64 dtk (model hangat; 52,4 dtk termasuk muat model dingin) — **budget resmi DITETAPKAN oleh keputusan owner 6 Des 2026** (model Large ditahan hangat sebagai layanan residen, latensi diterima): `T4−T3` p50 ≤ 45 dtk dengan model hangat, dari pengukuran 34,3 dtk (spike) dan 37,3 dtk (verifikasi layanan hangat); tempo putaran penuh setara "voice memo" dan diterima owner — bukan target percakapan real-time lalu dicatat di `docs/.sdd-v2/spike-s3.md`, PRD §12, dan requirement ini; sampai terisi, tidak ada klaim "target latensi cloud tercapai" dan tidak ada angka tebakan. Keberhasilan percakapan cloud (rekaman non-kosong, transkrip diterima Muse, jawaban terucap) SHALL ≥ 9 dari 10 percobaan berturut-turut di ruangan tenang dengan Wi-Fi rumah (PRD §5). Hasil SHALL dilaporkan bersama rincian per tahap, terutama `T4−T3` (transkrip + jawaban di Muse, di luar kendali app). Bila baseline menunjukkan budget hasil spike tidak dapat dipenuhi dari sisi app, pekerjaan SHALL berhenti dan dieskalasi ke Asta dengan data; budget tidak dilonggarkan tanpa keputusan Asta. Overlay Thinking tidak dihitung sebagai "jawaban mulai".

#### Scenario: Pengumuman lokal lolos
- **WHEN** 20 pengumuman lokal berturut-turut dijalankan
- **THEN** median selang pemicu → TTS `onStart` ≤ 4000 ms

#### Scenario: Budget cloud belum terisi
- **WHEN** spike S3 belum selesai
- **THEN** requirement ini tetap bertanda **[MENUNGGU SPIKE S3]** dan laporan tidak mengklaim target cloud tercapai

#### Scenario: Budget cloud terisi
- **WHEN** spike S3 selesai dan angka budget dicatat
- **THEN** ≥ 20 percakapan cloud berturut-turut dinilai terhadap angka itu dan ≥ 18 di antaranya sukses

#### Scenario: Di luar budget
- **WHEN** baseline `T4-T3` p50 sudah melebihi budget total hasil spike
- **THEN** laporan memuat data dan eskalasi; tidak ada klaim lolos

### Requirement: Prasyarat setup
Dokumen setup SHALL mencantumkan prasyarat: koneksi internet stabil dan Muse terhubung (percakapan suara tidak berfungsi tanpanya); sisi Muse memiliki model faster-whisper Large v3 Turbo yang siap dan mampu menerima berkas OGG/Opus (disiapkan sebagai bagian spike S3); SherpaTTS dengan voice Piper `id_ID` terpasang dan dipilih sebagai mesin TTS default; izin mikrofon diberikan; pengecualian optimasi baterai untuk Asta. WhisperIME (`org.woheller69.whisper`) SHALL dicantumkan sebagai **opsional**, hanya untuk saklar cadangan manual. Pengaturan Suara SHALL menampilkan status masing-masing (terpasang/tidak, koneksi Muse) secara baca-saja.

#### Scenario: Status suara
- **WHEN** pemilik membuka Pengaturan → Suara
- **THEN** status mesin TTS, bahasa bawaan, koneksi Muse, izin mic, dan saklar cadangan WhisperIME tampil sesuai kondisi sebenarnya

#### Scenario: WhisperIME tidak terpasang
- **WHEN** WhisperIME tidak terpasang dan saklar cadangan mati
- **THEN** percakapan cloud berfungsi normal dan status menandai WhisperIME "tidak terpasang (opsional)"
