# FEATURE-PROPOSAL — Asta Gadget vs Muse Charm

| | |
|---|---|
| **Status** | Diterima 4 Des 2026 dengan keputusan §7 terkunci di PRD.md |
| **Tanggal** | 4 Desember 2026 |
| **Dasar** | `PRD.md` (Fondasi → v1 Karakter → v2 Power), riset benchmark Muse Charm (`research_notes/muse-charm-feature-benchmark-20261203-1539/`), kemampuan runtime yang sudah terverifikasi di Pocophone F1 |
| **Catatan tata kelola** | Per CLAUDE.md, spec teknis hanya di `openspec/`. Bagian "Kelayakan" di bawah hanyalah penilaian *apakah mungkin* dan *pakai apa*, bukan desain. Fitur yang melampaui cakupan PRD ditandai ⚠️ dan butuh keputusan sebelum masuk OpenSpec. |

**Legenda.** Effort: **S** = kurang dari satu sesi kerja · **M** = 2–4 sesi · **L** = banyak sesi atau butuh riset/pengukuran dulu. Root: **Tidak** = jalan tanpa root (sesuai batasan keras PRD §8) · **Opsional** = lebih bagus dengan root, tapi ada jalur tanpa root · **Ya** = hanya jalan di HP ber-root (hanya boleh jadi bonus, bukan fitur inti). 🎨 = butuh aset visual → masuk daftar kebutuhan aset *setelah* design system (PRD §7), tidak boleh dikarang sebelumnya. ❓ = asumsi yang belum terverifikasi di device, harus dites dulu.

---

## 1. Ringkasan eksekutif

**Charm itu apa.** Charm ($299, US-only, 18+) adalah *remote saku* untuk agent cloud: layar 2 inci hampir seluruhnya dipakai avatar animasi, input utama suara, dan hal-hal lain (daftar percakapan, kamera, game, note-taker, settings) disembunyikan di swipe. Kekuatannya: karakter sebagai antarmuka, portabel, 5G sendiri, polesan hardware/desain kelas Meta, dan satu fitur yang paling dipuji reviewer — **notifikasi proaktif** (email penting, harga tiket turun, perubahan rencana). Kelemahannya yang konsisten di liputan: tidak bisa telepon, **tidak bisa memproses notifikasi HP**, nyaris tidak menambah apa pun dibanding app Muse gratis di HP/Apple Watch, butuh koneksi kuat, dan layar kecil yang redup di luar ruangan.

**Asta itu apa.** Bukan pesaing Charm di kategori yang sama. Charm adalah perangkat *bergerak*; Asta adalah **terminal meja yang selalu tercolok** — layar besar, daya tak terbatas, speaker dan mic yang tidak ikut kemana-mana, dan otak yang sama (Muse) dengan memori tentang pemilik. Karena itu kita tidak perlu menang di semua sisi; cukup menang di tempat Charm secara fisik tidak bisa.

**Menang telak (alasan struktural, bukan kosmetik):**
1. **Info ambient yang personal.** Charm memberi avatar + kartu tugas. Asta bisa memberi avatar + jam + agenda shift baito + jadwal kuliah + status tidur + cuaca + home tiles dalam layar 6" yang tidak perlu dimatikan. Kompetitor ambient (StandBy, Nest Hub, Echo Show) pintar tapi tidak punya otak yang *kenal* pemiliknya.
2. **Jembatan notifikasi HP.** Kelemahan terbesar Charm. Asta *adalah* sebuah HP Android, jadi bisa membaca notifikasi (LINE, kalender, bank, app shift) dan meneruskannya ke Muse sebagai konteks.
3. **Media & vision lokal.** Player native + antrean + subtitle, OCR + barcode **offline**. Charm tidak punya pemutar media sebagai fitur jual; vision-nya bergantung cloud.
4. **Ketahanan offline.** Aturan lokal (`automation.*`), TTS Indonesia (SherpaTTS) dan STT (WhisperIME) berjalan tanpa internet. Pelajaran Humane Pin: perangkat yang mati total saat cloud mati adalah perangkat yang mengecewakan.
5. **Bahasa Indonesia dan Jepang untuk pelajar bahasa Jepang.** Charm US-only dan tidak menjanjikan bahasa lain. Asta bisa dibentuk jadi partner belajar.
6. **Kontrol penuh atas HP lewat root (bonus).** Screenshot, input injection, kelola paket, watchdog. Tidak ada kompetitor yang menawarkan ini, tapi sengaja ditaruh sebagai *bonus* karena PRD mewajibkan inti tetap jalan tanpa root.
7. **Biaya & kebebasan.** Tanpa harga hardware baru, tanpa iklan (keluhan #1 Echo Show), tanpa langganan perangkat, bisa dikustomisasi sampai ke perintah.

**Charm tetap unggul (jujur):**
- **Portabilitas & konektivitas mandiri.** Saku/gelang/tas, 5G sendiri, baterai ±24 jam, IP54. Asta diam di meja dan bergantung Wi-Fi rumah. Tidak ada yang bisa kita lakukan soal ini.
- **Tombol sidik jari = langsung mendengar.** Satu sentuhan fisik, tanpa membuka apa pun. Asta harus pakai layar sentuh / tombol fisik HP / (nanti) wake word, yang lebih lambat atau lebih rawan salah.
- **Avatar yang dibuat dari prompt.** Charm menghasilkan karakter ter-rig penuh dari satu kalimat. Asta memakai aset yang dibuat operator dari character sheet (PRD K3/K4): hasilnya lebih personal dan konsisten, tapi **jumlah ekspresi dan animasinya dibatasi aset yang sempat dibuat**.
- **Mic array dan speaker khusus.** Mic Pocophone F1 bukan far-field dan speakernya mono; di ruangan berisik atau dari jarak jauh, penangkapan suara lebih lemah dari perangkat yang dirancang untuk itu.
- **Polesan, dukungan, dan integrasi kelas satu.** Charm didukung resmi Meta; Asta bergantung SDK pinned dan cloud di luar kendali kita (PRD §9).
- **Privasi by design di hardware.** Mic/kamera Charm hanya aktif saat diminta, dan ini bagian dari rancangan fisiknya. Asta mengandalkan disiplin perangkat lunak kita sendiri (lihat §6).

> **Satu kalimat:** Charm = Muse yang kamu *bawa*. Asta = Muse yang *tinggal bersamamu* — tahu jam tidurmu yang acak, jadwal shift-mu, dan bisa membaca layar HP-mu.

---

## 2. Tabel perbandingan Asta vs Charm

Asta = rencana setelah v2 (bukan keadaan hari ini). "Ya (cloud)" berarti butuh Muse cloud/internet.

| Aspek | Muse Charm | Asta (rencana) | Pemenang |
|---|---|---|---|
| Harga | $299 + paket seluler setelah 12 bulan (belum dipublikasikan) | HP cadangan yang sudah dimiliki; Muse mengikuti akun | **Asta** |
| Form factor / portabilitas | Puck 2" ±24 jam, IP54, lanyard | Terminal meja, selalu tercolok | **Charm** (beda kategori) |
| Layar | OLED 2", redup di sinar matahari | Pocophone F1 ±6.18" (spesifikasi publik), idle di dalam ruangan | **Asta** untuk info; Charm untuk dibawa |
| Konektivitas | 5G + Wi-Fi + BT, mandiri | Wi-Fi rumah (+ aturan lokal saat putus) | **Charm** |
| Avatar | Dibuat dari prompt, rigged otomatis; nama/suara/kepribadian/warna dari app | Karakter Asta tunggal dari character sheet; ekspresi terbatas aset | **Charm** (fleksibilitas), **Asta** (kepribadian & konsistensi) |
| Input suara | Sidik jari = langsung dengar; mode percakapan berkelanjutan | Sentuh/tombol → `voice.listen`; wake word masa depan | **Charm** |
| Bahasa Indonesia | Tidak dijanjikan (US-only) | TTS + STT Indonesia offline terverifikasi | **Asta** |
| Kualitas mic/speaker | Dirancang untuk fungsi ini | Mic/speaker bawaan HP lama | **Charm** |
| Proaktif | Proactive Insights (email, tiket, rencana) | Event lokal + event Muse, sadar jam tenang, sadar konteks pribadi | **Seri**, Asta unggul di konteks personal (jadwal tidur/shift) |
| Info ambient (jam, agenda, cuaca) | Minimal; avatar mendominasi | Jam + glance line + agenda + tile; Smart Stack kontekstual | **Asta** |
| Notifikasi HP | **Tidak bisa** | Jembatan notifikasi (allowlist) → Muse | **Asta** |
| Telepon/video | Tidak bisa | Tidak direncanakan di v1–v2 | Seri (sama-sama tidak) |
| Media (musik/video) | Tidak didokumentasikan sebagai fitur | Player native, antrean, subtitle, cast, Now Playing | **Asta** |
| Kamera/vision | 5 MP + 9 MP; hanya saat diminta | `camera.capture` + `vision.analyze` OCR/barcode offline | **Asta** (offline), **Charm** (kamera lebih bagus/portabel) |
| Smart home | Lewat skill Muse | `home.*` (Home Assistant) + `mqtt.publish` + tile | **Asta** |
| Catatan rapat | Note-taker bawaan, layar kuning perekaman | Catatan suara (`voice.listen` + `file.write` + ringkasan Muse) ❓ | **Charm** (matang) |
| Games | Fidget spinner, pinball, puzzle | Tidak direncanakan | **Charm** |
| Ketahanan offline | Butuh koneksi kuat | Aturan, TTS, STT, jam jalan tanpa cloud | **Asta** |
| Kustomisasi | Avatar/warna/suara/persona di app | Perintah custom, aturan, tema, layout — via kode | **Asta** (kedalaman), **Charm** (kemudahan) |
| Privasi mic/kamera | Aktif hanya saat diminta, dijaga hardware | Software saja; indikator + jam tenang + saklar mic | **Charm** |
| Baterai/panas | 24 jam, dirancang | Tercolok 24/7 → risiko panas & baterai kembung | **Charm** |
| Polesan & dukungan | Resmi Meta | Buatan sendiri; SDK pinned | **Charm** |
| Skor jujur | | | Asta menang di *konteks, ambient, offline, kontrol*; Charm menang di *portabilitas, kemudahan, polesan* |

---

## 3. Peta section / layar aplikasi (usulan)

**Prinsip.** (1) Karakter adalah antarmuka — default selalu kembali ke Avatar Home (meniru Charm, PRD v1). (2) Navigasi swipe 4 arah dari tengah, terinspirasi HA HUB dan tileview SDK, supaya tidak ada menu bertingkat di layar yang ditatap dari jauh. (3) Setiap layar punya *hero* satu hal terpenting, bukan dashboard padat (pelajaran Divoom: data padat di layar kecil tidak terbaca). (4) Gelap, jarang bergerak, hemat daya (PRD §3). (5) Orientasi (portrait/landscape) diputuskan oleh design system — usulan ini netral.

```
                    ↓ tarik dari atas
              ┌──────────────────────┐
              │  Inbox & Percakapan  │  (B)
              └──────────────────────┘
 ┌──────────┐ ┌──────────────────────┐ ┌──────────────┐
 │ Hari Ini │ │    AVATAR HOME (A)   │ │ Rumah & Media│
 │   (C)    │←│  Asta + jam + glance │→│     (D)      │
 └──────────┘ └──────────────────────┘ └──────────────┘
              ┌──────────────────────┐
              │   Alat (Tools) (E)   │  ↑ swipe dari bawah
              └──────────────────────┘
        Pengaturan (F): long-press avatar / ikon kecil
```

| Kode | Layar | Isi | Alasan | Tier |
|---|---|---|---|---|
| **A** | **Avatar Home (idle)** | Asta tengah layar; jam kecil + **glance line** satu baris di bawahnya (acara berikutnya / shift / timer aktif); lencana amplop bila ada Inbox; transisi state: boot, idle, listening, thinking, speaking, error, sleep. Sentuh = bicara. | Inti PRD v1 dan inti identitas Charm. Glance line menutup celah Charm (avatar saja, tanpa info). | v1 |
| **A′** | **Mode Malam** | Avatar redup/menyusut, jam merah-redup, pixel shift anti burn-in, jam tenang aktif, layar nyaris hitam; bangun bila disentuh atau ada alarm. | Dock 24/7 di kamar tidur pemilik dengan jadwal tidur acak; StandBy Night Mode dan HA night screensaver adalah pola terbukti. | v1 |
| **A″** | **Frame / Screensaver** | Setelah N menit idle: slideshow foto/arsip (`media.cache`), jam kecil di sudut; sentuh = kembali ke avatar. Tanpa iklan, selamanya. | Foto frame adalah fitur "killer" Nest Hub; Echo Show dibenci karena iklan. Opsional, bergantung kebutuhan aset/foto. | v2 |
| **B** | **Inbox & Percakapan** (swipe dari atas) | Daftar kartu proaktif yang belum dibaca (tiket, tagihan, pengingat, event Muse) + riwayat percakapan terakhir; tiap kartu bisa diketuk / ditutup / "tanya Asta soal ini". | Mengubah proaktif jadi *terlihat* alih-alih hanya diucapkan. Charm: "Proactive Insights" + daftar percakapan. Riwayat percakapan ❓ perlu dicek apakah tersedia di runtime Android. | v2 |
| **C** | **Hari Ini** (swipe kiri) | Agenda hari ini (kuliah, shift baito, janji), timer/alarm aktif, to-do, satu "kartu terpenting sekarang". Susunan berubah menurut konteks (pagi: briefing; malam: wind-down). | Smart Stack StandBy + agenda page Muse Echo + "hero tile" HA. Isi dari Muse (jadwal, kesehatan, keuangan). | v2 |
| **D** | **Rumah & Media** (swipe kanan) | Atas: chip "yang perlu perhatian" (pintu, listrik, suhu) + tile ringkas Home Assistant. Bawah/pop-up: **Now Playing** (cover, kontrol, subtitle/lirik) yang muncul otomatis saat media diputar dan kembali ke avatar saat selesai. | Pola HA HUB (auto media pop-up, tile zero-latency) dan fitur yang paling disukai di Echo/Nest. Bergantung `home.*` + player native. | v2 |
| **E** | **Alat** (swipe dari bawah) | Maksimal 4–6 tombol besar: Quick Actions (permintaan preset ke Muse), Lens (kamera/OCR), Catatan, Timer, Rumah. | Batas 4 tombol dari Muse Echo; tombol besar karena dilihat dari jauh. Menggantikan "bottom bar" Charm. | v2 |
| **F** | **Pengaturan** (long-press avatar / ikon pojok) | Asta (nama, tema), Tampilan (kecerahan, FPS, mode malam, jam tenang), Suara (volume, mode dengar), Privasi (saklar mic/kamera, allowlist notifikasi), **Kesehatan Gadget** (suhu, baterai, koneksi, uptime dari `device.health`), Penggunaan. | Charm punya Connectivity/Display/Usage. "Kesehatan Gadget" menjawab risiko panas/baterai kita sendiri. | v1 (dasar), v2 (lengkap) |
| **O** | **Overlay sementara** | Listening (gelombang mengikuti volume), Thinking (ring progres), Speaking (caption), Kartu (`screen.show`), Alarm/Timer, Konfirmasi (disetujui/ditolak untuk aksi sensitif), Offline. Selalu menutup sendiri lalu kembali ke A. | Charm: avatar bereaksi pada tugas. Kai: "fast brain/slow brain" — respons cepat dulu, hasil panjang menyusul. | v1 (listening/speaking), v2 (lainnya) |

---

## 4. Daftar fitur ter-tier

Format tiap fitur: **deskripsi** · **nilai buat pemilik** · **melampaui/menambal** · **kelayakan** · **effort**.

### 4.1 v1 Karakter

> Cakupan resmi PRD: layar idle hidup, nama & tema custom, anti burn-in. Item bertanda ⚠️ memperluas sedikit cakupan itu dan perlu keputusan Asta.

**V1-1. Avatar Asta dengan state machine**
- *Deskripsi:* Asta tampil di tengah layar dengan state minimal idle, listening, speaking (PRD), diperluas ke thinking, error, sleep, dan boot sesuai kosakata SDK (F1–F7). Transisi mulus, ekspresi sesuai character sheet K4.
- *Nilai:* Perangkat terasa "ada isinya", bukan layar jam.
- *Melampaui:* Charm membuat avatar dari prompt tapi generik; Asta adalah karakter milik pemilik (Black Bulls, headband banteng). Friend terkenal dengan personality yang menyebalkan — Asta dikendalikan Muse yang memang kita kenal.
- *Kelayakan:* Kotlin shell (View/Compose/Canvas) + event state dari runtime (`speech.say`, `voice.listen`). Root: **Tidak**. 🎨
- *Effort:* **L** (animasi + aset + soak 60 menit stabil).

**V1-2. Perilaku idle yang hidup**
- *Deskripsi:* Berkedip, bernapas, melirik, menguap, meregang, tertidur bila lama tidak dipakai. Dibatasi anggaran FPS dan hanya menggambar ulang bagian yang berubah.
- *Nilai:* Terasa hidup tanpa mengganggu; aman untuk 24/7.
- *Melampaui:* Menyamai SPOT/Kai/Charm, tapi dengan anggaran panas yang kita ukur sendiri (risiko PRD §9).
- *Kelayakan:* Shell Kotlin; pengukuran lewat `dumpsys meminfo` dan `device.health`. Root: **Tidak**. 🎨
- *Effort:* **M**.

**V1-3. Jam + glance line**
- *Deskripsi:* Jam kecil dan satu baris teks di bawah avatar (acara berikutnya, shift, timer aktif). Teks diisi Muse lewat `screen.show`/event lokal.
- *Nilai:* Gadget langsung berguna tanpa bicara; menjawab "jam berapa shift-ku".
- *Melampaui:* Charm nyaris tanpa info ambient; ini ide dari `glance.set` di Muse Echo.
- *Kelayakan:* Shell + `screen.show`; sumber isi dari Muse (kalender). Root: **Tidak**.
- *Effort:* **S**.

**V1-4. Mode Malam & anti burn-in** (PRD)
- *Deskripsi:* Redup otomatis menurut sensor cahaya atau jam; warna jam jadi merah-redup; avatar bergeser beberapa piksel secara berkala; layar hampir gelap saat jam tidur.
- *Nilai:* Tidak menyilaukan di kamar, mengurangi panas, melindungi panel.
- *Melampaui:* Pola StandBy Night Mode + HA pixel shift. Kelemahan kiosk HA (tablet panas/baterai) kita atasi sejak awal.
- *Kelayakan:* `sensors.read` (cahaya ambient), shell Kotlin untuk brightness/overlay. Root: **Tidak** (root hanya untuk kontrol brightness lebih rendah dari batas bawaan — opsional).
- *Effort:* **M**.

**V1-5. Reaksi fisik**
- *Deskripsi:* Asta bereaksi terhadap dunia nyata: kaget kecil saat kabel dicolok, jungkir balik saat HP dibalik/digoyang, menengok saat disentuh.
- *Nilai:* Detail yang membuat orang tersenyum; mengisi "personality quirk" Charm.
- *Melampaui:* Menyamai Charm (tumble/charge-surprise), memanfaatkan sensor gerak HP.
- *Kelayakan:* `sensors.read` (gerak, baterai/charging). Root: **Tidak**. 🎨
- *Effort:* **S–M**.

**V1-6. Caption & kartu bertema**
- *Deskripsi:* Teks yang diucapkan Asta tampil sebagai caption; kartu `screen.show` (judul, isi, tombol) memakai tema dan font design system, bukan tampilan generik.
- *Nilai:* Terbaca dari jauh, tetap bisa dibaca bila suara tidak dinyalakan.
- *Melampaui:* SDK default memakai caption saja; kita menambah bahasa visual yang konsisten dan tidak ada string "Muse" generik tersisa (PRD v1).
- *Kelayakan:* `screen.show`, `speech.say`, tema di shell. Root: **Tidak**.
- *Effort:* **M**.

**V1-7. Nama & tema custom + Pengaturan dasar**
- *Deskripsi:* Nama "Asta", palet warna, mode terang/gelap, jam tenang, kecerahan, volume. Satu layar Pengaturan yang rapi, termasuk ringkasan "Kesehatan Gadget".
- *Nilai:* Gadget terasa milik sendiri; pemilik bisa menyetel jam tenang tanpa menyentuh kode.
- *Melampaui:* Charm membatasi ke opsi app Meta; kita bisa menambah opsi apa pun.
- *Kelayakan:* Shell Kotlin + `device.health`. Root: **Tidak**.
- *Effort:* **M**.

**V1-8. Jam Tenang (quiet hours) sebagai fondasi** ⚠️
- *Deskripsi:* Aturan global "jangan bersuara/menyala" yang bisa diatur manual dan, lebih baik lagi, mengikuti jadwal tidur nyata pemilik yang disampaikan Muse.
- *Nilai:* Pemilik kerja malam dan jadwal tidurnya tidak teratur; gadget yang bersuara pada saat salah adalah gadget yang dimatikan.
- *Melampaui:* Charm/Echo memakai jadwal tetap; di sini jam tenang bisa dinamis. PRD v2 sudah menyebut jam tidur; jadi fondasinya harus ada sejak v1.
- *Kelayakan:* `automation.*` + `events.*` + preferensi di shell. Root: **Tidak**.
- *Effort:* **S**.

### 4.2 v2 Power

**V2-1. Paket perintah custom (≥5)** (PRD)
- *Deskripsi:* Perintah baru yang bisa dipanggil Muse, dibuat di overlay Python (mis. `asta.mood`, `asta.glance.set`, `asta.timer`, `asta.note`, `asta.frame`). Daftar akhir ditetapkan Asta/pemilik (PRD §10).
- *Nilai:* Muse mengendalikan layar dan perilaku gadget dengan bahasa yang kita rancang.
- *Melampaui:* Charm adalah kotak hitam; Muse Echo membuktikan perintah seperti `glance.set`, `quick_actions.set`, `timer.set` memang yang dibutuhkan orang.
- *Kelayakan:* Overlay Python `app/src/main/python/androidtv/`, mengikuti 36 command runtime. Root: **Tidak**.
- *Effort:* **M**.

**V2-2. Mesin Proaktif (Proactive Engine)** (PRD)
- *Deskripsi:* Gadget bereaksi tanpa diminta: aturan lokal (`automation.put` dengan event/interval/cooldown) dan event ke/dari Muse (`events.emit`). Tiap pemicu melewati penjaga: jam tenang, cooldown, prioritas.
- *Nilai:* Inilah fitur yang paling dipuji dari Charm, tapi dengan konteks yang jauh lebih personal (tidur, gym, keuangan, jadwal).
- *Melampaui:* Charm proaktif soal email/tiket; Asta proaktif soal *hidup pemilik*. Pelajaran Friend: proaktif tanpa konteks = menyebalkan, jadi semuanya lewat penjaga frekuensi.
- *Kelayakan:* `automation.put/list/run/delete`, `events.emit/list`, `screen.show`, `speech.say`. Root: **Tidak**.
- *Effort:* **L**.

**V2-3. Loop suara bahasa Indonesia** (PRD)
- *Deskripsi:* Sentuh → `voice.listen` (WhisperIME) → Muse → `speech.say` (SherpaTTS `id_ID`), dengan animasi listening/thinking/speaking. Target ≥9/10 sukses di ruangan tenang; latensi diukur lebih dulu (PRD §10).
- *Nilai:* Bicara natural dalam bahasa sehari-hari, tanpa mengetik.
- *Melampaui:* Menambal keluhan lag R1/Friend dengan jalur lokal yang bisa diukur; jalan walau jaringan jelek untuk bagian STT/TTS.
- *Kelayakan:* `voice.listen`, `speech.say`, STT/TTS offline sudah terverifikasi. Root: **Tidak**. Catatan: latensi di Snapdragon 845 belum diukur (risiko PRD).
- *Effort:* **L** (kualitas + latensi + soak).

**V2-4. Briefing Pagi Adaptif**
- *Deskripsi:* Bukan "jam 7 pagi", tapi "begitu kamu benar-benar bangun": Asta mendeteksi aktivitas (sentuh, sensor, atau sinyal dari Muse/Fitbit) lalu menampilkan dan mengucapkan ringkasan: cuaca di tempat tinggal, jadwal kuliah dan shift, tagihan terdekat, target gym.
- *Nilai:* Cocok dengan jadwal tidur yang tidak teratur dan kerja malam.
- *Melampaui:* Briefing Charm/Nest berbasis jam tetap atau permintaan manual.
- *Kelayakan:* `events.emit` dari Muse (pemicu), `screen.show`, `speech.say`, `sensors.read` (gerak). Root: **Tidak**.
- *Effort:* **M**.

**V2-5. Penjaga Tidur & Wind-Down**
- *Deskripsi:* Mendekati waktu tidur yang diinginkan (dihitung Muse dari data Fitbit dan jadwal baito), Asta meredupkan layar, menurunkan volume, menawarkan "waktunya tidur?" dan menyiapkan alarm. Pagi hari menampilkan ringkasan tidur.
- *Nilai:* Target naik massa otot butuh tidur; ini tombol yang membantu tanpa menggurui.
- *Melampaui:* Nest Hub Sleep Sensing butuh radar dan Fitbit Premium; kita memakai data yang sudah dimiliki Muse.
- *Kelayakan:* `events.emit`, `automation`, `screen.show`, `sensors.read`. Root: **Tidak**.
- *Effort:* **M**.

**V2-6. Timer, Alarm, Pomodoro di layar**
- *Deskripsi:* Hitung mundur di layar, bunyi + label terucap ("timer ayam goreng selesai"), Pomodoro untuk belajar bahasa Jepang.
- *Nilai:* Fungsi dasar yang paling sering dipakai di smart display.
- *Melampaui:* Charm tidak punya timer terdokumentasi sebagai fitur; ini kebutuhan sehari-hari.
- *Kelayakan:* `automation.put` (interval), `speech.say`, `screen.show`, alarm audio via `media.play`. Root: **Tidak**.
- *Effort:* **S–M**.

**V2-7. Jembatan Notifikasi (Notification Bridge)**
- *Deskripsi:* Asta membaca notifikasi yang masuk ke HP (LINE, kalender, bank, app shift) dan hanya meneruskan yang ada di allowlist ke Muse sebagai konteks atau Inbox. Tidak ada yang tersimpan di luar yang diizinkan.
- *Nilai:* Muse jadi tahu "ada pesan dari manajer baito" tanpa pemilik membuka HP.
- *Melampaui:* **Kelemahan terbesar Charm** (tidak bisa memproses notifikasi HP). Ini keunggulan yang tidak bisa disalin oleh perangkat bukan-Android.
- *Kelayakan:* Jalur utama: `NotificationListenerService` di shell Kotlin (izin dari pengguna; Root: **Tidak** ❓ perlu dites di LineageOS). Jalur bonus: baca via root. Teruskan lewat `events.emit`.
- *Effort:* **M**. Privasi: lihat §6.

**V2-8. Vision Lens (OCR + barcode, offline)**
- *Deskripsi:* Arahkan kamera ke label, struk, buku, kemasan; Asta membaca teks, memindai barcode, lalu mengucapkan atau meneruskan hasilnya ke Muse. Cocok untuk teks Jepang di kemasan, surat, menu.
- *Nilai:* Hidup di Jepang → banyak teks yang tidak terbaca; belanja dan surat jadi mudah.
- *Melampaui:* Charm memakai kamera hanya saat diminta dan bergantung cloud; OCR/barcode kita berjalan lokal.
- *Kelayakan:* `camera.capture` + `vision.analyze`; terjemahan/penjelasan oleh Muse. Root: **Tidak**. ❓ Dukungan OCR aksara Jepang (kanji/kana) harus dites.
- *Effort:* **M**.

**V2-9. Gym Companion**
- *Deskripsi:* Catat set/repetisi/berat dengan suara, hitung mundur istirahat, foto makanan untuk dikirim ke Muse, tampilkan progres mingguan dan streak. Asta bereaksi pada pencapaian.
- *Nilai:* Sasaran naik berat dan massa otot, tanpa menyentuh HP berkeringat.
- *Melampaui:* Charm/Echo tidak punya mode olahraga; ini mengubah gadget menjadi "pelatih meja".
- *Kelayakan:* `voice.listen`, `speech.say`, `automation` (timer), `camera.capture`, `file.write`. Root: **Tidak**. 🎨
- *Effort:* **M–L**.

**V2-10. Now Playing & Sudut K-pop**
- *Deskripsi:* Saat media diputar, kartu pop-up (cover, kontrol, subtitle/lirik) muncul lalu hilang saat selesai. Menyediakan rak khusus BABYMONSTER: klip, hitung mundur comeback, lagu favorit di-cache.
- *Nilai:* Hiburan personal; mengubah gadget menjadi pojok fandom.
- *Melampaui:* Charm tidak menyebut media; Echo/Nest unggul di sini dan kita menirunya tanpa iklan.
- *Kelayakan:* `media.play/control/cache` (antrean + subtitle), `cast`/`tv.cast` bila perlu. Root: **Tidak**. 🎨
- *Effort:* **M**.

**V2-11. Rumah: tile & "yang perlu perhatian"**
- *Deskripsi:* Beberapa tile besar dari Home Assistant (lampu, suhu, pintu) dan chip peringatan. Satu aksi sentuh, nol latensi terasa.
- *Nilai:* Kontrol rumah dari meja tanpa membuka app; juga cara memicu aturan lokal.
- *Melampaui:* Pola HA HUB; menambal beban YAML dan WebView yang lambat dengan UI native.
- *Kelayakan:* `home.call/states/status`, `mqtt.publish/status`. Root: **Tidak**. Bergantung instalasi HA milik pemilik ❓.
- *Effort:* **M**.

**V2-12. Quick Actions (≤4 tombol)**
- *Deskripsi:* Tombol preset yang mengirim permintaan ke Muse: "catat pengeluaran", "mulai gym", "briefing sekarang", "mode tidur".
- *Nilai:* Pintasan satu sentuhan untuk hal yang sering dilakukan.
- *Melampaui:* Menyamai Muse Echo; Charm menyembunyikan semuanya di bicara.
- *Kelayakan:* `screen.show` (tombol) + `events.emit`/perintah Muse. Root: **Tidak**.
- *Effort:* **S**.

**V2-13. Mode Mandiri (offline-resilient)**
- *Deskripsi:* Bila cloud/Wi-Fi putus, Asta tidak mati: jam, alarm, timer, aturan lokal, TTS, dan STT tetap jalan; avatar menunjukkan status "offline" yang tenang, lalu menyinkronkan lagi saat tersambung.
- *Nilai:* Kepercayaan: gadget yang selalu tercolok tidak boleh menjadi batu saat internet apartemen bermasalah.
- *Melampaui:* Humane Pin mati total saat cloud mati; Charm menurun di koneksi lemah.
- *Kelayakan:* `automation.*` lokal, `speech.say`, `sensors.read`, status dari `device.status`. Root: **Tidak**.
- *Effort:* **M**.

**V2-14. Penjaga Gadget (watchdog & kesehatan)**
- *Deskripsi:* Memantau suhu, baterai, memori, dan koneksi; menurunkan FPS atau meredupkan bila panas; memberi tahu bila ada yang tidak beres. **Bonus root:** membatasi pengisian (mis. berhenti di 80%) dan restart app bila macet.
- *Nilai:* Menjawab risiko terbesar proyek (panas, baterai kembung, app mati diam-diam).
- *Melampaui:* Menambal masalah klasik tablet 24/7 (HA wall panel).
- *Kelayakan:* `device.health/status`, `sensors.read`. Root: **Opsional** (tanpa root: peringatan + steker pintar via `home.call` untuk memutus daya; dengan root: kontrol sysfs pengisian ❓ bergantung kernel beryllium).
- *Effort:* **M**.

**V2-15. Catatan Suara**
- *Deskripsi:* Rekam ucapan panjang, simpan sebagai catatan, minta Muse meringkas dan mengambil to-do. Berguna untuk kuliah atau "otak kedua".
- *Nilai:* Menangkap ide tanpa membuka app.
- *Melampaui:* Menyamai note-taker Charm; milik kita tidak merekam diam-diam.
- *Kelayakan:* `voice.listen` (❓ batas durasi push-to-talk belum diukur), `file.write`, ringkasan Muse. Root: **Tidak**.
- *Effort:* **M**.

**V2-16. Frame / Screensaver tanpa iklan**
- *Deskripsi:* Setelah idle, slideshow foto atau kartu berseni dengan jam kecil; Asta muncul sesekali.
- *Nilai:* Layar tetap indah tanpa menjadi lampu sorot di kamar.
- *Melampaui:* Echo Show dibenci karena iklan di photo frame; Nixplay menaikkan harga penyimpanan. Punya kita lokal dan gratis.
- *Kelayakan:* `media.cache`, `file.read/write`, shell Kotlin. Root: **Tidak**. 🎨
- *Effort:* **S–M**.

### 4.3 Masa Depan

**F-1. Mode Sensei (partner belajar bahasa Jepang)**
- *Deskripsi:* Latihan percakapan Jepang dengan Asta, caption dengan furigana, koreksi pelafalan, kartu kosakata dari hasil OCR Lens, dan sesi "tanya apa saja soal kata ini".
- *Nilai:* Pemilik adalah pelajar bahasa Jepang di Jepang; ini fitur yang membuat gadget benar-benar berguna sehari-hari.
- *Melampaui:* Tidak ada pesaing di daftar riset yang menargetkan ini; Charm US-only.
- *Kelayakan:* `voice.listen` (butuh model STT Jepang ❓), `speech.say` (butuh voice TTS Jepang ❓), `vision.analyze`, `file.write`. Root: **Tidak**.
- *Effort:* **L**.

**F-2. Wake word lokal ("Hei Asta")**
- *Deskripsi:* Mendengar kata pemicu tanpa menyentuh layar.
- *Nilai:* Menutup celah sidik jari Charm saat tangan penuh.
- *Melampaui:* Charm/Echo punya; di SDK resmi wake word *mati secara default* karena baterai — di sini baterai bukan masalah karena tercolok.
- *Kelayakan:* ❓ Android 15 membatasi akses mic di background (perlu foreground service bertipe mikrofon); detektor lokal tambahan di shell. Root: **Opsional** (bisa membantu melewati batasan). Risiko privasi tinggi (§6).
- *Effort:* **L**.

**F-3. Tangan Muse (kontrol aplikasi lain, via root)**
- *Deskripsi:* Dengan persetujuan di layar, Muse bisa mengoperasikan app lain di HP (buka app shift, kirim pesan LINE, ambil screenshot "lihat apa yang ada di layar") memakai shell root.
- *Nilai:* Banyak layanan Jepang tidak punya API; ini jalan pintas ke sana.
- *Melampaui:* Rabbit R1 gagal karena integrasi tidak andal; kita memakai HP sungguhan. Tidak ada kompetitor yang bisa ini.
- *Kelayakan:* `system.run` (trusted developer mode) + input injection/screenshot. Root: **Ya** — hanya sebagai bonus. Wajib ada layar konfirmasi dan log.
- *Effort:* **L**. Risiko: tinggi (§6).

**F-4. Kehadiran (presence) → bangun layar**
- *Deskripsi:* Layar menyala bila pemilik mendekat; padam bila kamar kosong.
- *Nilai:* Menghemat daya, mengurangi panas dan cahaya di malam hari.
- *Melampaui:* Nest Hub memakai radar; WallPanel memakai kamera. Kita bisa memakai sensor proksimitas/gerak dulu, kamera hanya bila diizinkan.
- *Kelayakan:* `sensors.read`; versi kamera `camera.capture` + `vision.analyze` ❓ (privasi). Root: **Tidak**.
- *Effort:* **M**.

**F-5. Mood Asta terhubung ke kebiasaan**
- *Deskripsi:* Ekspresi dan sapaan Asta mengikuti kondisi hidup: bangga saat streak gym, khawatir saat tidur kurang, senang saat comeback BABYMONSTER.
- *Nilai:* Menjadikan gadget "tamagotchi" yang benar-benar tentang pemilik.
- *Melampaui:* Charm cuma bereaksi pada tugas; di sini bereaksi pada hidup.
- *Kelayakan:* `events.emit` dari Muse → state avatar. Root: **Tidak**. 🎨 ❓ bentuk event harus dirancang di OpenSpec.
- *Effort:* **M**.

**F-6. Kartu Generatif (Generative Cards)**
- *Deskripsi:* Muse menyusun tata letak kartu baru sesuai kebutuhan saat itu (mis. rencana moving-house, daftar belanja), bukan template tetap.
- *Nilai:* Layar menyesuaikan diri, bukan sebaliknya.
- *Melampaui:* SDK ESP32 punya WebAssembly app (`MUSE_APPS`) tapi khusus board; versi kita memakai `screen.show` dan UI native.
- *Kelayakan:* `screen.show` + skema kartu yang diperluas di shell. Root: **Tidak**. ❓ perlu desain skema.
- *Effort:* **L**.

**F-7. Keuangan & Langganan di layar**
- *Deskripsi:* Kartu tagihan/langganan yang akan jatuh tempo, sisa anggaran bulan ini (yen), pengingat sebelum perpanjangan.
- *Nilai:* Mahasiswa dengan penghasilan baito butuh pengingat yang jinak.
- *Melampaui:* Charm menawarkan belanja; Muse milik pemilik sudah punya data keuangan — kita hanya menampilkannya dengan baik.
- *Kelayakan:* `events.emit` dari Muse + `screen.show`. Root: **Tidak**. Privasi: layar terlihat tamu (§6).
- *Effort:* **S–M**.

**F-8. Layar tamu & QR Wi-Fi**
- *Deskripsi:* Mode "tamu" yang menyembunyikan konten pribadi dan menampilkan QR Wi-Fi.
- *Nilai:* Layar selalu menyala di kamar; teman datang tak perlu melihat semuanya.
- *Melampaui:* Pola HA HUB.
- *Kelayakan:* Shell Kotlin. Root: **Tidak**.
- *Effort:* **S**.

**F-9. Telepon/video-call ke Asta**
- *Deskripsi:* Panggilan video dari/ke gadget lewat Muse.
- *Nilai:* Kamera + layar besar di rumah.
- *Melampaui:* Charm tidak bisa telepon/video sama sekali.
- *Kelayakan:* ❓ SDK Linux punya jalur video-call; belum jelas ada di runtime Android. Root: **Tidak**.
- *Effort:* **L** (belum layak sebelum diverifikasi).

**F-10. Satelit kedua / multi-device**
- *Deskripsi:* HP kedua (A/B tester atau ruang lain) sebagai satelit.
- *Nilai:* Tidak diperlukan sampai satu unit stabil.
- *Melampaui:* Divoom/PhoneBox memakai banyak layar.
- *Kelayakan:* Di luar non-goals PRD saat ini (satu device). Tunda.
- *Effort:* **L**.

---

## 5. Top 10 fitur paling keren/powerful (penilaian saya)

| # | Fitur | Mengapa |
|---|---|---|
| 1 | **Avatar Asta yang hidup (V1-1/V1-2)** | Ini yang membuat gadget terasa seperti *seseorang*, dan satu-satunya hal yang tidak bisa dibeli dari perangkat lain. Pondasi semua yang lain. |
| 2 | **Mesin Proaktif (V2-2)** | Fitur yang paling dipuji dari Charm, tapi di sini dibumbui konteks hidup pemilik. Kunci agar gadget "berinisiatif", bukan sekadar menunggu. |
| 3 | **Jembatan Notifikasi (V2-7)** | Menutup kelemahan terbesar Charm dan hanya mungkin karena Asta adalah HP Android. Keunggulan struktural. |
| 4 | **Loop suara bahasa Indonesia (V2-3)** | Bicara natural dalam bahasa sehari-hari, TTS/STT offline sudah terbukti. Tanpa ini, semua yang lain terasa seperti layar pintar biasa. |
| 5 | **Mode Sensei (F-1)** | Paling personal untuk pelajar bahasa Jepang di Jepang. Tidak ada pesaing yang menyasar ini. (Masih Masa Depan karena butuh STT/TTS Jepang.) |
| 6 | **Vision Lens offline (V2-8)** | Membaca dunia nyata Jepang (label, surat, menu) tanpa cloud; sangat praktis tiap hari. |
| 7 | **Briefing Pagi Adaptif + Penjaga Tidur (V2-4/V2-5)** | Menjawab pola hidup yang tidak teratur dan kerja malam — hal yang tidak terpikirkan perangkat berbasis jam tetap. |
| 8 | **Tangan Muse via root (F-3)** | Paling "wow" dan paling berisiko: Muse mengoperasikan app lain. Di urutan 8 karena risikonya tinggi dan hanya bonus. |
| 9 | **Mode Mandiri / offline-resilient (V2-13)** | Tidak glamor, tapi inilah yang membedakan gadget yang dipercaya dari gadget yang cuma demo. Pelajaran Humane. |
| 10 | **Gym Companion (V2-9)** | Terhubung ke tujuan nyata pemilik (naik berat & massa otot); mengubah gadget menjadi pelatih meja. |

Nyaris masuk: Now Playing + Sudut K-pop (V2-10) dan Jam + glance line (V1-3) — murah, berdampak, tapi tidak se-unik sepuluh di atas.

**Urutan kerja yang saya sarankan:** V1-1/V1-2 → V1-3/V1-4/V1-8 → V2-3 → V2-2 → V2-7 → V2-4/V2-5 → V2-13/V2-14 → sisanya. Alasannya: avatar dan jam tenang harus ada sebelum suara dan proaktif, dan penjaga gadget harus ada sebelum soak 24 jam.

---

## 6. Risiko & batas jujur

**Baterai & panas (paling serius).** Pocophone F1 yang tercolok 24/7 dengan animasi dan layar menyala berisiko panas dan baterai kembung — masalah yang juga ditemui di tablet HA wall panel dan HP bekas sebagai asisten. Mitigasi: batas FPS, redup malam, pantau suhu (`device.health`), dan **batas pengisian** — tanpa root lewat steker pintar yang dikendalikan `home.call`; dengan root lewat kontrol pengisian ❓ (bergantung kernel beryllium). Estimasi jujur: sebelum soak 24 jam lulus dengan data suhu nyata, jangan dianggap aman.

**Privasi mic & kamera.** Charm merancang mic/kamera hanya aktif saat diminta, dan ini sebagian dijaga hardware. Di Asta kita hanya punya disiplin perangkat lunak.
- Aturan usulan: mic hanya aktif saat `voice.listen` dipanggil; kamera hanya saat `camera.capture` dipanggil; **indikator layar jelas** saat keduanya aktif; saklar "mic mati" di Pengaturan yang benar-benar menolak panggilan.
- Wake word (F-2) dan presence kamera (F-4) mengubah profil risiko menjadi "mendengar terus"; keduanya opt-in, ditunda, dan butuh keputusan eksplisit.
- Jembatan notifikasi (V2-7) membaca konten pribadi: **allowlist per app**, tanpa menyimpan lokal lebih lama dari perlu, dan tidak meneruskan konten sensitif (OTP, bank) kecuali diizinkan.
- Layar yang menyala di kamar akan terlihat tamu: perlu mode tamu (F-8) sebelum menampilkan keuangan/pesan.
- Perhatian: bila ada orang lain di rumah, perangkat yang bisa merekam harus jelas terlihat aktif.

**Batas SDK dan platform.**
- SDK `vendor/muse-gadget-sdk` terkunci dan bergantung cloud Meta di luar kendali kita. Pairing tidak boleh dilanggar; perubahan hanya di shell/overlay.
- Perilaku command (`link.register`/`link.invoke`) adalah API yang tidak sepenuhnya terdokumentasi menurut riset ("not a documented API yet"); bisa berubah.
- Peta layar yang bergantung data dari Muse (riwayat percakapan, event) hanya bisa dibangun bila runtime Android menyediakannya ❓.
- Voice default di SDK adalah push-to-talk, bukan wake word; semua jalur "tanpa sentuh" adalah kerja tambahan.
- Pemakaian Muse (kuota gratis mingguan) ikut terpakai oleh proaktif; terlalu cerewet berarti kuota cepat habis (pain point Charm).

**Batas Android 15 / LineageOS.** Pembatasan background (foreground service bertipe mikrofon/kamera, battery optimization) bisa mematikan layanan atau menghambat mic/kamera saat app tidak terlihat ❓. Perlu pengecualian baterai di setup dan uji soak (PRD §9). Semua fitur yang bergantung ini harus dites di device sebelum dijanjikan.

**Root.** Boleh jadi bonus, **bukan fondasi** (PRD §8): fitur inti harus tetap jalan tanpa root, jadi F-3 dan sebagian V2-14 harus gagal dengan anggun (menyembunyikan diri) bila root tidak tersedia. `system.run` hanya aktif dalam trusted developer mode; menjalankan shell root dari Muse berarti kesalahan Muse bisa menjadi kesalahan di HP. Setiap aksi sensitif butuh layar konfirmasi dan log.

**Aset visual.** Banyak fitur (🎨) bergantung aset buatan operator yang konsisten dengan character sheet K4. Jumlah ekspresi dan animasi yang bisa kita tampilkan dibatasi aset yang sudah dibuat, dan tidak ada aset sementara yang boleh dikarang (PRD §7).

**Batas jujur soal benchmark.** Beberapa klaim Charm masih konflik atau belum terverifikasi (spesifikasi kamera di liputan awal vs peluncuran, tanggal toko, halaman resmi tidak dibuka langsung, tidak ada bukti soal media/notifikasi/kesehatan di Charm — diperlakukan *tidak ada*, bukan *terbukti tidak ada*). Perbandingan di §2 adalah penilaian berdasarkan liputan per 4 Desember 2026.

**Keterbatasan HP.** Mic/speaker bukan far-field; Snapdragon 845 dengan Whisper lokal belum diukur latensinya; LCD punya risiko burn-in lebih kecil dari OLED tapi tetap bercahaya di kamar gelap, sehingga mode malam bukan opsional.

---

## 7. Keputusan yang dibutuhkan dari Asta

Semua terjawab 4 Des 2026; terkunci di `PRD.md` §4 (K6–K10).

1. **TERJAWAB** — Item ⚠️ (V1-8 Jam Tenang, glance line V1-3, Pengaturan dasar V1-7) **masuk cakupan v1** (PRD K6).
2. **TERJAWAB** — Lima perintah custom pertama: `glance.set`, `timer`, `note`, `quick_actions`, `mood`. Tiga event proaktif pertama: briefing pagi adaptif, wind-down tidur, **pengingat tagihan & langganan** (menggantikan usulan "notifikasi penting dari jembatan notifikasi"). Event "notifikasi penting" menjadi event **keempat**, setelah V2-7 terbukti di device (PRD K7).
3. **TERJAWAB** — Orientasi layar dock: **landscape** sebagai orientasi utama (PRD K8).
4. **TERJAWAB** — Prinsip privasi §6 **disetujui**: mic/kamera hanya saat dipanggil dengan indikator jelas, allowlist notifikasi per aplikasi, mode tamu wajib sebelum konten keuangan/pesan tampil (PRD K9).
5. **TERJAWAB** — F-3 **dipertahankan** sebagai bonus jangka panjang dengan pagar: hanya bonus (menyembunyi saat root tidak ada), wajib layar konfirmasi di device + log tiap aksi (PRD K10).

> **Aturan yang saya sarankan untuk CLAUDE.md proyek:** *"Fitur yang butuh root hanya boleh jadi bonus yang menyembunyikan diri saat root tidak ada; fitur inti wajib jalan tanpa root."* (sudah tersirat di PRD §8, tapi layak dijadikan checklist saat menulis OpenSpec.)
