## 🇮🇩 Bahasa Indonesia

**Status uji: belum diuji di HP.** Baru lolos build, lint, dan 13 uji otomatis terhadap 11 save asli owner (termasuk 4 save probe yang sudah dicek owner lewat screenshot In-Game Editor). APK masih ditandatangani kunci debug.

### What's New
- **14 atribut tambahan bisa diedit** di tab Players, bagian **More attributes**: Crossing, Dribbling, Passing, Shooting, Tackling, Creativity, Decisions, Movement, Positioning, Handling, Kicking, Reflexes, Throwing, dan Aerial (khusus kiper).
- Atribut ini disimpan relatif terhadap nilai dasar tersembunyi, jadi aplikasi belum bisa membaca angka yang tampil di game. Ada dua cara mengubahnya:
  - **Set**: ketik angka yang tampil di game sekarang dan angka baru (1–20). Hasilnya tepat selama angka di game bukan 1 atau 20.
  - **+1 / −1 / Min / Max**: naik/turun per poin, atau langsung ke batas bawah/atas. Min dan Max cocok untuk atribut yang di game sudah 1 atau 20.
- **Undo** per atribut membatalkan perubahan sebelum Apply.
- Tab Log mencatat setiap perubahan, termasuk byte lama dan baru, untuk lapor bug.
- Saran: cek hasilnya di profil pemain atau In-Game Editor sesudah save dimuat di game.

### Fixes
- Tidak ada perbaikan bug di versi ini.

### Catatan
- Transfer Budget save Bournemouth (£105.484.000) sudah cocok dengan screenshot owner, jadi deteksi otomatis kini terbukti di dua karier.
- Aerial pemain lapangan belum bisa diedit; datanya belum ketemu.
- Batas uang masih £2.000.000.000 sampai uji angka di atas itu selesai di HP.
- Saldo klub dan Wage Budget belum didukung.

## 🇬🇧 English

**Test status: not tested on a phone yet.** It passed the build, lint and 13 automated tests against 11 of the owner's real saves. Four of those are probe saves that the owner checked in the In-Game Editor with screenshots. The APK is still debug-signed.

### What's New
- **14 more attributes can be edited** under **More attributes** in the Players tab: Crossing, Dribbling, Passing, Shooting, Tackling, Creativity, Decisions, Movement, Positioning, Handling, Kicking, Reflexes, Throwing, and Aerial for goalkeepers.
- The save stores these relative to a hidden base value, so the app cannot read the number the game shows yet. There are two ways to change them:
  - **Set**: enter the number the game shows now and the number you want (1–20). The result is exact as long as the game does not show 1 or 20.
  - **+1 / −1 / Min / Max**: move one point at a time, or jump to the lowest or highest value. Use Min or Max for an attribute the game already shows as 1 or 20.
- **Undo** drops the change for one attribute before you tap Apply.
- The Log tab records every change, with the old and new bytes, for bug reports.
- Tip: after loading the save in the game, check the result on the player's profile or in the In-Game Editor.

### Fixes
- No bug fixes in this version.

### Notes
- The Bournemouth Transfer Budget (£105,484,000) now matches the owner's screenshot, so automatic detection is proven on two careers.
- Aerial for outfield players cannot be edited yet because its data has not been found.
- Money is still capped at £2,000,000,000 until larger amounts have been tested on a phone.
- Club balance and Wage Budget are not supported yet.
