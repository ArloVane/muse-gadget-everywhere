# Laporan Tugas 5 + 6

Status: DONE_WITH_CONCERNS (RED/GREEN ditunda ke CI; tidak ada Java/Gradle di mesin ini).

## Berkas dibuat
Main (`app/src/main/java/ai/muse/gadgeteverywhere/asta/`):
- `theme/IconNames.kt` — `IconNames.N5` (39 nama, satu tempat; dipakai ulang Tugas 9)
- `data/GlanceFile.kt` — `Urgency`, `GlanceContent`, `GlanceFile`, `GlanceSelector`
- `data/WorkspaceWatcher.kt` — `FileStat`, `FileSource`, `WorkspaceWatcher<T>`
- `data/QuietGate.kt` — `QuietGate`
Diubah: `data/QuietHours.kt` (ManualRange tidak diubah bentuknya; ditambah `QuietWindow`, `QuietWindows`, `QuietSource`, `QuietDecision`, `QuietHoursFile`, `QuietHoursResolver`, `internal fun parseIsoInstant`).

Tes (`app/src/test/java/ai/muse/gadgeteverywhere/asta/`, ditulis SEBELUM implementasi, tidak disesuaikan setelahnya):
- `GlanceFileTest`: valid_full_example, valid_with_expires_at_and_success_urgency, urgency_defaults_to_u0, broken_json_null, wrong_version_null, empty_text_null, oversize_null (4097 null, 4096 ok), text_81_chars_null, text_length_counts_code_points, progress_out_of_range_null, unknown_icon_falls_back, icon_list_has_39_names, selector_priority_file_beats_manual / _manual_as_fallback / _nothing, expired_file_ignored
- `QuietHoursFileTest`: spec_example_valid, spec_example_without_seconds..., end_before_start_dropped_others_kept, all_windows_invalid_null, fifteen_windows_rejected (14 ok), empty_windows_null, missing_updated_at_or_bad_version_null, broken_json_null, oversize_null (8193 null, 8192 ok)
- `QuietHoursResolverTest`: sanity_weekdays, dynamic_active, dynamic_overrides_manual, expired_after_7d, after_last_window_falls_to_manual, before_updated_at_is_outside_coverage, follow_off_uses_manual, no_dynamic_uses_manual, manual_crosses_midnight, manual_day_pills, manual_empty_days_never_active, manual_same_day_range, manual_start_equals_end_disabled, dst_free_timezone_change (Tokyo vs Jakarta), dynamic_decision_is_zone_independent
- `WorkspaceWatcherTest`: watcher_reads_only_on_change, watcher_keeps_last_good_on_broken, watcher_returns_false_when_rewritten_with_same_value, watcher_ignores_oversize, watcher_oversize_keeps_last_good, watcher_missing_file_keeps_none, watcher_missing_file_keeps_last_good, watcher_parse_exception_is_treated_as_broken
- `QuietGateTest`: gate_blocks_proactive_in_quiet, gate_allows_within_120s_of_interaction (30 s dan tepat 120 s), gate_blocks_at_120s_plus_1ms, gate_allows_when_not_quiet

## Cek silang statis (manual)
- Semua import/nama diperiksa: org.json 20240303 sudah di `testImplementation` (build.gradle.kts baris 103); java.time via desugaring/JDK; tidak ada `android.*` di kelas murni.
- Hari: 2026-12-04 Jumat, 12-05 Sabtu, 12-07 Senin (diverifikasi python3; juga ada tes sanity_weekdays).
- Jejak tiap asersi waktu (Tokyo/Jakarta, pil hari, batas 7 hari, dst.) dilakukan manual; semuanya konsisten dengan implementasi. dst test: 15:00Z = Tokyo Sab 00:00 (aktif) vs Jakarta Jum 22:00 (tidak).
- `git diff -- vendor` kosong; overlay Python tak disentuh; tidak ada commit.

## Keputusan tafsir (spec diam)
- Cakupan dinamis: `updated_at <= now < end terakhir`; kedaluwarsa bila `now > updated_at + 7 hari` (tepat 7 hari masih valid). `dynamicCoveredUntil` = end terakhir bila DYNAMIC, selain itu null.
- Glance: `meta` > 60 karakter / bukan string -> meta dibuang (kartu tetap valid); `expires_at` ada tapi tak bisa di-parse -> seluruh berkas ditolak; `progress` bukan angka -> ditolak; urgency tak dikenal -> U0; teks hanya spasi -> ditolak; teks manual dipotong 80 code point.
- QuietHoursFile: jendela tak bisa di-parse ikut dibuang; larik > 14 ditolak walau sebagian tak valid; jendela diurutkan per `start`.
- `WorkspaceWatcher.current` memakai `private set` (@Volatile); stat hilang -> isi valid terakhir dipertahankan; isi rusak tidak dibaca ulang tiap tick; kegagalan baca I/O dicoba lagi tick berikutnya.
- `QuietGate`: parameter `command` tidak dipakai (hanya untuk tanda tangan sesuai brief).

## Perlu diverifikasi CI
- Kompilasi + seluruh tes di atas (RED/GREEN tidak pernah dijalankan). Titik berisiko kompilasi: `when (val p = ...) { null, JSONObject.NULL -> ...}`, `assertThrows` dengan lambda SAM, inferensi `WorkspaceWatcher` di tes parse_exception.

## Perbaikan setelah review
- WorkspaceWatcher: stat null kini mengosongkan `current` (true bila sebelumnya terisi) dan mereset stat. Tes `watcher_missing_file_keeps_last_good` diganti `watcher_deleted_file_clears_current`; `watcher_missing_file_keeps_none` tetap. (Catatan: bagian "stat hilang -> isi valid terakhir dipertahankan" di atas sudah tidak berlaku.)
- QuietGate: hanya `speech.say` dan `screen.show` yang dicek; perintah lain lolos. Tes baru `gate_ignores_other_commands`. Parameter `command` kini dipakai.
- QuietGate KDoc: jam yang sama untuk nowMs/lastUserInteractionMs; "belum pernah interaksi" = nilai jauh di masa lalu.
- Tetap belum dijalankan (CI).

## Kekhawatiran
- Pemanggil nanti (Tugas 13/AstaSession) harus mengevaluasi ulang resolver saat ACTION_TIMEZONE_CHANGED / TIME_SET (spec ≤30 dtk); resolver sendiri murni dan menerima `ZonedDateTime` baru.
