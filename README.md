# CanvasPRO 5.5

**Aplikasi Template Cetak Profesional**

## Fitur
- ✅ Header auto load dari folder `header/`
- ✅ Pilihan layout 2, 3, 4, atau 6 gambar (klik area untuk upload)
- ✅ Hasil download JPEG kualitas 85% agar ukuran file lebih ringan
- ✅ APK Android dapat menyimpan hasil ke folder WhatsApp yang dipilih
- ✅ Cetak Pro 300 DPI (2400x1350px)
- ✅ PWA Offline Support
- ✅ APK Android offline
- ✅ Cloudflare Pages Ready

Saat mengunggah lewat APK, gambar yang didukung dekoder Android akan dinormalisasi ke JPEG sebelum dimuat. Format umum seperti JPG/JPEG, PNG, WEBP, GIF, BMP, dan HEIC/HEIF dicoba; dukungan HEIC/HEIF bergantung pada versi Android dan format lain pada dekoder perangkat.

Foto dipotong dari tengah agar memenuhi kotak gambar seragam. Bingkai dan celah putih tipis memisahkan foto dari tepi serta satu sama lain.

## Download APK Android

Unduh APK terbaru dari halaman [Releases](https://github.com/sukasada05/CanvaPro/releases/latest), lalu instal di perangkat Android. APK menyertakan file aplikasi sehingga dapat digunakan tanpa koneksi internet. Jika ada versi baru, unduh dan instal APK terbaru dari halaman Releases.

Setiap push ke branch `main` juga menghasilkan APK di tab **Actions**. Tag versi `v*` akan membuat GitHub Release dengan APK terlampir.

## Simpan Hasil ke WhatsApp (Android)

Di APK Android, ketuk **Pilih Folder WhatsApp** lalu pilih folder gambar WhatsApp, misalnya `Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images` jika tersedia. Android akan mengingat izin folder tersebut; tombol **DOWNLOAD** berikutnya langsung menyimpan JPEG ke sana. Folder dapat diganti kapan saja melalui tombol pilihan folder. Pada beberapa perangkat atau versi WhatsApp, nama dan lokasi folder dapat berbeda. Fitur ini memerlukan APK; versi web tetap mengunduh ke lokasi unduhan browser.

## Struktur Folder

Simpan gambar header di folder `header/` dengan salah satu nama berikut:
`header.png`, `header-1.png`, `header.jpg`, `header.jpeg`, `header.JPG`,
`header.JPEG`, `header-1.jpg`, `header-1.jpeg`, `header-1.JPG`, atau
`header-1.JPEG`. Format PNG, JPG, dan JPEG didukung.
