# Format save FMM 2020 (`fm_save*.dat`)

Status per 18 Des 2026. Semua temuan dibuktikan dari save asli owner (karier Newcastle, 1 Jul 2019, HP Android root). File save tidak di-commit.

## Bukti yang dipakai

| Kode | File | Keterangan dari owner |
|---|---|---|
| A | `fm_save1.dat` (23.52) | Apa adanya. Transfer Budget £141.876.000 |
| — | `hidden.dat`, `hidden2.dat` | Autosave |
| C | `fm_save1.dat` (00.23) | Transfer Budget diubah lewat Adjust Budgets, layar £17,742,000 |
| S2 | `fm_save2` (00.29) | Dubravka diedit lewat In-Game Editor (screenshot sebelum/sesudah) |
| S3, S4, S5 | `fm_save3`, `fm_save1` (00.39 dst) | Dubravka diedit lagi, tiap kali dengan screenshot profil |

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

**Belum terpecahkan:** Aerial, Handling, Kicking, Reflexes, Throwing, Positioning, Creativity, Decisions, Crossing, Dribbling, Passing, Shooting, Tackling, Movement. Byte yang berubah saat atribut ini diedit (posisi 0–4, 6–8, 22–24, 27–28, 30–31, 33) bernilai seperti 136, 176, 206, 236, 0, 55 dan tidak cocok dengan rumus linear apa pun. Ikut dipengaruhi oleh "Link Ability and Attribute Changes" di In-Game Editor, yang tidak bisa dimatikan. Rencana: save uji buatan sendiri, satu byte diubah per save, diperiksa owner di HP.

## Cache nama pemain

- Di akhir file (sekitar 37–38 MB) ada blok berisi pemain yang sedang tampil di layar/berita: `nama lengkap`, `nama depan`, `nama belakang`, u32 0, `nama tampilan`, `klub`, u32, `divisi` (semua string `u32 panjang + UTF-8`).
- **u32 indeks orang ada 79 byte setelah akhir string divisi.** Terbukti untuk 35 pemain Newcastle: indeks cocok, dan tanggal lahir di tabel orang benar (Dubravka 15/1/1989, Lascelles 11/11/1993).
- Cache memuat seluruh skuad klub sendiri (41 pemain Newcastle) + ±80 orang lain. Pemain di luar cache tidak bisa diberi nama dari save.
- Cache juga menyimpan salinan atribut, tetapi itu salinan lama (nilai sebelum edit), jadi tidak dipakai.

## Uang klub

- **Transfer Budget**: i64 (pound, tanpa pecahan) dengan pola di sekitarnya `FF×12, 00 00 00, [Transfer Budget i64], [i64], 00×20, FF×12`. A: 141.876.000; C: 17.741.576 (layar £17,742,000, dibulatkan ke ribuan). Hanya 4 byte ini yang berubah dalam ±4 KB.
- Pola ini muncul di ±5.900 tempat (tabel keuangan klub), jadi aplikasi meminta angka yang tampil di game lalu mencari nilai dengan selisih ≤ 1.000. Di save A dan C hasilnya tepat satu.
- i64 setelahnya (63.959.810) belum diketahui artinya; bukan Wage Budget mingguan (£4.21M). Saldo klub dan Wage Budget belum ditemukan.
