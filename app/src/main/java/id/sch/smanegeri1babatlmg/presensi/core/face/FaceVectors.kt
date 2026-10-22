package id.sch.smanegeri1babatlmg.presensi.core.face

import kotlin.math.sqrt

/** Utilitas vektor descriptor. Aturan cocok/tidak tetap diputuskan server. */
object FaceVectors {
    /** Sama dengan server `FaceDescriptor::MAX_ENROLLMENT_SPREAD` (jarak vector mentah ke rata-rata). */
    const val MAX_ENROLLMENT_SPREAD = 0.55

    /**
     * Batas konsistensi sampel presensi (jarak vector mentah ke rata-rata). Lebih ketat dari pendaftaran
     * karena sampel diambil beruntun dari wajah yang sama dalam posisi yang sama.
     */
    const val MAX_ATTENDANCE_SPREAD = 0.40

    fun euclidean(a: FloatArray, b: FloatArray): Double {
        require(a.size == b.size) { "Dimensi vector berbeda" }
        var sum = 0.0
        for (i in a.indices) {
            val d = a[i].toDouble() - b[i].toDouble()
            sum += d * d
        }
        return sqrt(sum)
    }

    fun l2Normalized(v: FloatArray): FloatArray {
        var sum = 0.0
        for (x in v) sum += x.toDouble() * x
        val norm = sqrt(sum)
        return if (norm > 0) FloatArray(v.size) { (v[it] / norm).toFloat() } else v.copyOf()
    }

    fun mean(vectors: List<FloatArray>): DoubleArray {
        require(vectors.isNotEmpty()) { "Daftar vector kosong" }
        val dim = vectors[0].size
        val out = DoubleArray(dim)
        for (v in vectors) {
            require(v.size == dim) { "Dimensi vector berbeda" }
            for (i in 0 until dim) out[i] += v[i].toDouble() / vectors.size
        }
        return out
    }

    /** Jarak tiap vector (mentah) ke rata-rata seluruh vector, urutan sama dengan input. */
    fun distancesToMean(vectors: List<FloatArray>): DoubleArray {
        val m = mean(vectors)
        return DoubleArray(vectors.size) { idx ->
            val v = vectors[idx]
            var sum = 0.0
            for (i in v.indices) {
                val d = v[i] - m[i]
                sum += d * d
            }
            sqrt(sum)
        }
    }

    /** Jarak terjauh ke rata-rata; sama dengan `FaceDescriptor::spread` di server. */
    fun spread(vectors: List<FloatArray>): Double = distancesToMean(vectors).maxOrNull() ?: 0.0

    fun isConsistentEnrollment(vectors: List<FloatArray>): Boolean = spread(vectors) <= MAX_ENROLLMENT_SPREAD
}
