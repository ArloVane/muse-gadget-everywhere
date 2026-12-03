# Brief Tugas 7: `LayoutSpec`, `PixelShift`, `GestureRouter`, `AutoReturnTimer`, `NightPolicy/BrightnessPlan`
**Menutup** 5.1, 5.2, 6.1, 6.2, bagian murni 5.3.
**Files:** Create `asta/layout/LayoutSpec.kt`, `asta/layout/PixelShift.kt`, `asta/layout/GestureRouter.kt`, `asta/layout/AutoReturnTimer.kt`, `asta/night/NightController.kt` (hanya bagian murni); Test `LayoutSpecTest.kt`, `PixelShiftTest.kt`, `GestureRouterTest.kt`, `AutoReturnTimerTest.kt`, `NightPolicyTest.kt`.
**Interfaces:**
- `data class Insets(val left: Float, val top: Float, val right: Float, val bottom: Float)` (dp); `data class RectDp(val l: Float, val t: Float, val r: Float, val b: Float)`
- `enum class Layout { LANDSCAPE, PORTRAIT }`; `data class AstaLayout(val kind: Layout, val bar: RectDp, val stage: RectDp, val rail: RectDp?, val clock: RectDp, val date: RectDp, val glance: RectDp, val hintTop: RectDp, val hintBottom: RectDp, val avatarBox: RectDp, val contentWidthDp: Float)`
- `object LayoutSpec { fun compute(widthDp: Float, heightDp: Float, cutout: Insets, gestureInsets: Insets): AstaLayout }` — `kind` dari rasio (tinggi > lebar → PORTRAIT)
- `object PixelShift { fun offsetDp(index: Int): Pair<Int, Int>; fun next(index: Int): Int; const val INTERVAL_MS = 180_000L }`
- `enum class AstaScreen { HOME, INBOX, TODAY, HOME_MEDIA, TOOLS, SETTINGS, FRAME }`; `object GestureRouter { fun decide(screen: AstaScreen, startX: Float, startY: Float, dx: Float, dy: Float, layout: AstaLayout, gestureInsets: Insets): AstaScreen? }`
- `class AutoReturnTimer { fun onShown(screen: AstaScreen, nowMs: Long); fun onTouch(nowMs: Long); fun isDue(nowMs: Long): Boolean }` — periode per layar di `AstaTheme.motion`
- `enum class DayNight { DAY, NIGHT }`; `object NightPolicy { fun decide(setting: NightSetting, quiet: Boolean): DayNight }`; `data class BrightnessResult(val windowBrightness: Float, val overlayAlpha: Float)`; `object BrightnessPlan { fun compute(requested: Float, daytimeMax: Float, systemMin: Float): BrightnessResult }` (alpha lapisan hitam 0–0,5 bila `requested*daytimeMax < systemMin`)
- [ ] **Step 1 (tes):**
  - `LayoutSpecTest`: landscape 817×393, cutout kiri 32: `contentWidth ≈ 737` hanya bila inset dihitung sesuai brief (assert `stage` kolom 1–7 lebar ±(7×46+6×16)), `rail` kolom 8–12; portrait 393×817 cutout atas 32: `bar.t = 56`, `bar.b = 88`, `avatarBox` 320×320, `clock.t ≥ 464`, `glance.t = 640`, `hintBottom` di 769–793; `portrait_upside_down_cutout_bottom` (cutout bawah 32 → margin bawah 56, bar.t = 24); `kind_from_ratio` (817×393 → LANDSCAPE, 393×817 → PORTRAIT, 600×600 → LANDSCAPE); `cutout_swaps_side` (landscape cutout kanan menggeser rail, bukan stage).
  - `PixelShiftTest`: `nine_distinct_positions` (indeks 0..8 → 9 pasangan unik, semuanya ∈ {-6,0,6}²); `cycle_27_min` (27 × `next` kembali ke indeks awal setelah 9 langkah); `never_exceeds_6dp`.
  - `GestureRouterTest` (tabel; portrait 393×817 `gestureInsets` kiri/kanan 24): `down_from_inbox_hint_band_opens_inbox` (start y 70, dy +120); `down_from_screen_edge_ignored` (start y 2); `horizontal_from_edge_ignored` (start x 10, dx +150 → null); `horizontal_from_content_right_opens_today` (start x 100, dx +150 → TODAY); `left_swipe_opens_media` (dx −150 → HOME_MEDIA); `up_from_bottom_hint_opens_tools` (start y 780, dy −120); `up_from_system_gesture_inset_ignored`; `side_to_side_forbidden` (screen=TODAY, dx −150 → HOME); `below_threshold_null`; `vertical_dominant_over_horizontal`.
  - `AutoReturnTimerTest`: `periods` (INBOX 30 000, TODAY 60 000, HOME_MEDIA 60 000, TOOLS 30 000, SETTINGS 120 000; HOME tidak pernah due; FRAME tidak pernah due); `touch_resets` (di TOOLS sentuh pada 25 000 → due pada 55 000, bukan 30 000); `no_api_for_rotation` — tes dokumentasi: `AutoReturnTimer` tidak punya metode `onRotate` (reflection assert) → rotasi tidak bisa me-reset.
  - `NightPolicyTest`: AUTO+quiet → NIGHT; AUTO+tidak quiet → DAY; ALWAYS → NIGHT; OFF+quiet → DAY. `BrightnessPlanTest` (digabung): `requested 0.10 × max 0.60 = 0.06` dengan `systemMin 0.10` → alpha ∈ (0, 0,5], `windowBrightness = 0.10`; `requested 0.60` → alpha 0.
- [ ] **Step 2:** GAGAL. **Step 3:** implementasi; angka dari `AstaTheme.grid`. **Step 4:** PASS. **Step 5:** Checkpoint.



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

