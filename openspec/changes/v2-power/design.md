## Context

Lihat `proposal.md` (Why/What), `PRD.md` §12 (kriteria terukur), dan `openspec/changes/v1-karakter/design.md` (pola yang diteruskan). Keadaan kode yang diperiksa saat menulis dokumen ini:

- **Jalur perintah**: Muse → runtime Python (`runtime.py::_execute`) → `validate(command, params, specs())` terhadap katalog `commands.py::SPECS` → bila `command in SPECS` → `native_call` → `DeviceBridge.invoke` → `dispatch` (when-statement Kotlin, `else -> error("unsupported native command")`). Galat `IllegalArgumentException`/`IllegalStateException` menjadi `{"ok":false,"error":<pesan>}`. Jadi perintah baru butuh **dua** entri: spesifikasi di `SPECS` (validasi + katalog yang didaftarkan ke cloud) dan cabang di `DeviceBridge.dispatch`. `runtime._run` tidak perlu diubah.
- **Event**: `events.emit` (lokal; `notify=true` meneruskan ke Muse hanya bila pengaturan `notify_muse` aktif). Sumber event native lewat `drainEvents` per `tick()`.
- **Suara (kondisi v1; diubah D17)**: tap avatar → `SpeechListener` (v1) → `events.emit voice.text` (`notify:true`) — sama dengan `VoiceActivity`. Jawaban datang dari Muse sebagai `speech.say` → `NativeMedia.speak` (memecah kalimat untuk caption; bahasa bawaan masih `Locale.getDefault()`).
- **Vision**: `vision.analyze` memakai ML Kit `ChineseTextRecognizerOptions` + barcode; tidak ada recognizer Jepang.
- **Penjadwalan saat ini**: `WorkspaceWatcher`/tick Jam Tenang di Home berhenti saat Home berhenti; v1 menambah `AstaSession.refreshQuietWindows()` untuk `QuietGate`. Belum ada penjadwal yang hidup selama `GadgetService` hidup.
- **Dokumen v1 yang tetap berlaku**: kontrak `glance.json` (≤ 4 KiB), `quiet-hours.json` (≤ 8 KiB), pagar jalur `DeviceBridge.workspaceFile` (tanpa symlink, tanpa dotfile), `QuietGate` + jendela pengecualian 120 detik (D8), `BoundedAssetCache` 16 MB, FPS idle 15.
- **Aturan keras**: `vendor/muse-gadget-sdk` tidak disentuh; build rilis via CI; tanpa root; tanpa aset karangan.
- Verifikasi API: context7 belum terotorisasi di sesi penyusunan; API Android yang tidak pasti ditandai **[verifikasi di device]** dan tidak dianggap benar sebelum diuji.

## Goals / Non-Goals

**Goals**
- Inti logika (penjadwal proaktif, penjaga frekuensi, parser kontrak, timer, validasi perintah, pencatat latensi) murni-JVM dan diuji tanpa device.
- Muse tidak perlu tahu detail UI: ia menulis berkas kontrak atau memanggil perintah; app memutuskan kapan dan bagaimana menampilkan.
- Semua perilaku proaktif lewat satu penjaga (`QuietGate`, Mode Tamu, batas frekuensi) — tidak ada jalur sampingan yang bersuara.

**Non-Goals**
- Lihat daftar di `proposal.md` (Tangan Muse, Gym, Mode Mandiri, Penjaga Gadget, wake word, Frame, Now Playing, Inbox/Hari Ini berisi data, QR Wi-Fi).
- Aset baru, ekspresi baru Asta, suara/ack kustom.
- Mengubah SDK atau protokol cloud.

## Decisions

### D1. Perintah custom: katalog di Python, perilaku di Kotlin, satu fasad
`commands.py::SPECS` mendapat lima entri (`glance.set`, `timer`, `note`, `quick_actions`, `mood`) dengan `required/optional` ketat (validator menolak parameter tak dikenal). `DeviceBridge.dispatch` mendapat **satu** cabang: `in AstaCommands.NAMES -> AstaCommands.dispatch(app, command, params)` — titik sentuh upstream tunggal dan terisolasi. `AstaCommands` (paket `asta/commands/`) mendelegasikan ke handler per perintah; tiap handler murni sejauh mungkin (parse+validasi → `Effect`) dan Android hanya di tepi (tulis berkas, tampilkan, bunyikan).
Nama mengikuti K7 apa adanya: `glance.set`, `timer`, `note`, `quick_actions`, `mood`. Perintah tanpa titik (`timer`, `note`, `mood`) memakai parameter `action` untuk sub-operasi. **[verifikasi di device]** apakah cloud Muse menerima nama tanpa titik dan nama baru pada `link.register`; bila ditolak, kembali ke `asta.<nama>` lewat satu konstanta (tugas 1.10 memprobe sebelum fitur dibangun).
*Alternatif*: perintah di overlay Python murni → butuh akses UI/audio, hanya ada di native; ditolak. Satu perintah `asta.*` bersama sub-`action` → menyalahi K7 dan memperburuk keterbacaan katalog Muse; ditolak.

### D2. Berkas workspace = status, perintah = penulis tervalidasi
State yang perlu dibaca Muse atau dipulihkan setelah restart hidup di `workspace/asta/`: `glance.json` (v1), `timers.json`, `notes.json`, `quick-actions.json`. Perintah menulis berkas **atomik** (tulis ke berkas parsial lalu rename, sama seperti `file.write`; pagar jalur lewat `workspaceFile`), pembaca memakai pola v1 (`WorkspaceWatcher`, isi valid terakhir dipertahankan, batas ukuran). Muse boleh juga menulis berkas langsung lewat `file.write`; parser yang sama menolak yang tidak valid. `mood` **tidak** dipersistenkan (memori `AstaSession`, hilang saat proses mati — sengaja).
Ledger proaktif (apa yang sudah dikirim) **bukan** di workspace: `filesDir/asta-state/proactive-ledger.json` (di luar jangkauan `file.write` Muse, dotfile di workspace dilarang pagar). 

### D3. Proactive Engine hybrid: dua sisi, satu kontrak
**Sisi Muse (konten)** menulis tiga berkas kontrak di `workspace/asta/`: `briefing.json` (isi + ucapan opsional), `winddown.json` (target tidur + pesan opsional), `reminders.json` (daftar tagihan/langganan + tanggal). Muse yang tahu jadwal kuliah/baito/Fitbit/keuangan; app tidak menebak.
**Sisi app (waktu & perilaku)** memutuskan *kapan*, *apakah boleh*, dan *bagaimana* (kartu, ucapan, redup, tombol). Berkas hanya berisi konten dan batas berlaku (`expires_at`), bukan jam eksekusi — kecuali `winddown.json.bedtime` (target) dan `reminders.json.items[].due` (tanggal jatuh tempo), yang merupakan fakta dunia, bukan perilaku.
Alasan: perilaku (jam tenang, batas frekuensi, Mode Tamu, offline) wajib andal saat Muse/cloud putus; konten wajib datang dari Muse. Bila Muse offline, app tetap menjalankan yang sudah ada di berkas selama belum kedaluwarsa dan tidak mengarang konten.
*Alternatif*: `automation.put` (aturan interval/event di runtime Python) dengan aksi `screen.show`/`speech.say` → tidak sadar Mode Tamu/ledger/penjaga frekuensi, dan tidak bisa menyusun ringkasan; ditolak untuk tiga event ini, tetapi `automation.*` tetap tersedia bagi Muse untuk aturan sederhana. *Alternatif*: Muse mendorong via `screen.show`+`speech.say` langsung → tidak ada penjaga frekuensi, boros kuota Muse, dan gagal bila cloud putus; ditolak.

### D4. `ProactivePlanner` murni + `ProactiveEngine` berumur-layanan
`ProactivePlanner.plan(now: ZonedDateTime, inputs: ProactiveInputs, ledger: Ledger, ctx: GateContext): List<Delivery>` murni (JVM). `inputs` = hasil parse ketiga berkas + `QuietWindows` + `ManualRange` + tanda interaksi pemilik; `ctx` = `quiet: QuietDecision`, `guest: Boolean`, `ownerInteractedSinceQuietEnd`, `lastInteractionMs`. Keluaran: kirim sekarang / tunda sampai (waktu) / buang (alasan). Aturan di spec `proactive-engine`.
`ProactiveEngine` (Android) memiliki satu `ScheduledExecutorService` single-thread, tick **30 detik**, dimulai di `GadgetService.onCreate` (proses foreground), bukan di Home — supaya jalan saat Home berhenti/layar redup. Pengiriman diposting ke main thread; keluaran dieksekusi oleh `DeliveryExecutor` lewat jalur UI yang sama dengan v1 (`CardOverlay`, `NativeMedia.speak`, `NightController`). Berkas dibaca lewat `WorkspaceWatcher` (pola v1, polling mtime+size; kini di luar siklus Home). **[verifikasi di device]** tick bertahan di balik Doze/optimasi baterai LineageOS pada HP tercolok 24/7 layar menyala; bila tidak, `AlarmManager.setExactAndAllowWhileIdle` (izin `SCHEDULE_EXACT_ALARM`/`USE_EXACT_ALARM` Android 14+) menjadi cadangan.

### D5. Penjaga: satu pintu `DeliveryGate`
Setiap pengiriman proaktif (kartu atau suara) lewat `DeliveryGate.check(delivery, ctx)` yang menggabung: (1) `QuietGate` v1 (Jam Tenang + jendela 120 detik), (2) Mode Tamu untuk konten `private`, (3) batas frekuensi (per hari, jeda minimal, per-id sekali), (4) satu-pengiriman-pada-satu-waktu (antrean, tanpa menimpa overlay Listening/Speaking). Alarm/timer yang disetel pemilik **dikecualikan** dari (1) (spec v1 `quiet-hours`) tetapi tetap tidak menimpa overlay Listening dan dihitung di log. Ucapan proaktif memakai `NativeMedia.speak` (jalur TTS v1, caption dan animasi SPEAKING dari v1).

### D6. Mode Tamu minimal
Satu saklar `guest` di `AstaSettings` (Pengaturan → Privasi) + chip di bar status saat aktif. Tidak ada QR Wi-Fi atau layar tamu terpisah (F-8 tetap Masa Depan). Efek: konten `private` (pengingat tagihan, `glance.json` dengan `private:true`, notifikasi) **tidak** ditampilkan atau diucapkan; pengiriman ditunda (bukan dibuang) sampai kedaluwarsa atau saklar mati. Alasan: K9 mewajibkan mode tamu sebelum konten keuangan/pesan tampil; ini bentuk terkecil yang memenuhi syarat itu.

### D7. `timer`: jam monoton + berkas, bukan `Handler` panjang
`TimerStore` murni menyimpan `{id,label,endEpochMs,startedEpochMs}` di `timers.json`. Penjadwal memakai jam dinding (`System.currentTimeMillis`) untuk persisten dan `SystemClock.elapsedRealtime` untuk hitung mundur tampilan; tick 1 detik hanya saat ada timer aktif dan Home terlihat, sedangkan penyelesaian dijadwalkan oleh `ProactiveEngine` tick 30 detik **plus** satu `Handler.postDelayed` tepat waktu bila proses hidup (akurasi ±1 detik). Setelah restart proses, timer dipulihkan dari berkas; timer yang lewat ≤ 10 menit berbunyi sekali ("terlambat"), > 10 menit hanya ditandai selesai di kartu tanpa bunyi. Bunyi memakai `RingtoneManager.TYPE_ALARM` bawaan sistem dengan `AudioAttributes.USAGE_ALARM` (tanpa aset audio baru) + ucapan "Timer <label> selesai" lewat TTS; berhenti saat disentuh atau 60 detik. Maks 5 timer aktif. **[verifikasi di device]** `USAGE_ALARM` mengalahkan volume media 0 dan mode DND LineageOS.

### D8. `quick_actions` dan layar E (Alat)
`QuickActionsFile` memiliki ≤ 4 item `{id,label,icon}` (icon ∈ 39 ikon yang sudah ada; tak dikenal → `bolt`). Layar E (v1: keadaan kosong jujur) menampilkan item sebagai tombol besar 64 dp; bila berkas kosong, keadaan kosong v1 tetap. Ketuk → `events.emit quick_action.tapped {id}` dengan `notify:true` + umpan balik (kartu "Terkirim", tanpa meminta Muse). Tombol tetap lokal di E: **Catatan** (daftar `notes.json`, hapus per item) dan, hanya bila S2 lolos, **Lens**; total tombol E ≤ 6 (batas brief). Keputusan produk: tombol lokal ikut di E agar `note` punya tempat "tampil" tanpa menambah layar baru.

### D9. `mood`: override pose dari 12 aset P1 dengan TTL
`mood` memetakan nama ke pose yang sudah ada: `calm`→idle, `focus`→think, `alert`→listen, `sleepy`→sleep, `uneasy`→error (pose berdiri 8 dtk v1 tidak otomatis kembali: `mood` memakai TTL sendiri). `ttl_s` 5–3600 (default 120). Mood tidak menimpa state nyata (LISTENING/SPEAKING/THINKING dari suara) dan jatuh ke idle saat TTL habis; saat Mode Malam/Jam Tenang pose `sleep` ditegakkan tetap oleh v1. State machine v1 mendapat satu event `MoodOverride(pose, untilMs)` pada tabel transisi (revisi spec avatar, dicatat; tes matriks ditambah, tidak ada tes lama yang diubah).
Ekspresi baru (senang, bangga, khawatir) membutuhkan aset P2 lewat alur PRD §7 dan **tidak** dikarang di sini.

### D10. Voice loop: ukur dulu, optimalkan yang terukur
> **Diamendemen oleh D17 (sesi B):** pipeline suara kini rekam → Muse transkrip (cloud) → `speech.say`; penanda T0–T4 di bawah menjadi T0–T5 dan target 4 detik hanya berlaku untuk pengumuman lokal. Teks D10 dipertahankan sebagai catatan asal; rujuk `specs/voice-loop/spec.md` untuk bunyi berlaku.

Tidak ada loop baru yang dibangun dari nol: v1 sudah punya tap-to-talk → `voice.text` → `speech.say` (caption + SPEAKING). v2 menambah (a) `LatencyTrace` murni: penanda waktu pada tahap `T0 onEndOfSpeech`, `T1 onResults`, `T2 events.emit selesai`, `T3 speech.say diterima`, `T4 TTS onStart`; ditulis sebagai satu baris CSV per percakapan di `filesDir/asta-state/voice-latency.csv` (**tanpa transkrip atau teks jawaban**); (b) bahasa TTS bawaan id-ID; (c) tombol "ulang" dan penanganan galat jujur; (d) pengukuran baseline sebelum menyetel apa pun. Latensi = `T4 − T0`; target p50 ≤ 4 detik pada ≥ 20 percobaan. Anggaran per tahap (tujuan, bukan janji): T0→T1 ≤ 1,5 dtk (Whisper), T1→T2 ≤ 0,2 dtk, T2→T3 = waktu cloud/Muse (di luar kendali, dilaporkan terpisah), T3→T4 ≤ 0,8 dtk. Bila baseline menunjukkan T2→T3 saja > 2,5 dtk, target ≤ 4 dtk tidak mungkin dicapai dari sisi app dan **dieskalasi ke Asta** (bukan diam-diam dilonggarkan). Penyetelan yang diizinkan: ukuran model WhisperIME (pengaturan app pihak ketiga, dicatat di prasyarat setup), `speech.say` memecah kalimat pertama lebih dulu (sudah ada di v1), dan pra-pemanasan TTS.
*Alternatif*: STT cloud → melanggar prinsip offline STT/TTS (proposal fitur §1); ditolak. **[Dibalik oleh keputusan owner di D17: STT cloud dipilih untuk semua suara.]**

### D11. Bahasa TTS bawaan id-ID
`NativeMedia.speak`: bila `language` tidak diberikan → `AstaSettings.ttsLanguage` (default `"id-ID"`, pilihan di Pengaturan → Suara). Bila `language` diberikan eksplisit dan tak tersedia → galat seperti sekarang (`requested TTS language is unavailable`). Bila default id-ID tak tersedia (SherpaTTS belum dipilih) → jatuh ke `Locale.getDefault()` dan respons menambahkan `"language_fallback": true` agar Muse tahu; tidak gagal diam-diam.

### D12. Revisi kecil atas kontrak v1 (dicatat, bukan diam-diam)
- `glance.json` mendapat kolom opsional `private` (boolean, default `false`) untuk Mode Tamu. Parser v1 yang mengabaikan kolom tak dikenal tetap kompatibel; tes parser ditambah, tes lama tidak diubah.
- `QuietGate`: timer dikecualikan lewat jalur terpisah `DeliveryGate.ownerSet` (v1 spec `quiet-hours` sudah menyebutnya); `speech.say`/`screen.show` dari Muse tetap diperiksa seperti v1.
- Tabel transisi avatar mendapat `MoodOverride` (D9).

### D13. Home sebagai launcher default
Tambah `<category android:name="android.intent.category.HOME"/>` dan `<category android:name="android.intent.category.DEFAULT"/>` pada intent-filter `HomeActivity` (filter terpisah dari LAUNCHER agar ikon peluncur tetap). `singleTop` dipertahankan. **[verifikasi di device]** dialog pemilih launcher LineageOS 22.2, perilaku tombol Home saat Asta default, dan bahwa `ControlActivity` tetap terjangkau; rollback = pilih launcher lain / `adb shell cmd package set-home-activity`.

### D14. Spike S1 — Notification Listener (gerbang event ke-4)
Spike tidak dibangun sebagai fitur: aplikasi uji kecil (atau build debug cabang terpisah) yang hanya berisi `NotificationListenerService` + log. Yang dibuktikan: (a) izin "Akses notifikasi" dapat diberikan untuk APK yang di-sideload (Android 13+ "restricted settings" memblokir sampai pengguna mengizinkan lewat info app) ; (b) `onListenerConnected` aktif setelah boot dan setelah pembaruan app, `requestRebind` memulihkan koneksi; (c) notifikasi dari ≥ 3 aplikasi nyata (LINE, kalender, app uji dengan `NotificationManager`) diterima ≤ 2 detik dengan `packageName`, `title`, `text`; (d) perilaku Android 15 yang menyamarkan konten sensitif (mis. OTP) untuk listener non-sistem **[verifikasi di device]**; (e) berjalan ≥ 24 jam tanpa terputus dengan pengecualian baterai; (f) tanpa root. Kriteria lolos/gagal di spec `notification-bridge`. Hasil dicatat di `docs/.sdd-v2/spike-s1.md`; **bila gagal, event ke-4 dan seluruh bagian bersyarat Jembatan Notifikasi dicoret dari v2** lewat revisi tasks/spec (bukan dipaksakan).

### D15. Spike S2 — OCR Jepang (gerbang Vision Lens)
`vision.analyze` kini `TextRecognition.getClient(ChineseTextRecognizerOptions...)`. ML Kit menyediakan `JapaneseTextRecognizerOptions` (artefak `com.google.mlkit:text-recognition-japanese`, model terbundel). Spike mengukur: akurasi (tingkat galat karakter) pada ≥ 20 foto nyata (kemasan, surat, menu, struk; horizontal, cahaya kamar), waktu ≤ 5 detik pada Snapdragon 845 di 2048 px, tambahan ukuran APK, dan perbandingan dengan recognizer Tionghoa pada set yang sama. Teks vertikal dan tulisan tangan dinyatakan di luar target. Hasil di `docs/.sdd-v2/spike-s2.md`; bila gagal → Vision Lens dicoret dari v2 dan dicatat sebagai Masa Depan (F-1 Mode Sensei tetap tak bergantung).

### D16. Urutan kerja dan isolasi
Kode baru di subpaket `asta/commands/`, `asta/proactive/`, `asta/voice/` (+ `asta/notify/`, `asta/lens/` bersyarat) agar merge upstream tetap murah. Titik sentuh upstream: `DeviceBridge` (1 cabang), `NativeMedia` (bahasa bawaan + 3 penanda latensi), `GadgetService` (mulai/hentikan engine), `commands.py` (entri katalog), `AndroidManifest.xml`, `AstaSettings`/`SettingsSections` (Suara, Privasi). Daftar ini menjadi cek `git diff` di tugas penutup.

### D17. Amendemen sesi B: STT cloud untuk semua suara (keputusan owner, final)
Tiga keputusan owner, dicatat tanpa diperdebatkan:
1. **Semua percakapan suara memakai STT cloud lewat Muse.** App merekam audio (perintah baru `voice.record`, Opus/OGG mono 16 kHz) → Muse mengambil berkas lewat `file.read` → Muse mentranskrip dengan Whisper Large v3 Turbo (faster-whisper di mesin Muse) → Muse menjawab dengan `speech.say` → app bicara via SherpaTTS. Alasan: akurasi model besar jauh di atas Whisper Small lokal untuk Bahasa Indonesia.
2. **Router hybrid lokal/cloud dibatalkan.** WhisperIME turun menjadi **saklar cadangan manual** di Pengaturan → Suara (sudah terpasang; yang dibangun hanya toggle + label + satu percabangan ke jalur v1 yang sudah ada). Tidak ada pemilihan otomatis berdasarkan jaringan atau akurasi.
3. **Fakta arsitektur yang ditulis jujur:** gadget adalah thin client. Tanpa internet Muse tidak terhubung, sehingga percakapan suara mati total di mode apa pun (termasuk saklar cadangan, karena jawaban tetap dari Muse). Yang hidup offline hanya perilaku lokal: jam/Home, Mode Malam, Jam Tenang, timer lokal, kartu dari berkas terakhir yang tersinkron, dan pengumuman TTS offline. Klaim "fallback offline untuk percakapan" dihapus dari seluruh dokumen.

Konsekuensi:
- **Satu pipeline suara tunggal** yang dibangun dan diuji (bukan dua jalur + router): beban uji, soak, dan penanganan galat turun; cabang v1 `SpeechListener` hanya dipertahankan di belakang saklar.
- **Privasi K9 ikut berubah bentuk:** audio kini meninggalkan device (hanya ke Muse, hanya lewat `file.read` oleh Muse). Karena itu `voice.record` menuntut indikator rekam pada frame pertama, batas durasi 30 detik, penolakan saat Jam Tenang tanpa interaksi, hapus otomatis 10 menit/maks 3 berkas, dan event `voice.audio` tanpa isi.
- **Latensi dipisah dua kelas:** target ≤ 4 detik hanya untuk pengumuman lokal. Mode cloud mendapat budget sendiri yang **angkanya menunggu spike S3** (tasks 1.11–1.13): ukur kirim + transkrip ujung-ke-ujung dan WER kasar vs WhisperIME Small sebagai baseline pada kalimat Indonesia yang direkam di F1. Tidak ada angka final yang dikarang di dokumen sebelum spike selesai.
- **Penanda latensi** D10 menjadi T0–T5 dan CSV mendapat kolom `mode`.
- **Kebutuhan sisi Muse:** model faster-whisper Large v3 Turbo disiapkan di mesin Muse sebagai bagian spike S3, termasuk kemampuan membaca berkas OGG/Opus dan cara `file.read` memberi data biner (base64/ukuran maksimum — belum diverifikasi).
- Event `voice.text` v1 tetap ada hanya untuk saklar cadangan.

## Risks / Trade-offs

- [Kunci debug CI berubah tiap run → update APK = uninstall + pairing ulang + berkas workspace hilang] → batching pemasangan di device; kunci debug stabil dari rahasia CI diusulkan ke Asta (keputusan di luar sesi ini); tabel di `docs/IMPLEMENTATION-PLAN-v2.md`.
- [Cloud menolak nama perintah baru / tanpa titik] → probe katalog di bagian pertama tasks (1.10) sebelum membangun; nama dikunci di satu konstanta.
- [Latensi STT cloud tidak diketahui sebelum diukur] → spike S3 mengisi budget cloud; target ≤ 4 detik hanya untuk pengumuman lokal; eskalasi, bukan pelonggaran diam-diam (D10, D17).
- [Tanpa internet percakapan suara mati total] → dinyatakan terbuka sebagai fakta thin client; pesan galat jujur; perilaku lokal tetap hidup (D17).
- [Audio rekaman keluar dari device] → indikator rekam frame pertama, batas durasi, hapus otomatis, event tanpa isi, penolakan saat Jam Tenang (D17, spec voice-loop).
- [Akurasi Whisper Large v3 Turbo belum terbukti lebih baik di F1/ruang kamar] → spike S3 mengukur WER kasar vs WhisperIME Small.
- [Tick proaktif dimatikan Doze/OEM] → verifikasi device + cadangan AlarmManager (D4); soak 24 jam dengan engine aktif.
- [Proaktif terlalu cerewet → kuota Muse habis / pemilik mematikan gadget] → batas per hari, jeda, per-id sekali, Jam Tenang, tanpa catch-up banjir setelah Jam Tenang (satu kartu ringkasan).
- [Konten keuangan terlihat tamu] → Mode Tamu wajib dan menunda; dites eksplisit (spec).
- [Berkas kontrak ditulis setengah jalan/rusak/kedaluwarsa] → pola v1 (atomik, isi valid terakhir, ukuran), parser murni, tes valid/rusak/kedaluwarsa/oversize untuk tiga berkas baru.
- [Timer meleset saat proses dimatikan sistem] → pemulihan dari berkas + aturan terlambat (D7); uji bunuh-proses.
- [`NotificationListenerService` diblokir / konten dikaburkan Android 15] → spike S1 sebagai gerbang (D14), tanpa janji.
- [OCR Jepang tidak cukup akurat / APK membengkak] → spike S2 sebagai gerbang (D15).
- [Asta sebagai launcher default mengunci pengguna keluar] → `ControlActivity` tetap terjangkau; langkah rollback tercatat (D13).
- [`mood` terbatas 5 ekspresi dari aset P1] → dinyatakan; ekspresi baru lewat daftar aset P2.

## Migration Plan

1. Merge bertahap per cabang fitur; CI (matrix universal + modern) harus hijau di tiap merge (JVM test + lint + tes Python `app/src/main/python/androidtv/tests`).
2. Pasang APK debug CI di device target berdampingan dengan versi resmi. **Pembaruan dari build CI sebelumnya menuntut uninstall + pairing ulang** (kunci debug berubah); jadwalkan pemasangan dalam batch (lihat rencana).
3. Tidak ada migrasi data: berkas kontrak baru = berkas baru; `AstaSettings` hanya menambah kunci (`ttsLanguage`, `guest`, `proactive.*`).
4. Rollback: pasang APK sebelumnya; berkas `workspace/asta/*` yang tak dikenal diabaikan app lama.

## Open Questions

- **Nilai produk yang ditetapkan di sini dan perlu dikonfirmasi Asta bila ingin diubah**: tick 30 detik, batas 6 pengiriman proaktif/hari, jeda minimal 10 menit, jam pengingat tagihan default 10:00, lead wind-down default 30 menit, TTL `mood` default 120 detik, maks 5 timer, ≤ 20 catatan. Semuanya konstanta; mengubahnya tidak mengubah struktur.
- Bentuk persis "bangun" pada briefing pagi: spec memakai sentuhan pertama setelah Jam Tenang berakhir atau berakhirnya Jam Tenang (mana lebih dulu); sinyal sensor/Fitbit ditunda (butuh keputusan).
- Pengiriman `reminders.json` dari Muse (kapan/siapa menulis) dan format nominal yen = sisi Muse; kontrak ini cukup bagi penulis mana pun yang memakai `file.write`.
- Cakupan "Catatan" di E: daftar baca + hapus; edit/ringkas oleh Muse = lewat perintah `note`.
