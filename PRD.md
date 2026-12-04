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
- [ ] Loop suara penuh (rekam `voice.record` → STT cloud lewat Muse → jawaban → TTS SherpaTTS `id_ID`) berhasil ≥ 9 dari 10 percobaan berturut-turut di ruangan tenang dengan internet.
- [ ] Latensi: **p50 ≤ 4 detik hanya untuk pengumuman lokal**; mode cloud memakai budget sendiri yang angkanya diisi dari hasil spike S3 (lihat §12.2; belum berangka sampai spike selesai).
- [ ] Soak 24 jam dengan event proaktif aktif: nol crash/ANR.

Rincian gelombang pertama v2 (scope terkunci, kriteria terukur per fitur, non-goals): **§12**.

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
| Akurasi/latensi Whisper di HP lama (SoC Snapdragon 845) | Loop suara lambat | **Diganti keputusan 4 Des 2026:** STT jalan di cloud (Whisper Large v3 Turbo di Muse), bukan di HP; WhisperIME hanya cadangan manual. Risiko baru: latensi/WER cloud → spike S3 |
| Ketergantungan pada layanan cloud Meta di luar kendali | Fitur bisa berubah/berhenti | Di luar kendali project; catat sebagai asumsi |

## 10. Pertanyaan terbuka

1. Apakah SDK/cloud menerima `applicationId` selain yang resmi untuk pairing? (diuji di Fondasi)
2. ~~Daftar 5 perintah custom dan 3 event proaktif pertama~~ — **terjawab 4 Des 2026 (K7).**
3. Jam tenang (tanpa event proaktif/suara): fitur sudah masuk v1 (K6). **Rentang waktunya tidak lagi satu angka tetap:** jendela dinamis dikirim lewat berkas kontrak `workspace/asta/quiet-hours.json` (kedaluwarsa 7 hari, lalu jatuh ke rentang manual di Pengaturan); detail di `openspec/changes/v1-karakter/specs/quiet-hours/spec.md`. Yang masih terbuka hanya **nilai default rentang manual** (placeholder 23:00–07:00 menunggu keputusan pemilik).
4. ~~Target latensi loop suara~~ — **terjawab 4 Des 2026:** p50 ≤ 4 detik (§12.3); dieskalasi ke operator bila pengukuran baseline menunjukkan waktu cloud saja sudah di atas anggaran.
5. Perlu varian tema (mis. siang/malam) atau satu tema saja untuk v1?
6. Apakah versi `universal` dan `modern` dari matrix CI sama-sama dibutuhkan untuk Asta, atau cukup satu untuk device target?

## 11. Langkah berikutnya

1. Riset Mobbin → `DESIGN-BRIEF.md`.
2. Design system → daftar kebutuhan aset → operator generate aset.
3. OpenSpec untuk Fondasi (lalu v1, v2).
4. Rencana eksekusi (superpowers `writing-plans`), TDD, verifikasi di device, review, deploy atas persetujuan operator.

---

## 12. v2 Power — gelombang pertama (ditulis 4 Desember 2026)

Bagian ini memperinci §5 "v2 Power" untuk gelombang pertama. Letaknya di dokumen ini (bukan `docs/PRD-v2.md`) karena aturan project menetapkan PRD sebagai **satu-satunya** dokumen "apa & kenapa"; file kedua akan menggandakan sumber kebenaran. Spec teknis: `openspec/changes/v2-power/`; urutan kerja: `docs/IMPLEMENTATION-PLAN-v2.md`. Dasar scope: `docs/FEATURE-PROPOSAL.md` dan keputusan K6–K10.

### 12.1 Scope gelombang ini (terkunci)

1. **Lima perintah custom** (K7): `glance.set`, `timer`, `note`, `quick_actions`, `mood`. Layar Alat (E) yang di v1 berupa keadaan kosong kini terisi oleh `quick_actions` dan catatan.
2. **Proactive Engine + tiga event pertama** (K7): briefing pagi adaptif, wind-down tidur, pengingat tagihan & langganan. Arsitektur **hybrid**: penjadwalan dan perilaku di app, konten dari Muse lewat berkas kontrak JSON di workspace (pola `quiet-hours.json`). Menghormati Jam Tenang (jendela 120 detik setelah interaksi pemilik).
3. **Mode Tamu minimal** — diturunkan dari K9 ("mode tamu wajib ada sebelum konten keuangan/pesan tampil"): satu saklar di Pengaturan + chip status; tanpa QR Wi-Fi atau layar tamu penuh.
4. **Voice loop Indonesia (diamendemen 4 Des 2026, keputusan owner)**: **semua** percakapan suara memakai STT cloud lewat Muse — app merekam (`voice.record`) → Muse mengambil file → Muse mentranskrip (Whisper Large v3 Turbo, faster-whisper di mesin Muse) → Muse menjawab → app bicara (SherpaTTS `id_ID`). Alasan: akurasi model besar jauh di atas Whisper Small lokal untuk Bahasa Indonesia. Router hybrid lokal/cloud **dibatalkan**; WhisperIME menjadi saklar cadangan manual di Pengaturan (bukan jalur otomatis). Gadget adalah thin client: **tanpa internet percakapan suara mati total** di mode apa pun; yang tetap hidup offline hanya perilaku lokal (jam/Home, Mode Malam, timer lokal, kartu dari berkas tersinkron terakhir, pengumuman TTS offline). Bahasa TTS bawaan `id-ID` (perbaikan v1.1).
5. **Dua spike kelayakan sebagai gerbang scope, dikerjakan paling awal** (spike ketiga, S3 STT cloud, bukan gerbang scope melainkan pengisi budget latensi voice loop — lihat §12.2): (a) `NotificationListenerService` di LineageOS 22.2 → menentukan **Jembatan Notifikasi** dan **event proaktif ke-4 "notif penting"** (hanya masuk scope bila lolos); (b) OCR aksara Jepang lewat `vision.analyze` → menentukan **Vision Lens** (hanya masuk scope bila lolos).
6. **Perbaikan v1.1 yang dilipat**: Asta dapat dipilih sebagai launcher default (category HOME + DEFAULT).

### 12.2 Kriteria sukses terukur per fitur

Semua harus dibuktikan **di device target** (bukan hanya tes otomatis) kecuali dinyatakan lain.

| Fitur | Kriteria terukur |
|---|---|
| `glance.set` | Teks tampil di kartu glance ≤ 5 detik setelah perintah; teks > 80 karakter ditolak; `private:true` tersembunyi saat Mode Tamu. |
| `timer` | Berbunyi dalam ±1 detik dari target pada timer 2 dan 10 menit; bertahan setelah proses dimatikan paksa (berbunyi sekali "terlambat" bila lewat ≤ 10 menit); bunyi + ucapan "Timer … selesai"; tetap berbunyi saat Jam Tenang; maks 5 timer. |
| `note` | Catatan tersimpan, tampil di E → Catatan, bertahan setelah restart; catatan ke-21 menggeser yang tertua; berkas rusak tidak ditimpa diam-diam. |
| `quick_actions` | ≤ 4 tombol dari Muse tampil di E (landscape + portrait); ketukan mengirim `quick_action.tapped` dan sampai ke Muse; 5 tombol ditolak. |
| `mood` | Pose berpindah ≤ 500 ms, kembali idle saat TTL habis; tidak menimpa LISTENING/SPEAKING; nilai tak dikenal ditolak. Hanya 5 ekspresi dari aset P1 (ekspresi baru = aset P2, PRD §7). |
| Kelima perintah | Ada di `device.capabilities.commands`; masing-masing terbukti dipanggil dari **Muse cloud** minimal sekali dan dari klien lokal. |
| Briefing pagi | Muncul pada "bangun" (sentuhan pertama setelah Jam Tenang, atau akhir Jam Tenang), sekali per `id`, tidak lagi setelah restart; basi > 18 jam tidak muncul; suara hanya bila pemilik hadir. |
| Wind-down | Dimulai `lead` menit (default 30) sebelum jendela Jam Tenang berikutnya ± 30 detik; tunda maks 2×; dilewati bila sudah Jam Tenang. |
| Pengingat tagihan | Tepat pada H-n pukul 10:00 (default), sekali per slot, digabung bila bersamaan; nol tampilan/suara saat Mode Tamu aktif. |
| Penjaga frekuensi | ≤ 6 pengiriman proaktif/hari, jeda ≥ 10 menit; nol suara proaktif saat Jam Tenang tanpa interaksi; setelah Jam Tenang tertahan → satu kartu ringkasan. |
| Mode Tamu | Chip tampil ≤ 1 detik, persisten setelah restart, nol konten privat tampil/terucap. |
| Voice loop (STT cloud untuk semua suara) | ≥ 9 dari 10 percobaan berturut-turut sukses di ruangan tenang dengan internet. **Target 4 detik dicabut dari mode cloud**: p50 ≤ 4 detik berlaku hanya untuk pengumuman lokal (pemicu lokal → TTS mulai, ≥ 20 pengumuman). Latensi cloud dinilai terhadap **budget hasil spike S3** — *belum berangka; diisi dari pengukuran kirim+transkrip ujung-ke-ujung dan WER kasar vs WhisperIME Small (tasks 1.11–1.13), jangan dikarang* — dengan laporan per tahap (rekam / kirim / transkrip+jawaban di Muse / TTS). WhisperIME = saklar cadangan manual di Pengaturan (default mati, tanpa router otomatis). Tanpa internet, percakapan suara mati; perilaku lokal tetap hidup. |
| TTS default | `speech.say` tanpa `language` berbicara id-ID; bila id-ID tak terpasang → jatuh ke bahasa sistem dengan penanda `language_fallback`. |
| Launcher | "Asta" muncul di pemilih launcher; tombol Home mengembalikan ke layar A tanpa memutus sesi. |
| Soak | 24 jam dengan engine proaktif, timer, dan percakapan sesekali: nol crash/ANR, memori tidak naik terus-menerus. |
| **Bersyarat — Jembatan Notifikasi (S1)** | Spike lolos bila izin dapat diberikan pada APK sideload tanpa root, terhubung setelah reboot/pembaruan, ≥ 3 sumber diterima ≤ 2 detik, bertahan ≥ 24 jam. Bila lolos: allowlist kosong = nol event; event ke-4 maks 3 kartu/jam, tanpa isi, tanpa suara. |
| **Bersyarat — Vision Lens (S2)** | Spike lolos bila CER ≤ 15% (cetak horizontal, ≥ 20 foto nyata), p95 ≤ 5 detik di 2048 px, APK naik ≤ 25 MB, offline. Bila lolos: Lens di E, hasil hanya dikirim ke Muse setelah ketukan "Tanya Asta". |

### 12.3 Keputusan produk yang diambil di PRD v2 ini (dapat diubah Asta)

Bukan K-nomor baru; semuanya konstanta yang bisa diganti tanpa mengubah struktur: tick penjadwal 30 detik, batas 6 pengiriman/hari, jeda 10 menit, jam pengingat default 10:00, lead wind-down 30 menit, TTL `mood` 120 detik, maks 5 timer, ≤ 20 catatan, target latensi p50 ≤ 4 detik (hanya pengumuman lokal; budget cloud menunggu spike S3).

### 12.4 Non-goals gelombang ini

Tangan Muse (F-3, bonus paling akhir; tetap K10), Gym Companion (V2-9), Mode Mandiri (V2-13), Penjaga Gadget (V2-14), wake word (F-2), Frame/slideshow (V2-16), Now Playing & Sudut K-pop (V2-10), tile Rumah (V2-11), Inbox (B) dan Hari Ini (C) berisi data, layar tamu penuh + QR Wi-Fi (F-8), Mode Sensei (F-1), ekspresi avatar baru, perubahan SDK. Event ke-4 dan Vision Lens **di luar scope sampai spike masing-masing lolos**.

### 12.5 Risiko khusus gelombang ini

| Risiko | Mitigasi |
|---|---|
| Kunci debug CI berubah tiap run → memperbarui APK di device = uninstall + pairing ulang + berkas workspace hilang | Pasang dalam batch; usulan kunci debug stabil dari rahasia CI (butuh persetujuan operator); lihat `docs/IMPLEMENTATION-PLAN-v2.md` |
| Cloud Muse menolak nama perintah baru / tanpa titik | Probe katalog di awal (tasks 1.10); nama dikunci di satu konstanta |
| Latensi STT cloud belum diketahui / audio keluar dari device | Spike S3 mengisi budget latensi dan WER; eskalasi ke operator bila di luar budget, bukan pelonggaran diam-diam; indikator rekam, batas durasi, dan hapus otomatis (K9) |
| Tanpa internet, percakapan suara mati total (thin client) | Dinyatakan terbuka; pesan galat jujur; perilaku lokal tetap hidup; tidak ada klaim fallback offline untuk percakapan |
| Tick proaktif dimatikan Doze/baterai LineageOS | Uji di device + cadangan `AlarmManager`; soak 24 jam |
| Konten keuangan terlihat tamu | Mode Tamu wajib dan menunda (bukan membuang) |
