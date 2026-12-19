## 🇮🇩 Bahasa Indonesia

**Status uji: belum diuji di HP.** Baru lolos build, lint, dan 7 uji otomatis terhadap save asli owner. Tampilan belum dicek di emulator. APK masih ditandatangani kunci debug.

### What's New
- Bilah judul bawaan Android dihapus. Judul "FMM Mania v0.3 (Pre-Release)" dan baris status sekarang ada di dalam layar aplikasi.

### Fixes
- Tombol **Open save** dan **Save as new file** terpotong di atas (laporan owner, v0.2). Penyebabnya: di Android 15, aplikasi digambar sampai ke belakang bilah status dan bilah atas, jadi bagian atas layar tertutup. Sekarang isi layar diberi jarak sesuai tinggi bilah status, bilah navigasi, dan notch.
- Di Android 15, keyboard bisa menutupi kolom input uang. Sekarang layar ikut naik saat keyboard muncul.
- Membuka save lain saat masih ada perubahan yang belum disimpan sekarang memunculkan peringatan dulu, tidak langsung hilang.
- Nama file di status/Save Info kadang tampil sebagai kode dokumen. Sekarang memakai nama file asli dari pemilih file.
- Pencarian Transfer Budget berjalan di latar belakang, jadi layar tidak macet sesaat.
- Pembaca save lebih tahan terhadap file terpotong atau file yang bukan save. Hasilnya pesan error, bukan crash.

## 🇬🇧 English

**Test status: not tested on a phone yet.** It only passed the build, lint and 7 automated tests against the owner's real saves. The layout has not been checked on an emulator. The APK is still debug-signed.

### What's New
- The default Android title bar is gone. The "FMM Mania v0.3 (Pre-Release)" title and the status line now sit inside the app screen.

### Fixes
- The **Open save** and **Save as new file** buttons were cut off at the top (reported by the owner on v0.2). On Android 15 the app is drawn behind the status bar and the title bar, so the top of the screen was hidden. The content is now padded by the height of the status bar, navigation bar and display cutout.
- On Android 15 the keyboard could cover the money input fields. The screen now moves up when the keyboard opens.
- Opening another save with unsaved changes now asks first instead of silently discarding them.
- The file name in the status line and Save Info sometimes showed a document id. It now uses the real file name from the file picker.
- The Transfer Budget search runs in the background, so the screen no longer freezes for a moment.
- The save reader handles cut-off files and files that are not saves more safely. These now show an error message instead of crashing.
