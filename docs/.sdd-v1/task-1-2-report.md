# Laporan Tugas 1 + 2 (build/CI infra, AstaTheme, AstaSettings)

Status: DONE_WITH_CONCERNS (satu edit diblokir: ci.yml)

## Dibuat / diubah
Diubah:
- `app/build.gradle.kts`: `isCoreLibraryDesugaringEnabled = true` di `compileOptions`; `coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")`; `testImplementation("org.json:json:20240303")`.
- `.github/workflows/ci.yml`: **BELUM DIUBAH.** Edit ditolak oleh sistem izin (tool Edit: "haven't granted it yet"). Perubahan yang dimaksud: pada langkah "Compile and lint Android runtime", sisipkan `:app:testDebugUnitTest` sebelum `:app:assembleDebug`, jadi baris menjadi
  `./gradlew -PmodernRuntime=${{ matrix.modern }} :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease :app:lintDebug --no-daemon`
  Koordinator/Asta perlu menerapkan ini (atau memberi izin tulis ke berkas itu).

Dibuat:
- `app/src/test/java/ai/muse/gadgeteverywhere/asta/SmokeTest.kt` (`json_and_java_time_work_on_jvm`; 1796342400 sudah dicek dengan python3)
- `app/src/test/.../asta/AstaThemeTest.kt` (base_palette, urgency_scale, privacy_and_night, text_tokens, motion_tokens, grid_tokens, no_pure_white)
- `app/src/test/.../asta/AstaSettingsTest.kt` (defaults, blank_name_rejected, long_name_rejected, name_trimmed_and_counted_per_code_point, legacy_keys_untouched, values_round_trip, corrupt_values_fall_back_to_defaults)
- `app/src/main/java/ai/muse/gadgeteverywhere/asta/theme/AstaTheme.kt` (semua token: warna dasar, urgensi U0/U1/U2/sukses, privasi, malam #000000/#A3261C/#5C1711 + faktor filter avatar 0,35/0,15, scrim 0x99000000, ukuran teks sp + spasi em, motion termasuk easing dan auto-kembali B30/C60/D60/E30/F120 dtk dalam ms (Long), grid/radius/target sentuh; `Colors.all(): List<Int>`)
- `.../asta/settings/AstaSettings.kt` (`SettingsStore`, `AppSettingsStore(context)`, enum `Accent`/`NightSetting`/`OrientationMode`, `AstaSettings`)
- `.../asta/data/QuietHours.kt` (hanya `data class ManualRange`)

## Keputusan desain
- `AstaSettings` membaca ulang store tiap akses dan menulis hanya kunci `asta` (kunci lain dipertahankan). `AppSettings` tidak diubah.
- Nama: trim, 1..16 per code point (`codePointCount`); `setName` false dan tidak mengubah nilai bila gagal. Nama tersimpan yang rusak/kosong dibaca sebagai "Asta".
- Nilai rusak jatuh ke default (aksen tak dikenal, idleFps selain 15/30, kecerahan di-clamp 0..1, rentang manual di luar 0..1439 -> default 23:00-07:00 semua hari). `quietManual.days` disimpan sebagai angka ISO 1..7.
- Tidak ada `android.*` di AstaTheme/QuietHours; AstaSettings.kt mengimpor `android.content.Context` hanya untuk `AppSettingsStore` (adapter produksi), sedangkan `AstaSettings` sendiri murni dan dites dengan store tiruan.

## Cek silang statis (tidak bisa compile)
- Semua import ada: `AppSettings.read/write(Context, JSONObject)` sesuai tanda tangan; `org.json.JSONArray(Collection)`, `DayOfWeek.value`/`DayOfWeek.of`, `String.codePointCount` valid.
- Semua properti yang dipakai tes ada di AstaTheme/AstaSettings (dicek manual satu per satu); tes tidak diubah mengikuti implementasi.
- Hex semua token dicocokkan dengan DESIGN-BRIEF §2.5 dan spec design-tokens.
- Tidak ada plugin kotlin-android ditambahkan.

## Ditunda ke CI / perlu diverifikasi
- RED/GREEN `./gradlew :app:testDebugUnitTest ...` ditunda ke CI (tak ada Java/Gradle). Begitu juga `assembleDebug`/`lintDebug`.
- Versi `desugar_jdk_libs:2.1.5` dan kompatibilitas AGP 9: dari brief, belum di-resolve. 2.1.x memerlukan AGP >= 8.x; seharusnya aman, tapi cek di CI.
- Risiko: `org.json:json` di test classpath bisa bentrok dengan stub org.json di android.jar (mockable jar) pada JVM unit test; biasanya `testImplementation` org.json:json mengalahkan stub, tetapi bila SmokeTest gagal dengan "not mocked"/NoSuchMethod, itu penyebabnya (solusi: `testOptions.unitTests.isReturnDefaultValues` tidak membantu; pindahkan urutan dependensi atau pakai `unitTests.all`).
- Lint: `isCoreLibraryDesugaringEnabled` bisa memicu baseline lint baru; belum diketahui.
- `git diff -- vendor/muse-gadget-sdk` tidak disentuh; tidak ada commit.

## Fix section (review findings)
- SettingsActivity.kt save button: before AppSettings.write, copies the existing "asta" sub-object (AppSettings.read(...).optJSONObject("asta")) into result, inside synchronized(AstaSettings.LOCK). No JVM test: it lives in an Activity (not feasible on JVM; verify on device/instrumentation: set name, save legacy settings, name persists).
- AstaSettings.update() now runs read-modify-write inside synchronized(LOCK); LOCK is a public companion val shared with SettingsActivity. Static check only; CI/GREEN deferred. ci.yml edit still pending (see above).
