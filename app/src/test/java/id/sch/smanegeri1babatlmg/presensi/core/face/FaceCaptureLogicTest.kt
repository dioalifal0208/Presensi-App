package id.sch.smanegeri1babatlmg.presensi.core.face

import id.sch.smanegeri1babatlmg.presensi.core.face.ParityFixtures.arr
import id.sch.smanegeri1babatlmg.presensi.core.face.ParityFixtures.num
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.float
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FaceCaptureLogicTest {

    private val W = 480
    private val H = 640
    private fun face(box: IntBox = IntBox(140, 200, 200, 240), y: Float = 0f, z: Float = 0f, l: Float? = 0.9f, r: Float? = 0.9f) =
        FaceObservation(box, y, z, l, r)

    @Test
    fun `quality gate menerima wajah lurus di tengah`() {
        assertEquals(FaceQuality.OK, FaceQualityGate.evaluate(listOf(face()), W, H))
        assertEquals(FaceQuality.EYES_CLOSED, FaceQualityGate.evaluate(listOf(face(l = null, r = null)), W, H))
    }

    @Test
    fun `quality gate menolak kondisi buruk`() {
        assertEquals(FaceQuality.NO_FACE, FaceQualityGate.evaluate(emptyList(), W, H))
        assertEquals(FaceQuality.MULTIPLE_FACES, FaceQualityGate.evaluate(listOf(face(), face()), W, H))
        assertEquals(FaceQuality.OUT_OF_FRAME, FaceQualityGate.evaluate(listOf(face(IntBox(-5, 200, 200, 240))), W, H))
        assertEquals(FaceQuality.OUT_OF_FRAME, FaceQualityGate.evaluate(listOf(face(IntBox(300, 200, 200, 240))), W, H))
        assertEquals(FaceQuality.NOT_CENTERED, FaceQualityGate.evaluate(listOf(face(IntBox(0, 0, 150, 150))), W, H))
        assertEquals(FaceQuality.TOO_SMALL, FaceQualityGate.evaluate(listOf(face(IntBox(200, 280, 80, 80))), W, H))
        assertEquals(FaceQuality.HEAD_TURNED, FaceQualityGate.evaluate(listOf(face(y = 12.5f)), W, H))
        assertEquals(FaceQuality.HEAD_TILTED, FaceQualityGate.evaluate(listOf(face(z = -13f)), W, H))
        assertEquals(FaceQuality.EYES_CLOSED, FaceQualityGate.evaluate(listOf(face(l = 0.1f)), W, H))
    }

    @Test
    fun `stabilitas butuh tiga frame berturut-turut yang berdekatan`() {
        val t = FaceStabilityTracker()
        val b = IntBox(140, 200, 200, 240)
        assertFalse(t.update(b))
        assertFalse(t.update(b.copy(x = 145)))
        assertTrue(t.update(b.copy(x = 148)))
        // Lompatan besar mengulang hitungan.
        assertFalse(t.update(b.copy(x = 260)))
        t.reset()
        assertFalse(t.update(b))
    }

    private fun vec(seed: Float) = FloatArray(128) { seed }

    @Test
    fun `spread sama dengan FaceDescriptor spread di server`() {
        // Dua vector, selisih 0.1 di 128 elemen: jarak ke rata-rata = 0.05 * sqrt(128).
        val spread = FaceVectors.spread(listOf(vec(0f), vec(0.1f)))
        assertEquals(0.05 * Math.sqrt(128.0), spread, 1e-6)
        assertTrue(FaceVectors.isConsistentEnrollment(listOf(vec(0f), vec(0.05f), vec(0.02f))))
        assertFalse(FaceVectors.isConsistentEnrollment(listOf(vec(0f), vec(0.2f))))
    }

    @Test
    fun `jarak fixture sama dengan generator web`() {
        val recognition = arr(ParityFixtures.root, "recognition").associate { r ->
            r.jsonObject["name"]!!.jsonPrimitive.content to
                r.jsonObject["descriptor_raw"]!!.jsonArray.map { it.jsonPrimitive.float }.toFloatArray()
        }
        for (d in arr(ParityFixtures.root, "distances")) {
            val a = recognition.getValue(d.jsonObject["a"]!!.jsonPrimitive.content)
            val b = recognition.getValue(d.jsonObject["b"]!!.jsonPrimitive.content)
            assertEquals(num(d, "euclidean_raw"), FaceVectors.euclidean(a, b), 1e-5)
            assertEquals(num(d, "euclidean_l2"), FaceVectors.euclidean(FaceVectors.l2Normalized(a), FaceVectors.l2Normalized(b)), 1e-5)
        }
    }

    @Test
    fun `enrollment mengumpulkan sampel berjarak minimal 300ms`() {
        val c = EnrollmentCollector(3)
        assertTrue(c.canAccept(0))
        assertEquals(EnrollmentCollector.Outcome.Accepted(1, 3), c.add(vec(0f), 0))
        assertFalse(c.canAccept(299))
        assertTrue(c.canAccept(300))
        assertEquals(EnrollmentCollector.Outcome.Accepted(2, 3), c.add(vec(0.01f), 300))
        val done = c.add(vec(0.02f), 600)
        assertTrue(done is EnrollmentCollector.Outcome.Complete)
        assertEquals(3, (done as EnrollmentCollector.Outcome.Complete).descriptors.size)
    }

    @Test
    fun `enrollment membuang sampel tidak konsisten lalu mengulang bila terlalu sering`() {
        val c = EnrollmentCollector(3)
        c.add(vec(0f), 0)
        c.add(vec(0f), 300)
        // Sampel ketiga sangat jauh: dibuang, tinggal 2.
        assertEquals(EnrollmentCollector.Outcome.Discarded(2, 3), c.add(vec(1f), 600))
        assertEquals(2, c.collected)
        assertTrue(c.add(vec(0.01f), 900) is EnrollmentCollector.Outcome.Complete)

        val bad = EnrollmentCollector(3)
        bad.add(vec(0f), 0)
        bad.add(vec(0f), 300)
        var last: EnrollmentCollector.Outcome? = null
        repeat(4) { i -> last = bad.add(vec(1f), 600L + i * 300) }
        assertEquals(EnrollmentCollector.Outcome.Restarted, last)
        assertEquals(0, bad.collected)
    }

    @Test
    fun `presensi memakai batas konsistensi lebih ketat dari pendaftaran`() {
        // Empat sampel identik + satu menyimpang: jarak ke rata-rata ~0.45 (lolos 0.55, gagal 0.40).
        fun collect(c: EnrollmentCollector): EnrollmentCollector.Outcome {
            var t = 0L
            repeat(4) { c.add(vec(0f), t); t += 300 }
            return c.add(vec(0.05f), t)
        }
        assertTrue(collect(EnrollmentCollector(5)) is EnrollmentCollector.Outcome.Complete)
        assertEquals(
            EnrollmentCollector.Outcome.Discarded(4, 5),
            collect(EnrollmentCollector(5, maxSpread = FaceVectors.MAX_ATTENDANCE_SPREAD))
        )
    }

    @Test
    fun `target sampel dijepit ke batas server 3 sampai 10`() {
        assertEquals(3, EnrollmentCollector(1).target)
        assertEquals(10, EnrollmentCollector(50).target)
        assertEquals(5, EnrollmentCollector(5).target)
    }
}
