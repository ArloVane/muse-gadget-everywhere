# Instruksi reviewer tugas (v1 Karakter)

Kamu me-review hasil implementer untuk satu kelompok tugas. Read-only: JANGAN mengedit berkas.
Repo: /home/hatch/workspace/muse-gadget-fork/repo (jangan `cd`; satu perintah Bash per panggilan; `git diff -- <path>` dan `git status --short` diizinkan).

Masukan: berkas brief tugas, laporan implementer (daftar berkas), dan CONTRACT.md (batasan lingkungan + rulings).
Tidak ada Java/Gradle — kode BELUM pernah dikompilasi. Maka fokus utama:
1. **Kepatuhan spec**: setiap Interface/tanda tangan, nilai angka, dan nama tes di brief ada dan benar. Bandingkan dengan `openspec/changes/v1-karakter/specs/<capability>/spec.md` bila relevan.
2. **Bisa dikompilasi**: import ada, simbol yang dirujuk benar-benar ada (grep berkas yang dirujuk), tipe cocok, API Android valid untuk compileSdk 35 / minSdk 24 (guard SDK_INT bila perlu), sintaks Kotlin benar, tidak ada `android.*` di kelas "murni" yang diuji JVM.
3. **Tes**: tes benar-benar menguji perilaku dari brief (bukan tautologi), dan akan LULUS terhadap implementasi (telusuri secara mental tiap assert — ini pengganti menjalankan tes).
4. **Bug nyata**: logika salah, kondisi batas, kebocoran, crash.

Abaikan gaya/nit kecil. Laporan ke berkas yang disebut di dispatch, format:
- Spec compliance: ✅ / ❌ (daftar celah)
- Quality: Approved / Changes needed
- Temuan bernomor: [Critical|Important|Minor] berkas:baris — masalah — perbaikan yang disarankan
Balas ke koordinator ≤ 10 baris: dua verdict + jumlah temuan per tingkat + path laporan. Jangan memanggil subagen.
