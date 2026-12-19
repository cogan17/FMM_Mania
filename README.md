# FMM Mania

## 🇮🇩 Bahasa Indonesia

Aplikasi Android untuk mengedit file save **Football Manager Mobile 2020**: Transfer Budget dan Wage Budget klub, serta atribut pemain (1–20, termasuk kiper), tanpa internet dan tanpa izin khusus. Semua rilis masih **Pre-Release**.

Alurnya: salin save keluar dari folder FMM (Android 11+ tidak mengizinkan aplikasi lain membuka `Android/data` tanpa root), buka di FMM Mania, simpan sebagai file baru, lalu salin kembali. Selalu simpan cadangan save asli.

Unduh APK di halaman [Releases](https://github.com/cogan17/FMM_Mania/releases). Catatan format save ada di [`docs/format-save.md`](docs/format-save.md).

Lapor bug: kirim screenshot, file save yang bermasalah, dan isi tab **Log** sekaligus.

## 🇬🇧 English

An Android app that edits **Football Manager Mobile 2020** saves: your club's Transfer Budget and Wage Budget, and player attributes (1–20, goalkeepers included). No internet access, no special permissions. Every release is still a **Pre-Release**.

Copy the save out of the FMM folder (Android 11+ blocks other apps from `Android/data` without root), open it in FMM Mania, save it as a new file and copy it back. Keep a backup of the original.

APKs are on the [Releases](https://github.com/cogan17/FMM_Mania/releases) page. Save format notes: [`docs/format-save.md`](docs/format-save.md).

Bug reports: please send a screenshot, the save file and the **Log** tab contents together.

## Build

```
./gradlew testDebugUnitTest assembleDebug
```

Unit tests read the owner's real saves from the folder in `FMM_SAVES` (A.dat, C.dat, S2–S5.dat, B1.dat, B2.dat, P1–P4.dat) and are skipped when it is not set. Saves are never committed.
