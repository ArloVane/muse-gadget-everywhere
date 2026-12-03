# Review Tugas 10: FrameClock + AvatarView

- Spec compliance: ✅ (dengan catatan penafsiran filter malam, temuan 3)
- Quality: Approved (tanpa Critical; 1 Important kecil bisa diperbaiki sekarang atau dicatat)

Poin keselamatan yang dicek:
- Tidak ada `Bitmap.recycle()` pada bitmap yang masuk cache (hanya `src` internal di `AvatarAssets.loader`, tidak pernah dibagikan). Cache hanya melepas referensi, jadi ImageView yang masih memegang bitmap lama tidak bisa memicu "recycled bitmap". Aman.
- Semua akses cache dari satu thread latar (FIFO) plus `@Synchronized`; urutan `retain` ↔ `get` terjaga. Status View (`base/alt/shownNames/...`) hanya disentuh di main thread. Hasil usang dibuang lewat `generation`.
- Setelah `onStopped()`: handler dikosongkan, hasil yang tiba ditahan di `deferred`, clock berhenti; `updateClock` menolak start saat `stopped`. Tidak ada callback yang menerapkan hasil setelah berhenti. `onStarted()` memutar ulang dengan benar.
- Akuntansi cache: maksimum 4 entri x ~3,1 MB (880x880 ARGB) ~12,4 MB <= 16 MB; jalur fallback tetap <= 4 entri. Pelepasan pasangan lama lewat `loadAlt -> retain(names)` sesuai tes.
- Tes: dependensi androidTest ada (runner 1.6.2, ext:junit 1.2.1); import benar; telusur mental ketujuh tes lulus (ValueAnimator tetap jalan tanpa window; `lastTransitionMs` di-reset sinkron di `showState`).

## Temuan
1. [Important] AvatarView.kt:387-392 / 144-155 — `scaleY` napas tidak direset saat keluar dari IDLE. Clock lanjut di LISTENING/THINKING/ERROR tetapi napas hanya dihitung untuk IDLE, jadi avatar tertinggal di skala 1,000-1,012 (misal 1,01) selama state itu, dan bila masuk SLEEP/BOOT jadi macet di skala acak. Perbaikan: di `applyBase` (dan saat `shownState != IDLE`) set `viewA.scaleY = viewB.scaleY = 1f`.
2. [Minor] AvatarView.kt:209-215 — `onDetachedFromWindow` men-set `stopped=true`, `generation++`, tetapi tidak ada `onAttachedToWindow`. Bila View dilepas lalu dipasang lagi tanpa `onStarted()`, tampilan beku; dan `showState(sama)` ditolak oleh guard `state == targetState` sementara `applyPending` masih true. Perbaikan: panggil `onStarted()` di `onAttachedToWindow` (atau dokumentasikan bahwa host wajib memanggilnya; HomeActivity tugas 11 harus memanggil `onStarted/onStopped` di onStart/onStop).
3. [Minor] AvatarView.kt:453-465 — Penafsiran filter malam: R = 0,35 x luma, G/B = R x 0,15. Spec design-tokens: "luminans x 0,35 dan G/B x 0,15" (ambigu). Dengan matriks ini luminans keluaran = 0,35 x 0,404 ~ 0,14 x masukan, bukan 0,35. Bila "luminans x 0,35" dibaca literal, R seharusnya ~0,866 x luma. Konfirmasi visual di device (tugas 21) dan catat penafsiran terpilih; tes `night_filter_matrix` mengunci penafsiran saat ini.
4. [Minor] AvatarView.kt:157-167 — `setSpeaking(false)` memanggil `refreshFront()` saat transisi masih berjalan: `base` sudah pose baru sementara front masih pose lama yang sedang memudar, sehingga terlihat kilatan. Lewati `refreshFront` bila `animator != null`.
5. [Minor] AvatarView.kt:103-104 — Setelah fallback (mis. thinking gagal -> idle), `targetState` tetap THINKING sehingga `showState(THINKING)` ulang tidak mencoba lagi; sesuai "jujur" tetapi tidak pulih bila aset muncul. Dapat diterima untuk v1.
6. [Minor] Tes — `cache.totalBytes`/`decodeCount`/`frameClock.isRunning` dibaca dari thread tes tanpa `@Volatile` (aman dalam praktik karena `Thread.sleep`/`runOnMainSync`). `missing_asset_falls_back_to_idle` tidak memeriksa Log.e (diakui di laporan). Tidak memblokir.
7. [Minor] Puncak memori decode ~5,8 MB + 3,1 MB di luar akuntansi cache (diakui; ditandai verifikasi di device).
