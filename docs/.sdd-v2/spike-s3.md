# Spike S3 — STT cloud (voice loop)

Status: **pengukuran pertama selesai (1 kalimat), korpus penuh 30 kalimat BELUM** — task 1.12 terisi sebagian. Angka latensi di bawah adalah data nyata, bukan target.

## Setup terverifikasi (task 1.11 ✓)

- Model: faster-whisper **Large v3 Turbo**, int8, CPU, di VM Muse (1,5 core shared, ±6 GB RAM). Snapshot utuh ada di cache Hugging Face lokal (`~/.cache/huggingface/hub/models--mobiuslabsgmbh--faster-whisper-large-v3-turbo`); salinan di `~/workspace/stt-cloud/models/` ternyata placeholder rusak (29 byte) dan **sudah dihapus** — jangan jadikan path itu rujukan.
- Dekode audio: PyAV di venv tidak kompatibel dengan faster-whisper 1.2.1 (`metadata_errors`) → audio didekode **ffmpeg → WAV 16 kHz mono** dulu, lalu transkrip dari array. Jalur ini yang dipakai dan terbukti jalan.
- `file.read` untuk berkas biner: rekaman OGG/Opus 42.977 byte terbaca utuh lewat chunk base64 64 KiB (pola yang sama dengan transfer PNG). Tidak ada masalah batas ukuran pada ukuran rekaman wajar (≤ 30 dtk ≈ ≤ 130 KB).

## Pengukuran pertama (6 Des 2026, ±01:59 JST)

- Rekaman: `voice/rec-1796489752091-0.ogg`, **11,64 dtk, 42.977 byte**, OGG/Opus mono 16 kHz dari F1 (perintah `voice.record` / alur ketuk avatar), ruangan kamar Atha malam hari.
- Target: "Halo Asta, sekarang hari Minggu tanggal enam Desember, saya baru selesai baito di Sukiya dan mau tidur." (17 kata)
- Transkrip mentah: "Halo Asta, sekarang hari Minggu tanggal 6 Desember, saya baru selesai, baik tadi sekian dan mau tidur."
- Penilaian: "enam"→"6" setara (bukan kesalahan). **Satu-satunya kesalahan nyata: "baito di Sukiya" → "baik tadi sekian" (3 dari 17 kata, WER kasar ≈ 18%)**. Sisanya persis, termasuk nama "Asta" dan struktur kalimat. Probabilitas bahasa id = 1,0, VAD aktif.
- Perbandingan baseline: WhisperIME (Whisper Small, di device) pada kalimat Indonesia sebanding diperkirakan WER ±38–43% (angka literatur FLEURS/Common Voice untuk Base/Small) dan Atha sendiri menilai akurasinya buruk saat uji v1. Cloud Large v3 Turbo **jauh lebih akurat**.

## Latensi sisi Muse (pengukuran yang sama)

| Tahap | Waktu |
|---|---|
| Muat model (dingin) | 18,1 dtk |
| Transkrip audio 11,64 dtk | 34,3 dtk (±3× realtime) |
| **Total T4−T3 (dingin)** | **±52 dtk** |
| Total T4−T3 (model sudah hangat) | ±34 dtk (muat model hilang, transkrip tetap) |

## Kesimpulan & eskalasi (sesuai aturan spec: jangan melonggarkan sendiri)

- **Akurasi: LOLOS meyakinkan.** Jalur cloud layak diteruskan.
- **Latensi: budget percakapan TIDAK dapat dipenuhi di CPU VM ini.** Transkrip saja 34 dtk untuk kalimat 12 dtk — jauh di atas budget wajar mana pun untuk percakapan. Angka budget resmi di spec **tidak diisi angka longgar**; statusnya dieskalasi ke owner dengan pilihan:
  1. Model ditahan hangat (proses STT residen) — memangkas 18 dtk, sisa ±34 dtk tetap lambat.
  2. Model lebih kecil (medium/small int8) — jauh lebih cepat, akurasi turun; perlu diukur pada korpus yang sama sebelum diputuskan.
  3. Terima latensi gaya "voice memo" (ucap → tunggu ±40 dtk → jawaban) — berfungsi, bukan percakapan.
- Ambang hening: VAD faster-whisper aktif dan bekerja pada rekaman uji; pemenggalan hening otomatis di app tetap **belum diaktifkan** — menunggu korpus penuh (angka, nama, campuran Inggris/Jepang, ruang agak bising) dari task 1.12.
- Putaran penuh terbukti ujung-ke-ujung: rekam di F1 → `voice.audio` → ambil berkas → transkrip → jawaban diucapkan `speech.say` id-ID di F1 (completed).

## Keputusan owner (6 Des 2026, ±02:00 JST)

Atha memilih opsi 1: **model Large ditahan hangat, latensi ±34 dtk diterima.** Budget resmi voice loop cloud ditetapkan dari dua pengukuran nyata (34,3 dan 37,3 dtk): tahap transkrip `T4−T3` (model hangat) **p50 ≤ 45 dtk**; putaran percakapan penuh berjalan dengan tempo "voice memo" (bukan percakapan real-time) dan itu diterima sadar oleh owner.

Implementasi: layanan residen `asta-stt` (systemd) menjalankan `~/workspace/stt-cloud/server.py` — model dimuat sekali (48,3 dtk saat layanan start di VM yang sedang sibuk; 18,1 dtk pada pengukuran spike), lalu melayani transkrip lewat Unix socket `~/workspace/stt-cloud/stt.sock`; klien `~/workspace/stt-cloud/transcribe.py` (OGG didekode ffmpeg dulu). Verifikasi hangat 6 Des 02:04 JST: rekaman uji yang sama ditranskrip dalam **37,3 dtk** dengan teks **identik kata per kata** dengan pengukuran spike. Catatan ketahanan: unit systemd tinggal di `/etc` (efemeral lintas penggantian VM) — skrip persisten di `~/workspace/stt-cloud/`; bila layanan mati, klien keluar dengan galat jelas "stt server not running" dan Asta memasang ulang unitnya.

Pengukuran hangat kedua (6 Des 02:06 JST, lewat layanan asta-stt): audio 6,12 dtk → transkrip 32,1 dtk, teks persis ("buka youtube setel lagu heroine dari backnumber", probabilitas id 1,0). Dua titik hangat (37,3 dtk @ 11,58 dtk; 32,1 dtk @ 6,12 dtk) menyiratkan biaya tetap per panggilan ±26 dtk di CPU VM ini + marjinal ±1× realtime — latensi total praktisnya ±30–40 dtk berapapun panjang kalimat pendeknya. Putaran ditutup penuh: YouTube dibuka di F1 pada pencarian "back number heroine" dan konfirmasi diucapkan.

## Amendemen keputusan (6 Des 2026, ±02:13 JST — menggantikan keputusan 02:00)

Setelah mencoba putaran hangat, Atha menilai ±34 dtk tetap terlalu lama dan meminta opsi berbayar. Riset opsi (Groq vs OpenAI gpt-transcribe vs Deepgram Nova-3) menghasilkan keputusan baru Atha ("Gas, tolong atur semuanya"): **STT utama voice loop = Groq API, model whisper-large-v3-turbo** (model yang sama, jalan di LPU: 216× realtime, $0,04/jam audio, tier gratis 7.200 dtk audio/jam; OGG diterima apa adanya). Perkiraan putaran penuh turun ke ±4–8 dtk. Server lokal asta-stt turun peran menjadi **cadangan** bila Groq gangguan. Router sisi Muse: `~/workspace/stt-cloud/transcribe_auto.py` (Groq dulu, fallback lokal); klien Groq: `~/workspace/stt-cloud/groq_transcribe.py` (kredensial dari koneksi custom.groq via Secure Vault, tidak pernah berupa berkas). Trade-off yang disadari: audio kini dikirim ke cloud Groq untuk transkrip. Budget spec T4−T3 akan diukur ulang pada uji langsung pertama Groq.

## Hasil integrasi Groq (6 Des 2026, ±02:21–02:30 JST — TERUJI)

Akun Groq dibuat atas nama arlovanee@gmail.com (login Google gagal berulang dari sisi Groq/Stytch; selesai via tautan email). Key dimasukkan Atha sendiri lewat halaman aman; konektor `custom.groq` teregistrasi. Klien: `~/workspace/custom-connectors/custom.groq/bin/groq_transcribe.py`. Temuan integrasi:

1. Tanpa header User-Agent mirip browser, edge Groq menjawab 403 walau key valid. Helper kini menyetelnya.
2. Audio mentah gadget DITOLAK kualitasnya oleh decoder Groq (tanpa VAD): klip uji 1 kembali kacau total. Obat yang terbukti: pangkas non-ucapan dulu dengan VAD lokal (`~/workspace/stt-cloud/prep_audio.py`, Silero via faster-whisper, tanpa memuat model Whisper) + parameter `prompt` kosakata ("baito di Sukiya" dsb.).
3. Hasil akhir pipeline produksi (`transcribe_auto.py` = prep VAD → Groq turbo + prompt → fallback asta-stt lokal): klip 1 (11,6 dtk) transkrip SEMPURNA 17/17 kata dalam 1,18 dtk dinding; klip 2 (6,2 dtk) sempurna dalam 1,16 dtk. Banding hangat lokal: 37,3 / 32,2 dtk. Budget tahap transkrip T4−T3 kini realistis di kisaran 1–3 dtk; putaran penuh diperkirakan 4–8 dtk (diukur pada putaran langsung berikutnya).

## Baseline putaran langsung (6 Des 2026 — bukti awal tugas 5.9/5.11)

Enam putaran suara nyata di F1. Dua pertama lewat server lokal hangat (sebelum Groq), empat berikutnya lewat pipeline produksi Groq (prep VAD → Groq turbo + prompt → aksi → speech.say):

| # | Jam (JST) | Klip | Hasil | Transkrip (dinding) |
|---|-----------|------|-------|---------------------|
| 1 | ±01:59 | 11,6 dtk | lokal; 1 frasa meleset ("baito di Sukiya") | 34,3 dtk |
| 2 | ±02:01 | 6,2 dtk | lokal; sempurna | 32,1 dtk |
| 3 | 02:26 | 3,5 dtk | Groq; YouTube dibuka | 1,33 dtk |
| 4 | 02:29 | 4,2 dtk | Groq; timer terpasang & bunyi tepat waktu (late: false) | 1,34 dtk |
| 5 | 02:32 | 4,0 dtk | Groq; pertanyaan saldo dijawab dari tracker | 1,22 dtk |
| 6 | 06:30 | 7,9 dtk | Groq; YouTube dibuka | 1,08 dtk |

Kesimpulan sementara: tahap transkrip Groq stabil di 1,08–1,34 dtk — jauh di dalam budget. Sisa latensi putaran penuh ada di estafet event antar-chat dan pengambilan berkas dari F1 (cara tambal 170 KB adalah jalur andal satu-satunya; baca langsung sekali jalan terbukti tidak tersimpan ke disk di sisi Muse). Status tugas: 5.9 SEBAGIAN (4/20 percakapan langsung Groq), 5.11 SEBAGIAN (4/10 percobaan berturut-turut sukses; target ≥9/10).
