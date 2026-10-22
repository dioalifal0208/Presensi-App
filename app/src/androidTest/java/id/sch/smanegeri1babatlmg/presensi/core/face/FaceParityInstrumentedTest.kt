package id.sch.smanegeri1babatlmg.presensi.core.face

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/** Official synthetic fixtures only; never loads participant photographs or stored descriptors. */
@RunWith(AndroidJUnit4::class)
class FaceParityInstrumentedTest {
    @Test fun cpuModelsMatchOfficialFixtures() {
        val executor = Executors.newSingleThreadExecutor()
        try {
            executor.submit {
                val instrumentation = InstrumentationRegistry.getInstrumentation()
                val assets = instrumentation.context.assets
                val target = instrumentation.targetContext
                fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
                val fixtureBytes = assets.open("face-parity/fixtures.json").use { it.readBytes() }
                assertEquals("74a0ddaa4c32a106e359cb148bfb3e7a4ae3d57719e9a719b65051773d7cf879", hash(fixtureBytes))
                val hashes = mapOf(
                    FaceApiModels.LANDMARK_ASSET to "7661b4fd200a26204bc002b66ae592a9f6183bd1a0c593fefe99c0a845f9d7fe",
                    FaceApiModels.RECOGNITION_ASSET to "af9b49c0a4d31e71a605b3d749bd420170dee85f43b49731e6444cf04c66b512"
                )
                hashes.forEach { (path, expected) ->
                    assertEquals("Asset checksum", expected, target.assets.open(path).use { hash(it.readBytes()) })
                }
                val root = Json.parseToJsonElement(fixtureBytes.decodeToString()).jsonObject
                fun vector(e: JsonElement) = e.jsonArray.map { it.jsonPrimitive.float }.toFloatArray()
                fun number(e: JsonElement, key: String) = e.jsonObject.getValue(key).jsonPrimitive.double
                fun image(e: JsonElement): RgbImage {
                    val o = e.jsonObject
                    val bytes = assets.open("face-parity/" + o.getValue("file").jsonPrimitive.content).use { it.readBytes() }
                    assertEquals(o.getValue("sha256").jsonPrimitive.content, hash(bytes))
                    return RgbImage.fromRgbBytes(bytes, o.getValue("width").jsonPrimitive.int, o.getValue("height").jsonPrimitive.int)
                }
                FaceApiModels(target, numThreads = 1, useXnnpack = false).use { models ->
                    for (case in root.getValue("recognition").jsonArray) {
                        val o = case.jsonObject
                        val actual = models.descriptor(ImageOps.toNetInput(image(o.getValue("input")), 150).data)
                        val expected = vector(o.getValue("descriptor_raw"))
                        assertEquals(128, actual.size)
                        assertTrue("Descriptor element tolerance", actual.indices.all { abs(actual[it] - expected[it]) <= 1e-3f })
                        assertTrue("Descriptor L2 tolerance", FaceVectors.euclidean(actual, expected) <= 5e-3)
                    }
                    val p = root.getValue("pipeline").jsonObject
                    val box = p.getValue("detection_box")
                    val result = requireNotNull(FaceApiDescriptorExtractor(models).extract(image(p.getValue("image")),
                        number(box, "x"), number(box, "y"), number(box, "width"), number(box, "height")))
                    p.getValue("landmarks_image_px").jsonArray.forEachIndexed { i, expected ->
                        assertTrue("Landmark X tolerance", abs(result.landmarks[i].x - number(expected, "x")) <= .5)
                        assertTrue("Landmark Y tolerance", abs(result.landmarks[i].y - number(expected, "y")) <= .5)
                    }
                    val rect = p.getValue("aligned_rect")
                    assertEquals(IntBox(number(rect, "x").toInt(), number(rect, "y").toInt(),
                        number(rect, "width").toInt(), number(rect, "height").toInt()), result.alignedRect)
                    assertTrue("Pipeline descriptor tolerance", FaceVectors.euclidean(result.descriptor, vector(p.getValue("descriptor_raw"))) <= 1e-2)
                }
            }.get(120, TimeUnit.SECONDS)
        } finally { executor.shutdownNow() }
    }
}
