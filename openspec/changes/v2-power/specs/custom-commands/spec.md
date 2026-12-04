## ADDED Requirements

### Requirement: Registrasi lima perintah custom
Katalog perintah (`commands.py::SPECS`) SHALL memuat tepat lima perintah baru bernama `glance.set`, `timer`, `note`, `quick_actions`, dan `mood`, masing-masing dengan parameter `required`/`optional` bertipe dan deskripsi bahasa Inggris singkat (katalog dilihat Muse). `DeviceBridge.dispatch` SHALL mengalihkan kelima nama itu ke satu fasad `AstaCommands` lewat satu cabang tunggal. Parameter tak dikenal, tipe salah, atau nilai di luar batas SHALL ditolak dengan `{"ok":false,"error":<pesan>}` tanpa efek samping. Perintah SHALL muncul di `device.capabilities.commands`.

#### Scenario: Terdaftar
- **WHEN** `device.capabilities` dipanggil
- **THEN** daftar `commands` memuat `glance.set`, `timer`, `note`, `quick_actions`, dan `mood`

#### Scenario: Parameter tak dikenal
- **WHEN** `mood` dipanggil dengan parameter `{"mood":"calm","volume":3}`
- **THEN** hasilnya galat `unknown parameters` dan pose tidak berubah

#### Scenario: Cloud menolak nama
- **WHEN** probe registrasi (tugas 1.10) menunjukkan nama tanpa titik ditolak cloud
- **THEN** semua nama diganti lewat satu konstanta awalan `asta.` dan spec direvisi sebelum fitur dibangun

### Requirement: glance.set
`glance.set` SHALL menerima `text` (wajib, 1–80 karakter) serta opsional `meta` (≤ 60), `icon` (salah satu ikon yang ada), `urgency` (`U0|U1|U2|success`), `progress` (0–1), `ttl_s` (1–86400), dan `private` (boolean, default `false`), lalu menulis `workspace/asta/glance.json` secara atomik sesuai kontrak v1 (`expires_at` = sekarang + `ttl_s` bila diberikan). `text` kosong atau lebih panjang dari 80 SHALL ditolak. Perintah `glance.set` SHALL tidak menghasilkan suara dan SHALL tidak melewati `QuietGate` (tampilan pasif). Kartu glance SHALL tampil ≤ 5 detik setelah perintah berhasil.

#### Scenario: Tulis glance
- **WHEN** `glance.set {"text":"Shift baito 18:00","urgency":"U1","ttl_s":3600}` dipanggil
- **THEN** `glance.json` berisi `version:1`, teks itu, `urgency:"U1"`, `expires_at` 1 jam ke depan, dan kartu glance di Home menampilkannya

#### Scenario: Teks terlalu panjang
- **WHEN** `text` berisi 81 karakter
- **THEN** perintah ditolak dan `glance.json` tidak berubah

#### Scenario: Glance privat saat Mode Tamu
- **WHEN** `glance.set {"text":"Tagihan sewa ¥62.000","private":true}` dipanggil dan Mode Tamu aktif
- **THEN** berkas ditulis tetapi kartu glance tidak tampil (jatuh ke teks Pengaturan atau tanpa kartu)

### Requirement: timer
`timer` SHALL mendukung `action` = `set` (default), `cancel`, `status`. `set` menerima `seconds` (wajib, 1–86400), `label` (≤ 40 karakter, default "Timer"), dan `id` (opsional; id sama menggantikan timer lama), disimpan di `workspace/asta/timers.json`; maksimum 5 timer aktif (yang ke-6 ditolak `too_many_timers`). Hitung mundur SHALL tampil di Home (kartu glance menampilkan timer terdekat dengan sisa waktu `MM:SS`/`H:MM:SS`) selama ada timer aktif dan timer SHALL berbunyi dalam ±1 detik dari `end`. Saat selesai: bunyi alarm sistem (`USAGE_ALARM`) hingga disentuh atau 60 detik, ucapan "Timer <label> selesai" lewat TTS, dan kartu selesai; event lokal `timer.done {id,label}` (notify). Timer SHALL dikecualikan dari penolakan `QuietGate` tetapi SHALL tidak menimpa overlay Listening. `status` SHALL mengembalikan daftar `{id,label,remaining_s}`.

#### Scenario: Set dan selesai
- **WHEN** `timer {"seconds":120,"label":"ayam goreng"}` dipanggil
- **THEN** glance menampilkan hitung mundur, dan 120 ± 1 detik kemudian alarm berbunyi dengan ucapan "Timer ayam goreng selesai"

#### Scenario: Batal
- **WHEN** `timer {"action":"cancel","id":"x"}` dipanggil untuk timer aktif
- **THEN** timer hilang dari tampilan dan tidak pernah berbunyi

#### Scenario: Proses mati saat timer berjalan
- **WHEN** proses aplikasi dimatikan sistem 10 detik sebelum `end` dan hidup lagi 30 detik setelah `end`
- **THEN** timer dipulihkan dari `timers.json` dan berbunyi sekali dengan penanda "terlambat"

#### Scenario: Terlambat lebih dari 10 menit
- **WHEN** timer yang lewat > 10 menit ditemukan saat aplikasi mulai
- **THEN** tidak ada bunyi; kartu menandai timer selesai

#### Scenario: Jam Tenang
- **WHEN** Jam Tenang aktif dan timer yang disetel pemilik selesai
- **THEN** alarm tetap berbunyi (pengecualian), sementara `speech.say` dari Muse tanpa interaksi tetap ditolak `quiet_hours`

#### Scenario: Batas jumlah
- **WHEN** 5 timer aktif dan `set` ke-6 dengan `id` baru dipanggil
- **THEN** ditolak `too_many_timers`

### Requirement: note
`note` SHALL mendukung `action` = `add` (default), `list`, `delete`, `clear`. `add` menerima `text` (wajib, 1–280 karakter), menyimpan di `workspace/asta/notes.json` (≤ 8 KiB, maks 20 catatan; catatan ke-21 menggeser yang tertua), mengembalikan `id`, dan menampilkan kartu "Catatan disimpan" ≤ 6 detik. Catatan SHALL dapat dilihat di layar E lewat tombol tetap "Catatan" (daftar terbaru-dulu, dapat dihapus per item). Catatan tidak pernah dikirim ke Muse kecuali Muse membacanya lewat `list`/`file.read`. `note` SHALL tidak bersuara.

#### Scenario: Tambah dan lihat
- **WHEN** `note {"text":"beli sabun cuci"}` dipanggil lalu pemilik membuka E → Catatan
- **THEN** "beli sabun cuci" tampil paling atas

#### Scenario: Penuh
- **WHEN** 20 catatan ada dan `add` dipanggil
- **THEN** catatan tertua dihapus dan yang baru tersimpan; `list` mengembalikan 20 item

#### Scenario: Berkas rusak
- **WHEN** `notes.json` berisi JSON tidak valid
- **THEN** `list` mengembalikan galat jujur `notes_unreadable`, berkas tidak ditimpa diam-diam, dan `add` menulis berkas baru hanya setelah berkas rusak dipindah ke `notes.json.bak`

### Requirement: quick_actions dan layar Alat (E)
`quick_actions` SHALL mendukung `action` = `set`, `get`, `clear`. `set` menerima `items` (larik 1–4 objek `{id (wajib, ≤ 24), label (wajib, ≤ 16), icon (opsional, nama ikon yang ada; tak dikenal → `bolt`)}`; id harus unik) dan menulis `workspace/asta/quick-actions.json` secara atomik. Layar E SHALL menampilkan item sebagai tombol besar (≥ 64 dp tinggi) bersama tombol tetap "Catatan" (dan "Lens" hanya bila gerbang S2 lolos), total ≤ 6. Mengetuk item SHALL menghasilkan event lokal `quick_action.tapped {id}` dengan `notify:true` dan kartu singkat "Terkirim". Bila berkas kosong/tidak ada, E SHALL menampilkan keadaan kosong v1 plus tombol tetap.

#### Scenario: Isi tombol
- **WHEN** `quick_actions {"action":"set","items":[{"id":"gym","label":"Mulai gym","icon":"fitness_center"}]}` dipanggil
- **THEN** layar E menampilkan tombol "Mulai gym" dan ketukan mengirim `quick_action.tapped {"id":"gym"}`

#### Scenario: Terlalu banyak
- **WHEN** `items` berisi 5 elemen
- **THEN** ditolak dan layar E tidak berubah

#### Scenario: Id ganda
- **WHEN** dua item memiliki `id` sama
- **THEN** ditolak

### Requirement: mood
`mood` SHALL menerima `mood` (wajib) bernilai salah satu `calm`, `focus`, `alert`, `sleepy`, `uneasy`, atau `clear`, dan `ttl_s` (opsional, 5–3600, default 120). Pemetaan pose SHALL memakai hanya aset P1 yang ada: `calm`→idle, `focus`→think, `alert`→listen, `sleepy`→sleep, `uneasy`→error. Override SHALL kembali ke idle saat TTL habis atau `clear`; SHALL tidak menimpa state nyata LISTENING/SPEAKING/THINKING dan SHALL tidak membangunkan avatar dari `sleep` yang ditegakkan Mode Malam/Jam Tenang. Nilai lain SHALL ditolak. Mood tidak dipersistenkan antar-proses.

#### Scenario: Atur mood
- **WHEN** `mood {"mood":"focus","ttl_s":60}` dipanggil saat avatar idle
- **THEN** pose berpindah ke think dengan transisi v1 (≤ 500 ms) dan kembali ke idle setelah 60 detik

#### Scenario: Tidak menimpa suara
- **WHEN** `mood {"mood":"sleepy"}` dipanggil saat avatar SPEAKING
- **THEN** pose tetap speaking; override dicatat dan berlaku setelah ucapan selesai bila TTL belum habis

#### Scenario: Mood tak dikenal
- **WHEN** `mood {"mood":"happy"}` dipanggil
- **THEN** ditolak `unknown_mood` (ekspresi baru butuh aset P2)

### Requirement: Berkas state tahan gangguan
Pembaca `timers.json`, `notes.json`, dan `quick-actions.json` SHALL mengabaikan berkas > batas ukur (timers 4 KiB, notes 8 KiB, quick-actions 2 KiB) atau JSON tidak valid, mempertahankan isi valid terakhir di memori, dan SHALL tidak menimpa berkas yang tidak terbaca tanpa menyimpan salinan `.bak`. Penulisan SHALL atomik.

#### Scenario: Berkas oversize
- **WHEN** `quick-actions.json` ditulis ulang dengan 3 KiB
- **THEN** diabaikan dan tombol E tidak berubah
