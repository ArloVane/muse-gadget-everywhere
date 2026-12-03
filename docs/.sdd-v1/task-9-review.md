# Review Tugas 9

- Spec compliance: ❌ (NOTICE atribusi belum ada)
- Quality: Changes needed (hanya 1 Important; kode lain OK)

## Hasil cek fokus
(a) Semua R.string/@string yang dirujuk ada di strings.xml (`cancel`/`ok` hanya hasil regex dari `android.R.string.*`, bukan kekurangan). 13 string berformat dicocokkan dengan pemanggil: jumlah dan tipe argumen cocok (%s/%d). Tidak ada key hilang.
(b) 39 ikon N5 semua ada (IconNames.N5 vs drawable). Semua ic_*.xml baru ter-parse; viewport 960 + `<group translateY=960>` benar untuk viewBox 0 -960; pathData ada. (6 ikon lama ic_device/display/gadget/gadget_mono/media/scenes tidak ber-viewport 960, bukan bagian tugas ini.)
(c) Fonts.kt: kompilasi OK secara statis (import R sesuai namespace, guard SDK_INT>=26, fallback Typeface.create, `fontFeatureSettings` API 21). Tidak ada dependensi baru.
(d) AssetInventoryTest: user.dir=app/ -> `src/main/assets/asta` ditemukan; 12 nama cocok daftar; offset header PNG benar (lebar 16, tinggi 20, color type 25); diharapkan LULUS.
(e) audit_strings.py: logika benar (regex \bMuse\b, allowlist per key, exit 1/0); dijalankan ulang -> "OK", exit 0. Tidak ada #FFFFFF di colors.xml.

## Temuan
1. [Important] NOTICE — atribusi Inter (OFL 1.1, wajib menyertakan hak cipta) dan Material Symbols (Apache-2.0) belum ditulis; brief Step 3 mewajibkannya. Tambahkan entri + salin teks OFL sebelum rilis.
2. [Minor] /.asta-dl-9/ (zip, SVG unduhan) masih ada dan untracked; hapus (dengan persetujuan Asta) dan jangan di-git add.
3. [Minor] ControlActivity.kt:71 literal "Muse Gadget" di UI pengguna; audit hanya memindai strings.xml, jadi celah di luar cakupan skrip. Pindahkan ke strings.xml/tugas lain agar terjaga audit.
4. [Minor] ic_home.xml lama ditimpa (dipakai ControlActivity:83); warna berubah dari @color/ink ke asta_text, perilaku visual berubah (sudah dilaporkan implementer).
5. [Minor] res/font berisi TTF mentah dengan minSdk 24: lint/aapt tidak diverifikasi (tak ada Gradle); pastikan CI lintDebug bersih.
