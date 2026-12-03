# Brief Tugas 10: `FrameClock` + `AvatarView`
**Menutup** 3.4 (bagian Android), 3.5. **Review Focus 4 (aset hilang).**
**Files:** Create `asta/avatar/FrameClock.kt`, `asta/avatar/AvatarView.kt`; Test instrumentasi `AvatarViewTest.kt`.
**Interfaces:** Consumes `AvatarStateMachine`, `BoundedAssetCache`, `BlinkScheduler`, `BreathCurve`, `SpeakMouthScheduler`, `FramePacer`.
- `class FrameClock(private val pacerFactory: () -> FramePacer) { fun start(onFrame: (nowNanos: Long) -> Unit); fun stop(); fun setMinIntervalNanos(v: Long); val isRunning: Boolean }` (pembungkus `Choreographer.postFrameCallback`)
- `class AvatarView(context: Context, private val cache: BoundedAssetCache<Bitmap>, private val assetLoader: (String) -> Bitmap) : FrameLayout { fun showState(state: AvatarState, animate: Boolean); fun setNightFilter(on: Boolean); fun setSpeaking(active: Boolean); fun onStopped(); val lastTransitionMs: Long }`
- [ ] **Step 1 (tes instrumentasi, device):** `transition_idle_to_listening_within_500ms` (ukur dari `showState` sampai crossfade selesai via `lastTransitionMs ≤ 500`); `cache_total_le_16mb_after_transition` (jumlah `bitmap.byteCount` di cache ≤ 16 × 1024 × 1024 dan bitmap `idle` sudah dilepas setelah transisi selesai); `missing_asset_falls_back_to_idle` (loader melempar untuk `asta_think_base` → tidak crash, pose idle tampil, kesalahan di logcat); `no_frames_when_stopped` (`onStopped()` → `FrameClock.isRunning == false`); `night_filter_matrix` (`ColorMatrix`: luminans × 0,35, G/B × 0,15 — periksa nilai matriks); `no_decode_on_reshow_same_state`.
- [ ] **Step 2:** `./gradlew :app:connectedDebugAndroidTest --tests "*AvatarViewTest"` → GAGAL (kelas tak ada). **Step 3:** implementasi: dua `ImageView` untuk crossfade 180 ms (`DecelerateInterpolator` setara `cubic-bezier(0,0,0,1)` via `PathInterpolator(0f,0f,0f,1f)`), loncat translasi −8 dp → 0, `pivotY` di titik tambat kaki (1120/1200 tinggi kotak), decode di satu thread latar, `retain(setOf(aktif, target))` dipanggil setelah transisi; decode skala ±880 px **[verifikasi di device: pilih `inDensity/inTargetDensity` vs `createScaledBitmap` berdasarkan puncak memori dan kualitas]**. **Step 4:** PASS di device. **Step 5:** Checkpoint.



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

