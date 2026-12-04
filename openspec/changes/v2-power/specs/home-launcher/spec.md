## ADDED Requirements

### Requirement: Asta dapat dipilih sebagai launcher default
Manifest `HomeActivity` SHALL memuat intent-filter dengan action `android.intent.action.MAIN` dan category `android.intent.category.HOME` serta `android.intent.category.DEFAULT`, di samping filter `LAUNCHER`/`LEANBACK_LAUNCHER` yang sudah ada (ikon peluncur tidak berubah). Setelah dipilih sebagai default, menekan tombol Home sistem SHALL membawa pengguna ke `HomeActivity` (layar A) tanpa membuat instance kedua (`singleTop`) dan tanpa memutus sesi mic/TTS/koneksi. Aplikasi SHALL tetap berfungsi penuh bila bukan launcher default, dan `ControlActivity` SHALL tetap terjangkau dari Pengaturan → Panel Kontrol.

#### Scenario: Muncul di pemilih
- **WHEN** tombol Home ditekan setelah APK terpasang dan launcher default belum dipilih
- **THEN** dialog pemilih launcher sistem menampilkan "Asta"

#### Scenario: Menjadi default
- **WHEN** pemilik memilih Asta "Selalu"
- **THEN** tombol Home dari aplikasi lain membawa kembali ke layar A tanpa re-launch penuh

#### Scenario: Bukan default
- **WHEN** launcher lain tetap menjadi default
- **THEN** Asta tetap bekerja lewat ikon peluncurnya seperti v1

#### Scenario: Rollback
- **WHEN** pemilik ingin keluar dari Asta sebagai default
- **THEN** pengaturan sistem Aplikasi default → Aplikasi layar utama dapat mengganti launcher dan langkahnya tercatat di dokumen setup
