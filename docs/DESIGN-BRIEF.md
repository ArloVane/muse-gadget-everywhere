# DESIGN-BRIEF — Asta Gadget (Fase 2: riset desain + design system)

| | |
|---|---|
| **Status** | Draf untuk ditinjau operator (Asta) |
| **Tanggal** | 4 Desember 2026 |
| **Dasar** | `PRD.md` (K1–K10, terutama K6 cakupan v1, K8 landscape, K9 privasi, K10 konfirmasi), `docs/FEATURE-PROPOSAL.md` §3 (peta layar) & §4.1 (fitur v1), laporan benchmark `research_notes/muse-charm-feature-benchmark-20261203-1539/report.md` |
| **Posisi dalam urutan aset (PRD §7)** | Langkah 1 (riset) → **langkah 2–4 (dokumen ini)** → langkah 5: operator men-generate aset persis dari §3 |
| **Bukan** | Spec teknis (itu milik `openspec/`). Angka-angka di sini adalah *token desain*; cara mengimplementasikannya diputuskan di OpenSpec. |

---

## 1. Riset pola

### 1.0 ⚠️ Mobbin TIDAK bisa diakses di sesi ini

Riset Mobbin **dicoba** lewat tool MCP Mobbin (`search_screens` untuk standby/ambient clock, AI companion avatar home, voice assistant listening; `search_flows` untuk music now playing). **Semua panggilan ditolak** dengan pesan:

> `Claude requested permissions to use mcp__claude_ai_Mobbin__search_screens, but you haven't granted it yet.`

Sesi berjalan non-interaktif sehingga izin tidak bisa diminta. Akibatnya:

- **Tidak ada satu pun pola di dokumen ini yang berasal dari Mobbin.** Tidak ada pola Mobbin yang dikarang.
- Pola di §1.1–1.5 diambil dari **laporan benchmark** (sumber publik: liputan, dokumentasi resmi, repo GitHub) dan `FEATURE-PROPOSAL.md`. Nama produk asal tetap dicantumkan, tetapi itu adalah *produk yang diulas*, bukan *layar Mobbin yang dilihat*.
- Pola di bawah bersifat **deskriptif dari teks**, bukan dari mengamati tangkapan layar. Ukuran/warna persis dari produk-produk itu tidak diketahui; angka di §2 adalah keputusan desain kita sendiri.
- **Tindak lanjut yang disarankan:** beri izin tool Mobbin di sesi interaktif, lalu jalankan riset ulang untuk lima area yang sama dan tambahkan bagian "1.6 Validasi Mobbin". Design system di §2 boleh direvisi bila riset itu menemukan pola yang lebih baik; daftar aset (§3) hanya terdampak bila anatomi layar berubah.

### 1.1 Standby / always-on / ambient clock

| Pola | Produk asal (sumber benchmark) | Dampak untuk Asta |
|---|---|---|
| Tiga bagian yang di-swipe: **Widgets / Photos / Clock**; jam raksasa sebagai satu pilihan layar penuh | iOS StandBy | Jam punya layar sendiri di Mode Malam (A′); Frame (A″) terpisah dari Home |
| **Smart Stack** yang berganti otomatis menurut konteks (kalender pagi, radar saat hujan salju) | iOS StandBy | Glance line dan "kartu terpenting sekarang" di Hari Ini (C) berganti menurut waktu/konteks |
| Live Activities & notifikasi *muncul lalu hilang* | iOS StandBy | Overlay selalu menutup sendiri dan kembali ke A (FEATURE-PROPOSAL §3 baris O) |
| **Satu baris di bawah jam** berisi acara berikutnya (`glance.set`) | Muse Echo (komunitas, Echo Show 5 + LineageOS) | Glance line V1-3 — satu baris, bukan blok info |
| Modul dalam **zona tetap** (jam, kalender, cuaca, ticker) | MagicMirror² | Grid kolom tetap; posisi tiap informasi tidak berpindah-pindah |
| Data padat di panel kecil **tidak terbaca** | Divoom Times Gate (keluhan pengguna) | Maksimal 3 level teks di layar ambient; satu *hero* per layar |
| Idle = jam + cuaca + suhu ruang di atas wallpaper; **auto-kembali ke home** | HA HUB (Home Assistant komunitas) | Semua layar non-Home kembali ke A setelah diam (lihat §2.1) |

### 1.2 AI companion / avatar-led home + state listening/thinking/speaking

| Pola | Produk asal | Dampak untuk Asta |
|---|---|---|
| Layar **hampir seluruhnya untuk karakter**; idle: berkedip, bergeser penasaran, istirahat/tidur | Muse Charm | Avatar = elemen visual terbesar di A |
| Kosakata state **boot, idle, listening, thinking, speaking, error, off** + progress ring, level meter, caption | Muse Gadget SDK (simulator ESP32/LVGL) | State minimum aset §3 mengikuti kosakata ini persis |
| Reaksi fisik: **jungkir balik saat dibalik, kaget kecil saat dicolok** | Muse Charm | Aset reaksi wajib (§3.2 R-01…R-03) |
| Listening = **gelombang mengikuti suara**; thinking; speaking; joy; **error = abu-abu, mata silang**; sleep; **lencana amplop** saat ada yang menunggu; long-press = menu | SPOT (klon Charm DIY) | Indikator level suara, badge Inbox, long-press avatar → Pengaturan |
| **"Fast brain / slow brain"**: respons cepat dulu, hasil panjang menyusul dan diucapkan saat siap; mode Offline→Idle→Listening→Thinking→Reply | Kai (M5StickS3) | Thinking dibatasi waktu; bila lama, Asta "pamit mengerjakan" lalu hasil masuk Inbox |
| **Warna cahaya = state AI** | Friend pendant | Warna aksen cincin/indikator dipetakan ke state (§2.2) |
| Layar perekaman **kuning terang penuh** supaya orang sekitar tahu | Muse Charm (note-taker) | Indikator mic/kamera harus mencolok & konsisten (K9) |
| Tileview: **Avatar ↔ Settings**; seret vertikal di avatar = volume | Muse Gadget SDK (ESP32 full UI) | Long-press avatar → F; gestur vertikal di avatar *tidak* dipakai (bentrok dengan swipe atas/bawah) |

### 1.3 Smart home dashboard

| Pola | Produk asal | Dampak untuk Asta |
|---|---|---|
| Home = **chip "yang perlu perhatian"** (pintu terbuka, kunci, bocor, asap, udara pengap) + **hero tile** | Home Assistant dashboard | Baris chip di atas layar D, bertingkat urgensi |
| **Tile toggle tanpa latensi terasa**, UI native (bukan WebView) | HA HUB | Tile langsung berubah state (optimistis), konfirmasi menyusul |
| Header ruangan bergambar yang mencerminkan state | Home Assistant (komunitas) | Ditunda (butuh aset per ruangan) — tidak masuk daftar v1 |
| Widget kalender, daftar, kamera sekilas | Amazon Echo Show | Hari Ini (C) menampung agenda/to-do, bukan D |
| **Iklan layar penuh** adalah keluhan #1 | Amazon Echo Show | Aturan desain: nol konten promosi, selamanya |

### 1.4 Music now playing

| Pola | Produk asal | Dampak untuk Asta |
|---|---|---|
| **Now Playing layar penuh** saat media diputar | iOS StandBy | Overlay Now Playing di D, muncul otomatis |
| **Auto media pop-up** (cover + kontrol) saat player mulai, **kembali ke ambient** saat selesai | HA HUB | Overlay menutup sendiri saat media berhenti > 10 dtk |
| Tombol Now Playing kadang hilang/salah state | iOS StandBy (keluhan) | Tombol play/pause selalu dari state player nyata, bukan cache |
| Kontrol landscape canggung bila HP diangkat | iOS StandBy (keluhan) | Tombol media besar (≥ 72 dp) dan berjauhan |

### 1.5 Night mode / sleep

| Pola | Produk asal | Dampak untuk Asta |
|---|---|---|
| **Night Mode: seluruh layar diwarnai merah dan diredupkan otomatis** | iOS StandBy | Palet malam monokrom merah (§2.2.2) |
| Night screensaver: **jam redup + suhu + alert**; **pixel shift anti burn-in**; hanya menggambar ulang yang berubah | Home Assistant kiosk / HA wall panel | A′ = jam + 1 baris + alert saja; pixel shift wajib |
| **Ambient EQ** (kecerahan & warna mengikuti ruangan) | Google Nest Hub | Kecerahan mengikuti sensor cahaya (`sensors.read`) |
| Bingkai foto **tidur otomatis di malam hari** | Aura / Skylight / Frameo | Frame (A″) tidak pernah aktif saat Jam Tenang |
| Deep-sleep dim mode | SPOT | Avatar tidur + layar nyaris hitam saat Jam Tenang |
| Tablet 24/7 **panas & baterai kembung** | HA wall panel (keluhan) | Anggaran FPS ketat + penurunan otomatis saat panas (§2.5) |

---

## 2. Design system

### 2.0 Prinsip (berkuasa di atas selera generik)

1. **Karakter adalah antarmuka.** Default selalu kembali ke Avatar Home (A).
2. **Dua jarak pandang, dua jenis layar.**
   - *Layar ambient* (A, A′, A″, overlay listening/speaking/alarm) dirancang untuk dibaca dari **1–2 m** tanpa disentuh.
   - *Layar sentuh* (B, C, D, E, F, kartu, konfirmasi) dirancang untuk **jarak tangan (≤ 60 cm)** — orang yang sedang menyentuh layar pasti dekat.
3. **Satu hero per layar.** Maksimal tiga level teks di layar ambient.
4. **Gelap, tenang, jarang bergerak.** Gerak hanya untuk avatar dan transisi; latar statis.
5. **Warna punya arti.** Emas = merek/aksi utama; merah rubi = hanya bahaya/kritis; hijau zamrud = aktif/mendengar/mic menyala. Warna tidak pernah satu-satunya pembawa arti (selalu ditemani ikon/teks).
6. **Privasi terlihat (K9).** Mic/kamera aktif = indikator yang tidak bisa terlewat; Mode Tamu menyembunyikan konten pribadi.
7. **Nol iklan, nol promosi** di layar mana pun.

### 2.1 Kanvas, grid & anatomi layout

**Kanvas acuan (Pocophone F1, landscape K8):** 2246 × 1080 px. Asumsi density 440 dpi (faktor 2,75×) → **≈ 817 × 393 dp**. *(Verifikasi dengan `adb shell wm density`; bila berbeda, semua dp tetap berlaku, hanya ukuran fisik bergeser.)* 1 dp ≈ 0,173 mm fisik. Layar ini **IPS LCD**, bukan OLED (lihat §4).

**Area aman:**
- Poni (notch) F1 berada di salah satu sisi pendek saat landscape (± 29 dp). Karena orientasi `sensorLandscape` (bisa terbalik 180°), **margin kiri = kanan = 40 dp** supaya layout tidak melompat saat diputar.
- Margin atas = bawah = **24 dp**. Mode imersif penuh (status bar & nav bar disembunyikan).
- Area kerja: **≈ 737 × 345 dp**.

**Grid:** 12 kolom, gutter 16 dp → lebar kolom ≈ **46,75 dp**. Baris vertikal dibagi tiga pita:

| Pita | Tinggi | Isi |
|---|---|---|
| Strip status | 32 dp | Indikator mic/kamera, offline, Jam Tenang, Mode Tamu, badge Inbox (rata kanan) |
| Konten | 281 dp | Hero layar |
| Strip bawah | 32 dp | Petunjuk swipe / tombol sekunder (sering kosong) |

**Peta navigasi (FEATURE-PROPOSAL §3):** dari A — tarik dari atas → B, swipe ke kanan (konten bergeser, layar kiri masuk) → C, swipe ke kiri → D, swipe dari bawah → E, long-press avatar / ikon roda kecil → F. Semua layar non-A **kembali otomatis ke A setelah 60 dtk tanpa sentuhan** (pola HA HUB). Swipe kebalikan selalu kembali ke A.

> Catatan gestur: swipe ke B/E harus **dimulai minimal 48 dp dari tepi layar** dan swipe ke C/D minimal 32 dp dari tepi, supaya tidak bentrok dengan tarik-panel-notifikasi dan gestur Kembali Android (lihat §4).

#### Anatomi tiap layar

**A — Avatar Home (ambient)**
```
┌ 40 ┬───────── kolom 1–5 ─────────┬──────────── kolom 6–12 ────────────┬ 40 ┐
│    │                              │                 [●mic][✉3][☾]  ←status│
│    │      ┌──────────────┐        │  21:47              ← jam 112 sp    │
│    │      │              │        │  Kamis, 4 Des       ← tanggal 26 sp │
│    │      │   ASTA       │        │                                      │
│    │      │  (300×300dp) │        │  [ikon] Shift baito 22:00  ← glance  │
│    │      │              │        │                         36 sp, 1 baris│
│    │      └──────────────┘        │                                      │
│    │   ═ bayangan kontak ═        │                                      │
└────┴──────────────────────────────┴──────────────────────────────────────┘
```
- Avatar: panggung kolom 1–5, kotak sprite 300 × 300 dp, rata bawah ke pita konten. Bayangan kontak elips dibuat terprogram (bukan aset).
- Jam: kolom 6–12, rata kiri, baseline di ± 40% tinggi kanvas. Tanggal tepat di bawah.
- Glance line: satu baris, ikon tipe 32 dp di depan, **maks. ± 22 karakter**, auto-shrink sampai 30 sp lalu elipsis. Kosong = baris tidak tampil (jam naik ke tengah vertikal).
- Sentuh avatar = bicara (listening). Long-press avatar (600 ms) = Pengaturan.
- Petunjuk swipe: empat "pil" 4 × 24 dp warna `gold-500` 40% di tengah tiap tepi, **hanya muncul 3 dtk setelah sentuhan**, tidak pernah permanen (burn-in).

**A′ — Mode Malam (ambient)**
- Latar hitam penuh. Jam **168 sp** palet malam, di tengah area drift (lihat pixel shift §2.5).
- Satu baris di bawah jam (24 sp): alarm berikutnya ("⏰ 07:30") atau kosong.
- Avatar tidur **120 dp**, pojok kiri-bawah, palet malam, *statis* (tanpa animasi) — boleh disembunyikan total saat Jam Tenang "dalam".
- Strip status hanya menampilkan indikator mic/kamera (K9) dan alert kritis.
- Sentuhan pertama = *bangun bertahap* (kecerahan naik 600 ms ke kecerahan malam-terbaca), bukan langsung ke A penuh.

**A″ — Frame / Screensaver (ambient, v2)**
- Foto layar penuh (crop *cover*), gradasi gelap 0→60% di 30% bawah.
- Jam 40 sp + tanggal 18 sp di satu pojok; **pindah pojok tiap 10 menit** (anti burn-in).
- Sesekali (≤ 1×/30 menit) Asta "mengintip" dari tepi (aset I-03) lalu hilang.
- Sentuh = kembali ke A. Tidak pernah aktif saat Jam Tenang/Mode Malam.

**B — Inbox & Percakapan (sentuh, v2)**
- Header 28 sp "Inbox · 3" di pita atas.
- Kiri kolom 1–5: daftar kartu ringkas (baris 88 dp: ikon tipe, judul 22 sp, waktu 16 sp, titik urgensi).
- Kanan kolom 6–12: detail kartu terpilih (judul 30 sp, isi 22 sp, maks. 6 baris) + tombol "Tanya Asta", "Tutup", "Buka".
- Tab kecil di atas daftar: "Kartu" | "Percakapan" (❓ riwayat percakapan bergantung runtime).
- **Mode Tamu:** kartu keuangan/pesan diganti "Konten pribadi disembunyikan" (K9).

**C — Hari Ini (sentuh + glance, v2)**
- Kiri kolom 1–5: **kartu hero** "terpenting sekarang" (judul 34 sp — terbaca ± 1,2 m).
- Kanan kolom 6–12: linimasa agenda (jam 24 sp angka tabular, judul 22 sp, chip tipe: kuliah/shift/janji).
- Bawah kanan: baris chip timer/alarm aktif (hitung mundur hidup).
- Susunan pagi = briefing; malam = wind-down (ganti urutan kartu, bukan ganti layout).

**D — Rumah & Media (sentuh, v2)**
- Pita atas (di bawah strip status): baris **chip perhatian** (scroll horizontal, urut kritis → info). Kosong = chip netral "Semua aman".
- Kolom 1–7: grid tile 3 × 2 (tile ≈ 140 × 112 dp).
- Kolom 8–12: kartu mini Now Playing (cover 96 dp, judul, tombol play/pause) bila ada media.
- **Overlay Now Playing** (otomatis saat media mulai): cover 1:1 260 dp di kolom 1–5; kolom 6–12: judul 34 sp, artis 24 sp, progress bar 6 dp, kontrol 72 dp (prev / play-pause 88 dp / next), baris lirik/subtitle 28 sp. Tutup sendiri 10 dtk setelah media berhenti.

**E — Alat (sentuh, v2)**
- Maksimal 6 tombol besar, grid 3 × 2 (tombol ≈ 220 × 128 dp): ikon 48 dp + label 22 sp. Bila ≤ 4 tombol: grid 2 × 2 yang lebih besar.
- Isi awal: Quick Actions, Lens, Catatan, Timer, Rumah.

**F — Pengaturan (sentuh, v1 dasar)**
- Dua panel: kiri kolom 1–4 daftar bagian (Asta, Tampilan, Suara, Privasi, Kesehatan Gadget, Tentang), baris 64 dp; kanan kolom 5–12 isi bagian, baris 72 dp dengan switch/slider/nilai.
- Header bagian "Asta": potret kecil avatar (aset I-01) + nama.
- v1 wajib: nama, tema/aksen, kecerahan, Mode Malam otomatis, **Jam Tenang** (rentang), volume, saklar mic.

**Overlay (O)** — semua berada di atas A, menutup sendiri, lalu kembali ke A:

| Overlay | Anatomi |
|---|---|
| **Listening** | Avatar ganti pose listening di tempat. Jam menyusut ke 40 sp pojok kanan atas. Kolom 6–12: pil "● Mendengarkan…" (zamrud), **meter level 7 batang** (tinggi mengikuti RMS mic), transkrip sementara 28 sp (maks. 2 baris). Sentuh = batal. |
| **Thinking** | Pose thinking. **Busur emas** berputar di sekeliling panggung avatar (1 putaran / 1,6 dtk). Teks 24 sp "Sebentar…". Setelah 8 dtk: "Aku kerjakan dulu, nanti kukabari" → kembali ke A, hasil masuk Inbox (pola Kai). |
| **Speaking** | Pose speaking + mulut bergerak. Kolom 6–12: **caption 28 sp, maks. 3 baris**, dipotong per kalimat (kalimat lama memudar ke atas). Jam tetap 40 sp di pojok. |
| **Kartu** (`screen.show`) | Kartu di kolom 5–12 (avatar tetap terlihat, menoleh ke kartu): judul 30 sp, isi 22 sp maks. 6 baris, gambar opsional 1:1 di kiri kartu, maks. 3 tombol 64 dp. |
| **Alarm / Timer** | Layar penuh. Waktu/hitung mundur 140 sp, label 34 sp, dua tombol 88 dp: "Tunda" (sekunder) dan "Matikan" (primer emas). Avatar aset alarm. Saat malam: mulai dari palet malam, naik ke tema utama dalam 30 dtk. |
| **Konfirmasi** (K10 / aksi sensitif) | Scrim 70%. Kartu tengah kolom 3–10: ikon peringatan oranye, judul "Asta minta izin", deskripsi aksi apa adanya (22 sp), sumber permintaan. Tombol kiri "Tolak" (sekunder), kanan "Izinkan" (**tahan 1,5 dtk** untuk aksi root, cincin progres mengisi). Tidak ada jawaban 30 dtk = **otomatis tolak**. Teks kecil "Tercatat di log". |
| **Offline** | Tidak modal. Chip di strip status "Offline · jam & alarm tetap jalan" + avatar pose offline. Tidak berkedip, tidak merah. |
| **Error** | Pose error 4 dtk + caption singkat 24 sp ("Aku nggak nangkep, coba lagi ya"), lalu kembali idle. |
| **Indikator privasi** (selalu) | Mic aktif: pil zamrud "● Mic" di strip status, posisi tetap kanan atas. Kamera aktif: pil zamrud "● Kamera". Muncul di **semua** layar termasuk A′ dan A″. |

### 2.2 Warna

> Warna karakter (rambut, mata, bulu, jubah) mengikuti **character sheet K4**; hex di bawah adalah token **UI**, diselaraskan dengan sheet tetapi tidak menggantikannya.

#### 2.2.1 Tema gelap utama ("Black Bulls")

| Token | Hex | Pemakaian |
|---|---|---|
| `bg-base` | `#0A0A0C` | Latar semua layar |
| `bg-raised` | `#16151A` | Kartu, tile, panel |
| `bg-raised-2` | `#201E25` | Kartu terpilih, tombol sekunder, track slider |
| `stroke` | `#2C2A31` | Garis 1 dp pengganti bayangan |
| `scrim` | `#000000` @ 60–70% | Latar overlay modal |
| `text-primary` | `#F2EDE4` | Teks utama (putih krem — mengikuti bulu krem) — kontras ± 17:1 |
| `text-secondary` | `#B8B0A3` | Tanggal, metadata — ± 9:1 |
| `text-tertiary` | `#7D776E` | Hanya teks ≥ 22 sp — ± 4,5:1 |
| `gold-500` | `#C9A54C` | Aksen merek (trim jubah): aksi primer, jam saat aktif, busur thinking |
| `gold-700` | `#8C6E2A` | Tekanan tombol primer, garis aksen redup |
| `gold-900` | `#2A2314` | Latar chip/tombol bernuansa emas |
| `emerald-500` | `#43C38A` | Mata hijau: listening, mic/kamera aktif, sukses |
| `emerald-900` | `#10301F` | Latar pil "Mendengarkan" |
| `steel-400` | `#9DA3AB` | Abu rambut: ikon netral, state tidak aktif |
| `cream-200` | `#EADBC4` | Highlight lembut (pendaran panggung avatar 8%) |

#### 2.2.2 Palet Mode Malam (A′, Jam Tenang)

Monokrom merah, tanpa biru/hijau (pola StandBy Night Mode). Diterapkan sebagai palet tersendiri + filter warna merah pada avatar.

| Token | Hex | Pemakaian |
|---|---|---|
| `night-bg` | `#000000` | Latar |
| `night-primary` | `#B3261E` | Jam |
| `night-secondary` | `#5C130F` | Baris alarm, ikon |
| `night-tertiary` | `#330A08` | Garis, avatar tidur (setelah filter) |
| `night-alert` | `#E0442F` | Alert kritis/alarm berbunyi (satu-satunya yang lebih terang) |

- Kecerahan jendela Mode Malam: **target 1–3%** dari maksimum (dikalibrasi di device, lihat §4).
- Di malam hari urgensi dibedakan oleh **kecerahan + ikon**, bukan hue (semua tetap merah), kecuali alarm yang memang membangunkan.

#### 2.2.3 Warna urgensi (chip perhatian, kartu Inbox, titik daftar)

| Tingkat | Hex | Ikon wajib | Contoh |
|---|---|---|---|
| Netral | `steel-400` `#9DA3AB` | — | "Semua aman" |
| Info | `#7FB2E5` | (i) | Paket datang, cuaca |
| Sukses | `emerald-500` `#43C38A` | ✓ | Timer gym selesai, tagihan lunas |
| Perhatian | `#F08A3C` (oranye — *sengaja* jauh dari emas) | △ | Tagihan jatuh tempo 3 hari, pintu terbuka > 10 mnt |
| Kritis | `#E5484D` (rubi — warna permata) | ⬣ / ! | Asap/bocor, suhu HP > ambang, tagihan lewat tempo |

Aturan: **rubi hanya untuk kritis & error**, tidak pernah dekoratif. Latar chip = warna tingkat @ 14% di atas `bg-raised`; teks chip tetap `text-primary`.

### 2.3 Tipografi

**Keluarga:** **Plus Jakarta Sans** (OFL, dirancang di Jakarta — sentuhan lokal pemilik) untuk semua teks Latin, dibundel di aplikasi. **Jam & angka wajib memakai angka tabular** (`tnum`) supaya digit tidak "bergoyang" tiap menit — bila fitur `tnum` tidak tersedia di build font, ganti keluarga khusus jam (keputusan di OpenSpec). Teks Jepang (notifikasi LINE, nanti Mode Sensei) memakai fallback sistem **Noto Sans CJK JP**.

**Dasar hitung keterbacaan:** tinggi huruf kapital ≈ 0,72 × ukuran font; 1 dp ≈ 0,173 mm. Teks dianggap nyaman dibaca bila tinggi kapitalnya ≥ ~16 menit-busur di mata (≥ 20 untuk sekilas-lirik).

| Token | Ukuran | Bobot | Tinggi kapital fisik | Terbaca nyaman sampai | Dipakai di |
|---|---|---|---|---|---|
| `clock-xl` | 168 sp | 300 Light | ± 21 mm | > 3 m | Jam Mode Malam (A′) |
| `clock-l` | 112 sp | 500 Medium | ± 14 mm | ± 2,4 m | Jam Avatar Home (A) |
| `alarm` | 140 sp | 600 | ± 17 mm | ± 3 m | Overlay alarm/timer |
| `glance` | 36 sp | 600 SemiBold | ± 4,5 mm | ± 1–1,2 m | Glance line |
| `hero-title` | 34 sp | 700 | ± 4,2 mm | ± 1 m | Kartu hero C, judul Now Playing |
| `card-title` | 30 sp | 700 | ± 3,7 mm | ± 80 cm | Judul kartu, judul overlay |
| `caption-live` | 28 sp | 500 | ± 3,5 mm | ± 80 cm | Caption speaking, transkrip listening |
| `date` | 26 sp | 500 | ± 3,2 mm | ± 70 cm | Tanggal di A |
| `body` | 22 sp | 400 | ± 2,7 mm | jarak tangan | Isi kartu, baris daftar |
| `label` | 20 sp | 600 | — | jarak tangan | Label tile & tombol |
| `meta` | 16 sp | 500 | — | jarak tangan | Waktu, sumber, catatan kaki. **Ukuran terkecil yang boleh ada.** |

**Jujur soal jarak:** pada layar 6,18″ hanya **jam** yang benar-benar terbaca dari 2 m. Glance line dirancang untuk ± 1 m (jarak nakas ke kepala). Isi kartu memang untuk jarak tangan — informasi yang *harus* sampai dari jauh wajib juga diucapkan.

Aturan teks: rata kiri (kecuali jam malam yang di tengah), tanpa huruf kapital semua kecuali singkatan, tinggi baris 1,2× untuk judul dan 1,35× untuk isi, maksimal 6 baris isi per kartu.

### 2.4 Komponen

**Token dasar:** spasi kelipatan 4 dp — `4, 8, 12, 16, 24, 32, 48`. Target sentuh minimum **64 dp** (lebih besar dari standar 48 dp karena disentuh sambil lalu). **Tanpa bayangan**: kedalaman = langkah warna permukaan + garis `stroke` 1 dp.

| Komponen | Spesifikasi |
|---|---|
| **Kartu** | `bg-raised`, radius **24 dp**, padding 24 dp, garis `stroke` 1 dp. Strip urgensi opsional 4 dp di tepi kiri. Kartu terpilih: `bg-raised-2` + garis `gold-700`. |
| **Chip** | Tinggi 40 dp (strip status: 28 dp), radius penuh (pil), padding horizontal 16 dp, ikon 20 dp + label 20 sp. Varian: netral / urgensi (§2.2.3) / status (mic, offline, tamu, Jam Tenang). |
| **Tile rumah** | ± 140 × 112 dp, radius **20 dp**. Mati: `bg-raised`, ikon `steel-400`. Nyala: latar `gold-900`, ikon & label `gold-500`. Ikon 36 dp kiri atas, label 20 sp kiri bawah, nilai (suhu dsb.) 28 sp kanan atas. Ketuk = toggle langsung (optimistis); tahan = detail. |
| **Tombol besar** | Tinggi 64 dp (alarm: 88 dp), radius **32 dp** (pil), label 20–24 sp. Primer: latar `gold-500`, teks `#0A0A0C`. Sekunder: `bg-raised-2`, teks `text-primary`. Bahaya: garis rubi 2 dp, teks rubi. Tombol Alat (E): 220 × 128 dp, radius 24 dp, ikon 48 dp di atas label. |
| **Glance line** | Ikon tipe 32 dp (`gold-500`) + jarak 12 dp + teks `glance`. Satu baris, auto-shrink 36→30 sp lalu elipsis. Ganti isi = crossfade 240 ms. |
| **Indikator state** | (1) *Pil mic/kamera*: 28 dp, `emerald-900` + titik & teks `emerald-500`. (2) *Meter level*: 7 batang 8 × (12–64) dp, radius 4, `emerald-500`. (3) *Busur thinking*: lebar 6 dp, sapuan 90°, `gold-500`, radius panggung avatar + 16 dp. (4) *Badge Inbox*: amplop 24 dp + angka 16 sp di lingkaran `gold-500`. |
| **Baris daftar / pengaturan** | Tinggi 64–72 dp, padding horizontal 24 dp, pemisah `stroke` 1 dp. Switch: track 56 × 32 dp, aktif `gold-500`. Slider: track 6 dp, thumb 28 dp. |
| **Scrim overlay** | `#000` 60% (konfirmasi 70%). **Tanpa blur.** |
| **Petunjuk swipe** | Pil 4 × 24 dp `gold-500` 40%, hanya 3 dtk setelah interaksi. |

Ikon: garis membulat 2 dp di grid 24 dp, diskalakan 20–48 dp (lihat §3.3 soal sumber ikon).

### 2.5 Motion

**Durasi & easing**

| Token | Durasi | Easing | Pemakaian |
|---|---|---|---|
| `micro` | 120 ms | standar | Tekan tombol, toggle tile, kedip |
| `state` | 180 ms | standar | Crossfade pose avatar antar state |
| `standard` | 240 ms | standar | Ganti isi glance, chip masuk/keluar |
| `enter` | 200 ms | decelerate | Overlay masuk (fade + naik 16 dp) |
| `exit` | 160 ms | accelerate | Overlay keluar |
| `screen` | 320 ms | standar | Pindah layar A↔B/C/D/E (geser penuh) |
| `wake` | 600 ms | decelerate | Bangun dari Mode Malam (kecerahan) |

Easing: *standar* = cubic-bezier(0.2, 0, 0, 1); *decelerate* = (0, 0, 0, 1); *accelerate* = (0.3, 0, 1, 1). Swipe **mengikuti jari**; dilepas > 30% lebar/tinggi atau kecepatan > 1000 dp/dtk = pindah, selain itu kembali dengan `standard`. Tanpa efek pantul berlebihan.

**Prinsip animasi avatar** (realistis untuk aset hasil generate, lihat §3.1):
1. **Pose diam + gerak terprogram.** Setiap state punya pose dasar; "hidup"-nya datang dari transformasi kecil: napas (skala Y 1,000 → 1,012, 4 dtk/siklus), mengambang (translasi Y ± 3 dp, 6 dtk), dan pertukaran gambar singkat (kedip, mulut).
2. **Kedip** tiap 3–7 dtk acak: buka → setengah → tutup → buka dalam ± 160 ms.
3. **Perilaku idle** (melirik, menguap, meregang) dipicu acak, **maks. 1× per 45 dtk**, durasi 1,5–3 dtk, lalu kembali ke pose dasar.
4. **Mulut bicara** ditukar 3–4 bentuk pada 10–12 fps selama TTS berjalan (amplitudo bila tersedia, pola semu bila tidak — §4).
5. **Reaksi** (charging, dibalik, disentuh) boleh memotong idle, tidak boleh memotong listening/speaking/alarm.
6. Pergantian state = crossfade `state` 180 ms; tidak ada "lompatan" posisi.

**Anggaran FPS**

| Situasi | Batas |
|---|---|
| Idle A | Avatar ≤ **12 fps**; elemen lain 0 fps (hanya redraw saat menit berganti) |
| Listening/Speaking | Avatar ≤ 15 fps, meter level ≤ 20 fps |
| Transisi layar/overlay | 60 fps, **hanya selama durasi transisi** |
| Mode Malam / Jam Tenang | **≤ 1 fps** efektif: avatar statis, jam redraw per menit |
| Frame (A″) | Ganti foto tiap 30–60 dtk, crossfade 1 dtk; selebihnya 0 fps |
| Suhu tinggi (ambang di OpenSpec, dari `device.health`) | Semua batas dibagi dua; di atas ambang kedua → avatar statis + layar redup |

**Anti burn-in & peredupan** (layar menyala 24/7)

| Aturan | Nilai |
|---|---|
| Pixel shift seluruh layar ambient | Geser acak dalam kotak **± 6 dp** tiap 60 dtk (A, A″); **± 12 dp** tiap 60 dtk untuk jam A′ (area drift lebih besar karena jam statis berjam-jam) |
| Elemen statis | Strip status & petunjuk swipe ikut pixel shift; ikon status yang tidak berubah > 30 mnt diredupkan ke 50% |
| Redup bertahap (siang) | Tanpa interaksi 2 mnt → 70% kecerahan; 10 mnt → 40% (atau masuk Frame, v2) |
| Kecerahan otomatis | Mengikuti sensor cahaya ambient; ruangan gelap → otomatis Mode Malam |
| Mode Malam | Palet merah, kecerahan 1–3%, avatar statis, **tanpa** idle behavior, tanpa petunjuk swipe |
| Jam Tenang (V1-8) | Semua aturan Mode Malam + **tanpa suara, tanpa event proaktif, tanpa reaksi berisik** (reaksi sentuhan diganti kedip pelan tunggal). Pengecualian: alarm yang disetel pemilik & alert kritis |

### 2.6 Aturan jam vs avatar vs glance line

| Layar | Hero visual | Hero informasi | Sekunder | Tersier |
|---|---|---|---|---|
| A (siang) | **Avatar** (elemen terbesar) | **Jam 112 sp** (teks terbesar) | Glance line 36 sp | Tanggal 26 sp, strip status |
| A saat overlay listening/speaking | Avatar | Transkrip/caption 28 sp | Jam menyusut 40 sp pojok | — (glance disembunyikan) |
| A′ (malam) | **Jam 168 sp** | — | Baris alarm 24 sp | Avatar tidur 120 dp |
| A″ (frame) | **Foto** | Jam 40 sp pojok | Tanggal 18 sp | Asta mengintip sesekali |
| Alarm | Waktu 140 sp | Label 34 sp | Avatar alarm | Tombol |

Aturan tambahan:
- Jam **tidak pernah hilang** dari layar ambient (minimal versi 40 sp di pojok).
- Glance line **satu sumber pada satu waktu**, prioritas: timer aktif > alarm < 1 jam > acara/shift berikutnya > isi manual `glance.set` > kosong.
- Jam & glance tidak pernah bertumpuk di atas avatar.
- Format jam 24 jam (`21:47`), tanggal Bahasa Indonesia ("Kamis, 4 Des").

### 2.7 Tema & nama custom (V1-7)

- v1 = **satu tema gelap utama + palet malam**. Usulan jawaban PRD §10 Q5: tidak ada tema terang di v1 (layar kamar 24/7; tema terang menyilaukan dan memperbesar risiko panas).
- "Tema custom" v1 = pilihan **warna aksen** pengganti `gold-500` (mis. emas / zamrud / steel), semua token turunan dihitung dari satu warna. Warna urgensi & palet malam **tidak** ikut berubah.
- Nama "Asta" muncul di: header Pengaturan, judul overlay konfirmasi, label launcher. Tidak ada string "Muse" generik di teks yang terlihat (kecuali atribusi wajib).

---

## 3. DAFTAR KEBUTUHAN ASET VISUAL

### 3.1 Aturan umum untuk operator (berlaku untuk semua aset karakter)

**Acuan tunggal:** character sheet yang disetujui pemilik 24 Nov 2026 (K4) — Asta versi **fluffy**: rambut **spiky abu-abu**, mata **hijau**, **headband hitam dengan permata merah dan emblem banteng emas**, **jubah hitam Black Bulls bertrim emas**, badan **fluffy krem**. Jangan menambah properti di luar sheet (senjata, buku sihir, aksesori baru) tanpa persetujuan pemilik.

**Kanvas & komposisi (konsistensi antar-gambar adalah syarat lulus):**
- Kanvas **persegi 1:1**, master **2048 × 2048 px**, latar **transparan**. Ekspor pakai: **840 × 840 px** (= panggung 300 dp × 2,75 + sisa).
- Kamera: setinggi mata, **tampak depan ¾ menghadap kiri-penonton** sedikit (sama di semua pose kecuali ditulis lain).
- Skala: tinggi karakter (ujung rambut sampai dasar badan) **± 78% tinggi kanvas**; dasar badan di **92%** dari atas; pusat badan di tengah horizontal. Pose yang meloncat/meregang boleh keluar dari 78% tetapi dasar tetap di garis yang sama.
- Pencahayaan: cahaya utama lembut dari kiri-atas, rim light tipis hangat; **tanpa bayangan lantai** (dibuat terprogram), tanpa latar, tanpa teks, tanpa ikon UI yang "dipanggang" ke gambar.
- **Pasangan pertukaran** (mis. `idle_base` ↔ `idle_blink`, bentuk mulut) **harus identik piksel di luar bagian yang berubah** — buat dengan mengedit gambar dasar (inpainting mata/mulut), bukan generate ulang dari nol.
- **Jangan di-mirror otomatis** untuk varian kiri/kanan: emblem banteng, permata, dan trim jubah akan terbalik. Varian kiri dan kanan dibuat terpisah.
- Siluet harus tetap terbaca saat dikecilkan ke 120 dp dan saat diwarnai monokrom merah (Mode Malam) — rambut spiky adalah penanda siluet utama.
- Penamaan file: `asta_<state>_<varian>[_<nomor-frame>].png` (huruf kecil, garis bawah). Master PNG disimpan; konversi ke WebP dilakukan saat masuk repo.

**Format:**
- **PNG statis** = satu pose. **Pasangan tukar** = 2–4 PNG identik kecuali satu bagian. **Rangkaian frame** = PNG bernomor `_01…_NN` pada kanvas & registrasi sama, 8–12 fps.
- Strategi realistis: **v1 mengandalkan pose statis + pasangan tukar + gerak terprogram**. Rangkaian frame penuh hanya untuk reaksi pendek. Ini mengikuti batas memori (§4) dan sulitnya menjaga konsistensi frame hasil generate.

**Prioritas:** **P1** = wajib sebelum v1 bisa diuji · **P2** = v1 lengkap · **P3** = v2 / opsional.

### 3.2 Aset karakter

| ID | Nama aset | Dipakai di | State / konteks | Rasio & ukuran acuan | Arah visual (pose · ekspresi · komposisi) | Format | Prio |
|---|---|---|---|---|---|---|---|
| C-00 | `asta_ref_front` | Tidak dikirim di app; acuan konsistensi untuk semua aset lain | — | 1:1, 2048² | Pose netral berdiri tegak, tangan di sisi, wajah tersenyum tipis, semua atribut K4 terlihat jelas (headband+permata+emblem menghadap depan, trim jubah). "Model master" yang diedit untuk pose lain. | PNG statis | P1 |
| I-01 | `asta_idle_base` | A (Avatar Home) | idle | 1:1, master 2048², pakai 840² | Duduk/berdiri santai di dalam jubah, tangan rileks, senyum kecil percaya diri, mata hijau terbuka menatap penonton. Pose "default" paling sering dilihat — paling penting. | PNG statis | P1 |
| I-02 | `asta_idle_blink_half` | A | idle — kedip | sama dengan I-01 | **Identik I-01**, kelopak mata setengah tertutup. | Pasangan tukar | P1 |
| I-03 | `asta_idle_blink_closed` | A | idle — kedip | sama | **Identik I-01**, mata tertutup (garis lengkung lembut). | Pasangan tukar | P1 |
| I-04 | `asta_idle_look_left` | A | idle — melirik | sama | Identik I-01, **hanya mata** melirik ke kiri penonton, alis sedikit terangkat penasaran. | Pasangan tukar | P2 |
| I-05 | `asta_idle_look_right` | A | idle — melirik | sama | Identik I-01, mata melirik ke kanan penonton (dibuat terpisah, bukan mirror). | Pasangan tukar | P2 |
| I-06 | `asta_idle_yawn` | A, wind-down | idle — menguap | sama | Mulut terbuka lebar menguap, mata menyipit berair, satu tangan menutup mulut, badan sedikit melengkung ke belakang. | PNG statis | P2 |
| I-07 | `asta_idle_stretch` | A | idle — meregang | sama | Kedua lengan terangkat ke atas meregang, mata tertutup puas, jubah tersibak sedikit. Dasar badan tetap di garis 92%. | PNG statis | P2 |
| I-08 | `asta_idle_drowsy` | A (sebelum tidur), transisi ke A′ | idle → sleep | sama | Kelopak berat setengah tertutup, kepala sedikit miring/terkulai, senyum mengantuk. | PNG statis | P2 |
| L-01 | `asta_listening_base` | Overlay listening | listening | sama | Badan condong ke depan, satu tangan didekatkan ke telinga, mata hijau terbuka lebar penuh perhatian, mulut tertutup sedikit terbuka. | PNG statis | P1 |
| L-02 | `asta_listening_blink` | Overlay listening | listening — kedip | sama | **Identik L-01**, mata tertutup. | Pasangan tukar | P2 |
| L-03 | `asta_listening_nod` | Overlay listening (akhir ucapan diterima) | listening → thinking | sama | Identik L-01 tetapi kepala sedikit menunduk mengangguk, mata menyipit senang "oke!". | Pasangan tukar | P3 |
| T-01 | `asta_thinking_base` | Overlay thinking | thinking | sama | Tangan di dagu, mata melirik ke kiri-atas, alis berkerut konsentrasi, bibir mengerucut kecil. | PNG statis | P1 |
| T-02 | `asta_thinking_alt` | Overlay thinking (bergantian tiap ± 1,5 dtk) | thinking | sama | Identik T-01, mata melirik ke kanan-atas. | Pasangan tukar | P2 |
| T-03 | `asta_thinking_working` | Thinking > 8 dtk ("aku kerjakan dulu") | thinking lama | sama | Mengepalkan tangan bersemangat, senyum yakin, seperti hendak berlari mengerjakan tugas. | PNG statis | P3 |
| S-01 | `asta_speaking_closed` | Overlay speaking | speaking — mulut tertutup | sama | Pose bicara ramah: satu tangan terbuka menjelaskan, wajah ceria, mata terbuka, **mulut tertutup**. Dasar untuk S-02…S-04. | PNG statis | P1 |
| S-02 | `asta_speaking_mid` | Overlay speaking | speaking — mulut setengah | sama | **Identik S-01**, mulut setengah terbuka. | Pasangan tukar | P1 |
| S-03 | `asta_speaking_open` | Overlay speaking | speaking — mulut terbuka | sama | **Identik S-01**, mulut terbuka lebar (vokal "a"). | Pasangan tukar | P1 |
| S-04 | `asta_speaking_round` | Overlay speaking | speaking — mulut bulat | sama | **Identik S-01**, mulut bulat (vokal "o/u"). | Pasangan tukar | P2 |
| S-05 | `asta_speaking_gesture` (+ varian mulut `_mid`, `_open`) | Overlay speaking (kalimat panjang, bergantian dengan S-01) | speaking | sama | Kedua tangan bergerak menjelaskan dengan semangat, alis terangkat. Set 3 gambar: tertutup / setengah / terbuka. | Pasangan tukar ×3 | P3 |
| E-01 | `asta_error_base` | Overlay error | error | sama | Menggaruk kepala bingung, tetes keringat kecil di samping kepala, alis miring, senyum canggung. Tidak menakutkan. | PNG statis | P1 |
| E-02 | `asta_offline` | Chip offline / mode mandiri | offline | sama | Duduk bersila dengan sabar, tangan di lutut, senyum tenang "aku tetap di sini". | PNG statis | P2 |
| Z-01 | `asta_sleep_a` | A′, Jam Tenang | sleep — tarik napas | sama | Meringkuk tidur berselimut jubah, mata tertutup, mulut kecil terbuka, headband tetap terpakai. Siluet kompak dan sederhana (dipakai juga kecil 120 dp). | PNG statis | P1 |
| Z-02 | `asta_sleep_b` | A′ (siang/sore saja — malam statis) | sleep — buang napas | sama | **Identik Z-01**, badan sedikit lebih rendah/rata (napas keluar). | Pasangan tukar | P3 |
| B-01 | `asta_boot_peek` | Boot (app baru dibuka / setelah restart) | boot 1/3 | sama | Hanya rambut spiky dan mata yang mengintip dari **tepi bawah** kanvas (badan di luar bingkai). | PNG statis | P1 |
| B-02 | `asta_boot_jump` | Boot | boot 2/3 | sama | Melompat di udara, kedua lengan terangkat, jubah berkibar ke atas, ekspresi semangat. | PNG statis | P1 |
| B-03 | `asta_boot_wave` | Boot | boot 3/3 → idle | sama | Mendarat, melambai dengan satu tangan, senyum lebar. Dasar badan di garis 92%. | PNG statis | P1 |
| R-01 | `asta_react_charge_shock` | Reaksi: kabel dicolok | kaget | sama | Tersentak kaget: rambut lebih berdiri, mata membelalak, bahu naik, dua tangan terangkat kecil. | PNG statis | P1 |
| R-02 | `asta_react_charge_happy` | Reaksi: setelah R-01 | lega/senang | sama | Nyengir lega, jempol ke atas, mata menyipit senang. | PNG statis | P2 |
| R-03 | `asta_react_tumble_ball` | Reaksi: HP dibalik/digoyang | jungkir balik | sama | Badan meringkuk menjadi **bola bulu** (jubah membungkus, rambut spiky mencuat) — bentuk hampir bulat supaya bisa **diputar terprogram 360°** tanpa terlihat aneh. Mata tertutup rapat. | PNG statis | P1 |
| R-04 | `asta_react_dizzy` | Reaksi: setelah R-03 | pusing | sama | Duduk terhuyung, mata berputar spiral, lidah sedikit keluar, rambut acak-acakan. | PNG statis | P1 |
| R-05 | `asta_react_tumble_seq_01…08` | Reaksi: alternatif R-03 bila operator sanggup | jungkir balik penuh | sama, 8 frame | Salto ke depan dalam 8 langkah 45°, registrasi pusat badan tetap di tengah kanvas. | Rangkaian frame | P3 |
| R-06 | `asta_react_touch_giggle` | Reaksi: avatar disentuh sekali | senang disentuh | sama | Mata menyipit bahagia, pipi merona, bahu terangkat geli. | PNG statis | P1 |
| R-07 | `asta_react_touch_look_left` | Reaksi: sentuhan di sisi kiri avatar | menengok | sama | Kepala & mata menoleh ke kiri penonton, ekspresi "hm?". | PNG statis | P2 |
| R-08 | `asta_react_touch_look_right` | Reaksi: sentuhan di sisi kanan avatar | menengok | sama | Seperti R-07 ke kanan (dibuat terpisah). | PNG statis | P2 |
| R-09 | `asta_react_poke_pout` | Reaksi: disentuh berulang (≥ 5× dalam 5 dtk) | kesal lucu | sama | Pipi menggembung cemberut, tangan bersilang, mata melirik sinis. | PNG statis | P3 |
| P-01 | `asta_portrait` | Header Pengaturan (F), kartu "dari Asta" di Inbox | — | 1:1, master 1024², pakai 256² | Potret **dada ke atas** dari I-01, kepala memenuhi ± 70% kanvas, latar transparan. | PNG statis | P2 |
| P-02 | `asta_alarm` | Overlay alarm/timer | alarm | 1:1, 840² | Melompat sambil berteriak semangat, kedua tangan membentuk corong di mulut, rambut berdiri. | PNG statis | P2 |
| P-03 | `asta_notify` | Kartu proaktif baru (badge Inbox muncul) | pemberitahuan | 1:1, 840² | Mengangkat amplop polos (tanpa tulisan) di atas kepala, senyum "ada kabar!". | PNG statis | P3 |
| P-04 | `asta_peek_edge` | Frame (A″) — mengintip | frame | **2:1, 1680 × 840** | Setengah badan muncul dari **tepi kanan** bingkai, satu tangan berpegangan ke tepi, melambai kecil. | PNG statis | P3 |
| P-05 | `asta_guest_shh` | Chip/kartu Mode Tamu (K9) | mode tamu | 1:1, 840² | Jari telunjuk di bibir "sst", mengedip satu mata. | PNG statis | P3 |
| P-06 | `asta_confirm_ask` | Overlay konfirmasi (K10) | minta izin | 1:1, 840² | Berdiri tegak sopan, kedua tangan terbuka ke depan seolah menyerahkan keputusan, ekspresi serius tapi ramah. | PNG statis | P3 |
| M-01…M-05 | `asta_mood_proud`, `_worried`, `_excited`, `_tired`, `_sad` | Perintah `mood` (K7, v2); F-5 | mood | 1:1, 840² | Bangga (kepalan tangan, dada membusung) · khawatir (alis turun, tangan saling menggenggam) · semangat (melompat kecil, mata berbinar) · capek (bahu turun, mata sayu) · sedih (mata berkaca-kaca, menunduk). Semua turunan I-01 — ekspresi & tangan saja yang berubah. | PNG statis | P3 |

**Ringkasan jumlah:** P1 = 18 gambar (cukup untuk v1 bisa diuji: idle + kedip, listening, thinking, speaking 3 mulut, error, sleep, boot 3, reaksi charging/dibalik/sentuh). P2 = 14. P3 = 24.

### 3.3 Aset non-karakter

| ID | Nama aset | Dipakai di | Konteks | Rasio & ukuran acuan | Arah visual | Format | Prio |
|---|---|---|---|---|---|---|---|
| N-01 | `ic_launcher_foreground` | Ikon launcher | — | 1:1, 432 × 432 px (zona aman lingkaran 264 px di tengah) | Kepala Asta (rambut spiky + headband + permata) dari P-01, disederhanakan, kontur tegas. | PNG transparan (atau vektor bila operator bisa) | P2 |
| N-02 | `ic_launcher_background` | Ikon launcher | — | 1:1, 432² | Latar `#0A0A0C` polos + cincin tipis `gold-500` — **tidak perlu digenerate**, cukup warna (dibuat di kode). | Warna/vektor | P2 |
| N-03 | `ic_launcher_monochrome` | Ikon bertema Android 13+ | — | 1:1, 432² | Siluet kepala Asta satu warna (putih di transparan). | PNG/vektor 1 warna | P3 |
| N-04 | `ic_notification` | Notifikasi foreground service | — | 24 dp vektor | Siluet rambut spiky / monogram "A" putih polos, tanpa detail. | Vektor | P2 |
| N-05 | Set ikon UI (± 45 ikon): glance (kalender, kuliah, shift, timer, alarm, tagihan, cuaca), status (mic aktif, mic mati, kamera aktif, offline, Wi-Fi lemah, Jam Tenang/bulan, Mode Tamu, amplop Inbox, suhu panas), urgensi (info, sukses, perhatian, kritis), rumah (lampu, AC/suhu, pintu, kunci, colokan, sensor), media (play, pause, next, prev, volume), alat (quick actions, lens, catatan, timer, rumah), pengaturan (roda, palet, speaker, perisai, hati/kesehatan, info) | Seluruh UI | — | Grid 24 dp, garis 2 dp membulat | **Usulan: tidak digenerate** — ambil dari **Material Symbols Rounded** (Apache-2.0) supaya konsisten dan tajam. Perlu persetujuan operator karena itu sumber luar (bukan karangan). | Vektor | P1 (status & glance), P2 (sisanya) |
| N-06 | Latar Frame — **foto pribadi pemilik** | A″ | frame | 2,08:1, 2246 × 1080 px (crop *cover*) | Foto milik pemilik dari galeri/arsip, **bukan generate**. Hindari foto berisi data pribadi bila Mode Tamu aktif. | JPEG/WebP | P3 |
| N-07 | `frame_art_01…05` | A″ bila tidak ada foto | frame | 2,08:1, 2246 × 1080 px | Ilustrasi landscape gelap & tenang dengan Asta kecil di dalamnya: (1) Asta tidur di atap dengan langit malam kota Jepang, (2) Asta belajar di meja dengan buku & lampu meja, (3) Asta angkat beban kecil di gym, (4) Asta memandangi hujan dari jendela, (5) Asta menikmati musik dengan headphone. Palet gelap dominan (`#0A0A0C`–`#201E25`) dengan aksen emas; **area kosong di satu pojok** untuk jam. | PNG/WebP statis | P3 |
| N-08 | Ornamen emblem (opsional) | Pemisah di Pengaturan / layar boot | dekorasi | 1:1, 256² | Emblem banteng emas kecil sesuai yang ada di headband, tunggal, tanpa teks. | PNG transparan / vektor | P3 |

**Tidak butuh aset (dibuat terprogram):** pendaran panggung avatar, bayangan kontak, busur thinking, meter level, pil/chip, kartu, tile, scrim, gradasi Frame, petunjuk swipe, filter merah Mode Malam.

**Di luar cakupan daftar ini (catatan):** aset suara (nada mulai-dengar, bunyi alarm, bunyi timer) — butuh daftar tersendiri; tidak dikarang.

---

## 4. Catatan implementasi jujur (Android Views terprogram, bukan Compose)

UI shell saat ini dibangun dengan **View terprogram** (`Ui.kt`: `LinearLayout`, `TextView`, `Button` yang dirakit di kode; tanpa Compose, tanpa XML layout). Design system di atas dinilai terhadap stack itu:

**Mudah (aman dikerjakan):**
- Warna, radius, garis tepi kartu/chip/tombol → `GradientDrawable`.
- Skala tipografi, font bundel, angka tabular → `Typeface` dari aset/`res/font` + `fontFeatureSettings = "tnum"`; auto-shrink glance → `autoSizeTextType` (API 26+).
- Durasi & easing → `ViewPropertyAnimator`/`ValueAnimator` + `PathInterpolator`.
- Pixel shift → `translationX/Y` pada root layar ambient.
- Filter merah Mode Malam pada avatar → `ColorMatrixColorFilter`.
- Scrim, gradasi, crop cover art membulat (`clipToOutline`).

**Sedang (bisa, tapi perlu kehati-hatian & diuji di device):**
- **Navigasi swipe 4 arah**: tidak ada komponen bawaan untuk 2D; perlu `FrameLayout` kustom + `GestureDetector`/`VelocityTracker`. Rawan bentrok dengan **gestur Kembali Android** (tepi kiri/kanan) dan **tarik panel notifikasi** (tepi atas) meski mode imersif. Mitigasi: zona mulai swipe menjauh dari tepi (§2.1), `systemGestureExclusionRects` (dibatasi sistem ± 200 dp per tepi), atau mode navigasi 3-tombol di device.
- **Animasi avatar**: `AnimationDrawable` memuat semua frame sekaligus → boros memori. Lebih aman: satu `View` kustom yang menggambar bitmap state aktif + transformasi, dengan `Choreographer` yang dibatasi fps. Avatar harus berada di `View` sendiri supaya redraw-nya tidak memicu redraw layar lain (dengan akselerasi hardware, `invalidate(Rect)` tidak lagi menghemat apa pun).
- **Memori sprite**: satu bitmap 840² ARGB = ± 2,8 MB; memuat semua aset P1–P3 sekaligus ≈ 150 MB+ → **wajib** muat-per-state + cache terbatas + daur ulang bitmap. Risiko utama soak 24 jam (PRD kriteria `dumpsys meminfo`).
- **Spring/pantulan swipe**: butuh `androidx.dynamicanimation` (dependensi baru) atau cukup easing biasa — design system sengaja tidak mewajibkan spring.
- **Kecerahan Mode Malam 1–3%**: `WindowManager.LayoutParams.screenBrightness` mendekati 0 perilakunya beda per device (bisa terlalu terang atau layar mati). Layar F1 **LCD** → piksel hitam tetap diterangi backlight; overlay hitam semi-transparan hanya menurunkan kontras, bukan cahaya. Harus dikalibrasi di device; root (opsional) bisa menurunkan backlight di bawah batas, tapi tidak boleh jadi syarat.

**Berisiko / belum pasti (❓ perlu dites sebelum dijanjikan):**
- **Meter level listening mengikuti suara**: bergantung `RecognitionListener.onRmsChanged` dari WhisperIME — belum diverifikasi apakah dikirim. Cadangan: denyut semu.
- **Gerak mulut sinkron TTS**: SherpaTTS adalah engine TTS terpisah; amplitudo audio tidak tersedia langsung ke shell. `UtteranceProgressListener.onRangeStart` mungkin tidak didukung engine. Cadangan realistis: mulut bertukar pola semu dari `onStart` sampai `onDone`. Juga ❓ apakah event `speech.say` dari runtime bisa disadap shell tanpa menyentuh `vendor/`.
- **Blur di belakang overlay** (`RenderEffect`, API 31+) secara teknis ada tapi mahal untuk GPU 24/7 → **sengaja tidak dipakai**.
- **Rotasi 180° + poni**: `sensorLandscape` memindahkan poni ke sisi lain; perlu `layoutInDisplayCutoutMode` dan margin simetris (sudah di §2.1). Reaksi "HP dibalik" (R-03) harus dibedakan dari rotasi landscape biasa (pakai akselerometer: layar menghadap bawah / guncangan), supaya tidak memicu jungkir balik tiap kali HP diputar.
- **Konsistensi aset hasil generate** (risiko PRD §9): pasangan tukar menuntut "identik kecuali mata/mulut". Bila tidak tercapai, kedip/bicara akan terlihat "melompat" — fallback: crossfade 120 ms, atau kurangi ke pose statis + gerak terprogram saja.

**Keputusan yang masih terbuka (bukan dikunci dokumen ini):**
1. Rentang Jam Tenang (PRD §10 Q3).
2. Usulan jawaban Q5: satu tema gelap + palet malam di v1 (§2.7) — butuh persetujuan.
3. Pemakaian Material Symbols Rounded sebagai sumber ikon (N-05) — butuh persetujuan.
4. Validasi ulang §1 dengan Mobbin setelah izin tool diberikan (§1.0).
