## ADDED Requirements

### Requirement: Spike S2 sebagai gerbang
Sebelum Vision Lens dibangun, spike S2 SHALL dijalankan pada Pocophone F1: membandingkan `TextRecognition` dengan `JapaneseTextRecognizerOptions` (artefak `com.google.mlkit:text-recognition-japanese`) terhadap `ChineseTextRecognizerOptions` yang dipakai sekarang, pada ≥ 20 foto nyata yang diambil pemilik (kemasan, surat, menu, struk; teks horizontal, cahaya kamar) dengan transkripsi acuan manual. Metrik SHALL dicatat di `docs/.sdd-v2/spike-s2.md`: tingkat galat karakter (CER) per jenis, waktu proses pada 2048 px (p50/p95), kenaikan ukuran APK, dan konfirmasi berjalan offline (mode pesawat). Spike LOLOS bila CER recognizer Jepang ≤ 15% pada foto cetak horizontal, waktu p95 ≤ 5000 ms, dan kenaikan ukuran APK ≤ 25 MB; bila tidak, GAGAL. Teks vertikal dan tulisan tangan di luar target dan hanya dicatat.

#### Scenario: Lolos
- **WHEN** CER ≤ 15%, p95 ≤ 5000 ms, APK +≤ 25 MB, berjalan offline
- **THEN** `spike-s2.md` menyatakan LOLOS dan requirement bersyarat berlaku

#### Scenario: Gagal
- **WHEN** CER > 15% atau waktu p95 > 5000 ms atau APK bertambah > 25 MB
- **THEN** Vision Lens dicoret dari v2 lewat revisi tasks/spec, dicatat sebagai Masa Depan, dan alasan masuk PRD §12

### Requirement: OCR Jepang lewat vision.analyze (bersyarat S2 lolos)
Bila S2 LOLOS, `vision.analyze` SHALL menerima parameter opsional `script` bernilai `ja` (default untuk Asta), `zh`, atau `latin`, memilih recognizer sesuai; `mode` dan batas gambar v1 tetap. Pemrosesan SHALL tetap `on_device` tanpa unggah. Hasil `text` SHALL tetap dipotong ≤ 20000 karakter. Nilai `script` lain SHALL ditolak.

#### Scenario: Teks Jepang
- **WHEN** `vision.analyze {"path":"photos/menu.jpg","mode":"text","script":"ja"}` dipanggil pada foto menu
- **THEN** hasil memuat `text` aksara Jepang dan `"processing":"on_device"`

#### Scenario: Script tak dikenal
- **WHEN** `script:"ko"`
- **THEN** ditolak `script must be ja, zh or latin`

### Requirement: Tile Lens di layar Alat (bersyarat S2 lolos)
Bila S2 LOLOS, layar E SHALL menampilkan tombol tetap "Lens". Mengetuknya membuka layar kamera yang terlihat (`CameraActivity` v1, pemilik menekan "Ambil foto"; kamera tidak pernah aktif tanpa ketukan), lalu menjalankan OCR dan menampilkan teks hasil pada kartu bertema dengan tombol "Tanya Asta" (mengirim `vision.text {text}` dengan `notify:true`) dan "Tutup". Gambar dan teks hasil SHALL tidak disimpan di luar berkas foto workspace yang sudah ada dan tidak dikirim ke Muse tanpa ketukan "Tanya Asta".

#### Scenario: Alur lens
- **WHEN** pemilik mengetuk Lens, mengambil foto kemasan, lalu mengetuk "Tanya Asta"
- **THEN** teks hasil tampil di kartu dan `vision.text` dikirim hanya setelah ketukan itu

#### Scenario: Tanpa teks
- **WHEN** foto tidak mengandung teks
- **THEN** kartu menampilkan kalimat jujur "Tidak ada teks terbaca" dan tidak mengirim apa pun

#### Scenario: Izin kamera ditolak
- **WHEN** izin kamera ditolak
- **THEN** kartu menjelaskan izin yang dibutuhkan tanpa crash
