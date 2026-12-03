# Laporan Tugas 12: Home (komponen, layout, NightController, HomeActivity, manifest)

Status: DONE_WITH_CONCERNS (tidak bisa compile/jalan di mesin ini; RED/GREEN ditunda ke CI/device).

## Konteks
Sesi sebelumnya mati di tengah tugas. Berkas komponen/layout/controller sudah ada; saya audit, perbaiki celah, lalu tulis tes dan `HomeActivity`.

## Dibuat
- `app/src/main/java/ai/muse/gadgeteverywhere/asta/ui/HomeActivity.kt` (baru): `Activity` biasa; FLAG_KEEP_SCREEN_ON; edge-to-edge (`setDecorFitsSystemWindows(false)` API 30+, flag `LAYOUT_*` di bawahnya; cutout mode ALWAYS/SHORT_EDGES); sistem bar disembunyikan transien (immersive); inset lewat `setOnApplyWindowInsetsListener` pada `controller.rootView`; `onStart` -> build bila belum (fallback inset kosong, supaya tak pernah layar hitam) lalu `controller.start()`; `onStop` -> `controller.stop()`; `onDestroy` -> `controller.release()`; `onConfigurationChanged` -> rebuild dengan inset terakhir + `requestApplyInsets()`; `dispatchTouchEvent` ACTION_DOWN -> `controller.onUserTouch()`. `BuildKey` (ukuran px + inset cutout + gestur bawah) mencegah rebuild ganda. `controller` internal (dipakai tes).
- `app/src/androidTest/java/ai/muse/gadgeteverywhere/asta/HomeLayoutTest.kt` (baru).

## Diubah
- `asta/ui/HomeViews.kt`: BUG: `nightClock` tidak pernah dimasukkan ke `nightLayer` (jam malam tak akan tampil). Ditambah `nightLayer.addView(nightClock)` di `assemble`.

## Audit (hasil)
- Manifest sudah benar: HomeActivity LAUNCHER + LEANBACK_LAUNCHER, `exported=true`, `singleTop`, `configChanges` persis brief; ControlActivity TANPA intent-filter (sudah dibereskan sesi lalu, `exported=false`).
- `AvatarView.onStarted/onStopped` (temuan parked T10): sudah dipanggil `HomeController.activate()` (onStarted) dan `pauseTimers()` (onStopped, dari `stop()` dan `detachAll()`); Activity memanggil `start/stop`, jadi lengkap.
- Berkas lain (ClockView, StatusBar, GlanceCard, EdgeHints, PrivacyIndicator, layout landscape/portrait, HomeText, ViewKit, NightController, HomeController) tidak ditulis ulang; tidak ada simbol hilang yang ditemukan.

## Tes (HomeLayoutTest, instrumentasi)
home_landscape_hierarchy, home_portrait_stack_order, glance_hidden_when_empty, avatar_does_not_move_when_glance_toggles, night_layout_only_red_elements, clock_not_clipped_portrait_night, privacy_indicator_not_in_cutout_band, clock_tnum_stable_width, launcher_is_home, long_name_ellipsized. Tes geometri membangun `HomeViews` + objek orientasi di root mandiri berukuran pasti (817x393 / 393x852 dp), jadi tak bergantung ukuran layar fisik; tes malam dan launcher memakai activity/PackageManager asli. Tes tidak diubah mengikuti implementasi.

## Cek silang statis (baca sumber, tanpa compile)
HomeController -> `LayoutSpec.compute(w,h,Insets,Insets)`, `AstaLayout.{kind,bar,clock,date,glance,avatarBox,hintBottom,widthDp,heightDp}`, `PixelShift.{offsetDp,next,INTERVAL_MS}`, `AstaSession.{pixelShiftIndex,pixelShiftAtMs,machine.state,connected,quietWindows,ui,noteUserInteraction,add/removeObserver}`, `SessionObserver` (3 metode cocok), `AstaSettings.{name,clock24,glanceText,nightMode,quietManual,quietFollowDynamic,clockOffAtNight}`, `GlanceSelector.select(null,String,Instant)`, `QuietHoursResolver.resolve(now,manual,dynamic,follow)`, `NightPolicy.decide`, `AvatarAssets.{loader,newCache}`, `AvatarView.{showState,setSpeaking,setNightFilter,onStarted,onStopped}`, `AstaScreen.HOME`, drawable ic_* yang dipakai: semua ada. HomeActivity -> `AstaSession.settings`, `AppSettingsStore`, `InsetsReader` (internal, satu modul), `HomeController` publik. Tes -> `StatusBar.labelView`, `HomeViews.HINT_CENTER_HALF_DP`, `HomeController.{buildFor,setNightProgressForTest,detachAll,rootView}` internal (androidTest satu modul dengan main). Tanpa "Muse" dan tanpa putih murni di teks/warna baru.

## Perlu CI / device
- Compile Kotlin + jalankan `--tests "*HomeLayoutTest"` (RED/GREEN ditunda; RED belum teramati).
- `clock_tnum_stable_width`: bergantung Inter di `res/font` memuat fitur `tnum`; jika gagal, ganti berkas font atau pakai pengukuran per-digit.
- [verifikasi di device] edge-to-edge/inset cutout beryllium (poni portrait), dispatch inset saat rotasi tanpa cutout (itulah alasan rebuild langsung di `onConfigurationChanged`), immersive bar transien, fade 3 dtk, pixel shift.

## Kekhawatiran
1. `SessionSurvivesActivityRecreateTest` masih `@Ignore("menunggu Tugas 12")`; bukan tesku jadi tidak saya ubah. Sekarang HomeActivity ada, koordinator bisa mencabut `@Ignore`.
2. Rotasi: rebuild pertama memakai inset basi (`rootWindowInsets`) lalu dikoreksi dispatch berikutnya; bisa dua kali rebuild pada perangkat dengan cutout (tidak berbahaya, avatar tak decode ulang). Poles penuh di Tugas 17.
3. Menyembunyikan bar sistem (immersive) adalah keputusan saya (spec hanya menyebut edge-to-edge); layout hanya membaca inset cutout/gestur, jadi tanpa ini isi menimpa status bar.
4. `StatusBar.onHold` -> membuka ControlActivity masih jembatan sementara (Tugas 14/16 menggantinya).
5. `night_layout_only_red_elements` mengubah sementara `clockOffAtNight` di pengaturan nyata (dipulihkan di `finally`).
