# Laporan Sesi C — v2 gelombang 1 (tasks.md seksi 2 + signing)

Status verifikasi: **belum ada yang dijalankan lewat Gradle** (tidak ada Android SDK di mesin ini, sesuai brief). Yang terbukti hanya: logika `commands.py` lewat smoke run Python biasa. Semua kode Kotlin dan semua tes JVM/pytest baru **belum dikompilasi dan belum dijalankan** — buktinya baru ada setelah CI (task 2.7, wilayah operator).

## Task selesai (kotak sudah dicentang di tasks.md)

| Task | Hasil |
|---|---|
| 2.1 | `HomeActivity` mendapat intent-filter terpisah MAIN + HOME + DEFAULT (filter LAUNCHER/LEANBACK tidak diubah, `singleTop` tetap). Tes: `HomeManifestTest` (parse XML manifest). |
| 2.2 | `AstaSettings`: `ttsLanguage` (default `id-ID`), `guest` (default false), `proactiveBriefing/Winddown/Reminders` (default true, disimpan di sub-objek `asta.proactive`). Tes: `AstaSettingsV2Test` (default, pulih setelah "restart", kunci lain tak terhapus, nilai rusak → default). |
| 2.3 | `NativeMedia.speak` memakai resolver murni `SpeechLanguage.resolve`: tanpa `language` → `ttsLanguage`; tak tersedia → bahasa sistem + `language_fallback:true`; `language` eksplisit tak tersedia → ditolak seperti v1. `speech.status` melapor bahasa terpakai + `language_fallback`. Tes: `SpeechLanguageTest`. |
| 2.4 | Fasad `AstaCommands` (+ `CommandRouter` generik agar teruji di JVM), satu cabang `in AstaCommands.NAMES ->` di `DeviceBridge.dispatch`. Tes: `AstaCommandsTest`. |
| 2.5 | `commands.py`: `custom_spec()` (cek saat definisi), `merge_custom()` (tolak nama yang menimpa perintah lain), `CUSTOM_SPECS` (kosong dulu) digabung ke `SPECS`. Tes: `tests/test_custom_commands.py`. |
| 2.6 | `AtomicJsonFile` (tulis ke `.nama.tmp` → fsync → rename; batas ukuran tulis & baca; berkas rusak dipindah ke `.bak` sebelum ditimpa; `lastValid` di memori; `forWorkspace` lewat pagar `DeviceBridge.workspaceFile`). Tes: `AtomicJsonFileTest`. |

## Signing stabil (di luar seksi 2)
`app/build.gradle.kts`: bila `ASTA_KEYSTORE_FILE` diset dan tidak kosong, `signingConfigs.debug` memakai keystore itu (`storeType = PKCS12`, sandi/alias dari `ASTA_KEYSTORE_PASSWORD`, `ASTA_KEY_ALIAS`, `ASTA_KEY_PASSWORD`). Bila tidak diset/kosong, blok dilewati → kunci debug bawaan Gradle persis seperti sebelumnya. Tidak ada file keystore dibuat. Kalau file diset tapi salah satu dari tiga env lain hilang, build gagal dengan pesan jelas (disengaja, sama polanya dengan blok `production` yang sudah ada).

## File diubah
`app/src/main/AndroidManifest.xml`, `app/build.gradle.kts`, `app/src/main/java/.../DeviceBridge.kt` (1 cabang), `.../NativeMedia.kt`, `.../asta/settings/AstaSettings.kt`, `app/src/main/python/androidtv/commands.py`, `openspec/changes/v2-power/tasks.md` (centang 2.1–2.6).

## File dibuat
- Kode: `asta/voice/SpeechLanguage.kt`, `asta/commands/AstaCommands.kt`, `asta/data/AtomicJsonFile.kt`
- Tes JVM: `HomeManifestTest`, `AstaSettingsV2Test`, `SpeechLanguageTest`, `AstaCommandsTest`, `AtomicJsonFileTest` (di `app/src/test/java/ai/muse/gadgeteverywhere/asta/`)
- Tes Python: `app/src/main/python/androidtv/tests/test_custom_commands.py`
- Laporan ini.

Tes lama tidak diubah. `vendor/` dan `.github/workflows/` tidak saya sentuh (catatan: `ci.yml` memang sudah berstatus modified sejak sebelum sesi ini, itu bukan dari saya).

## Keputusan kecil yang saya ambil
1. **Tabel `AstaCommands` sengaja kosong** dan `CUSTOM_SPECS` kosong. Alasannya: mendaftarkan lima perintah di katalog tanpa handler akan membuat Muse melihat perintah yang pasti gagal. Tiap perintah didaftarkan bersama handler-nya di task 3.x. Akibatnya cabang di `DeviceBridge` belum aktif di runtime sampai 3.x pertama masuk.
2. **Nama `proactive.*`** tidak didefinisikan di spec; saya pilih tiga saklar per jenis event (briefing, wind-down, pengingat), default hidup, di sub-objek `asta.proactive`.
3. `language_fallback` selalu ada di respons `speech.say`/`speech.status` (true/false), bukan hanya saat true.
4. Berkas setengah jadi bernama `.<nama>.tmp` (awalan titik) mengikuti konvensi v1 supaya pagar workspace/pemantau mengabaikannya. Rename memakai `File.renameTo` (bukan `java.nio.file`) agar aman untuk minSdk 24 dan lint.
5. Konstanta awalan `asta.` (fallback D1) tidak saya buat; itu terkait probe 1.10 yang belum dikerjakan.

## Yang masih ❓ (belum terbukti tanpa CI / device)
- ❓ Kompilasi Kotlin dan semua tes JVM baru (terutama `HomeManifestTest` yang membaca `src/main/AndroidManifest.xml` relatif terhadap folder `app/`, dan `AtomicJsonFileTest`).
- ❓ `pytest` untuk `test_custom_commands.py` belum dijalankan (pytest tidak terpasang di mesin ini). Yang sudah saya jalankan hanya smoke Python biasa atas logika `custom_spec`/`merge_custom`/`validate`/`catalog` (hasil sesuai harapan, katalog 36 entri, `system.run` tetap tersembunyi).
- ❓ Lint (`lintDebug`) terhadap perubahan manifest/Kotlin.
- ❓ Blok signing: sintaks Kotlin DSL `signingConfigs.getByName("debug") { ... }` belum dikompilasi; perilaku kedua cabang (env diset / tidak) baru terbukti saat CI jalan dengan dan tanpa secret.
- ❓ Di device: dialog pemilih launcher LineageOS, perilaku tombol Home, dan `speech.say` dengan id-ID/fallback (butuh SherpaTTS) — dijadwalkan sesi H.
- Task 2.7 (CI hijau) tidak saya sentuh — diverifikasi operator setelah push.
