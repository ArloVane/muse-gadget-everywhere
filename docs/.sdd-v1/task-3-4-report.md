# Laporan Tugas 3 + 4

Status: DONE_WITH_CONCERNS (tidak bisa compile/jalankan; RED/GREEN ditunda ke CI).

## Berkas dibuat
Main (`app/src/main/java/ai/muse/gadgeteverywhere/asta/avatar/`):
- `AvatarStateMachine.kt` (enum AvatarState/TimeoutKind, sealed AvatarEvent/AvatarEffect, kelas mesin)
- `Schedulers.kt` (BlinkScheduler, BreathCurve, SpeakMouthScheduler)
- `BoundedAssetCache.kt`, `FramePacer.kt`

Test (`app/src/test/java/ai/muse/gadgeteverywhere/asta/`):
- `AvatarStateMachineTest.kt`: transition_table, state_changed_effect_emitted, error_schedules_8s, invalid_event_ignored, boot_needs_both, app_started_schedules_boot_2s, thinking_times_out_30s, sleep_schedule_resets_on_interaction, entering_idle_schedules_sleep, all_states_all_events_never_throw (7 x (12 objek + 4 Timeout))
- `SchedulersTest.kt`: blink_delays_in_range, double_blink_rate, breath_bounds_and_period, mouth_rate
- `BoundedAssetCacheTest.kt`: budget_never_exceeded, retain_releases_others, second_get_is_cached, over_budget_throws, real_pair_sizes_fit
- `FramePacerTest.kt`: limits_to_15fps, limits_to_30fps, first_frame_is_drawn

## Keputusan desain
- Konstruktor mesin: `AvatarStateMachine(sleepAfterMs = 15*60_000, initialState = BOOT)`; `state` publik read-only. Boot 2000 / error 8000 dari `AstaTheme.motion`; thinking 30000 konstanta.
- Wildcard: AppStarted -> BOOT; ConnectionLost, RecognizerError, TtsError -> ERROR dari state mana pun (spec "*->error"). ERROR+error lagi = hanya Schedule ulang (tanpa StateChanged).
- ConnectionReady di luar BOOT diabaikan (tabel tak menjelaskan "tersambung ulang"; yang memicu boot ulang adalah AppStarted). Bila perilaku lain diinginkan, ubah di satu tempat.
- SLEEP bangun (-> IDLE) oleh Tap, MicStarted, Interaction.
- Keluar state membatalkan timernya (Cancel BOOT/SLEEP/THINKING/ERROR); masuk IDLE selalu Schedule(SLEEP).
- Interaction di IDLE: persis `[Cancel(SLEEP), Schedule(SLEEP, sleepAfterMs)]`.
- Cache: sebelum decode entri baru, semua entri di luar himpunan `retain` dibuang; lalu bila total+ukuran > max -> ISE("cache budget") (entri tidak disimpan). `get` tanpa `retain` sebelumnya berarti hanya entri terakhir yang bertahan.
- FramePacer: frame pertama selalu digambar; jam mundur = gambar ulang dan re-anchor.
- Tes `retain_releases_others` saya perbaiki sendiri sebelum selesai (versi awal salah memahami semantik evict-sebelum-decode; ini tes baru milik saya, bukan penyesuaian ke tes yang sudah disepakati).

## Penelusuran statis
- Pacer 60 Hz, t_i = i*1e9/60 (floor): 15 fps (min 66.666.666) gambar di i=0,4,...,56 = 15 (selisih floor 66.666.666/667 selalu >= min); 30 fps (min 33.333.333) i=0,2,...,58 = 30.
- double_blink: p ~ 0,10 sd 0,003 -> dalam [0,08;0,12]. mouth_rate: rata-rata delay ~146 ms -> 6,85/dtk. Breath: 0 -> 1,0; 2000 -> 1,012; 4000 -> 1,0.
- Cache: budget_never_exceeded maks 2 entri x 3.097.600 = 6,2 MB; over_budget: 10 MB + 10 MB > 16 MB -> throw, totalBytes tetap 10 MB.
- Matriks state x event: tiap cabang `when` eksaustif (else), tanpa pengecualian.
- Tidak ada import android.*. Dependensi junit 4.13.2 sudah ada di build.gradle.kts.

## Harus dicek CI
Kompilasi Kotlin (khususnya `object` bersarang di sealed interface, `data class Row` lokal di tes, `+=` pada val MutableList), dan semua tes hijau. `git diff -- vendor/` tidak disentuh.

## Kekhawatiran
- Tak ada compile lokal: mungkin ada salah ketik kecil yang baru ketahuan di CI.
- Keputusan ConnectionReady-di-luar-BOOT dan "bangun lewat Tap" adalah tafsir; tinjau.

## Perbaikan review (putaran 2)
- LISTENING: `TimeoutKind.LISTENING` ditambah; masuk LISTENING -> Schedule(LISTENING, 15000), keluar -> Cancel(LISTENING), Timeout(LISTENING) -> IDLE. Spec (avatar-state-machine dan spec lain) TIDAK menyebut durasi listening; 15000 ms adalah konstanta bernama `LISTENING_TIMEOUT_MS` pilihan sendiri. Matriks never-throw kini memakai TimeoutKind.values().size.
- Reconnect: mesin melacak `connected` (awal = initialState != BOOT). ConnectionReady di luar BOOT: bila sudah terhubung diabaikan, bila setelah ConnectionLost -> BOOT + Schedule(BOOT). AppStarted tidak melupakan koneksi (bootConnectionReady = connected), jadi BOOT selesai cukup dengan Timeout(BOOT).
- Tes baru: listening_times_out, leaving_listening_cancels_timer, reconnect_after_loss_boots, connection_ready_when_connected_is_ignored, app_started_when_already_connected_completes_on_timeout, tolerates_2ms_jitter.
- KDoc Schedule: "Replaces any pending timer of the same kind".
- FramePacer: toleransi 2 ms (gambar bila selisih >= min - 2.000.000). Telusur ulang: 15 fps ambang 64.666.666 -> gambar di i=0,4,..,56 = 15 (i=3 hanya 50 ms); 30 fps ambang 31.333.333 -> i=0,2,..,58 = 30 (i=1 hanya 16,7 ms).
- BoundedAssetCache loader-sebelum-budget dibiarkan (diparkir). Masih belum dikompilasi; CI yang memverifikasi.
