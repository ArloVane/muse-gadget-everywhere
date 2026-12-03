## ADDED Requirements

### Requirement: Token warna tema Black Bulls
Aplikasi SHALL memakai satu tema gelap "Black Bulls" dengan token warna persis sebagai berikut dan tidak memakai putih murni (`#FFFFFF`) di elemen mana pun: `bg.base #0C0B0D`, `bg.surface1 #17161A`, `bg.surface2 #221F26`, `line.subtle #2E2A33`, `text.primary #F3EBDD`, `text.secondary #B8AD9B`, `text.tertiary #7A7266`, `accent.gold #D9AE4F`, `accent.gold.container #3A2E14`, `accent.green #43C98A`, `accent.green.container #10291C`, `accent.red #E2473D`, `accent.red.container #3A1412`, `scrim #000000` @ 60%. Skala urgensi SHALL memakai isi/garis/teks: U0 `#17161A`/`#B8AD9B`/`#F3EBDD`; U1 `#33250D`/`#F2A93B`/`#F7E3BF`; U2 `#3A1412`/`#E2473D`/`#F8D9D5`; Sukses `#10291C`/`#43C98A`/`#D6F2E3`.

#### Scenario: Tidak ada putih murni
- **WHEN** seluruh resource warna dan konstanta tema diperiksa oleh uji otomatis
- **THEN** tidak ada nilai `#FFFFFF` (atau `#FFF`) yang dipakai sebagai warna UI

#### Scenario: Nilai token cocok dengan brief
- **WHEN** uji unit membandingkan token tema dengan tabel di `docs/DESIGN-BRIEF.md` §2.5
- **THEN** setiap hex identik

### Requirement: Token Mode Malam
Palet Mode Malam SHALL hanya berspektrum merah: `night.bg #000000`, `night.clock #A3261C`, `night.secondary #5C1711`. Avatar pada Mode Malam SHALL diwarnai dengan filter warna sehingga luminans × 0,35 dan saluran hijau/biru × 0,15.

#### Scenario: Warna jam malam
- **WHEN** Mode Malam aktif
- **THEN** jam digambar dengan `#A3261C` di atas latar `#000000` dan tidak ada elemen berwarna hijau, emas, atau krem yang tampil

### Requirement: Tipografi Inter dengan angka tabular
Seluruh teks SHALL memakai font Inter (Regular 400, Medium 500, SemiBold 600) yang dibundel di APK; Light/Thin SHALL NOT dipakai. Token ukuran SHALL: `clock.night 168sp`, `clock.home 104sp`, `clock.alarm 120sp`, `display 48sp`, `glance 32sp`, `title 28sp`, `caption.live 36sp`, `body 22sp`, `meta 20sp`, `label.caps 16sp` (kapital, spasi huruf +0,08 em). Jam SHALL memakai angka tabular (`tnum`), format 24 jam secara default, spasi huruf −0,02 em. Skala font sistem SHALL diabaikan untuk jam dan glance dan dihormati untuk body/meta.

#### Scenario: Jam tidak bergoyang
- **WHEN** jam berganti dari "07:45" ke "07:46" dan dari "11:11" ke "11:12"
- **THEN** lebar teks jam yang terukur identik pada kedua pergantian

#### Scenario: Font sistem diperbesar
- **WHEN** skala font sistem diubah menjadi 130%
- **THEN** ukuran jam dan glance tidak berubah, sedangkan body dan meta ikut membesar

### Requirement: Grid dan spasi
Grid landscape SHALL berupa 12 kolom dengan `margin.h` 40 dp (+ inset cutout di sisi poni), `margin.v` 24 dp, gutter 16 dp, stage kolom 1–7, rail kolom 8–12. Grid portrait SHALL berupa 4 kolom dengan `margin.h` 24 dp, `margin.top` 24 dp + inset cutout, `margin.bottom` 24 dp (+ inset cutout bila portrait terbalik), gutter 16 dp. Spasi SHALL berkelipatan 8 dp (4 dp hanya untuk jarak ikon–teks). Inset cutout SHALL selalu dibaca dari sistem pada runtime dan tidak di-hardcode. Angka dalam dp SHALL dikonfirmasi terhadap `wm size`/`wm density` di device sebelum rilis.

#### Scenario: Poni berpindah sisi
- **WHEN** HP diputar 180° sehingga poni berpindah sisi
- **THEN** margin tambahan akibat poni berpindah ke sisi yang kini ditempati poni, tanpa konten di pita poni

### Requirement: Ikon, bentuk, dan elevasi
Ikon UI SHALL berasal dari Material Symbols Rounded (bobot 400) sebagai VectorDrawable; ikon aktif memakai isi (fill). Radius SHALL: kartu 28 dp, tile 24 dp, chip dan tombol penuh (pil), sampul 16 dp. Aplikasi SHALL NOT memakai bayangan (elevasi); lapisan dibedakan oleh tangga `bg.base → surface1 → surface2` dan `scrim`, dengan satu pengecualian: elips bayangan di bawah kaki avatar. Aplikasi SHALL NOT memakai blur waktu-nyata.

#### Scenario: Tanpa elevasi
- **WHEN** semua tampilan kartu dan tombol diperiksa
- **THEN** tidak ada yang memiliki elevasi/bayangan bukan-nol

### Requirement: Target sentuh dan kontras
Target sentuh utama SHALL ≥ 64 × 64 dp. Rasio kontras `text.primary` terhadap `bg.base` SHALL ≥ 4,5:1; `night.clock` terhadap hitam SHALL tetap pada rasio rendah yang disengaja (±3,1:1) dan dikompensasi ukuran 168 sp.

#### Scenario: Tombol kecil terdeteksi
- **WHEN** uji tata letak mengukur semua tombol utama di Pengaturan dan overlay
- **THEN** tidak ada yang lebih kecil dari 64 × 64 dp

### Requirement: Tidak ada string "Muse" generik
Teks yang terlihat pengguna (string resource, label, judul, notifikasi, kartu) SHALL NOT memuat kata "Muse" kecuali atribusi wajib (layar Tentang dan teks pairing yang menyebut aplikasi resmi Muse sebagai pihak lain). Nama tampilan SHALL berasal dari pengaturan Nama (default "Asta").

#### Scenario: Audit string
- **WHEN** skrip audit memindai `res/values*/strings.xml` dan literal string UI
- **THEN** setiap kemunculan "Muse" berada pada daftar putih atribusi/pairing yang terdokumentasi, dan hasil audit nol pelanggaran di luar daftar itu

### Requirement: Sumber aset
Semua aset karakter SHALL berasal dari daftar kebutuhan aset di brief §3 (`asta_*.png` di `assets/asta/`). Aplikasi SHALL NOT memuat aset karangan di luar daftar tersebut.

#### Scenario: Aset tak dikenal
- **WHEN** uji inventaris membandingkan isi `assets/asta/` dengan daftar aset P1
- **THEN** setiap berkas ada di daftar, dan setiap aset P1 yang dibutuhkan ada
