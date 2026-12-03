## ADDED Requirements

### Requirement: Overlay Listening
Saat state `listening`, layar SHALL menampilkan pose `listen`, strip cahaya hijau selebar layar di tepi bawah dengan tinggi 8–24 dp mengikuti volume mic (≤ 30 fps), label "Mendengar…" 28 sp menggantikan glance (rail pada landscape, slot glance pada portrait), indikator mic, dan tombol ✕ ≥ 64 dp. Bila pengenal tidak melaporkan level suara, strip SHALL berdenyut tetap 1 Hz. Mikrofon SHALL hanya aktif saat overlay ini tampil.

#### Scenario: Tanpa level suara
- **WHEN** pengenal suara tidak mengirim perubahan level
- **THEN** strip berdenyut pada 1 Hz dan tidak diam

#### Scenario: Batalkan
- **WHEN** pengguna mengetuk ✕
- **THEN** mikrofon berhenti, indikator mic hilang, dan state kembali `idle`

### Requirement: Alur ketuk-bicara v1
Mengetuk avatar SHALL meminta izin mikrofon bila belum diberikan, lalu memulai pengenalan satu ucapan. Hasil teks SHALL dikirim sebagai event lokal `voice.text` (sama dengan alur yang ada) dan state menjadi `thinking` hingga TTS mulai atau timeout 30 detik. Bila tidak ada pengenal suara di device atau izin ditolak, aplikasi SHALL menampilkan pose `error` dengan kalimat yang jujur dan kembali `idle` setelah 8 detik. Loop suara penuh (otomatis dengar → jawab) berada di luar v1.

#### Scenario: Izin ditolak
- **WHEN** pengguna menolak izin mikrofon
- **THEN** state `error` tampil dengan kalimat bahwa izin mikrofon dibutuhkan, lalu kembali `idle` dalam 8 detik

#### Scenario: Hasil ucapan
- **WHEN** pengenal mengembalikan teks "jam berapa sekarang"
- **THEN** event `voice.text` dikirim dengan teks itu dan state menjadi `thinking`

### Requirement: Overlay Thinking
Saat state `thinking`, layar SHALL menampilkan pose `think`, busur emas 90° tebal 4 dp berputar mengelilingi kepala avatar satu putaran per 1,6 dtk (≤ 30 fps), dan label "{nama} mikir…" di slot glance. Busur SHALL berhenti dan hilang saat state berubah.

#### Scenario: Busur berhenti
- **WHEN** TTS mulai dan state berpindah ke `speaking`
- **THEN** busur tidak lagi digambar dalam ≤ 500 ms

### Requirement: Overlay Speaking dan caption
Saat state `speaking`, panel caption SHALL menampilkan kalimat yang sedang diucapkan dalam `caption.live` 36 sp tebal krem dan kalimat sebelumnya 24 sp opasitas 40% di atasnya; maksimum 4 baris tampil pada landscape dan 5 baris pada portrait; jam mengecil ke 28 sp (pojok rail pada landscape, bar atas tengah di bawah poni pada portrait). Karena sinkron per-kata belum terjamin, kalimat aktif SHALL berganti per kalimat saat ujaran kalimat selesai atau saat TTS melaporkan batas rentang bila tersedia. Kalimat caption tidak boleh diulang atau dimulai ulang oleh rotasi.

#### Scenario: Caption per kalimat
- **WHEN** teks "Halo. Ini jawaban." diucapkan
- **THEN** "Halo." tampil sebagai kalimat aktif lalu "Ini jawaban." menjadi aktif dan "Halo." turun ke baris lampau 40%

### Requirement: Kartu screen.show bertema
Perintah `screen.show` SHALL tampil sebagai kartu bertema: pada landscape kartu 9 kolom di kanan-tengah dengan avatar menyusut 70% di kiri; pada portrait avatar 224 dp di tengah-atas dan kartu selebar 4 kolom di bawahnya. Kartu berisi label kapital 16 sp, judul 32 sp, isi 22 sp (maksimum 4 baris landscape / 6 baris portrait, selebihnya elipsis), dan ≤ 2 tombol besar. Kartu tanpa tombol SHALL menutup sendiri setelah 20 detik. Perintah, hasil, dan event `screen.shown`/`screen.action`/`screen.error` yang ada SHALL tetap berfungsi tanpa perubahan kontrak.

#### Scenario: Tutup otomatis
- **WHEN** kartu tanpa tombol tampil
- **THEN** kartu tertutup sendiri setelah 20 detik dan kembali ke Home

#### Scenario: Kontrak tidak berubah
- **WHEN** `screen.show` dipanggil dengan judul, teks, dan dua tombol
- **THEN** event `screen.shown` terkirim dan penekanan tombol memicu `screen.action` dengan `id` tombol

### Requirement: Overlay Error
Saat error, layar SHALL menampilkan pose `error` dan kartu berpita merah berisi satu kalimat (mis. "{nama} nggak nangkep, coba lagi ya") selama 8 detik, lalu kembali ke `idle`. Pada portrait kartu menempati slot glance selebar penuh.

#### Scenario: Pita merah
- **WHEN** pengenal suara mengembalikan galat tanpa hasil
- **THEN** pose `error` dan kartu pita merah tampil 8 detik lalu hilang

### Requirement: Offline bukan modal
Saat koneksi ke cloud terputus, bar status SHALL menampilkan chip amber "Offline — jam, alarm, timer tetap jalan"; avatar memakai pose `error` selama 8 detik lalu `idle` (aset `asta_offline` ada di P2 dan belum tersedia); chip SHALL bertahan sampai tersambung kembali. Pada portrait kalimat lengkap tampil 8 detik di slot glance, lalu chip menyusut menjadi "Offline". Offline SHALL NOT menghalangi interaksi dan jam tetap berjalan.

#### Scenario: Koneksi putus
- **WHEN** koneksi layanan berubah menjadi terputus
- **THEN** chip Offline tampil, avatar `error` 8 detik lalu `idle`, dan jam tetap berjalan

#### Scenario: Tersambung kembali
- **WHEN** koneksi pulih
- **THEN** chip menghilang dan avatar menampilkan `boot` lalu `idle`
