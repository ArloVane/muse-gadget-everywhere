## Context

Lihat `proposal.md` (Why/What) dan `docs/DESIGN-BRIEF.md` (design system, anatomi layar, §6 portrait) — brief adalah sumber angka visual; dokumen ini hanya memutuskan **cara membangunnya**.

Keadaan kode saat ini (diperiksa di repo):
- Shell Kotlin memakai Android Views **terprogram** (`Ui.kt`; tanpa XML layout, tanpa `res/font`), paket `ai.muse.gadgeteverywhere` (namespace tetap; `applicationId` sudah `ai.asta.gadget`). `targetSdk 35`, `minSdk 24`. Launcher saat ini `ControlActivity` (panel pairing/layanan). Manifest belum mengunci orientasi dan belum menangani `configChanges`.
- Penyimpanan pengaturan: `AppSettings` (satu JSON di `SharedPreferences`). Workspace berkas: `filesDir/workspace`, akses berpelindung lewat `DeviceBridge.workspaceFile`; penulisan dari Python (`file.write`) atomik (`os.replace` dari berkas parsial berawalan titik).
- Sumber event suara: TTS ada di `NativeMedia` (`UtteranceProgressListener.onStart/onDone/onError`); `voice.listen` membuka `VoiceActivity`; status koneksi lewat `GadgetService.connectionChanged`. Kartu `screen.show` dirender `DisplayActivity` (aktivitas terpisah).
- Galat perintah native yang berupa `IllegalStateException`/`IllegalArgumentException` dikembalikan ke runtime sebagai `{"ok":false,"error":<pesan>}` (`DeviceBridge.invoke`) — dipakai untuk penolakan `quiet_hours`.
- Aturan keras: `vendor/muse-gadget-sdk` tidak disentuh; overlay Python tidak diubah di v1.
- Verifikasi API: context7 belum terotorisasi di sesi penyusunan ini, sehingga detail API Android di bawah yang tidak pasti ditandai **[verifikasi di device]** dan tidak boleh dianggap benar sebelum diuji.

## Goals / Non-Goals

**Goals**
- Logika yang bisa diuji tanpa device dipisah dari View: state machine avatar, penjadwal kedip, resolver Jam Tenang, parser kontrak berkas, pemilih glance, pixel shift, kalkulator grid, cache bitmap berbatas byte → seluruhnya JVM unit test (JUnit, sudah ada di `build.gradle.kts`).
- Satu objek sesi berumur-aplikasi memiliki sesi mic/TTS/state avatar agar rotasi atau pembuatan ulang activity tidak memutus apa pun.
- Perubahan terisolasi di subpaket baru supaya merge dari upstream tetap murah (PRD §9).

**Non-Goals**
- Perintah custom, event proaktif, loop suara penuh, alarm/timer/konfirmasi, Now Playing berlirik, slideshow Frame, aset P2/P3 (lihat `proposal.md`).
- Sensor cahaya ambient untuk Mode Malam: v1 memakai jadwal (Jam Tenang) atau pilihan manual agar perilaku deterministik dan dapat diuji; sensor cahaya = peningkatan kemudian.
- Compose, XML layout, ViewPager2, RecyclerView untuk layar v1 (daftar pendek memakai `ScrollView`/`LinearLayout`).

## Decisions

### D1. Subpaket `ai.muse.gadgeteverywhere.asta` + satu Activity Home
Semua kode baru di `app/src/main/java/ai/muse/gadgeteverywhere/asta/` dengan sub-berkas per tanggung jawab (peta berkas ada di `docs/IMPLEMENTATION-PLAN-v1.md`). Satu `HomeActivity` menjadi launcher dan menampung A–F, overlay, Frame lewat pohon View yang dibangun ulang (bukan banyak Activity), sehingga satu pemilik untuk gestur, timer auto-kembali, pixel shift, dan kecerahan. `ControlActivity` tetap, tidak lagi `LAUNCHER`, dijangkau dari Pengaturan → Panel Kontrol.
*Alternatif*: satu Activity per layar → state rotasi/timer/pixel shift tersebar dan kebocoran lebih mungkin; ditolak. Mengganti `ControlActivity` → merusak alur pairing yang sudah teruji; ditolak.

### D2. `AstaSession`: pemilik sesi berumur-aplikasi
Objek singleton (diinisialisasi dari `GadgetApplication`) memegang: `AvatarStateMachine`, `SpeechListener` (pembungkus `SpeechRecognizer`), subscriber event TTS dari `NativeMedia`, status koneksi, flag jendela pengecualian Jam Tenang, dan bus event ringan (callback terdaftar, dilepas saat view dilepas). `HomeActivity` hanya **mengikat/melepas** observer pada `onStart/onStop` dan pada pembangunan ulang layout. Dengan `configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden"` activity tidak dibuat ulang saat rotasi; bila sistem tetap membuatnya ulang (alasan lain), sesi mic/TTS tidak terputus karena bukan milik activity. `SpeechRecognizer` harus dibuat dan dipanggil di main thread (batasan API); sesi disimpan sebagai field `AstaSession`, bukan field view.
*Alternatif*: ViewModel — butuh dependensi AndroidX lifecycle yang belum dipakai dan hanya selamat dari pembuatan ulang activity, bukan seluruh siklus view; ditolak.
**[verifikasi di device]** apakah WhisperIME bertahan bila jendela berubah ukuran saat merekam.

### D3. State machine murni
`AvatarStateMachine` adalah kelas Kotlin tanpa dependensi Android: `fun onEvent(e: AvatarEvent, nowMs: Long): List<AvatarEffect>`; waktu (`boot` 2 dtk, `error` 8 dtk, `thinking` timeout 30 dtk, `idle→sleep` 15 menit) dijadwalkan oleh pemanggil lewat `AvatarEffect.ScheduleTimeout(kind, delayMs)` dan masuk lagi sebagai `AvatarEvent.Timeout(kind)`. Tabel transisi di spec = satu `when` yang diuji penuh (matriks state × event). Tidak ada `Handler` di dalamnya → uji deterministik.

### D4. Gambar avatar: dua ImageView bertumpuk, loop frame sendiri
`AvatarView` (View kustom turunan `FrameLayout`) berisi dua `ImageView` untuk crossfade 180 ms + `ViewPropertyAnimator` untuk loncat (translasi −8 dp → 0). Napas (scaleY, pivot di titik tambat kaki) dan kedip digerakkan oleh **`FrameClock`** (loop `Choreographer.postFrameCallback` yang melewatkan frame: ≥ 66 ms antar-gambar pada 15 fps, ≥ 33 ms pada 30 fps, tanpa batas hanya selama jendela transisi ≤ 600 ms). `FrameClock.stop()` dipanggil pada `onStop`, layar mati (`ACTION_SCREEN_OFF`), dan saat Mode Malam; tidak ada `ValueAnimator` yang berjalan terus. Titik tambat kaki: (600/1200, 1120/1200) dari kotak avatar.
*Alternatif*: `AnimatedVectorDrawable`/sprite sheet → memori/panas naik (brief §4); ditolak. `ValueAnimator` bebas → 60 fps terus-menerus; ditolak.

### D5. Cache bitmap berbatas byte, decode sekali ke ±880 px
`AvatarBitmapCache(maxBytes = 16 * 1024 * 1024, decoder)`: peta nama→bitmap dengan akuntansi `byteCount`; API `retain(names: Set<String>)` melepas semua yang tidak di himpunan (pasangan aktif + target) setelah transisi selesai. Decode: 1200 px → target ±880 px (4 bytes × 880² ≈ 3,1 MB per gambar; empat gambar = ±12,4 MB < 16 MB). `BitmapFactory.inSampleSize` hanya pangkat dua (600 atau 1200 px), jadi skala ke ±880 memakai `inDensity/inTargetDensity` atau `Bitmap.createScaledBitmap` pada decode tunggal; pilihan final **[verifikasi di device]** (kualitas gambar dan puncak memori saat decode). Decode di thread latar tunggal, hasil dipasang di main thread; permintaan yang usang dibatalkan. Bitmap yang dilepas tidak di-`recycle()` di bawah renderer (pola yang sama dengan `DisplayActivity`); dilepas referensinya agar GC mengambilnya. Kunci cache = nama aset, bukan orientasi.

### D6. Kontrak berkas dibaca dengan parser murni + pengamat ringan
`GlanceFile.parse(text, nowMs): GlanceContent?` dan `QuietHoursFile.parse(text): QuietWindows?` murni (uji unit dengan JSON valid/rusak/kedaluwarsa). `WorkspaceWatcher` memeriksa `lastModified+size` kedua berkas tiap 5 dtk **hanya saat layar menyala** (dan sekali pada `onResume`), membaca hanya bila berubah, mengabaikan berkas > batas ukuran. Jalur dibangun lewat `DeviceBridge.workspaceFile(context, "asta/glance.json")` (pagar jalur dan larangan dotfile yang sudah ada). Ekspirasi dievaluasi dari jam sistem pada setiap tick menit, bukan dari berkas.
*Alternatif*: `FileObserver` — andal untuk `MOVED_TO` pada penggantian atomik tetapi menahan inotify watch dan rentan terhadap pembuatan ulang folder; polling 5 dtk murah dan cukup memenuhi syarat ≤ 5 dtk. Ditolak untuk v1.

### D7. Resolver Jam Tenang murni, di-tick per 30 dtk
`QuietHoursResolver.isQuiet(now: ZonedDateTime, manual: ManualRange, dynamic: QuietWindows?, followDynamic: Boolean): QuietDecision` (berisi `quiet: Boolean`, `source: Dynamic|Manual`, `coveredUntil`). Cakupan dinamis = `[updated_at, end jendela terakhir]` dan berumur ≤ 7 hari; di luar cakupan → manual. `java.time` dipakai: `minSdk 24` tidak memiliki `java.time` tanpa desugaring — **[verifikasi di device/build]**: bila `coreLibraryDesugaring` belum aktif di `build.gradle.kts`, tambahkan (tugas di rencana); alternatif `ThreeTenABP` ditolak (dependensi tambahan). Tick 30 dtk lewat `Handler` hanya saat layar menyala; plus `ACTION_TIME_CHANGED/TIMEZONE_CHANGED` untuk evaluasi ulang.

### D8. `QuietGate`: penolakan `speech.say`/`screen.show` di `DeviceBridge`
Dua baris di `DeviceBridge.dispatch` sebelum `media.speak` / pembukaan kartu memanggil `QuietGate.checkProactive(command)`; bila Jam Tenang aktif dan tidak ada interaksi pengguna dalam 120 dtk (`AstaSession.lastUserInteractionMs`), melempar `IllegalStateException("quiet_hours")` → runtime menerima `{"ok":false,"error":"quiet_hours"}`. Titik sentuh upstream kecil dan terisolasi (dua panggilan). Interaksi pengguna = sentuhan pada `HomeActivity`/`dispatchTouchEvent`, ketuk avatar, dan mic. Alarm/timer (v2) akan memanggil jalur berbeda yang tidak melewati gate.
**Keputusan produk yang diambil di sini (bukan dari PRD verbatim):** jendela pengecualian 120 dtk, karena PRD hanya mengatakan "tidak ada event proaktif/suara" dan tidak membedakan jawaban atas pertanyaan pemilik dari siaran proaktif.

### D9. Mode Malam dan kecerahan
`NightController` memutuskan `Day | Night` dari (`NightModeSetting`, `QuietDecision`). Kecerahan lewat `window.attributes.screenBrightness` (0–1); bila nilai efektif < batas minimum yang bisa dicapai sistem **[verifikasi di device — nilai minimum LineageOS beryllium]** ditambah `View` hitam penuh dengan alpha 0–50% di lapisan teratas (di bawah indikator privasi). Layar tetap menyala dengan `FLAG_KEEP_SCREEN_ON`. Peredupan 5 menit dan pemulihan 400 ms memakai satu `Handler` yang dibatalkan saat `onStop`. Fade siang→malam 3 dtk: animasi alpha antara dua lapisan, satu-satunya animasi yang diizinkan "berulang" di sekitar peralihan; dihentikan di akhir.

### D10. Pixel shift sebagai lapisan akar
Seluruh konten (termasuk bar status dan indikator privasi) berada di satu `contentRoot`; `PixelShift` murni mengembalikan offset dp dari indeks 0..8 (pola 3×3 ±6 dp); indeks disimpan di `AstaSession` (bukan di view) sehingga tidak reset saat rotasi; ditick tiap 3 menit lewat `Handler`. Pergeseran dikurangi bila akan menimpa inset cutout.

### D11. Layout: dua penyusun, satu set token
`LayoutSpec.compute(widthDp, heightDp, insets: Insets): AstaLayout` (murni: rect stage, rail, bar, zona gestur, jumlah kolom) dipilih dari rasio layar. `HomeLayoutLandscape`/`HomeLayoutPortrait` menyusun View dari `AstaLayout` + `AstaTheme`. Insets dibaca dari `WindowInsets` (`displayCutout`, `systemBars`, `systemGestures`) lewat satu penangan; **jangan menebak sisi poni dari rotasi**. Dengan `targetSdk 35` edge-to-edge dipaksakan, jadi inset wajib dikelola sendiri.

### D12. Gestur: `GestureRouter` murni + detektor di akar
`GestureRouter.decide(down: Point, current: Point, layout: AstaLayout, insets: Insets): Gesture?` murni (diuji tabel: dari mana gestur sah dimulai, ambang geser, arah dominan). Detektor di akar `HomeActivity` meneruskan MotionEvent; daftar vertikal (`ScrollView`) mengungguli gestur vertikal app selama gulir (`requestDisallowInterceptTouchEvent`). Hint pita: atas = bar Inbox (56–88 dp portrait), bawah = 769–793 dp portrait / pita 24 dp landscape di atas inset gestur. Tekan lama avatar = `GestureDetector` 600 ms (`ViewConfiguration` default 400 ms → atur manual).

### D13. Rotasi dibangun ulang manual, bukan dibuat ulang
`onConfigurationChanged` → `HomeController.rebuild(config)`: (1) `detachAll()` menghentikan `FrameClock`, animator, handler, dan melepas observer `AstaSession`; (2) pohon view baru dari penyusun sesuai rasio; (3) restore state dari `HomeUiState` (layar aktif, overlay, indeks gulir, posisi pixel shift) yang hidup di `AstaSession`; (4) indikator privasi digambar lebih dulu pada frame pertama. Siang: animasi rotasi jendela crossfade via `window.setWindowAnimations`/`overridePendingTransition`-setara **[verifikasi di device; API untuk crossfade rotasi berbeda per versi]**; malam: potong. Orientasi: `requestedOrientation` = `SCREEN_ORIENTATION_FULL_SENSOR` (Otomatis), `SENSOR_LANDSCAPE`, `SENSOR_PORTRAIT`; **[verifikasi di device]** bahwa `FULL_SENSOR` benar-benar memberi portrait terbalik pada LineageOS 22.2 beryllium dan bagaimana ia berinteraksi dengan kunci rotasi sistem; bila portrait terbalik tidak diberikan sistem, perilaku itu dicatat dan spec disesuaikan lewat revisi (bukan diam-diam).

### D14. Kartu `screen.show`: overlay Home bila Home terlihat, `DisplayActivity` bila tidak
Bila `HomeActivity` sedang resumed, `DeviceBridge` mengalihkan kartu **tanpa gambar** ke `CardOverlay` lewat `AstaSession`; kontrak event (`screen.shown/action/error`, `job_id`) dipertahankan identik. Kartu **dengan gambar** serta mode `media` tetap lewat `DisplayActivity` (pemuat gambar berbatas 8 MiB yang sudah teruji) hanya dengan penyelarasan token tema. Ini mempersempit perubahan pada kode upstream yang rumit.
*Trade-off*: kartu bergambar tidak memakai tata letak overlay; diterima karena brief tidak mendefinisikan anatomi kartu bergambar.

### D15. Tema, font, ikon
`AstaTheme` (objek Kotlin) memegang semua token (warna, ukuran sp/dp, durasi, easing) — satu sumber, dipakai uji unit melawan tabel brief. Font Inter (Regular/Medium/SemiBold TTF, SIL OFL 1.1) diunduh dari rilis resmi rsms/inter dan ditaruh di `app/src/main/res/font/` (rujukan tugas T0 di rencana); `fontFeatureSettings = "tnum"`. Ikon: SVG Material Symbols Rounded (Apache 2.0) diunduh dari repo resmi `google/material-design-icons` dan dikonversi ke VectorDrawable (alat `vd-tool` atau impor Android Studio) → `res/drawable/ic_*.xml`; hanya 39 ikon di daftar N5. Audit string "Muse" lewat skrip `scripts/audit_strings.py` (daftar putih di berkas data).

### D16. Penyimpanan pengaturan
`AstaSettings` = pembungkus bertipe di atas `AppSettings` dengan satu sub-objek JSON `"asta"` (kunci: `name`, `accent`, `clock24`, `glanceText`, `brightnessDay`, `brightnessNight`, `nightMode`, `clockOffAtNight`, `idleFps`, `orientation`, `quiet.follow`, `quiet.start`, `quiet.end`, `quiet.days`, `sleepAfterMin`). Tidak mengubah kunci lama. `AppSettings.write` memakai `commit()` sinkron (sudah ada); perubahan slider ditulis saat jari diangkat, bukan tiap frame.

## Risks / Trade-offs

- [Memori bitmap pada 24/7 → crash jam ke-20] → cache berbatas byte (D5) dengan uji unit yang menegaskan ≤ 16 MB, uji instrumentasi dua pasang aktif, pengukuran `dumpsys meminfo` 60 menit dan 100× rotasi (runtime-stability).
- [Sesi mic putus saat rotasi] → `configChanges` + `AstaSession` pemilik sesi (D2, D13); uji instrumentasi memutar HP saat Listening/Speaking dan uji manual di device karena perilaku WhisperIME tidak dapat disimulasikan.
- [`FULL_SENSOR`/portrait terbalik tidak sesuai harapan] → ditandai [verifikasi di device]; bila ditolak sistem, catat dan ubah spec lewat revisi.
- [Gestur app bentrok gestur sistem] → zona mulai gestur (D12), uji dengan navigasi gestur LineageOS, bukan 3 tombol.
- [Panas SoC 845 24/7] → FPS idle 15, 0 fps malam, peredupan 5 menit; log suhu soak, ambang 42 °C.
- [WhisperIME tidak mengirim RMS] → strip berdenyut 1 Hz (spec Listening).
- [SherpaTTS tanpa `onRangeStart`] → caption per kalimat saat `onDone` per kalimat. Karena `NativeMedia.speak` mengirim satu ujaran, v1 memecah teks per kalimat sebelum antrean TTS hanya untuk caption **[verifikasi di device]**.
- [`java.time` di `minSdk 24`] → desugaring (D7), diverifikasi build.
- [Penolakan `speech.say` saat Jam Tenang merusak jawaban sah] → pengecualian 120 dtk (D8); uji skenario "jawab pertanyaan pemilik di malam hari".
- [Alarm layar penuh saat rotasi] → di luar v1 (alarm v2); dicatat sebagai uji v2.
- [Aset tidak sejajar tambat (loncatan avatar)] → uji tumpuk 50% dan difference sudah syarat brief §3.2; uji otomatis membandingkan dimensi 1200×1200 dan alpha di tepi.
- [Launcher berpindah → pengguna lama kehilangan panel] → Panel Kontrol di Pengaturan (spec `settings`).

## Migration Plan

1. Merge perubahan bertahap per cabang fitur; CI (`ci.yml` matrix universal + modern) harus hijau di tiap merge.
2. APK debug hasil CI dipasang berdampingan dengan versi resmi (`applicationId` sudah berbeda); tidak ada migrasi data (pengaturan baru = kunci baru).
3. **Rollback**: pasang ulang APK build sebelumnya (data pengaturan lama tetap karena hanya menambah sub-objek `"asta"`); bila Home bermasalah, `ControlActivity` masih dapat dijangkau lewat `adb shell am start -n ai.asta.gadget/ai.muse.gadgeteverywhere.ControlActivity`.
4. Prasyarat setup yang dicatat di dokumen: pengecualian optimalisasi baterai, WhisperIME + SherpaTTS sebagai default (PRD §9).

## Open Questions

- Nilai default rentang manual Jam Tenang (23:00–07:00 dipakai sebagai placeholder) menunggu keputusan pemilik; mengganti default tidak mengubah spec atau tugas (cukup nilai konstanta dan uji default).
- Durasi pose `boot` 2 dtk (keputusan desain di spec) dapat disetel setelah dilihat di device tanpa mengubah struktur.
- Lokasi pengisi `glance.json`/`quiet-hours.json` dari sisi Muse (perintah custom `glance.set` dan pengirim jadwal tidur) adalah cakupan v2; kontrak berkas di sini sudah cukup bagi penulis mana pun yang memakai `file.write`.
