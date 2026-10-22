# Integrasi presensi wajah Android — 19 Oktober 2026

## Kontrak dan batas perubahan

Android menggunakan model `faceapi-resnet34-128`: face-api.js FaceRecognitionNet/dlib ResNet-34, output mentah 128 float. Normalisasi piksel sudah berada dalam model. Android tidak mencocokkan wajah atau menerapkan threshold lokal; backend bertanggung jawab atas normalisasi L2 dan threshold 0,45.

Backend `C:/laragon/www/acara-smaba` hanya dibaca. Fitur device lock, device change request, dan bel notifikasi admin tidak diubah. Tidak ada commit/staging credential Firebase, token, foto, atau descriptor peserta.

Working tree sudah berisi implementasi parsial sebelum pekerjaan ini. Perubahan tersebut dipertahankan dan disambungkan; daftar di bawah mencakup file integrasi yang ditambahkan/dilengkapi, bukan klaim bahwa seluruh diff working tree berasal dari sesi ini.

## Berkas dan alasan

Path Kotlin berikut relatif terhadap `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/`.

| Berkas/kelompok | Perubahan |
|---|---|
| `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml` | Model tidak dikompresi, verifikasi SHA-256 sebelum build, lifecycle-process, Firebase opsional, izin lokasi/kamera/notifikasi dan dukungan worker |
| `app/src/main/assets/face/face_landmark_68.tflite`, `face_recognition.tflite` | Menggunakan aset resmi yang sudah ada di working tree dan cocok dengan laporan konversi backend |
| `core/face/FaceApiModels.kt` | CPU satu thread, XNNPACK/NNAPI/GPU nonaktif, memory-map, penguncian inferensi/close |
| `core/face/FaceCaptureLogic.kt` | Quality gate, validasi probabilitas mata, sampel finite 128-d, interval dan pembersihan sampel |
| `core/face/ImageOps.kt`, `FaceAlignment.kt`, `FaceApiDescriptorExtractor.kt`, `FaceVectors.kt` | Menggunakan pipeline crop/pad/resize/alignment dan descriptor kompatibel yang sudah tersedia |
| `feature/attendance/FaceRecognitionScreen.kt`, `FaceCaptureModels.kt` | Kamera depan, dua mode, frame tegak tanpa mirror, pekerjaan background, pelepasan kamera dan hasil callback tunggal |
| `feature/attendance/AttendanceRepository.kt`, `AttendanceOutcome.kt`, `AttendanceModule.kt` | Hasil typed, top-level message, success/already berbeda, retry stabil, validasi model/dimensi, binding enrollment |
| `core/network/ApiErrorParser.kt` | Status backend dan Retry-After detik/HTTP-date |
| `core/network/dto/MeStateDtos.kt`, `AttendanceDtos.kt`, `AuthDtos.kt`, `WorkcodeDtos.kt` | Integrasi DTO state/face/enrollment/presensi; sebagian DTO telah dibuat sebelum sesi ini |
| `core/network/api/WorkcodeApi.kt`, `AttendanceApi.kt`, `FaceEnrollmentApi.kt` | Menggunakan endpoint yang benar dan header conditional/idempotensi eksplisit |
| `feature/dashboard/AttendanceStateRepository.kt`, `AttendanceState.kt` | StateFlow, ETag, 304, isolasi generasi sesi, error state dan cooldown API |
| `feature/dashboard/DashboardViewModel.kt`, `DashboardScreen.kt` | Menggunakan state server, CTA enrollment, countdown, capture/submit/retry dan polling adaptif |
| `feature/dashboard/RefreshPolicy.kt`, `WorkcodeResult.kt`, `WorkcodeRepository.kt` | Kebijakan interval/batas jadwal, label backend dan pemetaan DTO yang dipakai state |
| `feature/dashboard/WorkcodeModule.kt` | Binding repository state yang sudah tersedia dipakai oleh dashboard |
| `feature/enrollment/FaceEnrollmentRepository.kt`, `FaceEnrollmentViewModel.kt`, `FaceEnrollmentScreen.kt` | Lima sampel dan JPEG q85 maks 640 px, pengajuan pending, refresh authoritative, penanganan hasil tidak pasti |
| `AppNavigation.kt` | Route face_recognition dan face_enrollment, callback in-memory, tanpa biometrik di arguments/SavedState |
| `core/ui/LocationPermissionDialog.kt` | Permintaan FINE+COARSE dan CTA App Settings |
| `feature/profile/ProfileScreen.kt`, `ProfileViewModel.kt` | CTA enrollment, penggunaan status server, invalidasi sesi terpusat |
| `feature/sync/SyncCoordinator.kt`, `AppVisibilityTracker.kt`, `StateRefreshWorker.kt`, `SyncModule.kt`, `PresensiApp.kt` | ProcessLifecycleOwner, pemicu FCM terfilter, refresh foreground, worker expedited dan pembersihan pekerjaan lama |
| `feature/dashboard/WorkcodeFirebaseMessagingService.kt`, `FcmRegistrationRepository.kt` | Push sebagai invalidasi saja, lifecycle token dan Firebase lokal opsional |
| `core/security/AuthTokenProvider.kt`, `feature/auth/AuthRepository.kt` | Generasi sesi, invalidasi cache pengguna, registrasi FCM sesudah login, cleanup logout |
| `core/network/AuthInterceptor.kt`, `NetworkModule.kt`, `SafeLoggingInterceptor.kt` | Bearer hanya ke origin API, gambar tanpa bearer, log metadata saja |
| `core/location/LocationProviderImpl.kt` | Pembatalan coroutine diteruskan |
| `app/src/test/**` | Fixture preprocessing/alignment, quality gate, parser/outcome, state/304/sesi, retry, enrollment, logging dan SyncCoordinator |
| `app/src/androidTest/**/FaceParityInstrumentedTest.kt`, `assets/face-parity/**` | Model nyata dan fixture sintetis resmi pada perangkat target |

FaceNet lama dan mekanisme WorkcodeUpdateSignal/worker periodik lama telah dihapus dalam working tree awal; referensi pemanggilnya kini dihilangkan. Pengajuan perubahan foto tetap terpisah dari enrollment.

## Perilaku

- Dashboard mengambil semua keputusan jadwal, aksi dan kesiapan wajah dari GET `/api/v1/me/state`. Tidak memakai fallback diam-diam ke endpoint lama.
- ETag hanya berada dalam memori sesi. HTTP 304 mempertahankan snapshot dan deadline lock. Respons dari sesi lama tidak boleh menerbitkan state akun baru.
- Capture presensi membuat satu UUID, request immutable, lokasi dan timestamp. Retry jaringan/5xx: jeda 1 dan 3 detik, key dan body identik. Retry manual memakai request yang sama; capture baru memakai UUID baru.
- `already` adalah informasi, bukan keberhasilan presensi baru. 401 menghapus sesi; 426 memblokir aksi dengan pesan wajib update; 429 menghormati waktu tunggu.
- Pendaftaran mengambil lima descriptor dengan interval minimal 300 ms, sebaran ke rata-rata maksimal 0,55, serta JPEG kualitas 85 sisi terpanjang maksimal 640 px. Server tetap memvalidasi data.
- Enrollment yang hasilnya tidak pasti tidak diulang otomatis: state diperiksa lebih dahulu. Pending bukan approved.
- FCM hanya menerima `state_changed` reason face/photo/leave/attendance dan `workcode_sync`. Payload tidak mengubah state.
- Polling dashboard 15 detik ketika aksi terbuka atau wajah pending, 60 detik selainnya; batas jadwal memicu refresh lebih awal. Timer tidak menentukan aksi datang/pulang.
- Logging hanya metadata metode/status HTTP pada debug; release tidak mencatatnya. URL, header, token, foto dan payload biometrik tidak dicatat.
- Firebase dapat dinonaktifkan untuk build lokal melalui `-PENABLE_FIREBASE=false`. Tidak diperlukan perubahan atau credential Firebase baru.

## Verifikasi aset

Laporan resmi ditemukan di `docs/android/face-parity/models/conversion_report.json` pada backend, bukan langsung di folder face-parity. Kedua aset dan fixture cocok, laporan konversi `pass: true`.

| Aset | SHA-256 |
|---|---|
| face_landmark_68.tflite | `7661b4fd200a26204bc002b66ae592a9f6183bd1a0c593fefe99c0a845f9d7fe` |
| face_recognition.tflite | `af9b49c0a4d31e71a605b3d749bd420170dee85f43b49731e6444cf04c66b512` |
| fixtures.json | `74a0ddaa4c32a106e359cb148bfb3e7a4ae3d57719e9a719b65051773d7cf879` |

Inspeksi ZIP APK devDebug mengonfirmasi ukuran tersimpan dan ukuran asli kedua model sama: 1.443.480 dan 22.507.284 byte. Model tidak dikompresi.

## Command dan hasil

Gunakan JAVA_HOME runtime Android Studio/JDK 25 yang tersedia. Tidak ada perubahan permanen environment sistem.

- `gradlew.bat :app:compileDevDebugKotlin :app:testDevDebugUnitTest :app:assembleDevDebug`: lulus; 114 tes JVM, 0 gagal, 0 error.
- `assembleDeviceDevDebugAndroidTest`: APK tes terkompilasi.
- `connectedDeviceDevDebugAndroidTest` dengan filter FaceParityInstrumentedTest: lulus pada Realme RMX2061; 1 tes, 0 gagal, 0 error, 0 skipped. Semua assert toleransi di dalam tes dijalankan.
- `lintDevDebug`: lulus, 0 error, 69 warning, 3 hint. Percobaan awal mengalami kegagalan internal FIR/UAST; pengulangan setelah sumber stabil berhasil.
- `assembleDevDebug -PENABLE_FIREBASE=false`: lulus; build tidak memerlukan plugin konfigurasi Firebase aktif.
- `git diff --check`: lulus.

Target perangkat: Realme RMX2061, Android API 30, halaman memori 4096 byte. Konfigurasi paritas sama dengan aplikasi: CPU built-in, satu thread, tanpa XNNPACK/NNAPI/GPU.

Laporan perangkat: `app/build/reports/androidTests/connected/debug/flavors/deviceDev/index.html`. XML hasil: `app/build/outputs/androidTest-results/connected/debug/flavors/deviceDev/TEST-RMX2061 - 11.xml`. Laporan JVM: `app/build/reports/tests/testDevDebugUnitTest/index.html`.

Lint masih menandai runtime TensorFlow Lite 2.16.1 arm64 belum selaras 16 KB. Kelulusan pada Realme 4 KB tidak membuktikan kompatibilitas perangkat 16 KB; perubahan runtime memerlukan pengulangan paritas. Warning versi/depresiasi dependency juga masih tersedia pada laporan lint.

Command paritas:

```powershell
$env:ANDROID_SERIAL = '<serial Realme dari adb devices>'
.\gradlew.bat :app:connectedDeviceDevDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=id.sch.smanegeri1babatlmg.presensi.core.face.FaceParityInstrumentedTest'
```

Batas: elemen descriptor <= 1e-3; L2 descriptor <= 5e-3; landmark <= 0,5 px; aligned rectangle identik; L2 pipeline <= 1e-2.

## Pengujian end-to-end yang masih memerlukan akun uji

Route B6 `POST /api/v1/me/face-enrollment`, B7 `POST /api/v1/attendance`, dan GET state tersedia dalam sumber backend. GET state di localhost:8000 dan acara-smaba.test merespons 401 tanpa autentikasi. Ini bukan bukti pengujian enrollment/presensi terautentikasi telah lulus.

Belum dilakukan: enrollment wajah nyata, persetujuan admin, pengiriman push FCM nyata, dan presensi datang/pulang terhadap akun peserta uji. Tidak menggunakan foto peserta atau membuat akun/token melalui perubahan backend.

Untuk pengujian dari HP via USB:

1. Jalankan backend yang tersedia pada port 8000.
2. Gunakan `adb reverse tcp:8000 tcp:8000`.
3. Set `API_DEVICE_BASE_URL=http://127.0.0.1:8000/api/v1/` pada local.properties (tidak di-commit), lalu build deviceDevDebug.
4. Login normal dengan akun peserta uji; jalankan enrollment, approval oleh admin dan presensi.

Fixture sintetis membuktikan paritas numerik saja, bukan tingkat salah-terima/salah-tolak pada wajah nyata.


## Daftar path working tree

Daftar ini juga mencakup perubahan yang sudah ada sebelum sesi implementasi. Alasan perubahan integrasi dikelompokkan pada tabel di atas. Berkas yang dihapus tetap muncul di daftar Git.

- `app/build.gradle.kts`
- `app/src/androidTest/assets/face-parity/fixtures.json`
- `app/src/androidTest/assets/face-parity/inputs/pipeline_320x240.rgb`
- `app/src/androidTest/assets/face-parity/inputs/recog_120x150_pad.rgb`
- `app/src/androidTest/assets/face-parity/inputs/recog_150_a.rgb`
- `app/src/androidTest/assets/face-parity/inputs/recog_150_b.rgb`
- `app/src/androidTest/assets/face-parity/inputs/recog_150_c.rgb`
- `app/src/androidTest/java/id/sch/smanegeri1babatlmg/presensi/core/face/FaceParityInstrumentedTest.kt`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/assets/face/face_landmark_68.tflite`
- `app/src/main/assets/face/face_recognition.tflite`
- `app/src/main/assets/facenet.tflite`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/AppNavigation.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/PresensiApp.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/core/face/FaceAlignment.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/core/face/FaceApiDescriptorExtractor.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/core/face/FaceApiModels.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/core/face/FaceCaptureLogic.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/core/face/FaceVectors.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/core/face/ImageOps.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/core/location/LocationProviderImpl.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/core/network/ApiErrorParser.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/core/network/AuthInterceptor.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/core/network/NetworkModule.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/core/network/SafeLoggingInterceptor.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/core/network/api/AttendanceApi.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/core/network/api/AuthApi.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/core/network/api/FaceEnrollmentApi.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/core/network/api/WorkcodeApi.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/core/network/dto/AttendanceDtos.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/core/network/dto/AuthDtos.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/core/network/dto/MeStateDtos.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/core/network/dto/WorkcodeDtos.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/core/security/AuthTokenProvider.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/core/ui/LocationPermissionDialog.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/attendance/AttendanceModule.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/attendance/AttendanceOutcome.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/attendance/AttendanceRepository.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/attendance/FaceCaptureModels.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/attendance/FaceNetHelper.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/attendance/FaceRecognitionScreen.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/auth/AuthRepository.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/dashboard/AttendanceState.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/dashboard/AttendanceStateRepository.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/dashboard/DashboardScreen.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/dashboard/DashboardViewModel.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/dashboard/FcmRegistrationRepository.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/dashboard/RefreshPolicy.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/dashboard/WorkcodeDomainModel.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/dashboard/WorkcodeFirebaseMessagingService.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/dashboard/WorkcodeModule.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/dashboard/WorkcodeRefreshWorker.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/dashboard/WorkcodeRepository.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/dashboard/WorkcodeResult.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/dashboard/WorkcodeUpdateSignal.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/enrollment/FaceEnrollmentRepository.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/enrollment/FaceEnrollmentScreen.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/enrollment/FaceEnrollmentViewModel.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/profile/ProfilePhotoCameraScreen.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/profile/ProfileRepository.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/profile/ProfileScreen.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/profile/ProfileViewModel.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/sync/AppVisibilityTracker.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/sync/StateRefreshWorker.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/sync/SyncCoordinator.kt`
- `app/src/main/java/id/sch/smanegeri1babatlmg/presensi/feature/sync/SyncModule.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/core/face/FaceAlignmentTest.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/core/face/FaceCaptureLogicTest.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/core/face/ImageOpsTest.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/core/face/ParityFixtures.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/core/network/ApiErrorParserTest.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/core/network/AuthInterceptorTest.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/core/network/SafeLoggingInterceptorTest.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/core/network/WorkcodeApiEndpointTest.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/feature/attendance/AttendanceRepositoryTest.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/feature/auth/AuthRepositoryTest.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/feature/auth/DashboardViewModelTest.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/feature/auth/FakeAuthApi.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/feature/dashboard/AttendanceStateRepositoryTest.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/feature/dashboard/AttendanceTimeWindowTest.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/feature/dashboard/AttendanceUiContractTest.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/feature/dashboard/DashboardViewModelWorkcodeTest.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/feature/dashboard/FakeDashboardDependencies.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/feature/dashboard/FakeWorkcodeApi.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/feature/dashboard/ServerControlledAttendanceTest.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/feature/dashboard/WorkcodeRepositoryTest.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/feature/enrollment/FaceEnrollmentRepositoryTest.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/feature/profile/ProfileRepositoryTest.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/feature/profile/ProfileViewModelTest.kt`
- `app/src/test/java/id/sch/smanegeri1babatlmg/presensi/feature/sync/SyncCoordinatorTest.kt`
- `app/src/test/resources/face-parity/fixtures.json`
- `docs/android-face-integration.md`
