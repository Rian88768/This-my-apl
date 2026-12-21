<div align="center">

# Kana (かな)

**Pemutar musik Android yang ringan, tanpa iklan, dengan lirik hidup dan Dynamic Island.**

[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(SDK%2026)-black?style=flat-square&logo=android)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0-black?style=flat-square&logo=kotlin)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-M3-black?style=flat-square&logo=jetpackcompose)](https://developer.android.com/compose)
[![License](https://img.shields.io/badge/License-GPL--3.0-black?style=flat-square)](LICENSE)

</div>

---

## Tentang

**Kana** adalah pemutar musik Android open-source yang dibangun dengan **Jetpack Compose** dan **AndroidX Media3**. Sumber lagu menggunakan **YouTube Music** melalui **NewPipe Extractor** dan InnerTube API, tanpa iklan dan tanpa pelacak.

Proyek ini adalah **fork dari [Kuro](https://github.com/ayashiiiyo/kuro)** karya [ayashiiiyo](https://github.com/ayashiiiyo), yang dikembangkan ulang dan diperluas oleh **ZennzDev**, dan kini diperbarui oleh **ThatsmeSul**.

---

## Pembaruan Terbaru — 4.0.51-r11

- **Dengarkan Bersama aktif** — buat room dan bagikan kode 6 karakter, atau gabung ke room teman dengan kodenya. Di dalam room ada antrean bersama, request lagu dari anggota (disetujui host), chat, dan sinkron putar/jeda/ganti lagu mengikuti host. Tiap HP tetap streaming lagunya sendiri, jadi kualitas dan kuota mengikuti perangkat masing-masing. Buka lewat foto profil di Beranda/Cari → **Dengarkan Bersama** → **Buat Room** atau isi nama + kode lalu **Gabung**.

## Pembaruan Sebelumnya — 4.0.51-r10

- **Perbaikan tombol Log Crash & baterai** — di r8/r9, mengetuk **Log Crash** dan **Agar tidak dimatikan sistem** di Pengaturan → TENTANG hanya memunculkan pesan gagal di sebagian perangkat (intent dibuka dari context non-Activity tanpa flag yang wajib). Kini menu berbagi log benar-benar terbuka, dan baris baterai membuka halaman yang benar (bila sudah dikecualikan, membuka detail aplikasi).
- **Lihat & salin log crash** — mengetuk **Log Crash** kini membuka isi log terakhir langsung di aplikasi, dengan tombol **Salin** (untuk ditempel di chat) dan **Bagikan**. Jadi log tetap bisa dikirim ke pengembang walau menu berbagi bermasalah di perangkat tertentu.
- **Cari langsung dari Beranda** (sejak r9) — kolom pencarian "Apa yang ingin kamu dengarkan?" di Beranda kini kolom teks sungguhan: ketuk, ketik, dan saran serta hasil lagu langsung tampil di Beranda tanpa dipaksa beralih ke tab Cari. Hasilnya sama seperti di tab Cari (ketuk lagu untuk memutar, menu lagu, favorit, putar berikutnya, tambah antrean; album/playlist dan halaman artis juga bisa dibuka). Saat kolom kosong, riwayat pencarian ditampilkan. Tombol kembali di kolom pencarian, tombol X untuk menghapus teks, atau tombol kembali Android mengembalikan tampilan Beranda seperti semula. Tab Cari tetap berfungsi seperti sebelumnya.

- **Pencatat crash lokal** (sejak r8) — bila Kana crash, atau musik berhenti sendiri karena aplikasi dimatikan sistem (mis. saat bermain game dan RAM tertekan), kejadiannya kini dicatat di perangkat. Buka **Pengaturan → TENTANG → Log Crash** untuk melihat statusnya dan membagikan log terakhir ke pengembang (mis. lewat WhatsApp di halaman Developers) agar penyebabnya bisa ditelusuri. Log hanya berisi waktu, versi aplikasi, model perangkat, versi Android, dan stack trace/alasan proses berakhir menurut sistem — tanpa data pribadi. Log bisa dihapus dari baris yang sama.
- **Agar tidak dimatikan sistem** — baris baru di **Pengaturan → TENTANG** untuk mengecualikan Kana dari optimasi baterai, supaya pemutaran tidak dihentikan sistem/OEM saat aplikasi lain (mis. game) memakai banyak RAM.
- **Lebih ringan di background** — artwork notifikasi diperkecil (512px → 384px), buffer pemutaran maks 50 detik → 30 detik, dan cache gambar di memori sedikit dikurangi, agar Kana tidak jadi kandidat utama dibunuh sistem saat RAM tertekan.

- **Perbaikan crash dialog update** (sejak r7) — di r5/r6, aplikasi bisa terpental keluar saat dialog "Update Tersedia" muncul (ikon aplikasi berupa adaptive-icon dimuat dengan cara yang tidak didukung). Di r7 ikon dimuat dengan aman dan dialog tidak lagi crash.
- **Catatan untuk pengguna r5/r6:** karena dialog update di versi tersebut crash, pasang r7 ini **manual sekali** dari halaman [Releases](https://github.com/Rian88768/This-my-apl/releases). Kunci penandatanganan r7 juga berbeda dari r5/r6, jadi bila pemasangan ditolak, hapus dulu aplikasi lama lalu pasang r7 (gunakan fitur Backup di Pengaturan bila ingin menyimpan data). Setelah r7 terpasang, update dari dalam aplikasi berjalan normal lagi.
- **Aksen Dinamis dari Sampul** (sejak r6) — warna aksen seluruh aplikasi (tombol, progress, highlight) kini mengikuti warna dominan sampul lagu yang sedang diputar, berpindah halus setiap ganti lagu dan disesuaikan otomatis agar tetap terbaca di mode terang/gelap maupun ketiga gaya antarmuka (Klasik, Liquid Glass, Neobrutalisme). Aktif secara bawaan; bisa dimatikan di **Pengaturan → Tampilan & Bahasa → Aksen Dinamis dari Sampul**. Saat tidak ada lagu diputar, warna aksen manual pilihanmu yang dipakai.
- **Dialog update tampilan besar** (sejak r5) — pemberitahuan update kini tampil besar bergaya *Software Update*: judul, banner versi, bagian "Yang baru" berisi catatan rilis, dan tombol **Unduh Sekarang** / **Ingatkan Nanti**.
- **Logo developer SulDev baru** di halaman Developers.
- **Kontak WhatsApp ThatsmeSul** — tautan di halaman Developers kini langsung membuka chat WhatsApp ke nomor ThatsmeSul.
- **Cek update ke GitHub ini** (sejak r4) — aplikasi mengecek rilis terbaru langsung dari [Rian88768/This-my-apl](https://github.com/Rian88768/This-my-apl), jadi update berikutnya terdeteksi otomatis dari dalam aplikasi.
- **Scrobble Last.fm** (sejak r3) — hubungkan akun Last.fm kamu di Pengaturan → Last.fm Scrobble dengan API Key + Shared Secret milikmu sendiri.

Unduh APK terbaru di halaman [Releases](https://github.com/Rian88768/This-my-apl/releases).

---

## Fitur Utama

### Lirik
- Lirik tersinkronisasi dengan **highlight per kata** (karaoke), mengikuti timing tiap kata sesuai liriknya.
- Estimasi timing kata otomatis bila provider tidak menyediakan word timing.
- Terjemahan lirik, romanisasi, dan offset lirik per lagu.
- Multi-provider: LRCLIB, KuGou, LyricsPlus, SimpMusic, YouTube Music, dan lainnya dengan rantai fallback.

### Code Lyrics
- Lirik dikompilasi menjadi kode bergaya Rust yang "diketik" sinkron dengan lagu.
- Dirender jadi **video MP4** (H.264 + AAC) yang bisa disimpan atau dibagikan.
- Pengaturan **fps 60/120**, rentang detik (range slider), dan tema video **Hitam/Putih**.
- Preview lagu langsung dari detik awal rentang yang dipilih.

### Dynamic Island
- Pill pemutar mengambang di dalam aplikasi dengan mode **Player / Lyrics / Karaoke**.
- Bisa muncul sebagai overlay di luar aplikasi (di atas aplikasi lain) dan bisa digeser.
- Bisa diaktifkan/dinonaktifkan di Pengaturan.

### Pemutar & Koleksi
- Playback Media3/ExoPlayer dengan MediaSession dan kontrol notifikasi.
- Playlist kustom, favorit, riwayat, antrean persisten, dan rekomendasi on-device.
- Widget homescreen, equalizer, serta output audio pintar (Bluetooth / kabel / speaker).
- Scrobble **Last.fm** dengan API key milik pengguna sendiri.
- Tema gelap (OLED hitam) dan terang, dengan warna aksen yang bisa diganti.

---

## Persyaratan

- Android 8.0 (API 26) atau lebih baru
- JDK 17
- Android SDK 34

## Build

```bash
git clone https://github.com/ZenzzXD/Kana-Music.git
cd Kana-Music
./gradlew assembleDebug
```

APK debug tersedia di `app/build/outputs/apk/debug/`.

Untuk build release bertanda tangan:

```bash
./build-release.sh
```

Hasilnya: `build-output/Kana.apk`.

---

## Struktur Singkat

```
app/src/main/java/zen/kana/app/
├── data/        # repository, lirik, cache, settings, codelyrics, island, share
├── service/     # PlaybackService (Media3), overlay island
├── ui/          # screens, components, design system, theme, island
├── viewmodel/   # MusicViewModel, CodeLyricsViewModel
├── widget/      # homescreen widgets
└── MainActivity.kt
kuro-core/       # native core (Rust)
```

---

## Kredit

- **[Kuro](https://github.com/ayashiiiyo/kuro)** oleh **ayashiiiyo** - basis proyek ini.
- **[NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor)** oleh **Team NewPipe** - ekstraksi stream audio dan metadata.
- **[InnerTube](https://github.com/TeamNewPipe/NewPipe)** - arsitektur data YouTube Music internal.
- **LRCLIB** dan komunitas open-source lirik.

## Developer

**ZennzDev** - Developer & Maintainer
GitHub: [@ZenzzXD](https://github.com/ZenzzXD)

Diperbarui oleh **ThatsmeSul**
GitHub: [@Rian88768](https://github.com/Rian88768) · [WhatsApp](https://wa.me/6283179956449)

## Lisensi

Proyek ini dilisensikan di bawah **GNU General Public License v3.0 (GPL-3.0)** - lihat file [LICENSE](LICENSE).
