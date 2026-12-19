## 🇮🇩 Bahasa Indonesia

**Status uji: belum diuji di HP.** Baru lolos build, lint, dan 10 uji otomatis terhadap 7 save asli owner (karier Newcastle dan karier Bournemouth). APK masih ditandatangani kunci debug.

### What's New
- **Transfer Budget terbaca otomatis.** Begitu save dibuka, tab Club Money langsung menampilkan nama klub dan Transfer Budget saat ini. Tinggal isi angka baru lalu tekan Apply, tanpa mengetik angka lama dari layar game.
- Cara kerjanya: FMM Mania mencari record klub dari judul save, lalu mengambil entri klub itu di tabel keuangan semua klub. Di save Newcastle hasilnya sama persis dengan angka di screenshot Club Finances (£141.876.000 dan £17.742.000).
- Pencarian manual lama tetap ada lewat tombol **Find manually instead**, dan otomatis dipakai bila klub tidak ketemu.
- Tab Save Info menampilkan record klub yang terdeteksi (nama lengkap, indeks, id) dan apakah Transfer Budget ditemukan otomatis.
- Tab Log mencatat detail deteksi klub dan budget, untuk lapor bug.

### Fixes
- Hasil pencarian manual yang selesai setelah save lain dibuka tidak lagi ditampilkan untuk save yang salah.
- Spasi di awal/akhir angka yang diketik tidak lagi membuat input ditolak.

### Catatan
- Save Bournemouth: aplikasi membaca Transfer Budget £105.483.608 (di game seharusnya tampil £105,484,000). Angka ini belum dicocokkan dengan screenshot.
- Batas uang masih £2.000.000.000 sampai uji angka di atas itu selesai di HP.
- Saldo klub dan Wage Budget belum didukung.

## 🇬🇧 English

**Test status: not tested on a phone yet.** It only passed the build, lint and 10 automated tests against 7 of the owner's real saves, from a Newcastle career and a Bournemouth career. The APK is still debug-signed.

### What's New
- **The Transfer Budget is read automatically.** When you open a save, the Club Money tab shows your club and its current Transfer Budget straight away. Type the new amount and tap Apply. You no longer need to copy the old amount from the game screen.
- How it works: FMM Mania finds your club's record from the save title, then reads that club's entry in the finance table that holds every club. On the Newcastle saves it gives exactly the figures from the Club Finances screenshots (£141,876,000 and £17,742,000).
- The old manual search is still available through **Find manually instead**. The app also falls back to it when your club cannot be found.
- Save Info shows which club record was detected (full name, index, id) and whether the Transfer Budget was found automatically.
- The Log tab records the club and budget detection details for bug reports.

### Fixes
- A manual search that finished after you had opened another save no longer shows its result against the wrong save.
- Spaces before or after a typed amount no longer cause the input to be rejected.

### Notes
- Bournemouth save: the app reads a Transfer Budget of £105,483,608, which the game should show as £105,484,000. This has not been checked against a screenshot yet.
- Money is still capped at £2,000,000,000 until larger amounts have been tested on a phone.
- Club balance and Wage Budget are not supported yet.
