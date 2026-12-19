# Format save FMM 2020 (`fm_save*.dat`)

Status per 19 Des 2026. Semua temuan dibuktikan dari save asli owner (karier Newcastle dan Bournemouth, 1 Jul 2019, HP Android root). File save tidak di-commit.

## Bukti yang dipakai

| Kode | File | Keterangan dari owner |
|---|---|---|
| A | `fm_save1.dat` (23.52) | Apa adanya. Transfer Budget £141.876.000 |
| — | `hidden.dat`, `hidden2.dat` | Autosave |
| C | `fm_save1.dat` (00.23) | Transfer Budget diubah lewat Adjust Budgets, layar £17,742,000 |
| S2 | `fm_save2` (00.29) | Dubravka diedit lewat In-Game Editor (screenshot sebelum/sesudah) |
| S3, S4, S5 | `fm_save3`, `fm_save1` (00.39 dst) | Dubravka diedit lagi, tiap kali dengan screenshot profil |
| B1 | `fm_save2.dat` (19 Des 2026) | Karier lain: Bournemouth, 1 Jul 2019, 43 MB. Screenshot Club Finances: Transfer Budget £105,484,000 |
| B2 | `fm_save2.dat` (19 Des 2026) | B1 setelah Adjust Budgets: slider penuh ke Wage Budget. Screenshot: Wage Budget £3.18M per week, Transfer Budget £0 |
| P1–P4 | `probe1–4.dat` (dibuat dari S5, 19 Des 2026) | Byte atribut relatif Dubravka diubah FMM Mania; owner mengirim screenshot In-Game Editor tiap save |
| E | Screenshot In-Game Editor 9 pemain Newcastle (S5) | Dubravka, Fernández, Lejeune, S. Longstaff, Saivet, Almirón, Darlow, Gayle, Saint-Maximin |

## Umum (terbukti)

- **Tidak dikompres, tidak dienkripsi, tidak ada checksum.** Game memuat save yang isinya berubah tanpa protes (S2–S5). Mengubah satu atribut hanya mengubah byte di record pemain itu.
- Little-endian. Panjang file berubah antarsave (data bervariasi), jadi **offset tidak tetap**; aplikasi mencari tabel lewat pola.
- `0x000`: judul save teks, mis. `1/7/19 - Reza Cogan (Newcastle)`, diisi NUL sampai `0xF8`.
- `0x109`: u32 yang berubah setiap simpan (bukan CRC32 / jumlah byte; arti belum diketahui). Tidak perlu disentuh.

## Tabel nama

- `0x123`: u32 jumlah (50.000), lalu string `u32 panjang + UTF-8`. Isinya nama untuk pemain buatan game; **nama pemain asli tidak ada di sini**.

## Tabel orang (person)

- Mulai tepat setelah tabel nama (+104 byte di save ini), dicari lewat pola indeks berurutan.
- Record **90 byte**, u32 indeks orang (mulai 1) di `+0`, jumlah 18.572 di save ini.
- `+20`: u16 hari ke-n dalam tahun (0 = 1 Jan), `+22`: u16 tahun lahir. Contoh Dubravka 14/1989 = 15/1/1989 ✔ (layar).
- `+55`: u32 indeks record atribut.

## Tabel atribut

- Mulai setelah tabel orang, record **78 byte**: u32 indeks (mulai 0) di `+0`, u32 ID di `+4`, byte atribut mulai `+8`.
- Posisi di bawah dihitung dari `+8`:

| Byte | Isi | Bukti |
|---|---|---|
| 10 | Pace | cocok layar di 5 save (C, S2–S5) |
| 11 | Strength | 5 save |
| 12 | Stamina | 5 save |
| 13 | Technique | 5 save |
| 15 | Aggression | 5 save |
| 18 | Leadership; **Communication kiper di layar selalu = nilai ini** | 5 save, In-Game Editor tidak punya kolom Communication |
| 29 | Agility | 5 save |
| 9 dan 25 | Teamwork = rata-rata kedua byte (dibulatkan ke bawah) | 5 save, mis. C: (12+10)/2 = 11 |
| 34–48 | Rating posisi 1–20 (Dubravka: GK = 20, lainnya 1) | dugaan kuat |
| 51 | u16 Current Ability | naik saat atribut dinaikkan (137 → 193) |
| 53 | u16 Potential Ability | 150 → 193 |

### Atribut relatif (terbukti lewat P1–P4, 19 Des 2026)

Byte berikut berisi **i8 bertanda**, bukan nilai 1–20. Nilai di layar = basis tersembunyi + byte/10, lalu dipotong ke 1–20. Dalam satu pemain, **+10 di byte = +1 di layar**.

| Byte | Atribut | Bukti |
|---|---|---|
| 0 | Crossing | P1 |
| 1 | Dribbling | P2 |
| 2 | Tackling | P1, P2 |
| 3 + 4 | Shooting (≈ 0,8·byte3 + 0,2·byte4) | P1 (byte 4 saja: hampir tidak terlihat), P3 (keduanya: +1 per 10) |
| 7 | Passing | P1, P2, P3 |
| 8 | Decisions | P4 |
| 22 | Creativity | P1, P4 |
| 23 | Movement | P2, P4 |
| 24 | Positioning | P1, P2, P4 |
| 27 | Handling | P3, P4 |
| 28 | Kicking | P1, P3, P4 |
| 30 | Aerial (kiper) | P2, P3, P4 |
| 31 | Reflexes | P1, P2, P3 |
| 33 | Throwing | probe5 (hanya byte 33 diubah, screenshot profil) |

- Byte 6 (P2, P3) dan byte 5, 14, 16, 17, 19, 20, 21, 26, 32 (probe6) diubah tanpa perubahan terlihat di layar.
- Uji `relativeAttributesMatchProbeScreens`: prediksi "nilai layar S5 + selisih byte/10" cocok ±1 dengan screenshot P1–P4 di 30+ atribut. Gagal hanya bila layar S5 sudah 20 (nilai asli di atas 20 dan terpotong), jadi kasus 1 dan 20 dilewati.
- Game sendiri menulis nilai −120 sampai +55. FMM Mania membatasi tulisan ke −120…+120.
- **Basis tersembunyi belum terpecahkan.** Dari 9 pemain (E): pemain lapangan ≈ 11–14 dan beda per atribut; Dubravka bertingkat ≈ 8,5 / 15 / 17. Tidak ada satu basis per pemain yang cocok untuk semua atribut, dan korelasi dengan CA atau byte lain belum meyakinkan. Karena itu aplikasi meminta pengguna mengetik nilai yang tampil di game sekarang (Set) atau memakai +1/−1/Min/Max.
- **Aerial pemain lapangan** tidak ikut byte 30; sumbernya belum ketemu.
- Rating posisi byte 34 ≥ 15 dipakai sebagai tanda kiper.

## Cache nama pemain

- Di akhir file (sekitar 37–38 MB) ada blok berisi pemain yang sedang tampil di layar/berita: `nama lengkap`, `nama depan`, `nama belakang`, u32 0, `nama tampilan`, `klub`, u32, `divisi` (semua string `u32 panjang + UTF-8`).
- **u32 indeks orang ada 79 byte setelah akhir string divisi.** Terbukti untuk 35 pemain Newcastle: indeks cocok, dan tanggal lahir di tabel orang benar (Dubravka 15/1/1989, Lascelles 11/11/1993).
- Cache memuat seluruh skuad klub sendiri (41 pemain Newcastle) + ±80 orang lain. Pemain di luar cache tidak bisa diberi nama dari save.
- Cache juga menyimpan salinan atribut, tetapi itu salinan lama (nilai sebelum edit), jadi tidak dipakai.

## Uang klub

- **Transfer Budget**: i64 (pound, tanpa pecahan) dengan pola di sekitarnya `FF×12, 00 00 00, [Transfer Budget i64], [i64], 00×20, FF×12`. A: 141.876.000; C: 17.741.576 (layar £17,742,000, dibulatkan ke ribuan). Hanya 4 byte ini yang berubah dalam ±4 KB.
- Pola ini muncul di ±5.900 tempat (tabel keuangan klub), jadi aplikasi meminta angka yang tampil di game lalu mencari nilai dengan selisih ≤ 1.000. Di save A dan C hasilnya tepat satu.
- i64 setelahnya (A: 63.959.810, B1: 52.121.346) belum diketahui artinya; tidak berubah saat Adjust Budgets, jadi bukan Wage Budget.
- **Saldo klub**: Club Finances dan Home FMM 2020 tidak menampilkan saldo (hanya Financial State, Transfer Budget, Wage Budget), jadi tidak dicari.

### Wage Budget (terbukti 19 Des 2026)

- **i64 mingguan (pound)** dengan pola `01, FF×60, 00 00 01 00, [Wage Budget i64], F4 01 ×5`. Pola ini muncul tepat sekali di 12 save dari dua karier.
- Bukti:

| Save | Wage Budget di save | Layar (dipotong, bukan dibulatkan) | Transfer Budget |
|---|---|---|---|
| B1 | 1.156.545 | £1.15M per week | 105.483.608 |
| B2 (B1 + Adjust Budgets, slider penuh ke wage) | 3.185.076 | £3.18M per week | 0 |
| A | 1.827.987 | – | 141.876.000 |
| C, S2–S5, P1–P4, uji_A | 4.215.187 | £4.21M per week (uji_A) | 17.741.576 (uji_A: 2.147.483.647) |

- Adjust Budgets memindahkan uang 52 : 1. B1→B2: (3.185.076 − 1.156.545) × 52 = 105.483.612 ≈ Transfer Budget 105.483.608. A→C: (4.215.187 − 1.827.987) × 52 = 124.134.400 ≈ 141.876.000 − 17.741.576 = 124.134.424.
- Wage Budget tidak dihitung dari Transfer Budget: di uji_A Transfer Budget diubah FMM Mania ke 2.147.483.647, Wage Budget tetap £4.21M.

### Batas uang (diuji owner di HP, 19 Des 2026)

- uji_A: Transfer Budget 2.147.483.647 (i32 maks). Game menampilkan £2,147,484,000 / £2.14B dan berjalan normal sampai 11 Jul 2019. Batas aplikasi: 2.147.483.647.
- Angka di atas i32 (uji_B, 5 miliar) belum diuji.
- Wage Budget dibatasi £40.000.000 per minggu (× 52 tetap di bawah batas i32), belum diuji di HP.

### Tabel keuangan klub (terbukti di A, C, S2–S5, B1, B2)

Sel-sel di atas ternyata satu tabel: **satu entri per klub, urut sesuai nomor indeks klub**. Dengan ini Transfer Budget klub sendiri ditemukan tanpa mengetik angka.

- **Record klub** (sekitar 3,4–9 MB): `FF×8, u32 indeks klub, u32 id klub, u32 panjang + nama lengkap, 00, u32 panjang + nama pendek, …`, lalu daftar indeks person skuad. Nama pendek = nama klub di judul save (`Newcastle`, `Bournemouth`).
  - A/C/S5: Newcastle United indeks 366, id 688. B1: AFC Bournemouth indeks 281, id 600; Newcastle di B1 indeks 360 (indeks berbeda per karier, id tetap).
  - Ada 4 nama pendek yang dipakai lebih dari satu klub. Bila terjadi, aplikasi memilih record yang berisi indeks person pemain skuad sendiri.
- **Tabel keuangan**: `u32 jumlah klub` (A: 12.314, B1: 12.282), `00×34`, lalu entri untuk indeks 1, 2, 3, … (jumlah − 1 entri).
  - Entri biasa 51 byte: `FF FF FF FF` + 8 byte, `00 00`, flag `00`, **Transfer Budget i64 di +15**, i64 kedua di +23, 20 byte.
  - Bila flag (+14) = `01`: entri 117 byte, berisi objek tersisip (`01 00 00 00 00` + hash kelas 4 byte, …); **Transfer Budget di +81**, i64 kedua di +89.
  - Diperiksa di semua entri A, S5, B1: 4 byte pertama selalu FF, byte +12/+13 selalu 00, flag hanya 0/1, entri 117 byte selalu berpola sama. Pola `jumlah + 00×34 + FF×12` yang lolos semua aturan ini muncul tepat sekali per save.
  - Bukti: entri indeks 366 di A = 141.876.000 (offset 10.043.869), di C = 17.741.576 (offset 10.043.866), sama persis dengan hasil pencarian manual dari screenshot. Klub lain masuk akal: Liverpool 188,8 jt, Tottenham 127,8 jt, Southampton 71,9 jt, klub non-liga 1.000–2.000. Setelah klub terakhir, entri negara bernilai 0.
  - B1: Bournemouth = 105.483.608 (screenshot owner: £105,484,000, cocok). Beberapa klub di B1 bernilai minus (berutang).

