package id.sch.smanegeri1babatlmg.presensi.core.face

import id.sch.smanegeri1babatlmg.presensi.core.face.ParityFixtures.arr
import id.sch.smanegeri1babatlmg.presensi.core.face.ParityFixtures.box
import id.sch.smanegeri1babatlmg.presensi.core.face.ParityFixtures.int
import id.sch.smanegeri1babatlmg.presensi.core.face.ParityFixtures.obj
import id.sch.smanegeri1babatlmg.presensi.core.face.ParityFixtures.point
import id.sch.smanegeri1babatlmg.presensi.core.face.ParityFixtures.points
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max

class FaceAlignmentTest {

    private val pipeline: JsonObject get() = obj(ParityFixtures.root, "pipeline")

    /**
     * Output mentah model landmark (relatif persegi 112) dibangun balik dari posisi relatif crop di
     * fixture: raw = (rel * lebarSkala + pad) / 112. Dipakai untuk menguji postProcess tanpa model.
     */
    private fun rawLandmarkOutput(relative: List<PointD>, cropW: Int, cropH: Int): FloatArray {
        val scale = 112.0 / max(cropW, cropH)
        val sw = cropW * scale
        val sh = cropH * scale
        val padX = if (sw < sh) abs(sw - sh) / 2 else 0.0
        val padY = if (sh < sw) abs(sw - sh) / 2 else 0.0
        val out = FloatArray(136)
        relative.forEachIndexed { i, p ->
            out[2 * i] = ((p.x * sw + padX) / 112).toFloat()
            out[2 * i + 1] = ((p.y * sh + padY) / 112).toFloat()
        }
        return out
    }

    @Test
    fun `alignment_cases fixture menghasilkan kotak dlib yang sama`() {
        val cases = arr(ParityFixtures.root, "alignment_cases")
        assertTrue(cases.isNotEmpty())
        for (c in cases) {
            val image = obj(c, "image")
            val ref = AlignmentRefPoints(
                leftEye = point(obj(c, "left_eye_center")),
                rightEye = point(obj(c, "right_eye_center")),
                mouth = point(obj(c, "mouth_center")),
            )
            val rect = FaceAlignment.dlibRect(ref, int(image, "width"), int(image, "height"))
            assertEquals(box(obj(c, "expected_rect")), rect)
        }
    }

    @Test
    fun `kotak dlib dihitung sesuai rumus README`() {
        // L=(280,200) R=(360,200) M=(320,290): |M-L| = |M-R| = sqrt(40^2+90^2) = 98.488..
        // size = floor(98.488/0.45) = 218; c = (320, 230); x = floor(320-109) = 211; y = floor(230-93.74) = 136.
        val rect = FaceAlignment.dlibRect(
            AlignmentRefPoints(PointD(280.0, 200.0), PointD(360.0, 200.0), PointD(320.0, 290.0)), 640, 480,
        )
        assertEquals(IntBox(211, 136, 218, 218), rect)
    }

    @Test
    fun `kotak alignment dipotong di tepi gambar`() {
        // Kasus mepet kiri-atas: x,y dijepit ke 0; lebar tidak melebihi gambar setelah clip.
        val ref = AlignmentRefPoints(PointD(20.0, 30.0), PointD(70.0, 32.0), PointD(44.0, 90.0))
        assertEquals(IntBox(0, 0, 142, 142), FaceAlignment.dlibRect(ref, 480, 640))
        assertEquals(IntBox(0, 0, 100, 120), FaceAlignment.alignedCropBox(ref, 100, 120))
    }

    @Test
    fun `refPoints dari landmark pipeline sama dengan fixture`() {
        val landmarks = points(arr(pipeline, "landmarks_image_px"))
        val ref = FaceAlignment.refPoints(landmarks)
        val expected = obj(pipeline, "alignment_ref_points")
        assertPoint(point(obj(expected, "left_eye_center")), ref.leftEye, 1e-4)
        assertPoint(point(obj(expected, "right_eye_center")), ref.rightEye, 1e-4)
        assertPoint(point(obj(expected, "mouth_center")), ref.mouth, 1e-4)
        val image = obj(pipeline, "image")
        assertEquals(
            box(obj(pipeline, "aligned_rect")),
            FaceAlignment.alignedCropBox(ref, int(image, "width"), int(image, "height")),
        )
    }

    @Test
    fun `postProcess landmark mengembalikan posisi relatif dan piksel fixture`() {
        val det = box(obj(pipeline, "detection_box"))
        val relative = points(arr(pipeline, "landmarks_relative_to_crop"))
        val raw = rawLandmarkOutput(relative, det.width, det.height)

        val processed = FaceAlignment.postProcessRelative(raw, det.width, det.height)
        processed.zip(relative).forEach { (a, e) -> assertPoint(e, a, 1e-5) }

        val px = FaceAlignment.toImagePixels(processed, det.width, det.height, det.x.toDouble(), det.y.toDouble())
        val expectedPx = points(arr(pipeline, "landmarks_image_px"))
        px.zip(expectedPx).forEach { (a, e) -> assertPoint(e, a, 1e-3) }
    }

    @Test
    fun `pipeline extractor dengan jaringan palsu memakai kotak dan crop yang benar`() {
        val image = obj(pipeline, "image")
        val w = int(image, "width")
        val h = int(image, "height")
        val rgb = RgbImage.fromRgbBytes(ParityFixtures.synthesize(obj(image, "generator")), w, h)
        val det = box(obj(pipeline, "detection_box"))
        val raw = rawLandmarkOutput(points(arr(pipeline, "landmarks_relative_to_crop")), det.width, det.height)

        var landmarkInputSize = 0
        var recognitionInputSize = 0
        val nets = object : FaceApiNets {
            override fun landmarks(input112: FloatArray): FloatArray {
                landmarkInputSize = input112.size
                return raw
            }

            override fun descriptor(input150: FloatArray): FloatArray {
                recognitionInputSize = input150.size
                return FloatArray(128) { it / 128f }
            }
        }
        val result = requireNotNull(
            FaceApiDescriptorExtractor(nets).extract(rgb, det.x.toDouble(), det.y.toDouble(), det.width.toDouble(), det.height.toDouble())
        )
        assertEquals(112 * 112 * 3, landmarkInputSize)
        assertEquals(150 * 150 * 3, recognitionInputSize)
        assertEquals(det, result.detectionCrop)
        assertEquals(box(obj(pipeline, "aligned_rect")), result.alignedRect)
        result.landmarks.zip(points(arr(pipeline, "landmarks_image_px"))).forEach { (a, e) -> assertPoint(e, a, 1e-3) }
        assertEquals(128, result.descriptor.size)
    }

    private fun assertPoint(expected: PointD, actual: PointD, tol: Double) {
        assertEquals(expected.x, actual.x, tol)
        assertEquals(expected.y, actual.y, tol)
    }
}
