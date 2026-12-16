# Audit bug pemutar — Upgrade 2 beta 1

Basis audit: `feature/polish` pada `8e8a2f7e`, tanpa perubahan kode pada tahap audit. Foto 1–6 dari pengujian pengguna; foto 7 adalah referensi visual saja, bukan sumber aset. Tidak ada perangkat Android/emulator yang terhubung ke lingkungan ini, sehingga screenshot bukan bukti semua interaksi, pengaturan, performa, atau kombinasi berhasil. Checklist berikut tidak boleh dicentang sebagai lulus sebelum diverifikasi.

## Matriks pemeriksaan

Dimensi: kaca ON/OFF; `MODERN`, `VINTAGE`, `CLASSIC`, `GLASS_CARD`, `VINYL`, `CAROUSEL` (kode memiliki enam tipe, termasuk Modern; `CAROUSEL` hanya di Android); thumbnail `COMPACT`, `FULLSCREEN`, `CANVAS`; tombol persegi panjang ON/OFF; tema terang/gelap; layar kecil/besar; font normal/besar. Total 480 kombinasi bila tiap dimensi biner dihitung; sebagian pilihan mungkin tidak berlaku pada gaya tertentu dan harus dicatat sebagai N/A dengan alasannya, bukan dianggap lulus. Tambahkan lirik terbuka/tertutup, pemuatan sampul, orientasi dan mode ringan sebagai pemeriksaan tambahan.

| Tipe | Compact | Fullscreen | Canvas |
|---|---|---|---|
| Modern | [ ] semua varian | [ ] semua varian | [ ] semua varian |
| Vintage | [ ] semua varian | [ ] semua varian | [ ] semua varian |
| Classic / kontrol putih | [ ] semua varian | [ ] semua varian | [ ] semua varian |
| Kartu Kaca | [ ] semua varian | [ ] semua varian | [ ] semua varian |
| Piringan | [ ] semua varian | [ ] semua varian | [ ] semua varian |

Setiap sel berarti kedua keadaan kaca, kedua bentuk tombol, kedua tema, dua ukuran layar, dan dua ukuran font; belum diuji di perangkat. Jalur thumbnail fullscreen dan canvas kini tersedia untuk Kartu Kaca; Piringan mempertahankan artwork cakram khusus sehingga pilihan tersebut perlu dicatat N/A jika memang tidak berlaku. Semua kombinasi masih harus diuji.

## Temuan awal dan prioritas

- [ ] **P1-01 — Panel menghilang saat kaca OFF (perbaikan kode awal; menunggu build dan uji perangkat).** Terlihat dari kode: `portraitPlayerGlassVisible` mensyaratkan master kaca dan kaca player, dan `PlayerLayout.kt` juga mengikat permukaan ke pengaturan tersebut. Panel dasar gaya perlu dipisah dari dekorasi kaca. Pengecualian permintaan eksplisit: Piringan tidak memakai panel kartu. Risiko kontras pada latar terang dan permukaan ganda saat lirik.
- [ ] **P1-02 — Pita/ruang kosong sampul dan fullscreen (crop statis dan jalur sampul animasi CanvasLayers diperbaiki; perangkat perlu verifikasi).** Foto 1 menunjukkan bidang kosong gelap. Ukuran dan pemotongan bergantung `usesFullscreenThumbnail`, `PlayerArtworkBackground.kt`, dan layout berbobot; investigasi geometry dan crop pada orientasi berbeda. Perlu placeholder tanpa mengubah aksi seek/swipe.
- [ ] **P1-03 — Tampilan sampul berbeda/flicker (state loading dan override pilihan Canvas diperbaiki; penyebab foto belum terbukti).** Foto 1–2 menunjukkan tampilan berbeda, tetapi screenshot tidak membuktikan apakah pilihan thumbnail, kondisi pemuatan, atau state yang berbeda. Periksa `playerThumbnailStyle`, `currentSong`, handoff/crossfade dan kondisi loading; jangan mengklaim reproduksi tanpa langkah atau perangkat.
- [ ] **P1-04 — Kontrol atas (outline bersama dan ukuran 48 dp diseragamkan; verifikasi visual/aksesibilitas menunggu).** Foto menunjukkan kemungkinan cincin ganda dan segmen headphone/video bertumpuk; audit `playerControlBlend`, `VintageAudioVideoModeSwitcher`, `ButtonGroup`, ukuran dan border tanpa mengubah aksi.
- [ ] **P1-05 — Tombol bawah (target 48 dp, overflow dan label sempit ditangani; perlu uji perangkat).** Audit ukuran sentuh, lebar dan pemotongan pada semua tipe serta font besar. Screenshot saja tidak membuktikan ketepatan target sentuh; periksa di HP/TalkBack.
- [ ] **P1-06 — Kartu Kaca ruang kosong (penyesuaian awal, perlu build dan pemeriksaan ukuran perangkat).** Foto 6 menunjukkan ruang di antara sampul dan judul; `GLASS_CARD` memakai weighted container dan pengaturan tinggi minimum. Periksa tinggi pendek/scroll dan pembagian ruang.
- [ ] **P1-07 — Piringan (perbaikan parsial: geometri, kecepatan, posisi istirahat, vignette, judul kapital dan tombol; belum lengkap/teruji).** Foto 5 berbeda dari acuan 7. Audit awal menemukan panel aktif saat kaca ON, label 47%, putaran terlalu cepat dan tonearm statis; kode sudah disesuaikan tetapi hasil visual dan gerak belum diverifikasi. Perbaiki gambar Canvas orisinal, tata letak serta gerak sesuai permintaan; semua callback dan semantik playback tetap existing. Gerak perlu berhenti sesuai visibilitas/mode ringan/skala sistem. Tidak menyalin aset referensi.
- [ ] **P1-08 — Kandidat dan versi (identitas disiapkan; build, tanda tangan dan prerelease belum).** Siapkan `14.0.1-upgrade.2-rc.2`, versionCode 159, chip About kandidat 2 dan catatan EN/ID tanpa penyebutan beta untuk kandidat baru. Sertifikat harus dibandingkan dengan APK beta 1. Tidak membuat stable release atau merge.

## Validasi akhir yang masih terbuka

- [ ] Semua unit test Android/shared, lint, debug dan benchmark; bandingkan sertifikat dan checksum APK kandidat sebelumnya.
- [ ] Matriks perangkat serta regresi Streak, Recap, navbar, Profil, poster, About, dan nilai bawaan lama.
- [ ] Perbarui `POLISH-DEVICE-TEST.md` untuk bug di atas.
- [ ] Preview sebelum/sesudah tiap gaya kaca ON/OFF memerlukan rendering/perangkat yang benar; jangan gunakan screenshot sintetis sebagai bukti hasil aplikasi. Foto pengguna bisa menjadi bukti sebelum untuk keadaan yang terlihat saja.
- [ ] Simpan/push commit kecil per bug; publish hanya prerelease `v14.0.1-upgrade.2-rc.2` setelah verifikasi yang bisa dilakukan, dengan status pengujian perangkat yang jujur. Tunggu persetujuan eksplisit sebelum merge/final.

## Kandidat 2 — pemeriksaan otomatis

Kandidat ditag pada commit `180c95c2`. Workflow `45535540956` lulus seluruh shared Android host tests, Android unit tests, Android lint, pemeriksaan sumber terlokalisasi dan ktlint. Workflow `45535553533` lulus build debug, benchmark, tes terpilih dan build release bertanda tangan. Paket kandidat `com.chi3zdev.metrolist`, versionCode 159, `14.0.1-upgrade.2-rc.2`, min SDK 24. SHA-256 APK: `0e938ec955d521591fd7dea58f10553763f7a9bb7fd74814b6d50577f77af29e`; checksum artefak cocok dan fingerprint sertifikat v2 cocok dengan Upgrade 2 beta 1.

Prerelease: https://github.com/Chi3zDev/S1kmaCampT-Metrolist-Upgrade/releases/tag/v14.0.1-upgrade.2-rc.2. Tidak ada perangkat atau emulator yang tersedia di lingkungan build: matriks, preview sesudah, animasi aktual, TalkBack dan regresi manual tetap **belum diuji**. Prerelease bukan bukti kesesuaian visual atau persetujuan untuk merge/rilis final.

## Laporan perangkat setelah RC2 (25 November)

Status: **belum selesai, belum diuji ulang**. Laporan ini menggantikan persyaratan panel lama: pengguna sekarang meminta **tidak ada kartu sama sekali ketika kaca dimatikan**, dan hanya tipe Kartu Kaca yang boleh memakai kartu ketika kaca diaktifkan; Modern, Vintage, Klasik dan Piringan tanpa kartu. Foto juga menunjukkan pergeseran ukuran/ruang kosong pada perubahan kepadatan layar, Kartu Kaca berubah saat fullscreen dipilih, dan video melampaui batas kartu. Gunakan foto pengguna sebagai bukti sebelum, bukan bukti hasil perbaikan.

- [ ] Perbaiki kebijakan panel dan semua orientasi tanpa mengubah setelan bawaan.
- [ ] Pertahankan thumbnail Kartu Kaca saat opsi fullscreen dipilih; cek Canvas terpisah.
- [ ] Batasi video agar sesuai lebar dan bentuk area Kartu Kaca, termasuk saat rotasi.
- [ ] Tata ulang ruang yang adaptif terhadap ukuran viewport/kepadatan dan font; jangan memaksa density/font sistem atau mengklaim sudah teruji di perangkat.
- [ ] Sempurnakan piringan; periksa kontras, gerak dan ukuran pada perangkat.
- [ ] Peningkatan Streak dan Recap yang baru diminta memerlukan implementasi, lokalisasi dan verifikasi terpisah; jangan ubah aturan hitung/pemulihan streak. Pengguna mengizinkan musik Recap mengganti sementara pemutaran dan mencoba memulihkan lagu/posisi saat Recap ditutup; perlu mekanisme aman dan tes agar tidak menimpa perubahan manual pengguna.
