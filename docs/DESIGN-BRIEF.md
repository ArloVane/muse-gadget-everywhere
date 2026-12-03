# DESIGN-BRIEF — Asta Gadget (landscape, dock 24/7)

| | |
|---|---|
| **Status** | Draf untuk ditinjau operator (Asta) — menggantikan seluruh versi lama |
| **Tanggal** | 4 Desember 2026 |
| **Dasar** | Riset Mobbin (MCP, 4 Des 2026) · `PRD.md` K1–K10 · `docs/FEATURE-PROPOSAL.md` §3 (peta layar) & §4 (fitur) |
| **Device** | Pocophone F1, LCD IPS 6,18" 2246×1080 px (~403 ppi), ada *notch* — saat landscape notch berada di salah satu sisi pendek |
| **Konteks pandang** | Dilihat dari **1–2 meter**, kamar tidur, menyala 24/7, input utama suara, sentuh sesekali |
| **Batas dokumen** | Dokumen ini = design system + daftar aset. Spec teknis (state machine, skema event, API) tetap di `openspec/`. Peta layar & daftar fitur **tidak** didesain ulang di sini — hanya diberi bentuk visual. |

---

## 0. Ringkasan satu halaman

- **Bahasa visual:** "Black Bulls di malam hari" — dasar hampir hitam yang hangat, teks krem (warna badan Asta), aksen **emas** (trim jubah) untuk fokus, **hijau** (mata Asta) untuk "Asta sedang mendengar/aktif", **merah** (permata headband) hanya untuk hal mendesak dan Mode Malam.
- **Layout landscape:** panggung avatar di kiri (7 dari 12 kolom), kolom info di kanan (5 kolom) berisi jam besar + satu kartu glance. Pola ini gabungan dari *lock screen + Live Activity* iOS (jam di atas, satu kartu konteks di bawah) dan tata letak *now playing* landscape Apple Music/Deezer web (visual kiri, teks kanan).
- **Hierarki siang:** avatar = area terbesar · jam = teks terbesar (terbaca 2 m) · glance = satu baris (terbaca 1–1,5 m). **Malam:** jam merah-redup memimpin, avatar kecil tertidur, glance hilang kecuali alarm berikutnya.
- **Gerak:** hemat. Idle maksimal 15 fps, Mode Malam praktis 0 fps (hanya ganti menit + pixel shift). Animasi avatar = **pasangan gambar yang ditukar** + transformasi ringan (napas, geser), bukan video.
- **Aset P1 untuk uji v1:** 12 gambar karakter (6 state × pasangan tukar) + ikon launcher + font Inter + set ikon Material Symbols (berlisensi terbuka, tidak digenerate).

---

## 1. Temuan riset Mobbin

**Cara riset.** Pencarian `search_screens` dan `search_flows` di Mobbin (iOS + web), beberapa sudut kata kunci per area. Semua pola di bawah adalah hal yang **benar-benar terlihat** di layar yang diamati; nama aplikasi asal dicatat di tiap butir. Tautan merujuk ke layar Mobbin.

**Batas jujur riset.**
- Mobbin **tidak memuat** layar iOS StandBy, Google Nest Hub, Echo Show, atau dasbor Home Assistant. Kata kunci "StandBy mode" mengembalikan nol hasil. Pola "layar meja landscape" karena itu **disimpulkan** dari layar portrait (lock screen, jam tidur, companion) dan dari layar web landscape (pemutar musik). Bagian yang merupakan inferensi saya ditandai *(inferensi)*.
- Pencarian smart-home di platform **web** hanya mengembalikan dasbor admin (Tailscale, AWS, Okta) — tidak relevan, diabaikan.
- Laporan benchmark publik (`research_notes/muse-charm-feature-benchmark-…/report.md`) **tidak bisa saya buka di sesi ini** (di luar direktori kerja yang diizinkan). Rujukan ke StandBy/Nest/HA di brief ini berasal dari FEATURE-PROPOSAL yang sudah disetujui, bukan dari Mobbin.

### 1.1 Standby / ambient / jam

| Pola konkret | Aplikasi asal |
|---|---|
| **Jam raksasa di atas, satu kartu konteks di bawah.** Tanggal kecil di atas jam; angka jam sangat besar (±¼ tinggi layar); di bawahnya satu kartu sudut membulat (radius besar, ±24–28 pt) berisi **satu angka utama + label kecil**, kadang progress bar tipis. Seluruh layar hanya punya dua blok informasi. | Live Activity di lock screen: [Strava](https://mobbin.com/screens/1e98a45d-14c5-4ef1-bc13-a5d65b2e6320), [Tiimo](https://mobbin.com/screens/8171ea74-fb00-475b-9362-cb10ee63264e), [Jomo](https://mobbin.com/screens/9dc8b7b4-1a33-48c4-b863-793c5d35064e), [Runbuds](https://mobbin.com/screens/8ebcad43-ccca-4a8e-81c2-70a0496a0393), [Sunlitt](https://mobbin.com/screens/e7f65163-1b63-4ad9-9624-40e24427091f), [Moonlitt](https://mobbin.com/screens/cee3304b-1709-427f-8ac4-7df615080050) |
| **Warna kartu = makna konteks.** Sunlitt memakai gradien oranye ("golden hour"), Jomo hitam netral, Runbuds merah tua untuk sesi aktif. **Duolingo memakai merah gelap + maskot bermata merah menyala + teks "Last chance"** — urgensi disampaikan lewat warna kartu dan ekspresi karakter, bukan pop-up. | [Duolingo](https://mobbin.com/screens/269fa3a3-12a4-4b07-b3d3-87cfce4b95aa), Sunlitt, Runbuds |
| **Maskot "mengintip" dari tepi kartu info.** Kepala karakter Duolingo terpotong di sudut kanan-bawah kartu, menyatu dengan data. | Duolingo |
| **Jam tidur: latar hampir hitam, angka tipis besar di tengah, satu baris sekunder abu-abu kecil** ("8hrs 33min left"); alarm & sleep aid sebagai *chip* membulat di atas; dua tombol bulat berkontur di bawah. | [Pillow](https://mobbin.com/screens/7dada5ea-5d2f-49c7-a52b-081a197be339) |
| **Jam ditumpuk jam-di-atas-menit, menit lebih transparan** — hierarki lewat opasitas, bukan ukuran; chip alarm kecil di bawah. | [TIDE](https://mobbin.com/screens/6da072f3-2c5d-493e-96b4-05869d8f5e9d) |
| **Satu angka abu-abu di layar hitam, tanpa elemen lain.** | [Eight Sleep](https://mobbin.com/screens/68f06175-c25e-4736-ae38-e068917363fc), [(Not Boring) Timer](https://mobbin.com/screens/108ca34e-b1f9-4d9c-91bc-c67634db8faf) |
| **Pengaturan jam kamar:** "Clock Display: Off At Night" dengan jam mati/nyala (22:00/07:00), **"Tap your Restore to see the time"** (sentuh untuk melihat jam di malam hari), **Daytime Brightness 60% / Nighttime Brightness 10%**. | [Hatch Sleep — Clock and Display](https://mobbin.com/flows/aaccd1df-7de0-4f9d-b3e3-edf9c9a3d3f6) |

### 1.2 AI companion / avatar / suara

| Pola konkret | Aplikasi asal |
|---|---|
| **Karakter memenuhi layar, chrome minimal.** Tolan: karakter berdiri full-body, hanya 3 ikon di bawah (kamera · chat · mic) dan satu chevron di tengah atas **dengan badge angka** (tarik turun = percakapan/inbox). | [Tolan](https://mobbin.com/screens/e3d06f86-9c1d-466e-aeb0-342a2e6ed946) |
| **Mic aktif = pil berisi ✕ merah + ikon mic, plus strip waveform berwarna di tepi bawah layar** yang bergerak mengikuti suara. | Tolan |
| **Ajakan bicara menempel di tubuh karakter:** chip "Start talking" dengan ikon gelombang tepat di bawah dada; tombol sekunder ditumpuk vertikal di tepi kanan. | [Grok companion](https://mobbin.com/flows/e2d268cf-49f7-4487-8e7b-b0aa9076cb92) |
| **Thinking = cincin spinner di atas avatar;** speaking = kartu kaca di atas berisi teks ucapan (asli + terjemahan) dengan tombol kecil; mic = tombol bulat besar di tengah bawah. | [Speak](https://mobbin.com/screens/61556f91-425a-4d72-8912-56b2e0bd840e) |
| **Thinking dengan karakter di dalam cincin progres** + teks "Generating … with Lee…". | [Finch](https://mobbin.com/screens/7719c649-c2b1-4ad7-aca6-1a232ba78c7d) |
| **Caption gaya karaoke:** kalimat yang sedang diucapkan putih tebal, kalimat berikutnya abu-abu memudar ke bawah; tag emosi "[cheerful]"; tombol Stop berupa pil merah. Versi WhatsApp: layar hitam, bar equalizer kapsul biru, kontrol dalam satu kapsul gelap (keyboard · speaker · mute · tutup merah). | [Meta AI](https://mobbin.com/screens/a13d716b-b9dc-4775-9934-b5c881b221a3), [WhatsApp Meta AI](https://mobbin.com/screens/dec0a731-2082-472d-b294-c3503e650710) |
| **Listening tanpa waveform:** hanya teks "Pi is listening.." di tengah + tombol bulat krem (… · CC · mic · ✕). Google: teks "Listening…" + **busur cahaya gradien dari tepi bawah**. Roku: cincin bercahaya di sekitar tombol mic. | [Pi](https://mobbin.com/screens/7f86354d-c06a-4c2f-8396-616c1ac2995c), [Google](https://mobbin.com/screens/6446a9af-3532-4ed8-b83f-614e6963d748), [Roku](https://mobbin.com/screens/9fc48322-f53d-463a-bde8-f2a5a92825d3) |
| **Thinking yang tenang:** layar hitam, teks serif "Dot is reflecting on your letter…", gumpalan kecil berwarna persik yang berubah bentuk. Meta AI: pola titik (dot-matrix) beranimasi + label "Thinking". | [Dot](https://mobbin.com/screens/adf02679-bcb3-45b9-aee0-c1ddf9af20f7), [Meta AI](https://mobbin.com/screens/ccc6cae2-ce09-4d1f-8182-0ca64d9472cb) |
| **Nama karakter sebagai pil di atas** ("Sammie · Your Friend"); bubble percakapan menimpa tubuh avatar. | [Replika](https://mobbin.com/screens/e03cb64b-64b4-42c1-9d51-e47204270ba7) |
| **Karakter mengekspresikan status sistem:** baterai berwajah dengan persentase (Flo), robot berkacamata hitam saat streak berhasil (Mimo), hewan peliharaan dengan bar hati/energi (Abode). | [Flo](https://mobbin.com/screens/b7cf47fb-2a0c-4ef0-9872-06eb1f311b3c), [Mimo](https://mobbin.com/screens/f5333bf0-bc83-4ccc-aa63-615816678920), [Abode](https://mobbin.com/screens/d450f05c-bebb-4852-a443-c8f62468ff03) |
| **App Muse sendiri:** karakter kecil ("Kit") di atas percakapan; tugas terjadwal tampil sebagai kartu ("Daily morning paper · Scheduled task" + tombol). | [Muse](https://mobbin.com/screens/c4249b96-4ec6-4ce1-bb5c-0f7955256d6a) |

### 1.3 Smart home

| Pola konkret | Aplikasi asal |
|---|---|
| **Tile membulat 2 kolom; status = isi warna.** Menyala = isi kuning hangat dengan ikon gelap + baris "On • 100%"; mati = abu-biru; **offline = abu dengan segitiga peringatan**. | [Google Home](https://mobbin.com/screens/2e24550f-ded1-432a-8da7-6470a509196d), [flow Devices](https://mobbin.com/flows/8b62ccef-2298-47f2-8193-d740fac356e4) |
| **Kartu = slider.** Hue: kartu ruangan lebar penuh di latar gelap; saat diredupkan, **isi kartu menjadi level kecerahan** (13% terisi); toggle di kanan. | [Philips Hue](https://mobbin.com/screens/386b38f7-4da6-4e79-8493-693d287f075c) |
| **Blok ruangan berwarna besar + chip skenario horizontal** ("Rise and shine · 7:00 AM · Daily", "After work"). | [IKEA Home smart](https://mobbin.com/flows/053fd623-38cb-4aa1-88b6-79928166c2c7) |
| **Saran berbingkai garis putus-putus**, tile favorit, kolom "Ask Alexa…" dengan mic di dasar layar. | [Amazon Alexa](https://mobbin.com/flows/7db28eda-b3e6-4948-ae78-198c4bc7d466) |
| **Tile dengan tombol daya bulat di pojok kanan-atas.** | [SmartThings](https://mobbin.com/screens/0a9e6ea2-77fc-49d4-9754-313d7fd32a10) |

### 1.4 Media

| Pola konkret | Aplikasi asal |
|---|---|
| **Landscape terbelah dua: sampul + kontrol di kiri, lirik di kanan.** Baris lirik aktif terang & tebal, baris lain redup/blur; latar = warna dominan sampul yang digelapkan. | [Apple Music web](https://mobbin.com/screens/a4d30e7d-ea87-4cbe-a591-d51ab9ac879a), [Deezer web](https://mobbin.com/screens/5b32824f-5503-4c29-b37a-6d733563574c) |
| **Layar penuh imersif:** sampul/visual memenuhi latar dan digelapkan, sampul kecil + judul di kiri-bawah, progress selebar layar, kontrol di tengah bawah. | [Spotify web](https://mobbin.com/screens/efef0633-0ba7-47c1-bdfe-f2f9e5359982) |
| **Latar mengambil warna sampul** (Deezer pink, YouTube Music merah marun); tombol play = lingkaran putih besar, prev/next lebih kecil. | [Deezer](https://mobbin.com/screens/6efd67b7-6a9a-466e-80bf-648638064d76), [YouTube Music](https://mobbin.com/screens/de099253-717e-4622-8a0d-ca3b1106055a) |
| **Lirik:** satu baris aktif besar tebal, sisanya pudar — Apple Music memburamkan baris berikut; Deezer memakai warna penuh + baris berikut 50% opasitas. | [Apple Music](https://mobbin.com/screens/cb958c7e-d09c-4a3c-95dd-4f14b2dbd066), [Deezer](https://mobbin.com/screens/4d076e31-d344-49a1-917e-43a909ba0345) |

### 1.5 Malam / tidur

| Pola konkret | Aplikasi asal |
|---|---|
| **Alarm berbunyi:** jam tipis besar, "Time to wake up!", **Snooze = pil oranye**, **stop = tombol bulat "Press and hold to stop"** (tahan agar tidak tak sengaja). TIDE: Snooze pil putih + "Get up" pil transparan, jam dalam lingkaran dengan titik progres. | [Pillow](https://mobbin.com/screens/d54a6c0a-137c-472d-883a-b3fc76940e4b), [TIDE](https://mobbin.com/screens/951a907e-fbcd-4ba4-8e7f-c2ccec28ba5f) |
| **Wind-down sebagai hitung mundur + garis waktu:** "Sleep in 1h 46m", ikon 10 PM → 11 PM → 7 AM di satu garis. | [Opal](https://mobbin.com/flows/c429f5a9-21a1-4d0c-9c57-bf48e21978b7) |
| **Kalimat rencana + dua waktu besar:** "Your alarm will go off at 6:20 AM. Get to bed by 9:18 PM"; dua angka besar dengan label huruf kapital kecil di bawahnya. | [WHOOP](https://mobbin.com/screens/228a22e8-9ec0-4e97-b77c-4a4d3e1e0e70) |
| **Ringkasan tidur = satu angka besar + kata penilai + 3 metrik.** Eight Sleep (gauge busur bergaris, "86 · In range", Quality/Consistency/Time slept), Garmin ("84 · Good · 6h 55m"), Flo (cincin "Good" + "Rise and shine"). | [Eight Sleep](https://mobbin.com/screens/ba56a4c8-589a-40e5-80b8-f731d661edc3), [Garmin](https://mobbin.com/screens/30ade06c-38dd-431a-b6fb-16a4bdefd0a8), [Flo](https://mobbin.com/screens/3ef54ae8-e4bf-49a1-b733-dd3037f75383) |
| **Pengingat wind-down 30 menit sebelum jam tidur.** | [Headspace](https://mobbin.com/screens/a38cf94c-bbad-4e8c-97b7-95771309651d) |
| **"Ready for bed?" + slider "Swipe to play"** — aksi malam memakai gestur yang sengaja, bukan ketukan. | [Calm Sleep](https://mobbin.com/screens/1480e9b1-d1f9-4a5f-b247-57401e7e0c0e) |
| **Jadwal mode tidur:** jam mulai/akhir + pil hari (S M T W T F S). | [Instagram](https://mobbin.com/flows/2bba9947-570c-4416-895b-75a3eaed698f) |

### 1.6 Inbox / briefing (pelengkap untuk layar B & C)

| Pola konkret | Aplikasi asal |
|---|---|
| **Baris chip konteks di atas** (status aktif, cuaca "32°C"), **banner oranye yang bisa ditutup**, cincin metrik, kartu teks AI berjudul pendek. | [Bevel](https://mobbin.com/screens/b3d64dfc-fba8-45cb-b3a8-68abc557ae4b) |
| **Daftar bernomor "My Daily 5"** dengan kategori kecil di atas judul. | [SCMP](https://mobbin.com/screens/90cc2499-4bc3-493f-a42b-705057c4cbf9) |
| **Satu kartu hero besar** di atas daftar. | [Particle](https://mobbin.com/screens/a44dd637-6e5c-4477-9d5f-76223aa7847d) |

### 1.7 Sintesis — 10 aturan yang dibawa ke design system

1. **Dua blok saja di layar idle** (jam + satu kartu) — lock screen/Live Activity.
2. **Warna kartu membawa urgensi**, ekspresi karakter memperkuatnya — Duolingo.
3. **Karakter adalah antarmuka; chrome ≤ 3 elemen kecil** — Tolan, Grok.
4. **Inbox = tarik dari atas dengan badge angka** — Tolan.
5. **Listening = cahaya/strip di tepi bawah + label satu kata**, bukan panel besar — Google, Tolan, Pi.
6. **Thinking = karakter + cincin/gerak pelan**, bukan spinner generik — Finch, Speak, Dot.
7. **Caption = karaoke satu kalimat aktif** — Meta AI, Apple Music.
8. **Malam = hitam + satu angka + kecerahan 10% + sentuh-untuk-lihat** — Pillow, Eight Sleep, Hatch.
9. **Aksi penting/berisiko memakai tahan-untuk-konfirmasi** — Pillow, Calm Sleep.
10. **Landscape = visual kiri, teks kanan** — Apple Music/Deezer web.

---

## 2. Design system Asta

### 2.1 Kanvas & grid

**Ukuran acuan.** 2246×1080 px. Densitas default LineageOS untuk beryllium ≈ 440 dpi (faktor 2,75) → **±817 × 393 dp**. ⚠️ Wajib dicek di device (`adb shell wm size` & `wm density`) sebelum angka grid dikunci di OpenSpec; semua ukuran di bawah dalam dp/sp sehingga tetap proporsional.

**Konversi fisik** (untuk aturan keterbacaan): 1 dp ≈ 0,173 mm → 10 mm ≈ 58 dp.

**Grid 12 kolom landscape**

| Token | Nilai |
|---|---|
| `margin.h` (kiri/kanan) | 40 dp — **+ inset notch** di sisi tempat notch berada (dibaca dari `WindowInsets.displayCutout`, ±32 dp) |
| `margin.v` (atas/bawah) | 24 dp |
| `gutter` | 16 dp |
| Lebar konten | ±737 dp → 12 kolom × ±46 dp |
| `stage` (panggung avatar) | kolom 1–7 |
| `rail` (kolom info) | kolom 8–12 (±296 dp) |
| Satuan spasi | kelipatan 8 dp (4 dp hanya untuk jarak ikon–teks) |
| Zona tepi gestur | 24 dp dari tiap tepi (lihat §2.3) |

Orientasi: **`sensorLandscape`** — layar ikut bila dock dibalik 180°, inset notch otomatis pindah sisi. Reaksi "HP dibalik" dipicu sensor gerak, bukan rotasi layout.

### 2.2 Hierarki jam vs avatar vs glance line

| Konteks | Peringkat 1 | Peringkat 2 | Peringkat 3 | Disembunyikan |
|---|---|---|---|---|
| **Siang, idle (A)** | Avatar — area terbesar (stage, tinggi ±300 dp) | Jam — **teks terbesar**, terbaca 2 m | Glance line — terbaca 1–1,5 m | — |
| **Mode Malam (A′)** | Jam merah-redup di tengah | Avatar kecil tertidur | Chip alarm berikutnya (bila ada) | Glance, badge Inbox, semua warna selain merah |
| **Overlay aktif** | Isi overlay (caption, kartu, alarm) | Avatar bereaksi | Jam mengecil ke pojok rail (28 sp) | Glance |
| **Frame (A″)** | Foto | Jam kecil | Asta mengintip sesekali | Glance |

*Catatan penyesuaian peta layar:* FEATURE-PROPOSAL §3 menulis "Asta tengah layar; jam kecil + glance line di bawahnya". Di landscape 393 dp, menumpuk jam + glance di bawah avatar akan memangkas avatar menjadi < 200 dp. Brief ini menerjemahkannya sebagai **avatar di panggung kiri + jam & glance di kolom kanan** — isi dan urutan baca sama, hanya disusun menyamping. Bila pemilik tetap ingin avatar persis di tengah, alternatifnya tercatat di §2.10 (Varian A-tengah).

### 2.3 Navigasi (sesuai FEATURE-PROPOSAL §3)

| Gestur dari Avatar Home | Tujuan | Kembali |
|---|---|---|
| Tarik ke bawah dari tepi atas | **B · Inbox & Percakapan** | Geser ke atas / ✕ / diam 30 dtk |
| Geser ke kanan (konten bergerak ke kanan) | **C · Hari Ini** (layar di kiri) | Geser ke kiri / diam 60 dtk |
| Geser ke kiri | **D · Rumah & Media** (layar di kanan) | Geser ke kanan / diam 60 dtk (kecuali Now Playing aktif) |
| Geser ke atas dari tepi bawah | **E · Alat** | Geser ke bawah / diam 30 dtk |
| Tekan lama avatar (600 ms) atau ikon ⚙ pojok kanan-atas | **F · Pengaturan** | Tombol ← / diam 120 dtk |
| Ketuk avatar | Mulai bicara (overlay Listening) | — |

- **Petunjuk tepi (edge hint):** di A, tiap arah punya penanda kecil 24 dp di tepinya (chevron + label 16 sp, opasitas 40%) — pola chevron-dengan-badge Tolan. Penanda atas membawa **badge angka Inbox** (lingkaran emas 20 dp). Penanda menghilang setelah 10 dtk tanpa interaksi, muncul lagi saat disentuh.
- **Tidak ada menu bertingkat.** Dari B–E hanya bisa kembali ke A (bukan pindah samping B→C), supaya peta mental tetap "satu pusat".
- **Auto-kembali ke A** sesuai prinsip FEATURE-PROPOSAL §3 (karakter adalah antarmuka). Pengecualian: Now Playing, alarm, dan kartu konfirmasi tidak ditutup otomatis.
- **Mode tamu (K9):** navigasi sama, tetapi isi B dan kartu keuangan/pesan di C diganti kartu "Konten pribadi disembunyikan".

### 2.4 Anatomi layout per layar

Diagram skala kasar 816 × 393 dp. `│` = batas stage/rail.

**A · Avatar Home (siang)**
```
┌──────────────────────────────────────────────────────────────────────┐
│ ● mic            ˅ 2 (Inbox)                                     ⚙   │ 32dp  bar status (ikon 20dp, 40% opas.)
│                                          │  07:45                    │ jam 104sp
│           ┌──────────────┐               │  Kamis, 4 Des             │ tanggal 22sp
│           │              │               │                           │
│           │  ASTA        │  stage        │ ┌───────────────────────┐ │
│           │  (±300dp)    │  kol 1–7      │ │ ◷  Shift baito 18:00  │ │ kartu glance: 1 baris 32sp
│           │              │               │ │    dalam 2 j 15 m ▓▓░ │ │ + meta 20sp + progress opsional
│           └──────────────┘               │ └───────────────────────┘ │
│        (bayangan elips)                  │                           │
│ ‹ Hari Ini              ˄ Alat                          Rumah ›      │ 24dp  edge hint
└──────────────────────────────────────────────────────────────────────┘
```
- Avatar ditambatkan ke **garis dasar** stage (kaki di 24 dp dari bawah), tengah horizontal stage.
- Kartu glance memakai pola Live Activity: ikon 28 dp kiri, teks satu baris, meta di bawah, progress 6 dp opsional. Bila tidak ada isi glance → kartu tidak tampil (jam + tanggal saja), bukan kartu kosong.
- Warna kartu glance mengikuti tingkat urgensi (§2.5).

**A′ · Mode Malam**
```
┌──────────────────────────────────────────────────────────────────────┐
│                                                                      │
│                        02:17                                         │ jam 168sp, merah redup, tengah
│                                                                      │
│                   ⏰ 07:30                         (Asta tidur 120dp)│ chip alarm 22sp · avatar pojok kanan-bawah
└──────────────────────────────────────────────────────────────────────┘
```
- Latar `#000000`. Kecerahan sistem 10% (Hatch) + opsi peredup perangkat lunak (lapisan hitam 0–50%).
- Opsi **"Jam mati saat malam, sentuh untuk lihat"** (Hatch): layar hitam total, sentuh → jam muncul 10 dtk lalu padam.
- Avatar = gambar `sleep` diperkecil (120 dp) dengan filter warna merah-redup (§2.5), tanpa animasi napas.
- Tidak ada edge hint, badge, atau glance. Alarm berikutnya hanya bila ≤ 12 jam lagi.

**A″ · Frame (v2)**
```
┌──────────────────────────────────────────────────────────────────────┐
│ [ foto penuh layar, gradien gelap 0→60% di 30% bawah ]               │
│                                                                      │
│ 07:45                                                    (Asta intip)│ jam 56sp kiri-bawah · Asta mengintip dari tepi kanan
└──────────────────────────────────────────────────────────────────────┘
```
- Ganti foto tiap 60 dtk dengan crossfade 1,2 dtk; tanpa efek zoom (hemat GPU). Asta mengintip 1× per 10 menit selama 5 dtk (pola maskot-di-tepi Duolingo).

**B · Inbox & Percakapan (v2)** — master-detail
```
┌──────────────────────────────────────────────────────────────────────┐
│ Inbox · 3 baru                                                  ✕    │ judul 28sp
│ ┌────────────────────┐ │ ┌──────────────────────────────────────────┐│
│ ▌Tagihan listrik  ●  │ │ │ ▌ TAGIHAN · jatuh tempo besok            ││ kartu fokus: label kapital 16sp
│ └────────────────────┘ │ │   ¥4.320 — Tokyo Denryoku                ││ judul 32sp
│ ┌────────────────────┐ │ │   Bayar sebelum 5 Des.                   ││ isi 22sp
│ ▌Briefing pagi       │ │ │                                          ││
│ └────────────────────┘ │ │ [ Tanya Asta ]   [ Tutup ]               ││ tombol besar 64dp
│  kol 1–5 (daftar)      │ └──────────────────────────────────────────┘│ kol 6–12
└──────────────────────────────────────────────────────────────────────┘
```
- Daftar: kartu ringkas 72 dp tinggi, **garis urgensi 6 dp di kiri** (warna §2.5), titik emas = belum dibaca. Riwayat percakapan di bawah daftar kartu, dipisah judul "Percakapan".
- Pola kategori-kapital-kecil-di-atas-judul dari SCMP; satu kartu fokus besar dari Particle.

**C · Hari Ini (v2)**
```
┌──────────────────────────────────────────────────────────────────────┐
│ (☁ 12°C) (⏱ Timer 08:12) (💪 Gym hari ini)                          │ baris chip 22sp
│ ┌──────────────────────┐ │  09:00  ●── Kuliah Linguistik           │
│ │ TERPENTING SEKARANG  │ │  13:00  ○── Makan siang                 │ garis waktu 24sp
│ │ Shift 18:00          │ │  18:00  ◉── Shift baito (3 j)           │ titik aktif = emas
│ │ berangkat 17:20      │ │  23:30  ☾── Waktunya wind-down          │
│ └──────────────────────┘ │                                         │
│  kol 1–5 (hero 48sp)       kol 6–12                                │
└──────────────────────────────────────────────────────────────────────┘
```
- Pagi: hero = ringkasan tidur (angka besar + kata penilai + 3 metrik, pola Eight Sleep/Garmin). Malam: hero = hitung mundur wind-down ("Tidur dalam 1 j 20 m", pola Opal/WHOOP).

**D · Rumah & Media (v2)**
```
Rumah (default)
┌──────────────────────────────────────────────────────────────────────┐
│ ⚠ Pintu depan terbuka 12 m      ⚠ Suhu kamar 29°C                   │ chip "perlu perhatian"
│ ┌────────────┐ ┌────────────┐ ┌────────────┐ ┌────────────┐          │
│ │ 💡 Lampu    │ │ ❄ AC       │ │ 🔌 Steker   │ │ 🌙 Mode     │          │ tile 160×120dp, 2 baris maks
│ │ Nyala·60%  │ │ 24°C       │ │ Mati       │ │   tidur    │          │
│ └────────────┘ └────────────┘ └────────────┘ └────────────┘          │
│ ▶ Now Playing: Drip — BABYMONSTER                    (bar mini 56dp) │
└──────────────────────────────────────────────────────────────────────┘
Now Playing (muncul otomatis saat media diputar, layar penuh)
┌──────────────────────────────────────────────────────────────────────┐
│ ┌──────────┐            │   baris lirik sebelumnya (28sp, 35%)       │
│ │  SAMPUL  │ 240dp      │   BARIS AKTIF (40sp, tebal, krem)          │
│ └──────────┘            │   baris berikut (28sp, 35%)                │
│ Judul 28sp · Artis 20sp │                                            │
│ ━━━━━━━━○───── 1:41     │                                            │
│   ⏮    ( ⏯ 80dp )   ⏭  │                                  Asta kecil│
└──────────────────────────────────────────────────────────────────────┘
```
- Tile: pola Google Home (isi warna = status, offline = abu + ⚠); kecerahan lampu = kartu-sebagai-slider (Hue) saat tile ditekan lama.
- Now Playing: pola Apple Music/Deezer web. Latar = warna dominan sampul digelapkan ke luminans ≤ 12%. Tanpa lirik → kolom kanan berisi judul besar 40sp + avatar menari kecil.

**E · Alat (v2)**
```
┌──────────────────────────────────────────────────────────────────────┐
│  ┌────────────┐ ┌────────────┐ ┌────────────┐                       │
│  │  ⚡         │ │  ◎         │ │  ✎         │                        │ tombol 200×140dp, ikon 48dp,
│  │ Quick      │ │ Lens       │ │ Catatan    │                        │ label 24sp, maks 6
│  └────────────┘ └────────────┘ └────────────┘                       │
│  ┌────────────┐ ┌────────────┐ ┌────────────┐                       │
│  │ ⏱ Timer    │ │ ⌂ Rumah    │ │ ☾ Tidur    │                        │
│  └────────────┘ └────────────┘ └────────────┘                       │
└──────────────────────────────────────────────────────────────────────┘
```

**F · Pengaturan (v1 dasar)** — master-detail
```
┌──────────────────────────────────────────────────────────────────────┐
│ ← Pengaturan                                                         │
│ ▸ Asta           │ Tampilan                                           │
│   Tampilan  ◀    │ Kecerahan siang ━━━━━━━━○── 60%                    │ baris 72dp, label 22sp
│   Jam Tenang     │ Kecerahan malam ━○───────── 10%                    │
│   Suara          │ Mode Malam  [Otomatis ▾]   Jam mati malam  [○ ]    │
│   Privasi        │ FPS idle    (15) (30)                              │
│   Kesehatan      │                                                    │
│  kol 1–4         │ kol 5–12                                           │
└──────────────────────────────────────────────────────────────────────┘
```
- Jam Tenang: jam mulai/akhir + pil hari (pola Instagram), saklar "ikuti jadwal tidur dari Muse".
- Kesehatan Gadget: baris status dengan titik warna (suhu, baterai, Wi-Fi, uptime).
- Pengaturan dilihat dari dekat (≤ 60 cm) → boleh memakai skala teks "dekat" (§2.6).

**Overlay** (menimpa A; semua menutup sendiri lalu kembali ke A kecuali disebut)

| Overlay | Anatomi | Pola asal |
|---|---|---|
| **Listening** | Avatar → pose `listen`. **Strip cahaya hijau 8–24 dp di tepi bawah** yang tingginya mengikuti volume mic; label "Mendengar…" 28sp di rail menggantikan glance; **indikator mic** (titik hijau + ikon) di pojok kiri-atas selama mic aktif (K9); tombol ✕ 64 dp di rail bawah. | Google, Tolan, Pi |
| **Thinking** | Avatar → pose `think`. **Busur emas** (arc 90°, tebal 4 dp) berputar pelan mengelilingi kepala avatar, 1 putaran / 1,6 dtk; label "Asta mikir…" 28sp. | Finch, Speak, Dot |
| **Speaking** | Avatar → tukar `speak_open`/`speak_closed`. Rail berubah jadi **panel caption**: kalimat aktif 36sp tebal krem, kalimat sebelumnya 24sp 40% opasitas di atasnya, maksimal 4 baris tampil; jam mengecil ke pojok (28sp). | Meta AI, WhatsApp |
| **Kartu (`screen.show`)** | Kartu 9 kolom di tengah-kanan, avatar menyusut 70% di kiri. Label kapital 16sp · judul 32sp · isi 22sp (maks 4 baris) · ≤ 2 tombol besar. Tutup otomatis 20 dtk bila tanpa tombol. | Live Activity, Particle |
| **Alarm / Timer selesai** | Layar penuh, **mengalahkan Mode Malam & Jam Tenang** dengan kecerahan naik bertahap 10→60% dalam 10 dtk. Label 40sp, jam 120sp, Asta pose `alarm`. **Tunda = pil emas 80 dp**; **Matikan = tombol bulat "tahan 1,5 dtk"** dengan cincin progres. Tidak menutup sendiri. | Pillow, TIDE |
| **Konfirmasi (K10, aksi sensitif)** | Kartu tengah 10 kolom, garis atas merah. Kalimat apa yang akan dilakukan (24sp) + detail (20sp). Tombol **Tolak** (sekunder, kiri) dan **Izinkan = tahan 1,5 dtk** (emas, kanan). Kedaluwarsa 60 dtk = ditolak. Tidak menutup sendiri. | Pillow, Calm Sleep |
| **Offline** | **Bukan modal.** Chip di bar status "Offline — jam, alarm, timer tetap jalan" (amber); avatar pose `offline` selama 8 dtk lalu kembali `idle`; chip tetap sampai tersambung. | Google Home (offline tile) |
| **Error** | Avatar pose `error` + kartu berpita merah satu kalimat ("Asta nggak nangkep, coba lagi ya") 8 dtk. | Duolingo (karakter membawa emosi) |

### 2.5 Palet warna

Prinsip: hangat dan gelap, tidak ada putih murni (silau di kamar), aksen diambil dari kostum Asta sehingga UI dan karakter terasa satu.

**Tema utama "Black Bulls" (siang/sore)**

| Token | Hex | Pakai | Asal |
|---|---|---|---|
| `bg.base` | `#0C0B0D` | Latar semua layar | jubah hitam |
| `bg.surface1` | `#17161A` | Kartu, tile mati | — |
| `bg.surface2` | `#221F26` | Kartu ditekan / terangkat, kartu fokus | — |
| `line.subtle` | `#2E2A33` | Kontur 1 dp kartu, pemisah | — |
| `text.primary` | `#F3EBDD` | Jam, judul, caption aktif | badan fluffy krem |
| `text.secondary` | `#B8AD9B` | Tanggal, meta, label | — |
| `text.tertiary` | `#7A7266` | Edge hint, baris caption lampau, disabled | — |
| `accent.gold` | `#D9AE4F` | Fokus, badge Inbox, tombol utama, busur thinking, tile aktif | trim emas, emblem banteng |
| `accent.gold.container` | `#3A2E14` | Isi tile/tombol emas yang lembut | — |
| `accent.green` | `#43C98A` | Listening, indikator mic, status OK | mata hijau |
| `accent.green.container` | `#10291C` | Isi kartu sukses | — |
| `accent.red` | `#E2473D` | Hanya urgensi tinggi, error, konfirmasi | permata merah |
| `accent.red.container` | `#3A1412` | Isi kartu mendesak | — |
| `scrim` | `#000000` @ 60% | Di belakang kartu/konfirmasi | — |

**Skala urgensi (kartu glance, Inbox, chip "perlu perhatian")** — pola warna-kartu Duolingo/Sunlitt

| Tingkat | Isi kartu | Garis/ikon | Teks | Contoh |
|---|---|---|---|---|
| U0 Biasa | `#17161A` | `#B8AD9B` | `#F3EBDD` | Acara berikutnya, cuaca |
| U1 Perhatian | `#33250D` | `#F2A93B` | `#F7E3BF` | Shift dalam 1 jam, pintu terbuka |
| U2 Mendesak | `#3A1412` | `#E2473D` | `#F8D9D5` | Tagihan jatuh tempo hari ini, timer selesai |
| Sukses | `#10291C` | `#43C98A` | `#D6F2E3` | Streak gym, perintah berhasil |

Indikator privasi (K9): mic aktif = titik `#43C98A`; kamera aktif = titik `#F2A93B`. Keduanya selalu di pojok kiri-atas dan **tidak bisa disembunyikan** selama perangkat keras aktif.

**Mode Malam & Jam Tenang** — hanya spektrum merah (tidak mengganggu adaptasi gelap mata, pola StandBy Night Mode yang dirujuk FEATURE-PROPOSAL)

| Token | Hex | Pakai |
|---|---|---|
| `night.bg` | `#000000` | Latar |
| `night.clock` | `#A3261C` | Angka jam |
| `night.secondary` | `#5C1711` | Chip alarm, tanggal (bila ditampilkan) |
| `night.avatar` | filter warna → luminans × 0,35, saluran hijau/biru × 0,15 | Gambar `sleep` diwarnai merah redup |
| `night.alarmRamp` | dari `#A3261C` → palet tema utama | Saat alarm membangunkan |

Kontras: `text.primary` di `bg.base` ±15:1; `text.secondary` ±8:1; `accent.gold` di `bg.base` ±8,9:1 — semua di atas AA. `night.clock` di hitam ±3,1:1, **sengaja rendah** (untuk mata yang sudah gelap; diimbangi ukuran 168 sp).

### 2.6 Tipografi

**Keluarga huruf:** **Inter** (lisensi SIL OFL 1.1) — satu keluarga untuk semua, dengan angka tabular (`tnum`) agar jam tidak "bergoyang" saat angka berganti. Bobot dipakai: Regular 400, Medium 500, SemiBold 600. Tanpa huruf tipis (Light/Thin): di LCD redup dari 2 m, goresan tipis menghilang — ini **sengaja menyimpang** dari jam tipis Pillow/TIDE yang dirancang untuk dilihat dekat.

**Dasar keterbacaan.** Huruf 20/20 Snellen = 5 menit busur → tinggi 1,45 mm di 1 m, 2,9 mm di 2 m. Nyaman dibaca ≈ 3× ambang → **tinggi huruf kapital ≥ 4,4 mm (1 m) / ≥ 8,7 mm (2 m)**. Dengan 1 dp ≈ 0,173 mm dan tinggi kapital Inter ≈ 0,73 em:

| Token | Ukuran | Bobot | Tinggi kapital | Jarak baca nyaman | Pakai |
|---|---|---|---|---|---|
| `clock.night` | 168 sp | Medium | ±21 mm | > 3 m | Jam Mode Malam |
| `clock.home` | 104 sp | Medium | ±13 mm | ±2,5 m | Jam A (muat di rail 296 dp: "07:45" ≈ 2,8 em ≈ 290 dp) |
| `clock.alarm` | 120 sp | Medium | ±15 mm | ±3 m | Overlay alarm |
| `display` | 48 sp | SemiBold | ±6 mm | ±1,4 m | Hero C, angka tidur, timer |
| `glance` | 32 sp | Medium | ±4 mm | ±1 m (sekilas: 1,5 m) | Glance line, label overlay |
| `title` | 28 sp | SemiBold | ±3,5 mm | 0,8 m | Judul layar & kartu kecil |
| `caption.live` | 36 sp | SemiBold | ±4,5 mm | ±1 m | Kalimat yang sedang diucapkan |
| `body` | 22 sp | Regular | ±2,8 mm | ≤ 0,6 m | Isi kartu, daftar (dibaca saat mendekat) |
| `meta` | 20 sp | Regular | ±2,5 mm | ≤ 0,6 m | Meta, tanggal, keterangan |
| `label.caps` | 16 sp, kapital, spasi huruf +0,08 em | SemiBold | — | ≤ 0,6 m | Label kategori kartu (pola SCMP/WHOOP) |

Aturan:
- **Minimum di layar idle 20 sp.** Di bawah itu hanya untuk Pengaturan.
- Jam: format **24 jam** default (konteks Jepang/Indonesia), spasi huruf −0,02 em, `tnum` wajib.
- Satu baris glance maksimal ±18 karakter di 32 sp; lebih panjang → elipsis, detail lewat ketukan.
- Skala teks sistem Android (font scale) **diabaikan** untuk jam dan glance (sudah besar), dihormati untuk body/meta.

### 2.7 Komponen

| Komponen | Spesifikasi | Pola asal |
|---|---|---|
| **Kartu glance** | Radius 28 dp · padding 20/16 dp · tinggi 88 dp (1 baris + meta) atau 104 dp (dengan progress) · isi sesuai urgensi · tanpa bayangan, kontur 1 dp `line.subtle` · ikon 28 dp | Live Activity (Strava, Tiimo, Jomo) |
| **Kartu konten** | Radius 28 dp · padding 24 dp · garis urgensi kiri 6 dp (Inbox) atau atas 4 dp (konfirmasi) · `bg.surface1`, fokus `bg.surface2` | Particle, Bevel |
| **Chip** | Tinggi 44 dp · radius penuh (pil) · padding 16 dp · ikon 20 dp + teks 20–22 sp · isi `bg.surface1` atau container urgensi | Pillow (chip alarm), Bevel, IKEA (skenario) |
| **Tile rumah** | 160×120 dp · radius 24 dp · ikon 32 dp kiri-atas · nama 22 sp + status 18 sp · aktif = `accent.gold.container` + ikon `accent.gold`; mati = `bg.surface1`; offline = `bg.surface1` 50% + ⚠ amber | Google Home, SmartThings |
| **Tombol besar** | Tinggi 64 dp (dekat) / 80 dp (alarm, Alat) · radius penuh · utama = isi `accent.gold`, teks `#1A1408` 22 sp SemiBold · sekunder = kontur 1,5 dp `text.secondary`, teks krem · **target sentuh minimum 64×64 dp** (lebih besar dari 48 dp standar, karena diketuk tanpa melihat dekat) | Pillow, TIDE |
| **Tombol tahan-untuk-konfirmasi** | Lingkaran 88 dp · cincin progres 4 dp `accent.gold` terisi selama 1,5 dtk · getar ringan di akhir · lepas sebelum penuh = batal | Pillow "Press and hold to stop" |
| **Glance line (isi)** | `[ikon] teks utama` 32 sp + `meta` 20 sp + progress opsional 6 dp radius penuh | Jomo, Sunlitt |
| **Indikator state** | Titik 10 dp + label 16 sp di bar status: hijau = mendengar, emas = memproses, amber = offline/kamera, merah = error. **Indikator mic selalu tampil saat mic menyala** | Tolan (pil mic), K9 |
| **Edge hint** | Chevron 20 dp + label 16 sp, opasitas 40%; badge = lingkaran 20 dp `accent.gold`, angka 14 sp gelap | Tolan |
| **Strip listening** | Lebar penuh, tinggi 8→24 dp mengikuti volume, gradien `accent.green` 0%→60%→0% horizontal | Tolan, Google |
| **Busur thinking** | Busur 90°, tebal 4 dp, `accent.gold`, berputar mengelilingi bounding box kepala | Finch |

**Elevasi:** tidak ada bayangan (bayangan tidak terlihat di latar gelap dan memboroskan render). Lapisan dibedakan dengan **tangga warna permukaan** (`base` → `surface1` → `surface2`) + `scrim` untuk overlay. Satu-satunya "bayangan" = elips lembut di bawah kaki avatar (digambar kode, `#000000` 40%, blur statis).

**Radius:** 28 kartu · 24 tile · penuh untuk chip & tombol · 16 untuk sampul album.

### 2.8 Motion

**Anggaran frame (wajib, menjawab risiko panas PRD §9)**

| Mode | Batas FPS | Yang boleh bergerak |
|---|---|---|
| Idle siang (A) | **≤ 15 fps** untuk animasi terus-menerus | Napas avatar, kedip, glance progress (1×/menit) |
| Transisi & overlay | ≤ 60 fps, **maks 600 ms**, lalu kembali ke 15 fps | Geser layar, masuk/keluar overlay, pergantian pose |
| Listening | ≤ 30 fps | Strip volume |
| Mode Malam / Jam Tenang | **0 fps terus-menerus** | Ganti menit (1×/menit), pixel shift (1×/3 menit), sentuh-untuk-lihat |
| Layar mati / screensaver sistem | 0 | Tidak ada; semua animator dihentikan |

**Perilaku avatar**

| Perilaku | Cara | Durasi / frekuensi |
|---|---|---|
| Napas | Skala-Y 1,000 ↔ 1,012 dari titik tambat kaki, sinus | Siklus 4 dtk |
| Kedip | Tukar `*_base` → `*_blink` → `*_base` | Tertutup 120 ms, jeda acak 3–7 dtk, 10% kemungkinan kedip ganda |
| Melirik/variasi | Tukar ke pose variasi (P2) | Tiap 20–40 dtk acak |
| Menguap / meregang | Pose P2, 1,5 dtk | Tiap 10–20 menit tanpa interaksi |
| Tertidur | Crossfade ke `sleep` | Setelah 15 menit tanpa interaksi (atur di F) |
| Bicara | Tukar `speak_open`/`speak_closed` selama audio TTS berbunyi | 6–8 tukar/detik, acak ±30 ms agar tidak mekanis; berhenti tepat saat audio selesai |
| Pergantian state | Crossfade 180 ms + "loncat" kecil translasi-Y −8 dp → 0 | 180–240 ms |
| Reaksi (charging, dibalik, disentuh) | Pose reaksi 1,2 dtk + goyang/rotasi kode | Cooldown 30 dtk agar tidak spam |

**Transisi layar & overlay**

| Gerak | Durasi | Easing |
|---|---|---|
| Geser antar layar (A↔B/C/D/E) | 280 ms | Decelerate `cubic-bezier(0, 0, 0, 1)` |
| Overlay masuk | 200 ms (fade + naik 16 dp) | Standard `cubic-bezier(0.2, 0, 0, 1)` |
| Overlay keluar | 160 ms | Accelerate `cubic-bezier(0.3, 0, 1, 1)` |
| Siang → Mode Malam | 3 dtk fade warna + kecerahan | Linear |
| Alarm membangunkan | Kecerahan naik 10 dtk | Linear |

**Anti burn-in & peredupan** (panel LCD: risiko retensi lebih kecil dari OLED tapi bukan nol; masalah utama adalah silau & panas)
- **Pixel shift:** seluruh lapisan konten bergeser ±6 dp mengikuti pola 3×3 (9 posisi) **tiap 3 menit**, termasuk jam dan avatar. Di Mode Malam juga.
- **Peredupan bertahap:** 5 menit tanpa interaksi → kecerahan turun ke 40% dari nilai siang; sentuhan/suara → kembali dalam 400 ms.
- **Kecerahan acuan:** siang maks 60%, malam 10% (Hatch); di bawah batas minimum sistem pakai lapisan hitam perangkat lunak 0–50% (tanpa root).
- Tidak ada elemen putih/terang yang statis berjam-jam; kartu glance memakai warna permukaan, bukan terang.

**Batas gerak Mode Malam / Jam Tenang**
- Nol animasi berulang; avatar statis pose `sleep`.
- Nol suara dan nol overlay proaktif (K6/V1-8). **Pengecualian tunggal: alarm & timer yang disetel pemilik.**
- Sentuhan membangunkan ke "redup" (bukan terang penuh) selama 10 dtk.

### 2.9 Tema & nama custom (V1-7)

- v1 = **satu tema** ("Black Bulls") + Mode Malam. Tidak ada tema terang (menjawab PRD §10 no. 5: satu tema cukup untuk v1; layar kamar 24/7 tidak butuh mode terang).
- Yang bisa diubah di F: nama panggilan (default "Asta", tampil di caption & kartu), warna aksen (emas default; alternatif hijau/merah — tetap dari palet karakter), format jam 12/24.

### 2.10 Varian & keputusan untuk ditinjau operator

1. **Varian A-tengah** (bila pemilik ingin avatar persis di tengah): avatar di kolom 4–9 (±260 dp tinggi), jam 64 sp di pojok kiri-atas, glance sebagai pil di tengah-bawah. Konsekuensi: jam tidak lagi terbaca dari 2 m. Rekomendasi saya tetap **stage kiri + rail kanan**.
2. **Rentang Jam Tenang** masih terbuka (PRD §10 no. 3) — design system siap untuk jadwal manual maupun dinamis.
3. Opsi **"jam mati saat malam"** default **mati** (jam tetap tampil merah redup) — bisa dibalik di F.

---

## 3. Daftar kebutuhan aset visual

**Pembuat:** operator (Asta) — K3. Claude tidak membuat gambar. Tidak ada aset sementara sebelum daftar ini disetujui (PRD §7).

### 3.1 Acuan karakter (character sheet K4, 24 Nov 2026)

Asta versi **fluffy/chibi**: rambut **spiky abu-abu**, mata **hijau**, **headband hitam** dengan **permata merah** dan **emblem banteng emas**, **jubah hitam Black Bulls bertrim emas**, badan fluffy **krem**. Proporsi chibi (kepala ±40% tinggi tubuh). Character sheet adalah acuan tunggal; perubahan desain karakter butuh persetujuan pemilik.

Warna acuan untuk konsistensi antar-gambar (sampel dari palet UI agar karakter dan UI menyatu — sesuaikan bila character sheet berbeda, lalu kunci):

| Bagian | Hex acuan |
|---|---|
| Badan fluffy | `#EFE3CC` (bayangan `#CDBB9A`) |
| Rambut | `#9EA2A9` (bayangan `#6E727A`) |
| Mata | `#43C98A` |
| Headband & jubah | `#141316` |
| Trim jubah & emblem banteng | `#D9AE4F` |
| Permata | `#E2473D` |

> Catatan: desain kostum merujuk karya berhak cipta pihak lain. Aman untuk gadget pribadi (PRD non-goal: tidak ada distribusi publik); **jangan** dipublikasikan di repo publik/rilis tanpa keputusan pemilik.

### 3.2 Aturan konsistensi antar-gambar (wajib untuk semua aset karakter)

1. **Kanvas tunggal:** 1200 × 1200 px, PNG RGBA, **latar transparan**, sRGB.
2. **Registrasi (titik tambat):** titik tengah antara kedua kaki di **x = 600, y = 1120**. Puncak rambut tertinggi ≤ y = 120. Lebar tubuh (tanpa tangan terentang) ±520 px. Semua pose memakai skala karakter yang sama — kepala ±470 px lebar di semua gambar.
3. **Arah cahaya sama:** cahaya lembut dari kiri-atas; tanpa cahaya latar/rim yang berubah-ubah.
4. **Gaya garis sama:** tebal kontur dan tingkat bulu (fluffiness) identik dengan `asta_idle_base`.
5. **Pasangan tukar dibuat dengan MENGEDIT gambar dasar** (inpainting hanya area mata/mulut), **bukan** generate ulang. Di luar area edit, piksel harus identik. Cek: tumpuk dua gambar dengan mode *difference* — di luar area mata/mulut harus hitam total.
6. **Pose baru (state berbeda) dibuat dari `asta_idle_base` sebagai referensi gambar**, dengan titik tambat yang sama, lalu blink/mulutnya dibuat dengan edit seperti aturan 5.
7. **Tanpa elemen di dalam gambar:** tidak ada teks, "Zz", tanda seru, kilat, keringat lepas, bayangan tanah, latar, atau efek cahaya — semuanya digambar kode atau ikon supaya bisa diwarnai Mode Malam dan dianimasikan terpisah. (Tetesan keringat yang menempel di wajah untuk `error` boleh.)
8. **Penamaan:** `asta_<state>_<varian>.png` huruf kecil, contoh `asta_idle_base.png`, `asta_idle_blink.png`.
9. **Cek terakhir sebelum masuk repo:** tumpuk semua gambar di satu kanvas 50% opasitas — kaki harus jatuh di titik yang sama, kepala tidak "melompat" ukuran.

### 3.3 Aset karakter

Format: **Statis** = satu PNG · **Pasangan** = dua PNG tukar (dasar + edit) · semua di kanvas 3.2. Prioritas: **P1** wajib untuk uji v1 · **P2** masih v1 (reaksi V1-5 & variasi idle V1-2) atau dibutuhkan perintah v2 · **P3** masa depan.

| # | Nama berkas | Dipakai di | State / konteks | Arah visual (pose · ekspresi · komposisi) | Format | Prio |
|---|---|---|---|---|---|---|
| C1 | `asta_idle_base` | A, kartu, Pengaturan (pratinjau) | idle | **Gambar induk.** Berdiri santai menghadap 3/4 kanan-penonton, kedua tangan di samping/setengah di saku jubah, jubah menjuntai, senyum kecil percaya diri, mata hijau terbuka penuh menatap penonton. Seluruh tubuh di kanvas. | Pasangan (dengan C2) | P1 |
| C2 | `asta_idle_blink` | A | idle — kedip | Edit C1: mata tertutup (garis lengkung ke bawah), sisanya identik. | Pasangan | P1 |
| C3 | `asta_listen_base` | Overlay Listening | listening | Condong sedikit ke depan, satu tangan di belakang telinga, alis terangkat penasaran, mata lebih lebar, mulut tertutup, rambut spiky sedikit lebih "berdiri". | Pasangan | P1 |
| C4 | `asta_listen_blink` | Overlay Listening | listening — kedip | Edit C3: mata tertutup. | Pasangan | P1 |
| C5 | `asta_think_base` | Overlay Thinking | thinking | Tangan di dagu, mata melirik ke kanan-atas, mulut sedikit miring, kepala miring 5–8°. Ruang kosong di atas kepala untuk busur thinking (jangan ada rambut menempel tepi atas kanvas). | Pasangan | P1 |
| C6 | `asta_think_blink` | Overlay Thinking | thinking — kedip | Edit C5: mata tertutup. | Pasangan | P1 |
| C7 | `asta_speak_closed` | Overlay Speaking | speaking — mulut tutup | Pose terbuka dan antusias: satu tangan terangkat setinggi dada seperti menjelaskan, senyum lebar mulut tertutup, mata cerah. | Pasangan (dengan C8) | P1 |
| C8 | `asta_speak_open` | Overlay Speaking | speaking — mulut buka | Edit C7: mulut terbuka (bentuk "a" sedang), sisanya identik. | Pasangan | P1 |
| C9 | `asta_sleep` | A (tertidur), A′ Mode Malam | sleep | Duduk meringkuk, jubah dibungkus seperti selimut, kepala menunduk ke samping, mata tertutup tenang, mulut kecil terbuka sedikit. Siluet harus tetap terbaca saat diperkecil ke 120 dp dan diwarnai merah redup → hindari detail halus penentu bentuk. | Statis | P1 |
| C10 | `asta_error_base` | Overlay Error | error | Menggaruk kepala, satu mata sedikit menyipit, mulut bergelombang bingung, satu tetes keringat menempel di pelipis. | Pasangan | P1 |
| C11 | `asta_error_blink` | Overlay Error | error — kedip | Edit C10: mata tertutup. | Pasangan | P1 |
| C12 | `asta_boot` | Saat app mulai / tersambung ulang | boot | Meregangkan kedua tangan ke atas, satu mata terbuka satu tertutup (baru bangun), mulut menguap kecil. | Statis | P1 |
| C13 | `asta_react_charge` | Reaksi kabel dicolok | reaksi charging | Melompat kaget: kaki sedikit terangkat (titik tambat tetap di y 1120 untuk posisi kaki normal; lompatan dibuat kode), rambut lebih runcing, mata membulat, mulut "O". | Statis | P2 |
| C14 | `asta_react_flip` | Reaksi HP dibalik/digoyang | reaksi dibalik | Pusing: mata spiral (tetap hijau), lidah sedikit keluar, tubuh miring 15°, tangan terentang menjaga keseimbangan. Digambar tegak — rotasi dilakukan kode. | Statis | P2 |
| C15 | `asta_react_touch` | Reaksi disentuh | reaksi sentuhan | Menoleh ke penonton, mata tertutup bahagia (^ ^), satu tangan melambai, pipi sedikit merona. | Statis | P2 |
| C16 | `asta_idle_look` | A | variasi idle | Edit C1: hanya pupil melirik ke kiri (kode bisa membalik horizontal untuk lirik kanan **hanya bila** emblem/headband simetris — bila tidak, buat C16b `look_right`). | Statis (edit C1) | P2 |
| C17 | `asta_idle_yawn` | A | variasi idle | Satu tangan menutup mulut menguap, mata menyipit berair. | Statis | P2 |
| C18 | `asta_offline` | Overlay Offline | offline | Duduk tenang memeluk lutut, menatap ke atas, ekspresi sabar (bukan sedih). | Statis | P2 |
| C19 | `asta_alarm` | Overlay Alarm/Timer | alarm | Berdiri tegap, kedua tangan membentuk corong di mulut seperti berteriak semangat, mata menyala, mulut terbuka lebar. | Pasangan (mulut tutup/buka) | P2 |
| C20 | `asta_mood_proud` | Perintah `mood` (K7) | bangga | Tangan bersedekap, dagu terangkat, senyum lebar percaya diri. | Statis | P2 |
| C21 | `asta_mood_worried` | Perintah `mood` | khawatir | Alis menurun ke tengah, kedua tangan menggenggam ujung jubah, mulut kecil miring. | Statis | P2 |
| C22 | `asta_mood_happy` | Perintah `mood` | senang | Melompat kecil dengan kepalan tangan ke atas, mata tertutup bahagia. | Statis | P2 |
| C23 | `asta_peek` | A″ Frame, kartu glance (maskot di tepi) | mengintip | **Kanvas khusus 600 × 600 px**, hanya kepala + dua tangan muncul dari tepi kanan kanvas (tubuh terpotong di x = 600), mata menatap ke kiri. | Statis | P3 |
| C24 | `asta_confirm` | Overlay Konfirmasi (F-3) | serius | Berdiri tegak menghadap depan, tangan terulur telapak ke atas seperti meminta izin, ekspresi serius tapi ramah. | Statis | P3 |

**Ringkasan P1:** C1–C12 = **12 PNG** (6 pasangan untuk idle/listen/think/speak/error + sleep + boot). Ini cukup untuk kriteria PRD v1 (≥ 3 state, transisi mulus) dan seluruh overlay v1.

### 3.4 Aset non-karakter

| # | Nama | Dipakai di | Ukuran / rasio | Arah visual | Format | Sumber | Prio |
|---|---|---|---|---|---|---|---|
| N1 | Ikon launcher (adaptive) — `ic_launcher_foreground` | Launcher Android | 432 × 432 px (108 dp @xxxhdpi); isi penting di lingkaran aman 66 dp (264 px) | Kepala Asta close-up (crop dari C1, headband & emblem terlihat jelas), menatap penonton | PNG transparan | **Operator** (edit dari C1) | P1 |
| N2 | `ic_launcher_background` | Launcher | 108 dp | Warna polos `#0C0B0D` dengan cincin tipis `#D9AE4F` | Vektor (warna saja, kode) | Kode | P1 |
| N3 | `ic_launcher_monochrome` | Ikon bertema Android 13+ | 432 × 432 px | Siluet satu warna kepala + rambut spiky (tanpa detail wajah) | PNG/vektor 1 warna | Operator | P2 |
| N4 | Font Inter (Regular, Medium, SemiBold) | Semua teks | — | — | TTF | **Unduh resmi** (SIL OFL 1.1) | P1 |
| N5 | Set ikon UI | Semua layar | 20/24/28/32/48 dp | Gaya **Rounded**, bobot 400, isi (fill) hanya untuk keadaan aktif | VectorDrawable | **Material Symbols Rounded** (Apache 2.0) | P1 |
| N6 | Emblem banteng emas (berdiri sendiri) | Kartu konfirmasi, layar boot, watermark Pengaturan | 512 × 512 px, 1:1 | Emblem dari headband, datar, emas `#D9AE4F` tanpa latar | PNG transparan | Operator | P3 |
| N7 | Foto Frame | A″ | 16:9, ≥ 1920 px | Foto milik pemilik | JPG | Pemilik | P3 (v2) |

**Ikon UI: kenapa diambil dari set berlisensi terbuka, bukan digenerate.**
- **Konsistensi:** ±35 ikon harus satu bobot garis, satu grid, satu radius sudut. Generator gambar tidak menjaga ini antar-ikon; set jadi sudah dirancang konsisten.
- **Teknis:** Material Symbols tersedia sebagai SVG → diimpor langsung sebagai **VectorDrawable** (Android Studio "Vector Asset"), tajam di semua ukuran, bisa diwarnai kode (penting untuk Mode Malam merah), ukurannya kecil di APK.
- **Gaya:** varian *Rounded* cocok dengan karakter fluffy dan radius kartu besar.
- **Lisensi:** Apache 2.0 — bebas dipakai, cukup cantumkan atribusi di "Tentang". Alternatif setara: Lucide (ISC).
- Yang **digenerate operator** hanya hal yang memang unik untuk Asta: karakter, ikon launcher, emblem.

**Daftar ikon N5 yang dibutuhkan** (nama Material Symbols): `mic`, `mic_off`, `close`, `settings`, `expand_more`, `expand_less`, `chevron_left`, `chevron_right`, `notifications`, `schedule`, `alarm`, `timer`, `snooze`, `bedtime`, `wb_sunny`, `cloud`, `thermostat`, `lightbulb`, `power`, `door_front`, `ac_unit`, `bolt`, `play_arrow`, `pause`, `skip_previous`, `skip_next`, `music_note`, `photo_camera`, `document_scanner`, `edit_note`, `home`, `fitness_center`, `wifi_off`, `warning`, `check_circle`, `lock`, `visibility_off`, `battery_charging_full`, `device_thermostat`.

---

## 4. Catatan implementasi (Android Views terprogram, bukan Compose)

Shell saat ini membangun UI dengan kode (`Ui.kt`: `LinearLayout`, `ScrollView`, `TextView` dibuat terprogram, tanpa XML layout, tanpa folder `res/font`, orientasi belum dikunci). Penilaian jujur:

### Mudah
- **Grid & layar statis:** `FrameLayout` sebagai root + `LinearLayout` berbobot untuk 7/5 kolom; token warna/ukuran dikumpulkan di satu objek tema (perluasan pola `Ui.kt`).
- **Tukar gambar avatar:** `ImageView.setImageBitmap` untuk pasangan tukar; crossfade lewat dua `ImageView` bertumpuk + `animate().alpha()`.
- **Napas & loncat kecil:** `ViewPropertyAnimator` (scaleY/translationY) dengan `pivotY` di titik tambat kaki.
- **Angka jam stabil:** `TextView.fontFeatureSettings = "tnum"` + font Inter dari `res/font` atau `assets`.
- **Kecerahan & layar tetap menyala:** `window.attributes.screenBrightness` + `FLAG_KEEP_SCREEN_ON` — tanpa root.
- **Warna Mode Malam pada avatar:** `ColorMatrixColorFilter` pada `ImageView`, tanpa aset tambahan.
- **Pixel shift:** `translationX/Y` pada lapisan konten tiap 3 menit lewat `Handler`.
- **Orientasi & notch:** `screenOrientation="sensorLandscape"` + `WindowInsets.displayCutout`.

### Sedang
- **Navigasi swipe 4 arah:** butuh `GestureDetector` buatan sendiri di root (ViewPager2 tidak menangani horizontal + vertikal sekaligus), dengan zona tepi 24 dp untuk tarik-atas/bawah dan penyelesaian konflik dengan daftar yang bisa digulir di B/C/F.
- **Pembatasan FPS:** animasi `ValueAnimator` default berjalan sesuai refresh layar (60 Hz). Untuk ≤ 15 fps perlu loop sendiri berbasis `Choreographer`/`Handler` yang melewatkan frame, dan **semua animator wajib dihentikan** saat `onStop`, layar mati, dan Mode Malam.
- **Strip volume listening:** perlu nilai RMS dari `RecognitionListener.onRmsChanged`. ❓ WhisperIME belum tentu mengirim RMS → siapkan cadangan: denyut tetap 1 Hz.
- **Caption karaoke:** pembagian per kalimat mudah; sinkron per kata butuh `UtteranceProgressListener.onRangeStart`. ❓ SherpaTTS belum tentu melaporkan rentang → cadangan: ganti kalimat saat `onDone` tiap kalimat.
- **Bicara sinkron audio:** tukar mulut hanya antara `onStart`–`onDone` TTS; bukan lip-sync sungguhan.
- **Warna dominan sampul (Now Playing):** pakai `androidx.palette` (dependensi kecil) atau rata-rata piksel sampel 32×32 manual.
- **Tombol tahan-untuk-konfirmasi:** `View` kustom dengan `onDraw` (busur di `Canvas`) + `onTouchEvent`.
- **Tile rumah / Inbox master-detail:** `RecyclerView` dengan adapter terprogram — jumlah kode lumayan, tapi pola standar.

### Berisiko
- **Memori bitmap.** Satu PNG 1200×1200 = **±5,8 MB** setelah didecode. 12 aset P1 sekaligus ±69 MB — terlalu boros untuk app 24/7. Wajib: muat per state saat dibutuhkan, `LruCache` ±40 MB, decode dengan `inSampleSize` sesuai ukuran tampil (stage ±300 dp ≈ 825 px → decode setengah resolusi aman), dan uji `dumpsys meminfo` 60 menit (kriteria PRD v1). Kebocoran kecil di sini = crash di jam ke-20 soak test.
- **Animasi rangkaian frame (sprite sheet / banyak frame)** sengaja **tidak dipakai di v1**: memori dan panas naik berlipat. Bila nanti dibutuhkan, pertimbangkan `AnimatedImageDrawable` (WebP animasi) dan ukur dulu.
- **Panas Snapdragon 845 tercolok 24/7.** Animasi terus-menerus + kecerahan tinggi adalah sumber panas utama; anggaran FPS di §2.8 adalah batas keras, bukan saran. Perlu dipantau lewat Kesehatan Gadget.
- **Blur langsung** (`RenderEffect`, API 31+) tersedia di Android 15 tetapi mahal di GPU → **jangan dipakai** untuk lirik/latar; pakai opasitas dan warna gelap sebagai pengganti blur Apple Music.
- **Alarm membangunkan layar dari Mode Malam** bergantung pada app tetap hidup di foreground service dan izin `USE_FULL_SCREEN_INTENT` di Android 15 — harus diuji di device.
- **Ukuran layar sebenarnya** (densitas LineageOS bisa diubah pengguna) memengaruhi seluruh grid — cek `wm size/density` sebelum OpenSpec mengunci angka.
- **Asset swap jumping:** bila operator tidak mematuhi registrasi §3.2, avatar akan "melompat" saat tukar pose — tidak bisa diperbaiki dengan kode secara bersih. Cek tumpuk 50% wajib sebelum aset masuk repo.

---

## 5. Langkah berikutnya

1. Operator meninjau brief ini (terutama §2.2 hierarki, §2.10 varian, §3 daftar aset).
2. Operator men-generate **aset P1 (C1–C12, N1)** mengikuti §3.2; aset diperiksa dengan uji *difference* dan uji tumpuk.
3. Angka grid & token dari §2 dipindahkan ke **OpenSpec** sebagai spec teknis v1 (dokumen ini tidak menjadi spec).
4. Setelah layar A + overlay v1 jalan di device: uji keterbacaan nyata di 1 m dan 2 m (siang & malam), lalu sesuaikan token tipografi bila perlu.

---

## 6. Varian portrait (ditambahkan 4 Des 2026, PRD K8)

**Keputusan acuan (K8, 4 Des 2026):** landscape tetap orientasi utama dan acuan desain; portrait **didukung penuh sebagai varian rancangan**. Tiap layar punya susunan portrait sendiri, bukan layout landscape yang diregangkan atau diputar.

**Yang tidak berubah di portrait:** seluruh token §2.5 (warna, skala urgensi, palet Mode Malam), §2.6 (tipografi, termasuk ukuran jam), §2.7 (komponen, radius, elevasi), §2.8 (anggaran FPS, perilaku avatar, durasi & easing), §2.9 (tema), dan peta navigasi §2.3. Yang berubah hanya **grid, susunan per layar, dan beberapa batas isi** (jumlah kolom/baris, maks baris teks).

**Hubungan dengan isi lama.** Bagian §1–§5 tidak ditulis ulang. Dua kalimat lama kini digantikan oleh §6.4: "Orientasi: `sensorLandscape`" (§2.1) dan "`screenOrientation="sensorLandscape"`" (§4 Mudah). Varian A-tengah (§2.10 no. 1) tetap hanya opsi landscape; portrait tidak memakainya.

### 6.1 Kanvas & grid portrait

**Ukuran acuan.** 1080 × 2246 px. Densitas sama dengan §2.1 (≈ 440 dpi, faktor 2,75) → **±393 × 817 dp**. Konversi fisik tetap 1 dp ≈ 0,173 mm. ⚠️ Sama seperti landscape: angka baru dikunci di OpenSpec setelah `wm size` & `wm density` dicek di device.

**Poni (notch).** Di portrait tegak poni berada di **sisi atas** (sisi pendek). Tinggi inset ±32 dp (≈ 88 px, angka yang sama dengan inset samping di §2.1). Nilainya **selalu dibaca** dari `WindowInsets` tipe `displayCutout`, jangan di-hardcode. Bila HP dipasang terbalik (portrait terbalik), poni pindah ke bawah dan aturan inset ikut pindah sisi (§6.4).

**Grid 4 kolom portrait**

| Token | Nilai | Catatan |
|---|---|---|
| `margin.h` (kiri/kanan) | 24 dp | Lebih sempit dari landscape (40 dp) karena lebar hanya 393 dp; tetap > pixel shift 6 dp |
| `margin.top` | 24 dp **+ inset poni** (±32 dp) = **±56 dp** | Tidak ada elemen apa pun di pita poni, termasuk di "telinga" kiri/kanan poni |
| `margin.bottom` | 24 dp | Ditambah inset poni bila portrait terbalik |
| `gutter` | 16 dp | Sama |
| Lebar konten | ±345 dp → 4 kolom × ±74 dp | |
| Tinggi konten | ±737 dp (817 − 56 − 24) | Kebetulan sama dengan lebar konten landscape |
| Satuan spasi | kelipatan 8 dp | Sama |
| Zona tepi gestur | 24 dp dari tiap tepi, **ditambah** inset gestur sistem (§6.5) | |

**Zona vertikal Avatar Home (A) portrait**, dalam dp dari tepi atas layar:

| Zona | Rentang | Isi |
|---|---|---|
| Pita poni + margin | 0–56 | Kosong |
| `bar` | 56–88 (32) | Indikator privasi/state kiri · edge hint Inbox tengah · ⚙ kanan |
| `stage` | 88–440 (352) | Kotak avatar **320 × 320 dp**, kaki ditambatkan 16 dp di atas dasar stage, tengah horizontal |
| jeda | 440–464 | — |
| `clock` | 464–584 | Jam 104 sp (token `clock.home` tidak diubah; "07:45" ≈ 291 dp, muat di 345 dp) |
| `date` | 584–616 | Tanggal 22 sp |
| jeda | 616–640 | — |
| `glance` | 640–744 | Kartu glance 88/104 dp, lebar penuh 4 kolom |
| ruang lentur | 744–769 | Menyerap perbedaan densitas |
| `hint.bottom` | 769–793 | Edge hint bawah |
| margin bawah | 793–817 | Kosong |

### 6.2 Anatomi portrait per layar

Diagram skala kasar 393 × 817 dp, dipadatkan secara vertikal. `▀▀` = pita poni.

**A · Avatar Home (siang)**
```
┌───────────▀▀▀▀▀▀▀▀▀▀────────────┐
│ ● mic      ˅ 2 Inbox        ⚙   │ bar 32dp
│                                  │
│        ┌────────────────┐        │
│        │                │        │
│        │  ASTA 320dp    │        │ stage, avatar tengah-atas
│        │                │        │
│        └────────────────┘        │
│         (bayangan elips)         │
│             07:45                │ jam 104sp
│          Kamis, 4 Des            │ tanggal 22sp
│ ┌──────────────────────────────┐ │
│ │ ◷  Shift baito 18:00         │ │ kartu glance lebar penuh
│ │    dalam 2 j 15 m  ▓▓▓░░     │ │
│ └──────────────────────────────┘ │
│ ‹ Hari Ini    ˄ Alat    Rumah ›  │ edge hint
└──────────────────────────────────┘
```
- **Berubah:** stage kiri + rail kanan → **tumpukan vertikal** avatar · jam · tanggal · glance. Ini persis komposisi FEATURE-PROPOSAL §3 ("Asta tengah layar; jam + glance line di bawahnya") yang di landscape harus dikompromikan (§2.2). Di portrait kompromi itu tidak perlu.
- **Berubah:** avatar sedikit lebih besar (kotak 320 dp vs ±300 dp) karena tinggi tersedia; kartu glance selebar konten (345 dp vs ±296 dp), jadi batas ±18 karakter glance (§2.6) makin aman.
- **Tetap:** hierarki (avatar area terbesar, jam teks terbesar, glance satu baris), ukuran jam 104 sp, aturan "tanpa isi glance → kartu tidak tampil". Ruang kosongnya diserap ruang lentur; avatar **tidak** ikut bergeser, supaya tidak meloncat saat glance muncul/hilang.

**A′ · Mode Malam**
```
┌───────────▀▀▀▀▀▀▀▀▀▀────────────┐
│                                  │
│               02                 │ jam 168sp, ditumpuk
│               17                 │ jam-di-atas-menit
│                                  │
│            ⏰ 07:30              │ chip alarm 22sp
│                                  │
│                    (Asta 120dp)  │ avatar tidur kanan-bawah
└──────────────────────────────────┘
```
- **Berubah:** "02:17" pada 168 sp ≈ 470 dp, **tidak muat** di lebar 345 dp. Jam ditumpuk **jam di atas menit** (pola TIDE, §1.1). Ukuran tetap `clock.night` 168 sp, keduanya warna `night.clock`, tanpa trik opasitas ala TIDE (kontras malam sudah sengaja rendah). Blok jam di ±35–40% tinggi layar.
- **Tetap:** latar `#000000`, avatar `sleep` 120 dp di pojok kanan-bawah area aman dengan filter merah, opsi "jam mati, sentuh untuk lihat", tanpa edge hint/badge/glance.

**A″ · Frame (v2)**
```
┌───────────▀▀▀▀▀▀▀▀▀▀────────────┐
│ [ foto portrait penuh layar ]    │
│                                  │
│                                  │
│                      (Asta intip)│ mengintip dari tepi kanan
│ 07:45                            │ jam 56sp kiri-bawah
└──────────────────────────────────┘
```
- **Berubah, pemilihan foto per orientasi:** foto landscape 16:9 di layar portrait hanya setinggi ±221 dp (27% layar) bila ditampilkan utuh, atau kehilangan ±74% lebarnya bila dipotong. Aturan: di portrait **tampilkan hanya foto berorientasi tegak** (isi penuh, potong tengah). Bila album tidak punya foto tegak, foto landscape tampil "muat lebar" di tengah, dengan bidang atas/bawah berwarna dominan foto yang digelapkan ke luminans ≤ 12% (cara yang sama dengan Now Playing, **tanpa blur**). Foto tidak pernah dipotong > 20% dari sisinya.
- **Tetap:** gradien gelap di 30% bawah, crossfade 1,2 dtk tiap 60 dtk, Asta mengintip 1×/10 menit dari tepi kanan (aset C23 dipakai apa adanya).

**B · Inbox & Percakapan (v2)**: master-detail menjadi **hero + daftar**
```
┌───────────▀▀▀▀▀▀▀▀▀▀────────────┐
│ Inbox · 3 baru              ✕   │ judul 28sp
│ ┌──────────────────────────────┐ │
│ ▌ TAGIHAN · jatuh tempo besok  │ │ kartu fokus (hero) lebar penuh
│ │ ¥4.320 — Tokyo Denryoku      │ │
│ │ Bayar sebelum 5 Des.         │ │
│ │ [ Tanya Asta ]  [ Tutup ]    │ │ tombol 64dp berdampingan
│ └──────────────────────────────┘ │
│ ┌──────────────────────────────┐ │
│ ▌ Briefing pagi              ● │ │ daftar kartu ringkas 72dp
│ └──────────────────────────────┘ │ (gulir vertikal)
│ Percakapan                       │
└──────────────────────────────────┘
```
- **Berubah:** dua kolom → satu kolom. Kartu fokus di atas daftar (pola "satu kartu hero besar di atas daftar" dari Particle, §1.6). Mengetuk kartu di daftar memindahkannya ke posisi hero lalu menggulir ke atas. **Tidak ada layar detail terpisah**, jadi tetap satu tingkat.
- **Tetap:** garis urgensi 6 dp kiri, titik emas belum dibaca, token teks kartu fokus, auto-kembali 30 dtk, mode tamu.

**C · Hari Ini (v2)**
```
┌───────────▀▀▀▀▀▀▀▀▀▀────────────┐
│ (☁ 12°C) (⏱ Timer 08:12)         │ chip, maks 2 baris
│ (💪 Gym hari ini)                │
│ ┌──────────────────────────────┐ │
│ │ TERPENTING SEKARANG          │ │ hero lebar penuh, 48sp
│ │ Shift 18:00 · berangkat 17:20│ │
│ └──────────────────────────────┘ │
│ 09:00 ●── Kuliah Linguistik      │ garis waktu vertikal 24sp
│ 13:00 ○── Makan siang            │ (gulir vertikal)
│ 18:00 ◉── Shift baito (3 j)      │
│ 23:30 ☾── Waktunya wind-down     │
└──────────────────────────────────┘
```
- **Berubah:** hero (kiri) & garis waktu (kanan) → hero di atas, garis waktu di bawah. Baris chip **membungkus ke maks 2 baris**, bukan gulir horizontal (lihat §6.5). Bila lebih dari 2 baris, chip prioritas rendah disembunyikan.
- **Tetap:** isi hero pagi/malam, warna titik garis waktu, token teks.

**D · Rumah & Media (v2)**
```
Rumah                                Now Playing (dengan lirik)
┌──────────▀▀▀▀▀▀▀▀▀▀──────────┐     ┌──────────▀▀▀▀▀▀▀▀▀▀──────────┐
│ ⚠ Pintu depan terbuka 12 m   │     │ ┌────────┐ Judul 28sp        │
│ ⚠ Suhu kamar 29°C            │     │ │SAMPUL  │ Artis 20sp        │ sampul 160dp
│ ┌───────────┐ ┌───────────┐  │     │ └────────┘                   │
│ │💡 Lampu    │ │❄ AC       │  │     │   baris sebelumnya 28sp 35%  │
│ └───────────┘ └───────────┘  │     │   BARIS AKTIF 40sp           │ lirik
│ ┌───────────┐ ┌───────────┐  │     │   baris berikut 28sp 35%     │
│ │🔌 Steker   │ │🌙 Tidur    │  │     │ ━━━━━━━━○───────── 1:41     │
│ └───────────┘ └───────────┘  │     │   ⏮     ( ⏯ 80dp )     ⏭    │
│ ▶ Drip — BABYMONSTER (56dp)  │     │                   Asta kecil │
└──────────────────────────────┘     └──────────────────────────────┘
```
- **Berubah (Rumah):** tile 160 × 120 dp dalam **2 kolom × maks 4 baris** (2 × 160 + 16 = 336 dp ≤ 345 dp). Jumlah maks tetap 8 tile. Chip "perlu perhatian" ditumpuk satu per baris, maks 2.
- **Berubah (Now Playing):** belahan kiri/kanan → vertikal. Dengan lirik: sampul mengecil ke 160 dp sejajar judul, lirik di tengah, progress & kontrol di bawah. Tanpa lirik: sampul 240 dp (token landscape) di tengah-atas, judul 40 sp di bawahnya, avatar menari kecil di kanan-bawah. Baris lirik aktif 40 sp boleh membungkus ke 2 baris.
- **Tetap:** pola isi warna tile, kartu-sebagai-slider, latar warna sampul digelapkan, bar mini 56 dp, Now Playing tidak ditutup otomatis.

**E · Alat (v2)**
```
┌───────────▀▀▀▀▀▀▀▀▀▀────────────┐
│ ┌─────────────┐ ┌─────────────┐ │
│ │ ⚡ Quick     │ │ ◎ Lens      │ │ tombol 164×140dp
│ └─────────────┘ └─────────────┘ │ 2 kolom × 3 baris
│ ┌─────────────┐ ┌─────────────┐ │
│ │ ✎ Catatan   │ │ ⏱ Timer     │ │
│ └─────────────┘ └─────────────┘ │
│ ┌─────────────┐ ┌─────────────┐ │
│ │ ⌂ Rumah     │ │ ☾ Tidur     │ │
│ └─────────────┘ └─────────────┘ │
└──────────────────────────────────┘
```
- **Berubah:** 3 × 2 → **2 kolom × 3 baris**, lebar tombol 200 → **164 dp** (2 × 164 + 16 = 344 dp). Grid diletakkan di **setengah bawah** layar, dekat asal gestur geser-atas.
- **Tetap:** tinggi 140 dp, ikon 48 dp, label 24 sp, maks 6 tombol.

**F · Pengaturan (v1 dasar)**: master-detail menjadi **daftar → detail**
```
┌───────────▀▀▀▀▀▀▀▀▀▀────────────┐      ┌───────────▀▀▀▀▀▀▀▀▀▀────────────┐
│ ← Pengaturan                     │  →   │ ← Tampilan                       │
│   Asta                        ›  │      │ Kecerahan siang                  │
│   Tampilan                    ›  │      │ ━━━━━━━━━━━━━○──── 60%          │
│   Jam Tenang                  ›  │      │ Kecerahan malam                  │
│   Suara                       ›  │      │ ━○──────────────── 10%          │
│   Privasi                     ›  │      │ Mode Malam       [Otomatis ▾]   │
│   Kesehatan                   ›  │      │ Orientasi        [Otomatis ▾]   │
└──────────────────────────────────┘      └──────────────────────────────────┘
```
- **Berubah:** dua panel → satu panel, masuk ke detail dengan geser dari kanan (280 ms, decelerate). Label slider di atas slider, bukan di sampingnya. Ini satu-satunya layar dengan tingkat kedua; dapat diterima karena Pengaturan dilihat dari dekat (§2.4 F).
- **Tambahan:** baris **Orientasi** (Otomatis / Kunci landscape / Kunci portrait) di Tampilan, lihat §6.4. *(Usulan untuk ditinjau operator.)*
- **Tetap:** baris 72 dp, label 22 sp, isi tiap halaman, auto-kembali 120 dtk.

**Overlay di portrait**

| Overlay | Yang berubah di portrait | Yang tetap |
|---|---|---|
| **Listening** | Label "Mendengar…" 28 sp menempati slot glance di bawah jam (glance disembunyikan); tombol ✕ 64 dp di tengah bawah, di atas strip | Strip hijau di tepi bawah (kini lebar 393 dp), pose `listen`, indikator mic |
| **Thinking** | Label "Asta mikir…" di slot glance | Busur emas di kepala avatar, pose `think` |
| **Speaking** | Jam mengecil 28 sp ke **bar atas** (tengah, di bawah poni); panel caption menempati zona 464–769 dp (±305 dp) di bawah avatar. Kalimat aktif 36 sp ≈ 17 karakter/baris → maks **5 baris** tampil, kalimat lampau 24 sp 40% di atasnya | Token caption, tukar mulut, avatar tetap ukuran penuh |
| **Kartu (`screen.show`)** | Avatar menyusut 70% (224 dp) **tetap di tengah-atas**; kartu lebar penuh 4 kolom di bawahnya. Isi maks **6 baris** body (setara ±4 baris landscape) | Token kartu, ≤ 2 tombol, tutup otomatis 20 dtk |
| **Alarm / Timer** | Ditumpuk: Asta `alarm` 240 dp · label 40 sp · jam 120 sp ("07:30" ≈ 336 dp, nyaris selebar konten; bila di device melebihi lebar, turunkan ke 104 sp, jangan dipotong) · **Tunda (pil 80 dp) + Matikan (tahan, 88 dp) berdampingan** di sepertiga bawah | Mengalahkan Mode Malam & Jam Tenang, kenaikan kecerahan 10 dtk, tidak menutup sendiri |
| **Konfirmasi (K10)** | Kartu lebar penuh 4 kolom di tengah vertikal; Tolak (kiri) dan Izinkan-tahan (kanan) tetap berdampingan | Garis atas merah, kedaluwarsa 60 dtk, tahan 1,5 dtk |
| **Offline** | Teks chip lengkap (±440 dp) tidak muat di bar portrait. Kalimat lengkap tampil **8 dtk di slot glance**, lalu chip di bar menyusut menjadi "Offline" saja | Bukan modal, pose `offline` 8 dtk, chip bertahan sampai tersambung |
| **Error** | Kartu berpita merah di slot glance, lebar penuh | Pose `error`, 8 dtk |

### 6.3 Indikator privasi mic/kamera (K9) di portrait

- Posisi: **pojok kiri-atas area aman**, yaitu di `bar` tepat **di bawah pita poni**. Tidak di "telinga" samping poni: sudut layar yang membulat bisa memotongnya, dan area itu bentrok dengan gestur turun status bar.
- Aturan untuk kedua orientasi: indikator selalu di kiri-atas **area aman** orientasi yang sedang tampil, dan ikut pindah saat HP diputar.
- Selama transisi rotasi indikator **tidak boleh hilang**. Ia berada di lapisan teratas tersendiri yang tidak ikut memudar (§6.4); bila tetap ada satu frame kosong karena animasi rotasi sistem, indikator digambar pada frame pertama layout baru, sebelum elemen lain.
- Ikut pixel shift ±6 dp, tetapi tidak pernah masuk pita poni (margin atas 24 dp > 6 dp).

### 6.4 Perilaku rotasi

**Kapan layout berganti**
- Mode orientasi app: **ikut sensor ke empat arah** (landscape, landscape terbalik, portrait, portrait terbalik) sebagai default. Pilihan di F → Tampilan → Orientasi: *Otomatis* (default) · *Kunci landscape* (perilaku lama, dua arah landscape) · *Kunci portrait* (dua arah portrait). Kunci perlu ada karena dock yang miring jauh ke belakang (HP hampir rebah) membuat sensor orientasi tidak stabil.
- Layout berganti **hanya saat sistem menyatakan orientasi berubah** (perubahan konfigurasi), bukan dari pembacaan sensor sendiri. Penundaan bawaan Android sudah mencegah kedip bolak-balik.
- Layout dipilih dari **rasio layar** (tinggi > lebar → portrait), bukan nama orientasi, sehingga portrait terbalik memakai layout portrait dengan inset poni di bawah.
- **Ditunda** selama tombol tahan-untuk-konfirmasi sedang ditekan (Matikan alarm, Izinkan K10): orientasi dikunci sementara selama jari menahan, lalu dibuka lagi. Rotasi di tengah tahanan bisa memicu batal/izin tak sengaja.
- Rotasi **bukan** reaksi "HP dibalik" (C14). Reaksi dibalik/digoyang hanya dari pola sensor gerak (goyang/balik cepat), dan diredam 2 dtk di sekitar perubahan orientasi.

**Transisi saat HP diputar (siang)**
- Animasi rotasi jendela: **crossfade** sistem, bukan animasi putar default yang memperlihatkan pojok hitam.
- Setelah layout baru tampil, avatar melakukan "loncat" kecil pergantian state (§2.8, 180–240 ms), seolah Asta menyesuaikan diri. Total ≤ 600 ms di ≤ 60 fps, lalu kembali ke anggaran 15 fps.
- **State dipertahankan utuh:** layar yang terbuka (B–F), overlay aktif (mic tetap mendengar, TTS tetap bicara, kalimat caption tidak diulang), pose & fase napas avatar, kartu fokus di B, posisi gulir (per item, bukan piksel). Timer auto-kembali **tidak** di-reset oleh rotasi.

**Transisi di Mode Malam / Jam Tenang**
- **Potong langsung** tanpa animasi (anggaran 0 fps), kecerahan tidak berubah, layar tidak "dibangunkan". Avatar tidak meloncat.

**Pixel shift & anti burn-in di portrait**
- Aturan §2.8 berlaku sama: ±6 dp pola 3×3 tiap 3 menit, termasuk Mode Malam, diterapkan ke lapisan konten pada sumbu layar yang sedang tampil.
- Saat rotasi, **posisi pola dan hitungan 3 menit tidak di-reset**. Siklus 9 posisi berlanjut, jadi HP yang sering diputar tidak terus kembali ke posisi tengah yang sama.
- Titik rawan baru di portrait: bar atas (indikator, ⚙, hint Inbox) selalu di pita yang sama di bawah poni. Bar ini sudah ikut pixel shift dan edge hint tetap menghilang setelah 10 dtk (§2.3), jadi tidak perlu aturan tambahan.
- Peredupan bertahap 5 menit, batas kecerahan 60%/10%, dan lapisan hitam perangkat lunak berlaku sama.

### 6.5 Gestur tepi di portrait

| Gestur app (§2.3) | Bentrok di portrait | Aturan portrait |
|---|---|---|
| Tarik ke bawah → B Inbox | Tepi atas = poni + gestur turun status bar/notifikasi | Gestur dimulai dari **pita hint Inbox di `bar` (56–88 dp)**, bukan dari tepi layar. Tarik dari tepi layar dibiarkan untuk sistem |
| Geser kanan/kiri → C / D | Gestur Kembali sistem ada di **tepi kiri & kanan, yang kini sisi panjang (817 dp)**. Android membatasi pengecualian gestur maks 200 dp per tepi, jadi tidak bisa menutup seluruh sisi | Geser horizontal **dimulai dari dalam konten** (≥ 32 dp dari tepi), tidak pernah dari tepi. Pengecualian gestur hanya untuk slider di F |
| Geser ke atas → E Alat | Tepi bawah = gestur Beranda sistem (tidak bisa dikecualikan) | Gestur dimulai dari **pita hint bawah (769–793 dp)**, yang berada di atas inset gestur sistem |
| Tekan lama avatar → F | Tidak bentrok | Sama |

- **Tanpa gulir horizontal di layar mana pun** di portrait (chip C membungkus, bukan menggulir), karena gulir horizontal berebut dengan geser C/D.
- Aturan ini sebenarnya juga berlaku di landscape, tetapi lebih kritis di portrait karena sisi gestur Kembali jauh lebih panjang.

### 6.6 Dampak ke daftar aset

| Aset | Butuh varian portrait? | Alasan |
|---|---|---|
| C1–C24 (karakter) | **Tidak** | Kanvas 1:1 dengan titik tambat kaki tetap (§3.2) dipakai apa adanya di dua orientasi. Ukuran tampil portrait (kotak 320 dp ≈ 880 px) masih di bawah resolusi sumber 1200 px |
| C23 `asta_peek` | Tidak | Mengintip dari tepi kanan bekerja di dua orientasi |
| N1–N3 ikon launcher, N4 font, N5 ikon UI, N6 emblem | Tidak | Tidak bergantung orientasi |
| Latar layar (semua) | Tidak | Latar = warna dari kode, bukan gambar |
| **N7 Foto Frame** | **Ya** | Foto 16:9 di portrait hanya mengisi ±27% tinggi layar (§6.2 A″). Frame portrait yang layak butuh foto tegak. Bukan aset generate, melainkan foto milik pemilik |

Tambahan untuk tabel §3.4:

| # | Nama | Dipakai di | Ukuran / rasio | Arah visual | Format | Sumber | Prio |
|---|---|---|---|---|---|---|---|
| N8 | Foto Frame portrait | A″ saat portrait | ±9:19,5 (1080 × 2246 px), atau 9:16 (≥ 1080 × 1920 px, dipotong tengah ≤ 20%) | Foto tegak milik pemilik; subjek utama di ⅔ atas (⅓ bawah tertutup gradien + jam) | JPG | Pemilik | P3 (v2) |

Ringkasan: **aset P1/P2 tidak bertambah.** Satu-satunya tambahan adalah N8 (P3, v2, foto milik pemilik, tidak digenerate).

### 6.7 Catatan implementasi portrait (Android Views terprogram)

Fakta yang sudah dicek di repo: `targetSdk = 35` (Android 15), dan manifest belum mengunci orientasi maupun menangani perubahan konfigurasi.

**Mudah**
- **Dua penyusun layout per layar** (landscape & portrait) yang memakai satu objek token yang sama (§4 Mudah), dipilih dari rasio layar saat layout dibangun. Token tidak diduplikasi.
- **Grid portrait** = satu set nilai margin/kolom tambahan di objek tema.
- **Inset poni:** dengan `targetSdk 35`, Android 15 memaksa tampilan *edge-to-edge* dan mode cutout diperlakukan seperti "selalu", jadi app **wajib** membaca sendiri inset `displayCutout` (juga `systemBars`/`systemGestures`). Satu penangan inset untuk empat arah; jangan menebak sisi poni dari nama orientasi.
- **Bitmap avatar sama untuk dua orientasi:** decode sekali ke ukuran tampil terbesar (kotak portrait ≈ 880 px), dipakai juga di stage landscape. Kunci cache = state, bukan orientasi, sehingga rotasi tidak memicu decode ulang.
- **Mode orientasi & kunci di F:** atribut orientasi activity default ikut sensor penuh, lalu diubah saat runtime sesuai pilihan F.
- **Animasi rotasi:** atribut animasi rotasi jendela (crossfade siang, potong langsung Mode Malam).

**Sedang**
- **Rotasi tanpa membuat ulang activity** (deklarasi `configChanges` untuk orientasi & ukuran layar), lalu pohon view dibangun ulang secara terprogram. Wajib: hentikan & lepas semua animator/handler milik layout lama sebelum membangun yang baru, dan simpan state (§6.4) di objek yang hidup lebih lama dari view.
- **Gestur tepi** (§6.5): detektor gestur root mengabaikan sentuhan yang dimulai di inset `systemGestures`, dan tarik-bawah/geser-atas hanya dimulai dari pita hint. Uji dengan navigasi gestur LineageOS (bukan 3 tombol).
- **Layar yang berubah struktur** (B hero+daftar, F daftar→detail, Now Playing vertikal): susunannya berbeda, bukan sekadar ukuran. Kode lebih banyak, tetapi komponennya sama.
- **Pemilihan foto Frame per orientasi:** baca rasio foto (memperhitungkan orientasi EXIF) dan pisahkan dua antrean.
- **Kunci orientasi sementara saat tombol tahan ditekan**, lalu kembalikan ke mode pilihan F.

**Berisiko**
- **Kebocoran memori per rotasi.** Pohon view lama yang masih dipegang (listener, animator, handler) ikut menahan bitmap. Kebocoran kecil × puluhan rotasi = crash di soak test. Tambah uji: **putar HP 100× berturut-turut**, bandingkan `dumpsys meminfo` sebelum/sesudah; harus kembali ke baseline.
- **Bila activity tetap dibuat ulang** (mis. deklarasi konfigurasi terlewat), sesi mic, TTS, dan koneksi SDK bisa terputus di tengah percakapan. Perilaku SDK resmi terhadap pembuatan ulang activity belum diketahui (SDK tidak boleh diubah), jadi harus diuji di device: putar HP saat Listening & Speaking.
- **Sensor tidak stabil di dock miring** → layout bolak-balik. Mitigasi: kunci orientasi di F; uji di dock sebenarnya.
- **Alarm layar penuh tiba saat rotasi sedang berlangsung** (full-screen intent bersamaan dengan perubahan konfigurasi): uji khusus di device.
- **Jam alarm 120 sp** hampir selebar konten portrait. Lebar nyata font Inter di densitas device harus diukur; fallback 104 sp sudah ditetapkan (§6.2).

### 6.8 Tambahan langkah berikutnya

1. Operator meninjau §6, terutama komposisi A portrait (§6.2), usulan pengaturan **Orientasi** di F (§6.4), dan N8 (§6.6).
2. Grid & zona portrait (§6.1) dipindahkan ke OpenSpec bersama angka landscape, setelah `wm size/density` dicek.
3. Uji di device: keterbacaan portrait di 1 m & 2 m, gestur tepi dengan navigasi gestur, putar HP saat Listening/Speaking/alarm, dan uji memori 100× rotasi.
