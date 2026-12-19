## 🇮🇩 Bahasa Indonesia

**Status uji: belum diuji di HP.** Baru lolos build dan uji otomatis. APK masih ditandatangani kunci debug.

### What's New
- Bilah judul bawaan Android dihapus. Judul "FMM Mania v0.3 (Pre-Release)" dan baris status sekarang ada di dalam layar aplikasi.

### Fixes
- Tombol **Open save** dan **Save as new file** terpotong di atas (laporan owner, v0.2). Penyebabnya: di Android 15, aplikasi digambar sampai ke belakang bilah status dan bilah atas, jadi bagian atas layar tertutup. Sekarang isi layar diberi jarak sesuai tinggi bilah status, bilah navigasi, dan notch.

## 🇬🇧 English

**Test status: not tested on a phone yet.** It only passed the build and automated tests. The APK is still debug-signed.

### What's New
- The default Android title bar is gone. The "FMM Mania v0.3 (Pre-Release)" title and the status line now sit inside the app screen.

### Fixes
- The **Open save** and **Save as new file** buttons were cut off at the top (reported by the owner on v0.2). On Android 15 the app is drawn behind the status bar and the title bar, so the top of the screen was hidden. The content is now padded by the height of the status bar, navigation bar and display cutout.
