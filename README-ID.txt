AI ROBOT V2 + QUIZ NINJA — PROYEK REKONSTRUKSI
================================================

Tujuan
- Mempertahankan aset web AI Robot V2 yang diekstrak dari APK sumber.
- Menambahkan Quiz Ninja sebagai aplikasi/jendela terpisah, bukan mengganti fitur lama.
- Menyediakan pemeriksaan preservasi aset dan pipeline build APK debug melalui GitHub Actions.

Yang sudah ada
- Aset HTML, CSS, JavaScript, plugin web, dan video tutorial hasil ekstraksi.
- Menu desktop dan Start Menu untuk Quiz Ninja.
- Quiz Ninja untuk membahas soal latihan yang dimasukkan manual.
- Peta kelas native yang ditemukan di classes.dex: MainActivity, AndroidBridge, BubbleManager, FeatureOverlayManager, KeyboardOverlayManager, LightToolsAccessibilityService, dan BubbleReviveReceiver.
- Script `tools/decompile-native.sh` untuk mengekspor bytecode native APK dengan JADX saat JADX tersedia.
- Script verifikasi file asli dan sintaks JavaScript: tools/verify-project.sh.
- Workflow build Android debug: .github/workflows/android-debug.yml.

Temuan native yang penting
Bytecode native masih ada di classes.dex. Jadi, komponen native tidak sepenuhnya hilang. Namun source Java/Kotlin yang siap diedit dan konfigurasi build asli belum tersedia. Simbol DEX menunjukkan keyboard asli merupakan panel keyboard custom/overlay, bukan IME sistem. Lihat docs/FORENSIC-NATIVE-MAP-ID.md.

Status yang belum boleh diklaim selesai
- Source native belum didekompilasi dan dipulihkan ke proyek Cordova.
- Native bridge yang digunakan build rekonstruksi belum diverifikasi.
- Floating Bubble/Accessibility belum diuji pada perangkat.
- Panel keyboard asli belum diuji pada perangkat.
- APK Android belum berhasil dibangun di lingkungan lokal ini karena Android SDK/Gradle tidak tersedia.
- Build GitHub Actions baru berjalan setelah proyek diunggah ke repository GitHub dan workflow dijalankan.

Mengekspor source native dari APK
1. Instal JADX CLI.
2. Jalankan: `bash tools/decompile-native.sh "/path/ke/ai robot v2 full fitur keyboard asli.apk"`
3. Tinjau source pada folder `native-decompiled`, khususnya kelas yang tercantum di `docs/FORENSIC-NATIVE-MAP-ID.md`.

Menjalankan pemeriksaan lokal
1. Instal Node.js.
2. Dari folder proyek jalankan: npm install
3. Jalankan: npm run verify

Build APK di komputer Android
1. Instal JDK 17 dan Android Studio/Android SDK (API 35 + Build Tools 35.0.0).
2. Jalankan: npm install
3. Jalankan: npx cordova platform add android@13.0.0
4. Jalankan: npx cordova build android --debug

Build APK melalui GitHub Actions
1. Buat repository GitHub milik sendiri dan unggah seluruh isi folder proyek ini.
2. Buka tab Actions.
3. Jalankan workflow “Build Android debug APK”.
4. Unduh artifact `ai-robot-v2-reconstructed-debug-apk` jika workflow berhasil.

Penting
- Ini bukan source project asli pembuat APK. Package ID dan signing key asli tidak dipulihkan; APK rekonstruksi tidak dijamin dapat menjadi update langsung dari aplikasi asli.
- Jangan menghapus file/folder aset asli. `npm run verify` membandingkan aset hasil ekstraksi dengan salinan proyek (kecuali index.html yang memang menjadi titik integrasi Quiz Ninja).
- Quiz Ninja ditujukan untuk latihan manual, bukan membaca halaman CBT aktif, memilih jawaban otomatis, atau mengirim jawaban ke sistem ujian.

Asisten Layar (www/js/screen-assist.js)
- Memproses hasil scan otomatis: ringkasan AI dan/atau dibacakan suara. Ikon "Asisten Layar" ada di desktop dan Start Menu.
- Bisa dihentikan lewat tombol Berhenti di jendela atau pil merah melayang; berhenti otomatis jika tidak ada teks baru (default 5 menit).
- Tidak mengklik apa pun dan tidak membantu menjawab soal ujian. Auto click belum ada: butuh source native AndroidBridge yang dipulihkan dan diuji di perangkat.
- Belum diuji di perangkat Android. Scan tetap dipicu dari bubble; pemicu scan berkala dari JS belum tersedia (method native belum terverifikasi).
