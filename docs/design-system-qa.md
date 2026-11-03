# Design system — QA tahap 1

Perubahan: spacing bersama, radius input/tombol 12 dp, kartu 16 dp, dialog 24 dp,
tombol minimum 52 dp dengan tinggi fleksibel, heading accessibility, label loading
dari resources, serta komponen AppEmptyState dan AppErrorState.
Hijau SMABA, Inter, dan tema sistem dipertahankan.

## Pemeriksaan perangkat
- Login: label, input, tombol normal/loading/error, keyboard tidak menutupi form.
- Beranda, Riwayat, Izin, Profil: kartu dan header konsisten, tombol dapat disentuh.
- Ulangi dengan tema gelap dan ukuran font terbesar (target pengujian 200%).
- Periksa teks tombol panjang membungkus dan tetap terbaca.
- TalkBack: judul dikenali sebagai heading; loading memiliki keterangan.
- Pastikan warna bukan satu-satunya pembeda status.

## Preview
Buka core/ui/components/DesignSystemPreview.kt di Android Studio:
Light (360 dp), Dark (360 dp), Large text (320 dp, font 200%).
Empty/error state baru tersedia untuk migrasi layar berikutnya.

## Batas tahap ini
Dashboard masih memakai tinggi terkunci; overflow di tingkat layout layar akan
ditangani pada tahap dashboard. Tombol lokal yang tidak menggunakan komponen
bersama belum dimigrasikan. Aturan presensi, lokasi, kamera, dan API tidak diubah.

Catat temuan QA: layar, tema, ukuran font, langkah reproduksi, hasil aktual/harapan.
## Build untuk perangkat yang sudah memakai server SMABA
Gunakan assembleProductionRelease, bukan deviceDevRelease.
deviceDev menunjuk server LAN pengembangan dan tidak boleh menggantikan aplikasi
produksi untuk QA dengan akun produksi. Verifikasi API_BASE_URL pada BuildConfig
hasil build sebelum pemasangan. Gunakan adb install -r agar data dipertahankan.

## Regresi loading sesi
- Saat /me gagal, tampilkan pesan dan Coba lagi, bukan skeleton tanpa batas.
- Permintaan /me dibatasi 20 detik; retry otomatis tetap berjalan.
- Coba lagi memulai ulang permintaan; token tidak dihapus untuk kegagalan jaringan.
- Setelah pulih, nama dan data dashboard muncul, pesan error hilang.
## QA Beranda satu layar (revisi terbaru)
- Beranda tidak dapat digulir; header, kartu presensi, peta, dan navigasi muat di perangkat QA.
- Header ringkas: avatar, sapaan/tanggal, nama, dan tombol refresh.
- Nama kegiatan maksimum dua baris; ikon info membuka nama dan pesan server lengkap.
- Status selesai menggunakan ringkasan singkat; rincian tersedia di dialog jadwal.
- Kendala wajah, lokasi, retry, atau data lama tersedia melalui Periksa status presensi.
- Peta menyesuaikan ruang tersisa; ketuk untuk memperbesar.
- Verifikasi radius, jarak dan status area terlihat di atas navigasi bawah.
- Uji jadwal datang/pulang, teks panjang, loading/error, tema gelap dan ukuran font perangkat.
- Refresh memakai tombol header. Dialog detail boleh digulir untuk pesan panjang.