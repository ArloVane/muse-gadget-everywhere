## ADDED Requirements

### Requirement: State avatar
Avatar SHALL berada tepat di salah satu state: `boot`, `idle`, `listening`, `thinking`, `speaking`, `error`, `sleep`. Pemetaan aset: idle → `asta_idle_base`/`asta_idle_blink`; listening → `asta_listen_base`/`asta_listen_blink`; thinking → `asta_think_base`/`asta_think_blink`; speaking → `asta_speak_closed`/`asta_speak_open`; error → `asta_error_base`/`asta_error_blink`; sleep → `asta_sleep`; boot → `asta_boot`. Perpindahan antar state SHALL hanya lewat tabel transisi di bawah; kejadian di luar tabel SHALL diabaikan tanpa mengubah state.

Tabel transisi: `boot→idle` (setelah 2 dtk atau saat layanan tersambung, mana yang lebih lama); `idle→listening` (ketuk avatar / mic mulai); `listening→thinking` (hasil ucapan diterima); `listening→idle` (dibatalkan atau waktu habis); `listening→error` (kegagalan pengenal); `thinking→speaking` (TTS mulai); `idle→speaking` (TTS mulai tanpa pertanyaan, mis. `speech.say` — revisi atas keputusan Asta, sesi 3/6: ucapan proaktif tetap menganimasikan mulut); `thinking→idle` (timeout 30 dtk tanpa jawaban); `speaking→idle` (TTS selesai); `*→error` (kegagalan koneksi, pengenal, atau TTS); `error→idle` (setelah 8 dtk); `idle→sleep` (15 menit tanpa interaksi, dapat diatur); `sleep→idle` (sentuhan, suara, atau event); `*→boot` (app mulai atau tersambung ulang).

#### Scenario: Dari idle ke listening
- **WHEN** pengguna mengetuk avatar saat state `idle`
- **THEN** state menjadi `listening` dan pose berganti ke `asta_listen_base`

#### Scenario: Kejadian tak valid
- **WHEN** event "TTS selesai" datang saat state `idle`
- **THEN** state tetap `idle` dan tidak ada animasi tambahan

#### Scenario: Ucapan proaktif dari idle
- **WHEN** TTS mulai saat state `idle` (tanpa pertanyaan sebelumnya)
- **THEN** state menjadi `speaking`, mulut beranimasi, lalu kembali `idle` saat TTS selesai

#### Scenario: Error kembali ke idle
- **WHEN** state menjadi `error` karena koneksi terputus
- **THEN** pose `error` tampil 8 detik lalu state kembali `idle`

### Requirement: Transisi cepat
Perpindahan pose antar state SHALL menyelesaikan crossfade 180 ms dan "loncat" translasi-Y −8 dp → 0 dalam total ≤ 500 ms sejak state berubah hingga pose baru tampil penuh. Pada Mode Malam/Jam Tenang transisi SHALL berupa potong langsung tanpa animasi.

#### Scenario: Batas durasi
- **WHEN** state berubah dari `idle` ke `listening`
- **THEN** pose baru tampil penuh dalam ≤ 500 ms (diukur dari log waktu perubahan state hingga frame terakhir transisi)

### Requirement: Perilaku idle yang hidup
Saat `idle`, avatar SHALL bernapas dengan skala-Y 1,000 ↔ 1,012 berpivot di titik tambat kaki, siklus 4 dtk. Kedip SHALL menukar `*_base → *_blink → *_base` dengan mata tertutup 120 ms, jeda acak 3–7 dtk, dan 10% kemungkinan kedip ganda. Pada state `listening`, `thinking`, dan `error`, kedip memakai pasangan masing-masing. Pada `sleep`, avatar SHALL statis tanpa napas dan tanpa kedip.

#### Scenario: Jeda kedip
- **WHEN** 200 kedip idle disimulasikan dengan generator acak ber-seed
- **THEN** semua jeda antar kedip berada di 3,0–7,0 dtk dan sekitar 10% (±5 poin) adalah kedip ganda

### Requirement: Bicara sinkron TTS
Pada `speaking`, avatar SHALL menukar `asta_speak_closed` dan `asta_speak_open` 6–8 kali per detik dengan jitter acak ±30 ms, hanya antara awal dan akhir ujaran TTS. Saat ujaran selesai atau dihentikan, tukar mulut SHALL berhenti dalam ≤ 200 ms dengan pose berakhir di `asta_speak_closed`.

#### Scenario: Berhenti tepat waktu
- **WHEN** TTS melaporkan selesai
- **THEN** tidak ada pergantian mulut lagi setelah 200 ms dan state menjadi `idle`

### Requirement: Anggaran frame
Animasi terus-menerus saat `idle` SHALL dibatasi ≤ 15 fps; `listening` ≤ 30 fps; transisi dan overlay ≤ 60 fps dengan durasi maksimum 600 ms lalu kembali ke batas state. Pada Mode Malam/Jam Tenang animasi berulang SHALL 0 fps. Seluruh animator SHALL dihentikan saat layar mati, saat aplikasi tidak terlihat, dan saat Mode Malam aktif.

#### Scenario: Animator berhenti saat layar mati
- **WHEN** layar dimatikan atau aplikasi berpindah ke latar
- **THEN** tidak ada animator atau penjadwalan frame yang aktif (jumlah frame yang digambar 0 selama 10 detik)

#### Scenario: Batas fps idle
- **WHEN** layar Home idle diukur selama 60 detik pada siang hari
- **THEN** rata-rata frame yang digambar oleh loop animasi ≤ 15 per detik

### Requirement: Cache bitmap terbatas
Cache bitmap avatar SHALL menyimpan hanya pasangan state aktif dan pasangan state target, dengan total byte terdecode ≤ 16 MB (16 × 1024 × 1024 byte). Bitmap SHALL didecode sekali ke ukuran tampil terbesar (≈ 880 px) yang dipakai kedua orientasi; kunci cache SHALL berupa state, bukan orientasi. Bitmap state yang tidak lagi aktif atau target SHALL dilepas. Aplikasi SHALL NOT memuat seluruh 12 aset sekaligus.

#### Scenario: Batas total byte
- **WHEN** transisi `idle → listening` selesai dan cache diperiksa
- **THEN** jumlah `byteCount` seluruh bitmap di cache ≤ 16 MB dan bitmap pasangan `idle` telah dilepas setelah transisi selesai

#### Scenario: Rotasi tidak decode ulang
- **WHEN** HP diputar dari landscape ke portrait pada state `idle`
- **THEN** jumlah operasi decode bitmap selama rotasi adalah 0

### Requirement: Kegagalan aset
Bila sebuah aset gagal dimuat, avatar SHALL jatuh ke aset `idle` yang tersedia, mencatat kesalahan, dan SHALL NOT crash. Bila tidak ada aset satu pun yang bisa dimuat, area avatar SHALL menampilkan keadaan kosong jujur berupa teks nama pengguna.

#### Scenario: Berkas aset hilang
- **WHEN** `asta_think_base.png` tidak bisa didecode saat state `thinking`
- **THEN** avatar tetap tampil memakai pose `idle`, tidak ada crash, dan kesalahan tercatat di log
