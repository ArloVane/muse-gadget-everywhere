# Brief Tugas 17: Rotasi dan orientasi
**Menutup** 9.1, 9.2, 9.3, 9.4. **Review Focus 3. Item uji eksplisit — SESI MIC SAAT ROTASI (R1–R6) dan MEMORI (lihat Tugas 18).**
**Files:** Create `asta/ui/OrientationController.kt`; Modify `HomeController.kt` (`rebuild`/`detachAll`), `HomeActivity.kt` (`onConfigurationChanged`), `DisplayActivity.kt` (token tema); Test instrumentasi `RotationTest.kt` + aktifkan `SessionSurvivesActivityRecreateTest` dari Tugas 11.
**Interfaces:** `class OrientationController(activity: Activity, settings: AstaSettings) { fun apply(); fun mapping(mode: OrientationMode): Int }` — `AUTO → SCREEN_ORIENTATION_FULL_SENSOR`, `LOCK_LANDSCAPE → SCREEN_ORIENTATION_SENSOR_LANDSCAPE`, `LOCK_PORTRAIT → SCREEN_ORIENTATION_SENSOR_PORTRAIT` **[verifikasi di device: FULL_SENSOR memberi portrait terbalik di LineageOS 22.2 beryllium? interaksi dengan kunci rotasi sistem?]**.
- [ ] **Step 1 (tes instrumentasi):**
  - **R1 `rotation_while_listening_keeps_session`:** mulai Listening dengan `FakeSpeechEngine`; putar landscape → portrait; assert engine sama, `isListening` true, `onError` tidak terpanggil, indikator mic tidak absen > 1 frame (sampel via `Choreographer` selama rotasi), lalu `deliver("jam berapa")` menghasilkan `SpeechOutcome.Text`.
  - **R2 `rotation_while_speaking_no_repeat`:** TTS tiruan dengan ujaran 20 detik; putar di detik ke-5; assert `onStart` dipanggil 1×, `onDone` 1×, `CaptionModel.index` tidak turun.
  - **R3 `rotation_does_not_recreate_activity`:** `onCreate` dihitung 1× setelah 10 rotasi (`configChanges` terdaftar).
  - **R4 `connection_status_unchanged_across_10_rotations`.**
  - **R5 `activity_recreate_does_not_kill_session`:** `scenario.recreate()` saat Listening (aktifkan tes Tugas 11).
  - **R6 `night_rotation_cuts_without_wake`:** dalam NIGHT, kecerahan jendela sebelum = sesudah, tanpa animasi (durasi layout baru ≤ 1 frame), avatar tidak melompat.
  - Lainnya: `layout_follows_aspect_not_name` (portrait terbalik → layout portrait, cutout bawah); `state_preserved` (layar Pengaturan bagian Tampilan tetap, slider sama); `auto_return_not_reset_by_rotation`; `pixel_shift_index_preserved`; `rotation_not_a_flip_reaction` (tidak ada event reaksi "dibalik"); `avatar_decode_count_zero_on_rotation` (`decodeCount` sama sebelum/sesudah); `detach_all_stops_frame_clock_and_handlers` (setelah `detachAll()` tidak ada callback tertinggal).
- [ ] **Step 2:** GAGAL. **Step 3:** implementasi — `detachAll()` (hentikan `FrameClock`, batalkan `Handler`, lepas `SessionObserver`, kosongkan referensi view) → bangun pohon baru dari `LayoutSpec` → pulihkan `HomeUiState` → gambar `PrivacyIndicator` lebih dulu; transisi siang crossfade **[verifikasi di device: mekanisme crossfade rotasi]**; malam potong. **Step 4:** PASS di device. **Step 5:** Checkpoint.


## Global Constraints (dari rencana)

- `vendor/muse-gadget-sdk` **tidak boleh diubah**; `git diff -- vendor/muse-gadget-sdk` harus kosong di akhir tiap tugas.
- Overlay Python (`app/src/main/python/androidtv/`) **tidak diubah** di v1.
- `applicationId = ai.asta.gadget`; `namespace` tetap `ai.muse.gadgeteverywhere` (jangan direfaktor).
- `minSdk 24`, `targetSdk 35`, `compileSdk 35`.
- Cache bitmap avatar ≤ **16 MB** (`16 * 1024 * 1024` byte); hanya pasangan aktif + target.
- Transisi pose ≤ **500 ms**; FPS: idle ≤ 15, listening ≤ 30, transisi ≤ 60 maks 600 ms, malam 0.
- Auto-kembali: B 30, C 60, D 60, E 30, F 120 detik. Error: pose 8 detik lalu idle. Boot 2 detik.
- Kontrak berkas: `workspace/asta/glance.json` (≤ 4 KiB) dan `workspace/asta/quiet-hours.json` (≤ 8 KiB); jalur lewat `DeviceBridge.workspaceFile` (pagar jalur yang ada); kedaluwarsa Jam Tenang 7 hari.
- Tanpa root; tanpa bayangan/elevasi; tanpa putih murni; tanpa string "Muse" di teks pengguna (kecuali daftar putih atribusi).
- Perilaku API yang belum pasti ditandai **[verifikasi di device]** — jangan dianggap benar sampai tugas 21 mencatat hasilnya.
- **Commit dan push hanya bila Asta memintanya.** Langkah "checkpoint" di bawah = jalankan `git status`/`git diff --stat` dan laporkan; commit hanya atas permintaan, dengan gaya pesan riwayat repo dan baris `Co-Authored-By` dari konfigurasi sesi.

## Review Focus

Masukan/kondisi yang disiratkan spec tetapi paling mungkin menggigit pemakai; tiap butir punya tes di tugas pemilik (tertera):

1. **Berkas kontrak ditulis setengah jalan / rusak / sangat besar** → tampilan tidak berkedip atau crash; isi valid terakhir dipertahankan (Tugas 5, 6, 13).
2. **Jam/zona waktu sistem berubah, atau HP melewati tengah malam saat rentang manual melewati tengah malam** → status Jam Tenang tepat (Tugas 5).
3. **Rotasi saat transisi avatar, saat overlay Listening/Speaking, atau berturut-turut cepat** → tanpa crash, tanpa decode ulang, tanpa sesi putus (Tugas 11, 17, 18, 20).
4. **Aset gambar hilang/rusak, atau izin mikrofon ditolak / pengenal suara tidak ada** → pose `idle`/`error` yang jujur, bukan crash (Tugas 10, 11, 15).
5. **Nama panggilan kosong, sangat panjang, atau berisi karakter khusus; teks glance 80 karakter** → ditolak/dipotong rapi, tata letak utuh (Tugas 2, 12, 16).


## Review Focus (dari rencana)

Masukan/kondisi yang disiratkan spec tetapi paling mungkin menggigit pemakai; tiap butir punya tes di tugas pemilik (tertera):

1. **Berkas kontrak ditulis setengah jalan / rusak / sangat besar** → tampilan tidak berkedip atau crash; isi valid terakhir dipertahankan (Tugas 5, 6, 13).
2. **Jam/zona waktu sistem berubah, atau HP melewati tengah malam saat rentang manual melewati tengah malam** → status Jam Tenang tepat (Tugas 5).
3. **Rotasi saat transisi avatar, saat overlay Listening/Speaking, atau berturut-turut cepat** → tanpa crash, tanpa decode ulang, tanpa sesi putus (Tugas 11, 17, 18, 20).
4. **Aset gambar hilang/rusak, atau izin mikrofon ditolak / pengenal suara tidak ada** → pose `idle`/`error` yang jujur, bukan crash (Tugas 10, 11, 15).
5. **Nama panggilan kosong, sangat panjang, atau berisi karakter khusus; teks glance 80 karakter** → ditolak/dipotong rapi, tata letak utuh (Tugas 2, 12, 16).


## Peta berkas (dari rencana)

Semua jalur Kotlin relatif ke `app/src/main/java/ai/muse/gadgeteverywhere/`; tes JVM di `app/src/test/java/ai/muse/gadgeteverywhere/asta/` (nama `<Kelas>Test.kt`); tes instrumentasi di `app/src/androidTest/java/ai/muse/gadgeteverywhere/asta/`.

| Berkas (baru kecuali ditandai) | Tanggung jawab | Murni (JVM)? |
|---|---|---|
| `asta/theme/AstaTheme.kt` | semua token (warna, sp/dp, durasi, easing) | ya |
| `asta/theme/Fonts.kt` | muat Inter, `tnum` | tidak |
| `asta/settings/AstaSettings.kt` | pembungkus bertipe di atas `AppSettings` (sub-objek `asta`) | ya (store tiruan) |
| `asta/avatar/AvatarStateMachine.kt` | state + tabel transisi + efek | ya |
| `asta/avatar/Schedulers.kt` | `BlinkScheduler`, `BreathCurve`, `SpeakMouthScheduler` | ya |
| `asta/avatar/BoundedAssetCache.kt` | cache berbatas byte | ya |
| `asta/avatar/FramePacer.kt` + `FrameClock.kt` | pembatas FPS; pembungkus `Choreographer` | pacer ya |
| `asta/avatar/AvatarView.kt` | View avatar | tidak |
| `asta/data/GlanceFile.kt` | parse + pemilih glance | ya |
| `asta/data/QuietHours.kt` | parse, `ManualRange`, `QuietHoursResolver` | ya |
| `asta/data/WorkspaceWatcher.kt` | polling 5 dtk, simpan isi valid terakhir | ya (sumber tiruan) |
| `asta/data/QuietGate.kt` | tolak `speech.say`/`screen.show` proaktif | ya |
| `asta/layout/LayoutSpec.kt` | grid landscape/portrait, zona | ya |
| `asta/layout/PixelShift.kt` | pola 3×3 | ya |
| `asta/layout/GestureRouter.kt` + `AutoReturnTimer.kt` | zona gestur, timer | ya |
| `asta/night/NightController.kt` | `NightPolicy`, `BrightnessPlan` (murni) + pengendali jendela | sebagian |
| `asta/session/AstaSession.kt` | pemilik sesi berumur-aplikasi, `HomeUiState` | sebagian |
| `asta/session/SpeechListener.kt` | pembungkus `SpeechRecognizer` di balik `SpeechEngine` | sebagian |
| `asta/ui/*` | `ClockView`, `StatusBar`, `GlanceCard`, `EdgeHints`, `PrivacyIndicator`, layout landscape/portrait, `ScreenHost`, `EmptyStateScreen`, `FrameScreen`, overlay, `SettingsScreen` | tidak |
| `asta/ui/HomeActivity.kt` + `HomeController.kt` | host, rotasi, pemulihan state | tidak |
| `asta/ui/CaptionPanel.kt` | `SentenceSplitter`, `CaptionModel` murni + View | sebagian |
| *ubah* `GadgetApplication.kt`, `NativeMedia.kt`, `GadgetService.kt`, `DeviceBridge.kt`, `DisplayActivity.kt`, `AppSettings.kt` (hanya baca), `AndroidManifest.xml`, `res/values/strings.xml`, `colors.xml`, `.github/workflows/ci.yml`, `app/build.gradle.kts` | titik sentuh minimal | — |
| `scripts/audit_strings.py`, `scripts/soak_sample.sh`, `scripts/rotate_100x.sh` | audit dan pengukuran di device | — |

