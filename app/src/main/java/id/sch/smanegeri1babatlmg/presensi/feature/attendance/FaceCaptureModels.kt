package id.sch.smanegeri1babatlmg.presensi.feature.attendance

/**
 * Model wajah tunggal yang dipakai web dan Android: face-api.js 0.22.2 FaceRecognitionNet
 * (dlib ResNet-34), descriptor 128 dimensi. Server menolak descriptor dari model lain.
 */
const val FACE_MODEL_ID = "faceapi-resnet34-128"

/** Mode layar kamera wajah. */
sealed interface FaceCaptureMode {
    /**
     * Presensi: satu descriptor + foto JPEG dari frame yang sama (null bila encode gagal), lalu
     * [FaceRecognitionScreen] memanggil `onFaceDetected` sekali.
     */
    data object Attendance : FaceCaptureMode

    /** Pendaftaran wajah: [samples] descriptor dari frame berbeda + satu foto JPEG. */
    data class Enrollment(val samples: Int = 5) : FaceCaptureMode
}

/**
 * Hasil pendaftaran wajah. [descriptors] berisi vector mentah 128 float (belum L2, server yang
 * menormalisasi). [photoJpeg] adalah frame tegak tanpa cermin, JPEG kualitas 85, sisi terpanjang <= 640.
 * Data biometrik: jangan di-log.
 */
class FaceEnrollmentCapture(val descriptors: List<FloatArray>, val photoJpeg: ByteArray)
