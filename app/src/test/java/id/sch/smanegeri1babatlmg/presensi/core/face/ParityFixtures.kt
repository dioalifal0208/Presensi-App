package id.sch.smanegeri1babatlmg.presensi.core.face

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.security.MessageDigest

/**
 * Pembaca `face-parity/fixtures.json` (salinan dari repo backend `docs/android/face-parity`).
 * Semua input sintetis (bukan wajah), jadi aman dipakai di test.
 */
object ParityFixtures {
    val root: JsonObject by lazy {
        val stream = requireNotNull(javaClass.classLoader?.getResourceAsStream("face-parity/fixtures.json")) {
            "face-parity/fixtures.json tidak ada di test resources"
        }
        Json.parseToJsonElement(stream.bufferedReader().use { it.readText() }).jsonObject
    }

    fun obj(e: JsonElement?, key: String): JsonObject = requireNotNull(e).jsonObject[key]!!.jsonObject
    fun arr(e: JsonElement?, key: String): JsonArray = requireNotNull(e).jsonObject[key]!!.jsonArray
    fun num(e: JsonElement?, key: String): Double = requireNotNull(e).jsonObject[key]!!.jsonPrimitive.double
    fun int(e: JsonElement?, key: String): Int = requireNotNull(e).jsonObject[key]!!.jsonPrimitive.int

    fun point(e: JsonElement): PointD = PointD(num(e, "x"), num(e, "y"))
    fun points(a: JsonArray): List<PointD> = a.map(::point)
    fun box(e: JsonElement): IntBox = IntBox(int(e, "x"), int(e, "y"), int(e, "width"), int(e, "height"))

    /** Bangkitkan ulang input sintetis sesuai README §4 (xorshift32 + gradien). */
    fun synthesize(generator: JsonObject): ByteArray {
        val width = int(generator, "width")
        val height = int(generator, "height")
        val gx = int(generator, "gx")
        val gy = int(generator, "gy")
        val mask = int(generator, "noiseMask")
        var state = int(generator, "seed")
        val out = ByteArray(width * height * 3)
        var i = 0
        for (y in 0 until height) {
            for (x in 0 until width) {
                for (c in 0 until 3) {
                    state = state xor (state shl 13)
                    state = state xor (state ushr 17)
                    state = state xor (state shl 5)
                    out[i++] = ((x * gx + y * gy + c * 85 + (state and mask)) and 255).toByte()
                }
            }
        }
        return out
    }

    fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
