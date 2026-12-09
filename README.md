# LeleMotion (`lelexyz`)

Aplikasi motion graphics & video editor ringan untuk Android (terinspirasi dari Alight Motion), dibangun dengan **Kotlin + Jetpack Compose + Android Canvas + MediaCodec** tanpa pustaka berat seperti FFmpeg atau WebView.

## Fitur Utama
- **Ringan & Cepat:** Menggunakan `Canvas` native Android dan `MediaCodec` + `MediaMuxer` bawaan sistem, serta R8 shrinking pada build release.
- **Import & Export XML (Alight Motion-style):** Mendukung tag `<scene>`, `<shape>`, `<text>`, `<image>`, `<nullobj>`, `<transform>`, `<kf>` (Linear, EaseIn, EaseOut, EaseInOut, `cubicBezier(...)`), serta efek (`blur`, `drop_shadow`, `oscillate`, `swing`, `pulse`, `hue_shift`, `motion_tile`).
- **Validasi Preset ≤ 5 MB:** Otomatis membatasi ukuran preset impor/ekspor maksimal **5 MB** (`5 * 1024 * 1024` bytes) dan mengompres gambar layer agar tetap ringan.
- **Ekspor Video MP4:** Render langsung ke `.mp4` (720p atau resolusi proyek) ke folder `Movies/LeleMotion/`.
- **Build Otomatis via GitHub Actions:** Setiap `push` ke `main` menjalankan unit test, membangun Debug APK & Release APK, dan mengunggahnya sebagai Artifacts.

## Cara Mengambil APK dari GitHub Actions
1. Buka tab **Actions** di repositori ini.
2. Pilih workflow run terbaru **Build Android APK**.
3. Unduh **LeleMotion-release-apk** atau **LeleMotion-debug-apk** di bagian **Artifacts**.
