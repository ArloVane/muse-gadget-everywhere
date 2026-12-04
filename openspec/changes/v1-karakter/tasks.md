## 1. Persiapan & infrastruktur

- [x] 1.1 Aktifkan JVM unit test di build (`testImplementation` sudah ada) dan tambahkan `:app:testDebugUnitTest` ke `.github/workflows/ci.yml` (matrix universal + modern)
- [x] 1.2 Aktifkan core library desugaring untuk `java.time` di `minSdk 24` (design D7; verifikasi build)
- [x] 1.3 Unduh font Inter (Regular/Medium/SemiBold) dari rilis resmi, taruh di `res/font/`, catat lisensi SIL OFL 1.1 (design D15)
- [x] 1.4 Unduh 39 ikon Material Symbols Rounded dari sumber resmi, konversi ke VectorDrawable `res/drawable/ic_*.xml`, catat atribusi Apache 2.0
- [x] 1.5 Tulis skrip audit string "Muse" + daftar putih, dan uji inventaris `assets/asta/` terhadap daftar aset P1 (spec `design-tokens`)
- [x] 1.6 Cek `adb shell wm size` dan `wm density` di Pocophone F1, catat hasil, bandingkan dengan angka grid (spec `design-tokens`) — hasil: 1080×2246 @440 dpi (via root, 4 Des 2026)
- [ ] 1.7 (Operator, tidak memblokir) Ikon launcher N1 dari operator; sementara memakai ikon yang ada

## 2. Token tema & pengaturan (design-tokens, settings)

- [x] 2.1 `AstaTheme` — token warna, tipografi, grid, gerak, ikon + uji token terhadap brief
- [x] 2.2 `AstaSettings` — pembungkus bertipe di atas `AppSettings` (sub-objek `asta`) + uji default dan penolakan nama kosong
- [x] 2.3 String Indonesia untuk seluruh teks v1 dengan nama dinamis dan tanpa "Muse" generik

## 3. Avatar (avatar-state-machine)

- [x] 3.1 `AvatarStateMachine` murni dengan tabel transisi lengkap + uji matriks state × event
- [x] 3.2 `BlinkScheduler`, `BreathCurve`, `SpeakMouthScheduler` murni + uji ber-seed
- [x] 3.3 `AvatarBitmapCache` berbatas 16 MB + uji akuntansi byte dan pelepasan
- [x] 3.4 `FrameClock` pembatas FPS (15/30/transisi 60) + uji logika lewat-frame
- [x] 3.5 `AvatarView` (crossfade, loncat, napas, kedip, bicara, filter merah malam, kegagalan aset)
- [ ] 3.6 Uji instrumentasi: transisi ≤ 500 ms dan cache ≤ 16 MB pada device

## 4. Kontrak data & Jam Tenang (glance-line, quiet-hours)

- [x] 4.1 `GlanceFile.parse` + `GlanceSelector` (prioritas berkas > Pengaturan > kosong) + uji valid/rusak/kedaluwarsa/oversize
- [x] 4.2 `QuietHoursFile.parse` + uji jendela valid/tidak valid/oversize
- [x] 4.3 `ManualRange` + `QuietHoursResolver` + uji resolusi dinamis vs manual, kedaluwarsa 7 hari, lewat jendela terakhir, melewati tengah malam, pil hari
- [x] 4.4 `WorkspaceWatcher` (polling 5 dtk saat layar menyala; pagar jalur workspace)
- [x] 4.5 `QuietGate` + dua titik sentuh di `DeviceBridge` (`speech.say`, `screen.show`) + uji jendela pengecualian 120 dtk

## 5. Layout & layar Home (home-screen, night-mode)

- [x] 5.1 `LayoutSpec` murni (grid landscape 12 kolom, portrait 4 kolom, zona, inset) + uji angka brief §2.1/§6.1
- [x] 5.2 `PixelShift` murni + uji 9 posisi/27 menit dan tidak reset saat rotasi
- [x] 5.3 `NightController` (Day/Night, kecerahan, lapisan hitam, peredupan 5 menit, fade 3 dtk, jam mati/sentuh-untuk-lihat)
- [x] 5.4 Komponen Home: `ClockView`, `StatusBar`, `GlanceCard`, `EdgeHints`, `PrivacyIndicator`
- [x] 5.5 `HomeLayoutLandscape` (A dan A′)
- [x] 5.6 `HomeLayoutPortrait` (A dan A′ jam ditumpuk)
- [x] 5.7 `HomeActivity` + manifest (launcher, `configChanges`, orientasi, edge-to-edge) dan `ControlActivity` tidak lagi launcher

## 6. Navigasi (screen-navigation)

- [x] 6.1 `GestureRouter` murni + uji tabel zona mulai dan konflik gestur sistem
- [x] 6.2 `AutoReturnTimer` murni (B 30, C 60, D 60, E 30, F 120) + uji reset sentuhan dan bukan-reset rotasi
- [x] 6.3 `ScreenHost` + `EmptyStateScreen` untuk B/C/D/E (keadaan kosong jujur)
- [x] 6.4 `FrameScreen` cangkang (A″) dengan keadaan kosong

## 7. Overlay & sesi (overlays, orientation-rotation)

- [x] 7.1 `AstaSession` pemilik sesi berumur-aplikasi; sambungkan `NativeMedia` (TTS), `GadgetService` (koneksi), `GadgetApplication`
- [x] 7.2 `SpeechListener` pembungkus `SpeechRecognizer` (izin, RMS opsional, galat → `error`)
- [x] 7.3 Overlay Listening (strip, label, ✕, indikator mic, denyut cadangan 1 Hz)
- [x] 7.4 Overlay Thinking (busur emas)
- [x] 7.5 `CaptionPanel` + `SentenceSplitter` (caption per kalimat)
- [x] 7.6 `CardOverlay` + pengalihan `screen.show` dari `DeviceBridge` dengan kontrak event tak berubah
- [x] 7.7 Overlay Error dan chip Offline

## 8. Pengaturan (settings)

- [x] 8.1 `SettingsScreen` kerangka (master-detail landscape, daftar→detail portrait)
- [x] 8.2 Bagian Tampilan: kecerahan, Mode Malam, jam mati, FPS idle, Orientasi, pratinjau avatar
- [x] 8.3 Bagian Jam Tenang: saklar dinamis, jam manual, pil hari, baris status sumber
- [x] 8.4 Bagian Asta: nama, aksen, format jam, teks glance manual, Layar Frame, Tentang
- [x] 8.5 Bagian Kesehatan (baca saja)
- [x] 8.6 Bagian Suara/Privasi (keadaan kosong) dan baris Panel Kontrol

## 9. Rotasi (orientation-rotation)

- [x] 9.1 `OrientationController` (Otomatis/Kunci landscape/Kunci portrait) + penangan inset empat arah
- [x] 9.2 `HomeController.rebuild` — lepas animator/handler lama, bangun layout baru dari rasio, pulihkan `HomeUiState`
- [x] 9.3 Transisi rotasi: crossfade siang, potong malam, loncat avatar, tidak memicu reaksi "dibalik"
- [x] 9.4 Selaraskan `DisplayActivity` (kartu bergambar/media) ke token tema

## 10. Verifikasi (runtime-stability)

- [x] 10.1 Seluruh JVM unit test hijau lokal dan di CI; `lintDebug` bersih — CI run 47226642582 hijau penuh (4 Des 2026)
- [ ] 10.2 Uji instrumentasi (transisi, cache, rotasi, mic saat rotasi) hijau di device
- [x] 10.3 Skrip sampling `dumpsys meminfo` dan suhu (`scripts/soak_sample.sh`)
- [ ] 10.4 Uji stabilitas 60 menit dengan batas PSS spec
- [ ] 10.5 Uji rotasi 100× dengan batas baseline spec
- [ ] 10.6 Uji manual: putar HP saat Listening dan Speaking (sesi mic dan TTS tidak putus)
- [ ] 10.7 Uji gestur dengan navigasi gestur LineageOS (bukan 3 tombol) di portrait
- [x] 10.8 Verifikasi di device semua butir bertanda "verifikasi di device" di `design.md`; catat hasil, revisi spec bila perlu — ronde verifikasi 4 Des 2026, hasil lengkap di `HANDOVER.md`
- [ ] 10.9 Soak 24 jam di dock dengan siklus siang/malam; lampirkan grafik PSS, suhu, log
- [x] 10.10 Cek berdampingan dengan versi resmi, pairing resmi utuh, `git diff vendor/` kosong, jalan tanpa root — premis berubah: owner memutus app resmi sendiri 4 Des 2026; `git diff vendor/` kosong terverifikasi; app jalan mandiri
- [x] 10.11 Review agent `code-reviewer` atas diff; tindaklanjuti masalah serius

## 11. Dokumen

- [x] 11.1 Perbarui PRD §10 no. 3 agar menunjuk kontrak dinamis `quiet-hours.json`
- [x] 11.2 Catat hasil verifikasi dan prasyarat setup (pengecualian baterai, WhisperIME, SherpaTTS) di `HANDOVER.md` saat fase handover — `HANDOVER.md` ditulis 4 Des 2026
