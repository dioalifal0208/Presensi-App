package id.sch.smanegeri1babatlmg.presensi.core.face

import kotlin.math.abs
import kotlin.math.max

/** Hasil satu deteksi wajah (dari ML Kit) dalam koordinat frame tegak. */
data class FaceObservation(
    val box: IntBox,
    val eulerY: Float,
    val eulerZ: Float,
    val leftEyeOpen: Float? = null,
    val rightEyeOpen: Float? = null,
)

enum class FaceQuality(val message: String) {
    OK("Tahan posisi, wajah sedang dipindai..."),
    NO_FACE("Arahkan wajah ke kotak"),
    MULTIPLE_FACES("Pastikan hanya ada satu wajah di kamera"),
    OUT_OF_FRAME("Wajah terpotong, mundur sedikit"),
    NOT_CENTERED("Posisikan wajah di tengah kotak"),
    TOO_SMALL("Dekatkan wajah ke kamera"),
    HEAD_TURNED("Hadapkan wajah lurus ke kamera"),
    HEAD_TILTED("Tegakkan posisi kepala"),
    EYES_CLOSED("Buka mata Anda"),
    WARMING_UP("Menyiapkan kamera, arahkan wajah ke kotak"),
}

/** Syarat kualitas sebelum descriptor diambil. Sama untuk presensi dan pendaftaran. */
object FaceQualityGate {
    const val MAX_HEAD_ANGLE = 12f
    const val MIN_EYE_OPEN = 0.5f
    const val MIN_FACE_WIDTH_RATIO = 0.30f
    const val CENTER_MIN = 0.3f
    const val CENTER_MAX = 0.7f

    fun evaluate(faces: List<FaceObservation>, imageWidth: Int, imageHeight: Int): FaceQuality {
        if (faces.isEmpty()) return FaceQuality.NO_FACE
        if (faces.size > 1) return FaceQuality.MULTIPLE_FACES
        val face = faces[0]
        val b = face.box
        // Kotak harus utuh di dalam frame agar crop sama persis dengan jalur face-api.js.
        if (b.isEmpty || b.x < 0 || b.y < 0 || b.right > imageWidth || b.bottom > imageHeight) return FaceQuality.OUT_OF_FRAME
        val cx = b.x + b.width / 2f
        val cy = b.y + b.height / 2f
        if (cx < imageWidth * CENTER_MIN || cx > imageWidth * CENTER_MAX ||
            cy < imageHeight * CENTER_MIN || cy > imageHeight * CENTER_MAX
        ) return FaceQuality.NOT_CENTERED
        if (b.width < imageWidth * MIN_FACE_WIDTH_RATIO) return FaceQuality.TOO_SMALL
        if (!face.eulerY.isFinite() || abs(face.eulerY) > MAX_HEAD_ANGLE) return FaceQuality.HEAD_TURNED
        if (!face.eulerZ.isFinite() || abs(face.eulerZ) > MAX_HEAD_ANGLE) return FaceQuality.HEAD_TILTED
        val l = face.leftEyeOpen
        val r = face.rightEyeOpen
        if (l == null || r == null || !l.isFinite() || !r.isFinite() || l < MIN_EYE_OPEN || r < MIN_EYE_OPEN) return FaceQuality.EYES_CLOSED
        return FaceQuality.OK
    }
}

/** Wajah dianggap stabil bila [requiredFrames] frame berturut-turut nyaris tidak bergeser. */
class FaceStabilityTracker(
    private val requiredFrames: Int = 3,
    private val maxCenterShift: Float = 0.08f,
    private val maxSizeChange: Float = 0.15f,
) {
    private var last: IntBox? = null
    private var count = 0

    /** @return true bila sudah stabil. */
    fun update(box: IntBox): Boolean {
        val prev = last
        count = if (prev != null && isClose(prev, box)) count + 1 else 1
        last = box
        return count >= requiredFrames
    }

    fun reset() {
        last = null
        count = 0
    }

    private fun isClose(a: IntBox, b: IntBox): Boolean {
        val ref = max(a.width, 1).toFloat()
        val dx = abs((a.x + a.width / 2f) - (b.x + b.width / 2f))
        val dy = abs((a.y + a.height / 2f) - (b.y + b.height / 2f))
        val ds = abs(a.width - b.width) / ref
        return dx / ref <= maxCenterShift && dy / ref <= maxCenterShift && ds <= maxSizeChange
    }
}

/**
 * Pengumpul sampel wajah (pendaftaran dan presensi): sampel dari frame berbeda berjarak minimal [minIntervalMs],
 * lalu seluruh sampel harus konsisten (jarak ke rata-rata <= [FaceVectors.MAX_ENROLLMENT_SPREAD]).
 * Bila tidak konsisten, sampel terjauh dibuang; setelah terlalu sering, semua diulang.
 */
class EnrollmentCollector(
    target: Int,
    private val minIntervalMs: Long = 300,
    private val maxSpread: Double = FaceVectors.MAX_ENROLLMENT_SPREAD,
) {
    sealed interface Outcome {
        data class Accepted(val collected: Int, val target: Int) : Outcome
        class Complete(val descriptors: List<FloatArray>) : Outcome
        data class Discarded(val collected: Int, val target: Int) : Outcome
        data object Restarted : Outcome
    }

    /** Server menerima 3..10 sampel. */
    val target: Int = target.coerceIn(MIN_SAMPLES, MAX_SAMPLES)
    private val samples = mutableListOf<FloatArray>()
    private var lastAcceptedAt = Long.MIN_VALUE
    private var discards = 0

    val collected: Int get() = samples.size

    fun canAccept(nowMs: Long): Boolean =
        lastAcceptedAt == Long.MIN_VALUE || nowMs - lastAcceptedAt >= minIntervalMs

    fun add(descriptor: FloatArray, nowMs: Long): Outcome {
        require(descriptor.size == 128 && descriptor.all { it.isFinite() })
        require(canAccept(nowMs)) { "Sampel terlalu berdekatan" }
        samples += descriptor.copyOf()
        lastAcceptedAt = nowMs
        if (samples.size < target) return Outcome.Accepted(samples.size, target)

        val distances = FaceVectors.distancesToMean(samples)
        val worst = distances.indices.maxByOrNull { distances[it] } ?: 0
        if (distances[worst] <= maxSpread) return Outcome.Complete(samples.map { it.copyOf() })

        samples.removeAt(worst).fill(0f)
        discards++
        if (discards > target) {
            reset()
            return Outcome.Restarted
        }
        return Outcome.Discarded(samples.size, target)
    }

    fun reset() {
        samples.forEach { it.fill(0f) }
        samples.clear()
        discards = 0
        lastAcceptedAt = Long.MIN_VALUE
    }

    companion object {
        const val MIN_SAMPLES = 3
        const val MAX_SAMPLES = 10
    }
}
