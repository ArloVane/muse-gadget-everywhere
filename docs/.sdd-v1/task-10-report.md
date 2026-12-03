# Laporan Tugas 10: FrameClock + AvatarView

Status: DONE_WITH_CONCERNS (belum bisa compile/jalan; RED/GREEN ditunda ke CI/device).

## Berkas
Dibuat (semua di `app/src/main/java/ai/muse/gadgeteverywhere/asta/avatar/` kecuali tes):
- `FrameClock.kt` : pembungkus `Choreographer.postFrameCallback` + `FramePacer`; `start/stop/setMinIntervalNanos/isRunning`.
- `AvatarAssets.kt` : `loader(context)` (decode PNG lalu `createScaledBitmap` ke 880, `recycle` aslinya, [verifikasi di device]), `newCache(loader)`, `newCache(context)`, `MAX_BYTES = 16 MiB`, `sizeOf = byteCount`.
- `AvatarView.kt` : `showState`, `setNightFilter`, `setSpeaking`, `onStopped`, tambahan `onStarted()`, `lastTransitionMs`, `shownAsset`, `frameClock`; companion `poseNames(state)` dan `nightMatrix()`.
- Tes: `app/src/androidTest/java/ai/muse/gadgeteverywhere/asta/AvatarViewTest.kt`.
Tidak diubah: vendor/, python/, tes lain.

## Tes (instrumentasi, hanya compile di CI)
transition_idle_to_listening_within_500ms, cache_total_le_16mb_after_transition, missing_asset_falls_back_to_idle, missing_idle_asset_blanks_without_crash, no_frames_when_stopped, night_filter_matrix, no_decode_on_reshow_same_state. Tes memakai loader palsu (bitmap 880x880) dan View tanpa Activity lewat `runOnMainSync`. Tes ditulis dari brief. RED/GREEN ditunda ke CI/device.

## Desain singkat
- Dua ImageView; crossfade 180 ms + loncat -8 dp -> 0 memakai satu `ValueAnimator` dengan `PathInterpolator(0,0,0,1)` (bukan ViewPropertyAnimator: ia memakai `postOnAnimation` yang tidak jalan pada View yang belum terpasang ke jendela, sehingga tes tanpa Activity tak bisa diandalkan). Penyimpangan kecil dari design D4.
- Decode di satu thread latar (`asta-avatar-decode`, daemon); `retain` dan `get` cache hanya di thread itu (cache memegang kunci saat decode, jadi main thread tidak diblok). Hasil dipasang di main thread lewat `Handler`; hasil usang dibuang lewat penghitung `generation`.
- Retain: sebelum decode = pasangan tampil + pasangan target; setelah transisi = pasangan target saja. Pasangan mitra (kedip/mulut) didecode setelah transisi.
- Kegagalan aset: `Log.e("AvatarView", ...)`, jatuh ke idle; bila idle gagal: gambar dikosongkan.
- Napas (idle, 15 fps), kedip (idle/listening/thinking/error, 30 fps selain idle), tukar mulut (speaking aktif, 30 fps) semuanya dari satu `FrameClock`. BOOT, SLEEP, malam: clock berhenti. Pivot napas = (tengah, 1120/1200 kotak persegi terkecil).
- `onStopped()`: stop clock, `removeCallbacksAndMessages(null)`, `animator.end()`. Hasil yang tiba saat berhenti ditahan; `onStarted()` memutar ulang yang hilang. `onDetachedFromWindow` memanggil `onStopped` + mematikan executor.
- Filter malam: matriks 4x5: R = 0,35 x luma (0,299/0,587/0,114); G = B = R x 0,15; alpha utuh. Nilai dari `AstaTheme.colors.nightAvatarLuma/GreenBlue`. Penafsiran "G/B x 0,15" = relatif terhadap kanal merah; dikonfirmasi di device secara visual.

## Cek silang statis
Dicek terhadap berkas repo: `BoundedAssetCache(maxBytes, sizeOf, loader)`, `retain(Set)`, `get`, `contains`, `totalBytes`, `decodeCount`; `FramePacer(minIntervalNanos)` + `shouldDraw`; `BlinkScheduler(Random).closedMs/nextDelayMs/isDouble`; `SpeakMouthScheduler(Random).nextSwapDelayMs`; `BreathCurve.scaleY(Long)`; `AstaTheme.motion.crossfadeMs/idleFps/listenFps`, `AstaTheme.colors.nightAvatarLuma/nightAvatarGreenBlue`; enum `AvatarState` (7 nilai). Aset: 12 PNG ada di `assets/asta/`, nama cocok dengan spec.
API Android dan level API: Choreographer.getInstance/postFrameCallback/removeFrameCallback (16), ValueAnimator + AnimatorListenerAdapter (11), PathInterpolator (21, minSdk 24 aman), ColorMatrix/ColorMatrixColorFilter (1), ImageView.setColorFilter/clearColorFilter/setScaleType (1), View.setPivotX/Y, alpha, translationY, scaleY (11), Handler/Looper.getMainLooper (1), SystemClock.elapsedRealtime (1), Bitmap.byteCount (12), Bitmap.createScaledBitmap/recycle (1), BitmapFactory.decodeStream/Options (1), Log.e (1), AssetManager.open (1), java.util.concurrent Executors (Java 5). Tidak ada API di atas 24, jadi tanpa guard SDK_INT. Androidtest: `androidx.test.platform.app.InstrumentationRegistry` (ada di androidx.test:runner 1.6.2), `AndroidJUnit4` dari androidx.test.ext:junit.
Kelas murni tidak diubah dan tidak diduplikasi.

## Untuk CI/device
- Compile Kotlin belum pernah dijalankan; periksa terutama lambda SAM `handler.post { return@post }`, tipe `Pair<String,String?>`.
- `./gradlew :app:connectedDebugAndroidTest --tests "*AvatarViewTest"`.
- [verifikasi di device] kualitas dan puncak memori `createScaledBitmap` vs `inDensity`; puncak sementara decode ≈ 5,8 MB (1200²) + 3,1 MB.
- Lihat logcat tag `AvatarView` untuk skenario aset hilang.
- Tampilan malam secara visual; kedip/napas terasa wajar.

## Kekhawatiran
1. Ruling menyebut `AvatarAssets.newCache()` tanpa argumen, tetapi `BoundedAssetCache` butuh loader di konstruktor; saya sediakan `newCache(loader)` dan `newCache(context)`. Parameter `assetLoader` di konstruktor `AvatarView` praktis tidak terpakai (cache yang men-decode); dokumentasi menyatakan harus loader yang sama. Pemanggil (HomeActivity) cukup `val loader = AvatarAssets.loader(ctx); AvatarView(ctx, AvatarAssets.newCache(loader), loader)`.
2. Lonjakan antar pose selama transisi mengikuti refresh layar (60 Hz), bukan `FrameClock`; sesuai batas "transisi <= 60 fps, <= 600 ms".
3. Tidak ada cek otomatis bahwa Log.e tertulis; hanya manual lewat logcat.
4. `FrameClock` tetap menerima callback vsync 60 Hz dan melewatkan frame (sesuai D4), bukan benar-benar tidur.
5. Teks nama pengguna sebagai keadaan kosong (spec "Kegagalan aset", bila semua aset gagal) belum ada: View hanya mengosongkan gambar; tugas HomeActivity/layar perlu membaca `shownAsset == null`.

## Perbaikan putaran 1
- Temuan Important (scaleY napas tidak direset): `resetBreath()` (scaleY=1f pada kedua ImageView) dipanggil di `showState` ke state non-IDLE, di `applyBase` bila pose tampil bukan IDLE, dan di `onStopped()`. Napas di `onFrame` hanya berjalan bila `shownState` dan `targetState` sama-sama IDLE, supaya frame tersisa tidak menerapkannya kembali.
- Tambahan `val breathScaleY` (pengait tes) di `AvatarView`; tes baru `breath_scale_reset_outside_idle` di `AvatarViewTest.kt` (tes lama tidak diubah). Belum dikompilasi/dijalankan (ditunda ke CI/device).
- Temuan Minor 2-7 tidak disentuh pada putaran ini.
