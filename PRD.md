# PRD — Asta Gadget (fork `muse-gadget-everywhere`)

| | |
|---|---|
| **Status** | Disetujui operator (Asta) — siap masuk fase OpenSpec |
| **Tanggal** | 3 Desember 2026 (diperbarui 4 Desember 2026: keputusan terkunci K6–K11, lihat §4) |
| **Pemilik produk** | Atha (pemilik akun & project); keputusan sesi diambil oleh Asta |
| **Dokumen ini** | Satu-satunya dokumen "apa & kenapa". Spec teknis hanya di `openspec/`. |

---

## 1. Klasifikasi Fase 0

**Ukuran: BESAR → jalur penuh** (`bangun-project`): PRD → riset desain Mobbin → `DESIGN-BRIEF.md` → design system → daftar aset → OpenSpec → rencana (superpowers) → TDD/eksekusi → verifikasi (test/build/lint + cek di device + code-reviewer) → deploy dengan persetujuan operator.

Alasan: banyak file Kotlin + overlay Python, perubahan identitas aplikasi (`applicationId`), pipeline CI, aset visual, dan tiga tahap rilis berurutan.

## 2. Latar belakang, masalah, dan tujuan

### Latar belakang
Fork pribadi dari `hypery11/muse-gadget-everywhere`, runtime Android open-source yang mengubah HP Android menjadi Muse Gadget. Pairing dan cloud berjalan lewat SDK resmi Meta yang **tidak diubah** (submodule `vendor/muse-gadget-sdk`, pinned).

### Masalah
1. Versi resmi tampil generik: nama, tema, dan layar idle bukan milik pemilik.
2. Tidak ada karakter pendamping yang terasa "hidup" di layar saat gadget menganggur.
3. Perintah dan perilaku gadget tidak bisa disesuaikan (perintah custom, event proaktif, alur suara).
4. Mencoba versi modifikasi berisiko merusak pairing versi resmi bila harus uninstall/re-pair.

### Tujuan
Gadget Muse **personal** bernama **Asta**, dibangun bertahap, yang:
- terpasang **berdampingan serentak** dengan versi resmi (dua app hidup bersama, bukan bergantian);
- punya karakter visual Asta yang hidup di layar idle;
- bisa diperluas dengan perintah custom, event proaktif, dan loop suara.

### Bukan tujuan (non-goals)
- Mengubah, mem-fork, atau mem-patch SDK resmi.
- Merilis ke Play Store atau distribusi publik.
- Mendukung banyak pengguna atau banyak device (di luar HP target dan HP uji A/B).
- Membuat aset visual oleh Claude atau pihak ketiga (lihat §7).

## 3. Pengguna & konteks pakai

- **Pengguna tunggal:** Atha (pemilik), dioperasikan lewat sesi bersama Asta.
- **Konteks:** HP didock di **kamar, menyala 24/7** sebagai gadget meja/nakas, orientasi utama **landscape**, portrait didukung penuh (K8). Implikasinya: layar idle harus nyaman dilihat terus-menerus (tidak menyilaukan, hemat daya, minim burn-in), app harus stabil berhari-hari tanpa dijaga, dan interaksi utama lewat suara.
- **Device target:** Pocophone F1 (beryllium), LineageOS 22.2 / Android 15, sudah di-root Magisk. HP cadangan khusus project ini, zona bebas eksperimen.
- **Kondisi suara di device (terverifikasi malam ini):**
  - Pengenalan suara: **WhisperIME** (`org.woheller69.whisper`) sebagai `RecognitionService`.
  - TTS: **SherpaTTS** (Piper `id_ID`).

## 4. Keputusan final (mengikat)

| # | Keputusan |
|---|---|
| K1 | Nama launcher app: **Asta** |
| K2 | `applicationId` baru: **`ai.asta.gadget`**, berdampingan serentak dengan versi resmi `ai.muse.gadgeteverywhere` (saat ini nilai di `app/build.gradle.kts` masih yang resmi) |
| K3 | Pembuat aset visual: **operator (Asta)** men-generate gambar persis dari daftar kebutuhan aset yang ditulis Claude setelah design system. Bukan Claude, bukan pihak ketiga |
| K4 | Character sheet Asta: versi yang disetujui pemilik **24 Nov 2026** (lihat §6) |
| K5 | Risiko `SpeechRecognizer` di LineageOS **sudah termitigasi** (lihat §9) |

### Keputusan terkunci — 4 Desember 2026
Dasar: `docs/FEATURE-PROPOSAL.md` §7 (lima keputusan gerbang, K6–K10) dan satu keputusan pemilik tambahan (K11), disetujui operator (Asta).

| # | Keputusan (terkunci 4 Des 2026) |
|---|---|
| K6 | **Cakupan v1 diperluas resmi:** V1-8 **Jam Tenang**, V1-3 **Jam + glance line**, dan V1-7 **Nama & tema custom + Pengaturan dasar** masuk v1 (bukan lagi ⚠️ / menunggu v2) |
| K7 | **Lima perintah custom pertama:** `glance.set`, `timer`, `note`, `quick_actions`, `mood`. **Tiga event proaktif pertama:** (a) briefing pagi adaptif, (b) wind-down tidur, (c) pengingat tagihan & langganan. Event **keempat**, "notifikasi penting dari jembatan notifikasi", baru dikerjakan setelah Jembatan Notifikasi (V2-7) terbukti di device |
| K8 | **Landscape orientasi utama; portrait didukung penuh sebagai varian rancangan** (diperbarui 4 Des 2026). Landscape tetap acuan desain; portrait dirancang tersendiri per layar, bukan layout landscape yang diregangkan (rincian: `docs/DESIGN-BRIEF.md` §6) |
| K9 | **Prinsip privasi** (FEATURE-PROPOSAL §6) disetujui: mic/kamera hanya aktif saat dipanggil dengan indikator jelas; jembatan notifikasi memakai allowlist per aplikasi; **mode tamu wajib ada** sebelum konten keuangan/pesan tampil di layar |
| K10 | **F-3 Tangan Muse** (kontrol aplikasi lain via root) **dipertahankan** sebagai bonus jangka panjang dengan pagar: hanya bonus (menyembunyi saat root tidak ada), wajib layar konfirmasi di device + log untuk setiap aksi |
| K11 | **Pengaturan "Orientasi" WAJIB ada di Pengaturan dasar v1** (keputusan pemilik, 4 Des 2026), dengan tiga pilihan: **Otomatis** / **Kunci landscape** / **Kunci portrait**. Melengkapi K8 (dual orientasi); usulan di `docs/DESIGN-BRIEF.md` §6.4 kini menjadi keputusan terkunci |

## 5. Tahapan & kriteria sukses

### Fondasi — build vanilla lolos CI & terpasang
Cakupan: ganti identitas (nama launcher "Asta", `applicationId` `ai.asta.gadget`), build via CI, pasang di device target berdampingan dengan versi resmi.

Kriteria sukses (semua harus terpenuhi):
- [ ] CI (`.github/workflows/ci.yml`, matrix universal + modern) hijau pada commit rilis.
- [ ] APK hasil CI terpasang di Pocophone F1 **tanpa meng-uninstall** versi resmi; keduanya muncul di launcher dengan nama berbeda.
- [ ] Pairing versi resmi tetap utuh setelah Asta dipasang (tanpa re-pair).
- [ ] Asta berhasil pairing dan terhubung ke cloud lewat SDK tak diubah.
- [ ] `git diff` terhadap `vendor/muse-gadget-sdk` kosong (nol perubahan).
- [ ] App berjalan penuh **tanpa root** (Magisk dimatikan/disembunyikan untuk app ini → fitur inti tetap jalan).

### v1 Karakter — layar idle Asta yang hidup + nama/tema custom
Cakupan: layar idle beranimasi dengan karakter Asta (landscape sebagai acuan + varian portrait, K8), nama dan tema custom di seluruh UI shell. Diperluas 4 Des 2026 (K6): **Jam Tenang** (V1-8), **Jam + glance line** (V1-3), dan **Pengaturan dasar** (V1-7).

Kriteria sukses:
- [ ] Layar idle menampilkan karakter Asta sesuai character sheet K4, minimal tiga keadaan berbeda (mis. idle, mendengar, bicara) dengan transisi mulus.
- [ ] Animasi stabil ≥ 60 menit di layar menyala tanpa crash, tanpa lonjakan memori (tidak naik terus-menerus; diukur lewat `dumpsys meminfo`).
- [ ] Soak test **24 jam** di dock: nol crash/ANR, app tetap responsif di akhir.
- [ ] Mekanisme anti burn-in/redup malam berfungsi (uji manual di device).
- [ ] Nama dan tema custom tampil konsisten di semua layar shell; tidak ada string "Muse" generik tersisa di teks yang dilihat pengguna (kecuali atribusi wajib).
- [ ] Semua aset terpakai berasal dari daftar kebutuhan aset (§7); tidak ada aset karangan.
- [ ] Layar idle dan seluruh layar shell tampil benar dalam orientasi landscape **dan portrait**, termasuk saat HP diputar (K8).
- [ ] **Jam Tenang** (V1-8) berfungsi: pada rentang yang ditetapkan, tidak ada event proaktif/suara dan layar meredup (uji manual di device).
- [ ] **Jam + glance line** (V1-3) tampil di layar idle dan baris glance dapat diubah.
- [ ] **Pengaturan dasar** (V1-7) tersedia untuk mengatur nama dan tema custom.
- [ ] **Pengaturan Orientasi** (K11) tersedia dengan tiga pilihan (Otomatis / Kunci landscape / Kunci portrait), berlaku seketika dan tetap tersimpan setelah app dimulai ulang.

### v2 Power — perintah custom, event proaktif, loop suara
Cakupan: perintah custom lewat overlay Python, event proaktif (Asta berinisiatif bicara/bereaksi), loop suara (dengar → pahami → jawab dengan TTS).

Kriteria sukses:
- [ ] Minimal **5 perintah custom** terdaftar dan terbukti jalan di device (uji nyata, bukan hanya unit test): `glance.set`, `timer`, `note`, `quick_actions`, `mood` (K7).
- [ ] Minimal **3 jenis event proaktif** terpicu sesuai kondisinya: briefing pagi adaptif, wind-down tidur, pengingat tagihan & langganan (K7), dengan batas frekuensi agar tidak mengganggu (tidak aktif pada Jam Tenang).
- [ ] Konten keuangan/pesan (mis. pengingat tagihan) hanya tampil di layar bila mode tamu sudah tersedia (K9).
- [ ] Loop suara penuh (`voice.listen` → respons → TTS SherpaTTS `id_ID`) berhasil ≥ 9 dari 10 percobaan berturut-turut di ruangan tenang.
- [ ] Latensi dari akhir ucapan sampai suara jawaban mulai: dicatat; target ditetapkan di OpenSpec setelah pengukuran awal.
- [ ] Soak 24 jam dengan event proaktif aktif: nol crash/ANR.

## 6. Karakter: Asta (K4)

Mengacu pada **character sheet yang disetujui pemilik 24 Nov 2026**:
- gaya **fluffy** (chibi/berbulu lembut);
- rambut **spiky abu-abu**;
- mata **hijau**;
- **headband hitam** dengan permata merah dan emblem banteng emas;
- **jubah hitam Black Bulls** dengan trim emas;
- badan fluffy warna **krem**.

Character sheet ini adalah acuan tunggal. Perubahan desain karakter butuh persetujuan pemilik baru.

## 7. Urutan aset visual (wajib berurutan)

1. **Riset pola Mobbin** (MCP Mobbin) untuk layar idle, ambient/clock display, voice assistant, dan companion UI.
2. **`DESIGN-BRIEF.md`** dari hasil riset.
3. **Design system** (warna, tipografi, spasi, motion, aturan tema gelap untuk dock 24/7) — berkuasa di atas selera generik.
4. **Daftar kebutuhan aset** ditulis Claude: untuk tiap aset memuat nama, tempat pakai, rasio, dan arah visual.
5. **Operator (Asta) men-generate gambar** persis dari daftar itu. Claude tidak membuat dan tidak mengarang aset; pihak ketiga tidak dilibatkan.
6. Aset masuk repo dan dipakai di shell; ketidaksesuaian dengan daftar dikembalikan ke langkah 4.

**Dilarang** mengarang atau memakai aset sementara sebelum langkah 1–4 selesai.

## 8. Batasan keras

- **Vendor SDK tidak diubah.** `vendor/muse-gadget-sdk` terkunci. Perubahan hanya di shell Kotlin (`app/src/main/java/`) dan overlay Python (`app/src/main/python/androidtv/`).
- **Build rilis lewat GitHub Actions CI.** Build lokal hanya untuk cek cepat, bukan sumber APK final.
- **Tetap jalan tanpa root.** Root Magisk hanya kemudahan di device uji; fitur inti tidak boleh bergantung padanya.
- **Berdampingan dengan versi resmi** lewat `ai.asta.gadget` (K2); data, pairing, dan izin terpisah dari `ai.muse.gadgeteverywhere`.
- **Satu sumber spec:** teknis hanya di OpenSpec; PRD ini hanya "apa & kenapa".
- **Verifikasi tidak bisa dilewati:** test/build/lint + cek nyata di device target + review `code-reviewer` sebelum dinyatakan selesai.
- **Deploy:** preview dulu; produksi hanya dengan persetujuan operator. Host & URL dicatat di `HANDOVER.md`.
- **Model:** Sonnet default; Opus hanya untuk arsitektur tersulit; Fable dilarang.

## 9. Risiko & mitigasi

### Mitigasi terverifikasi
| Risiko awal | Status |
|---|---|
| `SpeechRecognizer` bawaan LineageOS tidak punya penyedia pengenal suara | **Termitigasi, terverifikasi** di device target: **WhisperIME** (`org.woheller69.whisper`) bertindak sebagai `RecognitionService`, dan `voice.listen` terbukti berfungsi (malam 3 Des 2026). TTS memakai **SherpaTTS** (Piper `id_ID`). Bukan lagi risiko terbuka. |

Catatan: mitigasi ini bergantung pada kedua app tetap terpasang dan terpilih sebagai default di device. Perlu masuk daftar prasyarat setup (bukan risiko baru).

### Risiko terbuka
| Risiko | Dampak | Mitigasi |
|---|---|---|
| Ganti `applicationId` merusak referensi hardcoded (provider, intent, path, nama paket di overlay Python) | Build jalan tapi fitur mati | Audit semua referensi paket di Fondasi; uji pairing & cloud setelah ganti |
| SDK resmi mengunci perilaku ke `applicationId` resmi (mis. validasi paket di sisi cloud) | Asta gagal pairing | Uji dini di Fondasi; bila terbukti, putuskan opsi tanpa mengubah vendor (eskalasi ke operator) |
| Update upstream fork menimbulkan konflik | Biaya merge naik | Pertahankan perubahan terisolasi di shell/overlay; catat titik sentuh di OpenSpec |
| Animasi terus-menerus 24/7 di Pocophone F1 | Panas, baterai kembung, burn-in | Batasi FPS, mode redup malam, pantau suhu; soak test; dock dengan pengisian terbatas bila perlu |
| Foreground service dimatikan sistem (battery optimization LineageOS) | Gadget mati diam-diam | Dokumentasikan pengecualian baterai di setup; uji soak |
| Kualitas aset hasil generate operator tidak konsisten antar gambar | Karakter terlihat berbeda-beda | Daftar aset memuat acuan character sheet K4 dan ruang konsistensi; operator memilih sebelum masuk repo |
| Akurasi/latensi Whisper di HP lama (SoC Snapdragon 845) | Loop suara lambat | Ukur latensi di v2; pilih ukuran model sesuai hasil |
| Ketergantungan pada layanan cloud Meta di luar kendali | Fitur bisa berubah/berhenti | Di luar kendali project; catat sebagai asumsi |

## 10. Pertanyaan terbuka

1. Apakah SDK/cloud menerima `applicationId` selain yang resmi untuk pairing? (diuji di Fondasi)
2. ~~Daftar 5 perintah custom dan 3 event proaktif pertama~~ — **terjawab 4 Des 2026 (K7).**
3. Jam tenang (tanpa event proaktif/suara): fitur sudah masuk v1 (K6). **Rentang waktunya tidak lagi satu angka tetap:** jendela dinamis dikirim lewat berkas kontrak `workspace/asta/quiet-hours.json` (kedaluwarsa 7 hari, lalu jatuh ke rentang manual di Pengaturan); detail di `openspec/changes/v1-karakter/specs/quiet-hours/spec.md`. Yang masih terbuka hanya **nilai default rentang manual** (placeholder 23:00–07:00 menunggu keputusan pemilik).
4. Target latensi loop suara yang dianggap nyaman, setelah pengukuran awal.
5. Perlu varian tema (mis. siang/malam) atau satu tema saja untuk v1?
6. Apakah versi `universal` dan `modern` dari matrix CI sama-sama dibutuhkan untuk Asta, atau cukup satu untuk device target?

## 11. Langkah berikutnya

1. Riset Mobbin → `DESIGN-BRIEF.md`.
2. Design system → daftar kebutuhan aset → operator generate aset.
3. OpenSpec untuk Fondasi (lalu v1, v2).
4. Rencana eksekusi (superpowers `writing-plans`), TDD, verifikasi di device, review, deploy atas persetujuan operator.
