package id.sch.smanegeri1babatlmg.presensi.core.face

import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImageOpsTest {

    /** Gambar 1 kanal disalin ke R, G+1, B+2 agar mudah dicek. */
    private fun image(width: Int, height: Int, values: List<Int>): RgbImage {
        require(values.size == width * height)
        val data = FloatArray(width * height * 3)
        values.forEachIndexed { i, v ->
            data[i * 3] = v.toFloat()
            data[i * 3 + 1] = v + 1f
            data[i * 3 + 2] = v + 2f
        }
        return RgbImage(width, height, data)
    }

    private fun red(img: RgbImage): List<Float> = List(img.width * img.height) { img.data[it * 3] }

    @Test
    fun `fromArgb mengambil RGB dan mengabaikan alpha`() {
        val img = RgbImage.fromArgb(intArrayOf(0x80112233.toInt(), 0xFFFFFFFF.toInt()), 2, 1)
        assertArrayEquals(floatArrayOf(0x11.toFloat(), 0x22.toFloat(), 0x33.toFloat(), 255f, 255f, 255f), img.data, 0f)
    }

    @Test
    fun `clipAtImageBorders meniru face-api termasuk floor`() {
        // Kotak di dalam gambar.
        assertEquals(IntBox(96, 40, 128, 150), ImageOps.clipAtImageBorders(96.0, 40.0, 128.0, 150.0, 320, 240))
        // x/y negatif: dijepit ke 0, lebar dipotong dari kanan asli.
        assertEquals(IntBox(0, 0, 40, 25), ImageOps.clipAtImageBorders(-10.0, -5.0, 50.0, 30.0, 320, 240))
        // Melewati tepi kanan/bawah.
        assertEquals(IntBox(300, 230, 20, 10), ImageOps.clipAtImageBorders(300.0, 230.0, 50.0, 50.0, 320, 240))
        // Pecahan dibulatkan ke bawah per komponen.
        assertEquals(IntBox(10, 20, 30, 40), ImageOps.clipAtImageBorders(10.7, 20.2, 30.9, 40.99, 320, 240))
    }

    @Test
    fun `cropClip mengembalikan null bila kotak kosong`() {
        val img = image(4, 4, List(16) { it })
        assertNull(ImageOps.cropClip(img, 10.0, 10.0, 5.0, 5.0))
        val (box, crop) = requireNotNull(ImageOps.cropClip(img, 1.0, 2.0, 10.0, 10.0))
        assertEquals(IntBox(1, 2, 3, 2), box)
        assertEquals(listOf(9f, 10f, 11f, 13f, 14f, 15f), red(crop))
    }

    @Test
    fun `padToSquare pad akhir dibulatkan ke atas, gambar di tengah`() {
        // Lebar 2, tinggi 5: d = 3, akhir = round(1.5) = 2, awal = 1.
        val tall = ImageOps.padToSquare(image(2, 5, List(10) { it + 1 }))
        assertEquals(5, tall.width)
        assertEquals(5, tall.height)
        assertEquals(
            listOf(
                0f, 1f, 2f, 0f, 0f,
                0f, 3f, 4f, 0f, 0f,
                0f, 5f, 6f, 0f, 0f,
                0f, 7f, 8f, 0f, 0f,
                0f, 9f, 10f, 0f, 0f,
            ),
            red(tall),
        )
        // Pad bernilai 0 di semua kanal (bukan hanya R).
        assertEquals(0f, tall.data[1], 0f)
        assertEquals(0f, tall.data[2], 0f)

        // Lebar 3, tinggi 2: d = 1, akhir (bawah) = round(0.5) = 1, awal = 0.
        val wide = ImageOps.padToSquare(image(3, 2, listOf(1, 2, 3, 4, 5, 6)))
        assertEquals(listOf(1f, 2f, 3f, 4f, 5f, 6f, 0f, 0f, 0f), red(wide))

        // Lebar 1, tinggi 5: d = 4, akhir = 2, awal = 2.
        val even = ImageOps.padToSquare(image(1, 5, List(5) { 9 }))
        assertEquals(listOf(0f, 0f, 9f, 0f, 0f), red(even).subList(0, 5))
    }

    @Test
    fun `padToSquare persegi tidak diubah`() {
        val img = image(2, 2, listOf(1, 2, 3, 4))
        assertEquals(img, ImageOps.padToSquare(img))
    }

    @Test
    fun `resizeBilinear tanpa alignCorners dan tanpa half pixel`() {
        // Upscale 2 -> 4: src = dst * 0.5, indeks atas dijepit ke tepi.
        val up = ImageOps.resizeBilinear(image(2, 1, listOf(0, 10)), 1, 4)
        assertEquals(listOf(0f, 5f, 10f, 10f), red(up))

        // Downscale 4 -> 2: src = dst * 2 (tepat di piksel, tanpa rata-rata).
        val down = ImageOps.resizeBilinear(image(4, 1, listOf(1, 2, 3, 4)), 1, 2)
        assertEquals(listOf(1f, 3f), red(down))

        // 2D 2x2 -> 3x3: rasio 2/3.
        val src = image(2, 2, listOf(0, 30, 60, 90))
        val out = ImageOps.resizeBilinear(src, 3, 3)
        val r = red(out)
        // Baris 0: kolom 0 -> 0, kolom 1 -> src 0.666.. -> 20, kolom 2 -> src 1.333.. (floor 1, ceil 1) -> 30.
        assertEquals(0f, r[0], 1e-4f)
        assertEquals(20f, r[1], 1e-4f)
        assertEquals(30f, r[2], 1e-4f)
        // Baris 1: src row 0.666..: kolom 0 -> 40, kolom 1 -> 60, kolom 2 -> 70.
        assertEquals(40f, r[3], 1e-4f)
        assertEquals(60f, r[4], 1e-4f)
        assertEquals(70f, r[5], 1e-4f)
        // Baris 2 = baris bawah sumber.
        assertEquals(60f, r[6], 1e-4f)
        assertEquals(80f, r[7], 1e-4f)
        assertEquals(90f, r[8], 1e-4f)
        // Kanal lain ikut diinterpolasi.
        assertEquals(61f, out.data[4 * 3 + 1], 1e-4f)
    }

    @Test
    fun `toNetInput pad lalu resize, tidak resize bila sudah ukuran model`() {
        val square = image(3, 3, List(9) { it })
        assertEquals(square, ImageOps.toNetInput(square, 3))
        val padded = ImageOps.toNetInput(image(1, 2, listOf(5, 7)), 2)
        // 1x2 -> pad (awal 0, akhir 1) -> 2x2 persis.
        assertEquals(listOf(5f, 0f, 7f, 0f), red(padded))
        val resized = ImageOps.toNetInput(image(2, 1, listOf(10, 20)), 4)
        assertEquals(4, resized.width)
        assertEquals(4, resized.height)
    }

    @Test
    fun `input sintetis fixture dibangkitkan ulang identik`() {
        val recognition = ParityFixtures.arr(ParityFixtures.root, "recognition")
        val inputs = recognition.map { it.jsonObject["input"]!!.jsonObject } +
            ParityFixtures.obj(ParityFixtures.root, "pipeline")["image"]!!.jsonObject
        for (input in inputs) {
            val generator = ParityFixtures.obj(input, "generator")
            val bytes = ParityFixtures.synthesize(generator)
            assertEquals(input["file"].toString(), input["sha256"]!!.toString().trim('"'), ParityFixtures.sha256(bytes))
        }
    }

    @Test
    fun `crop recog_120x150 dipad dan diresize ke 150`() {
        val fx = ParityFixtures.arr(ParityFixtures.root, "recognition").first {
            it.jsonObject["name"].toString().trim('"') == "recog_120x150_pad"
        }
        val input = ParityFixtures.obj(fx, "input")
        val img = RgbImage.fromRgbBytes(ParityFixtures.synthesize(ParityFixtures.obj(input, "generator")), 120, 150)
        val net = ImageOps.toNetInput(img, 150)
        assertEquals(150, net.width)
        assertEquals(150, net.height)
        // d = 30 -> pad kiri 15, kanan 15; kolom 0..14 nol, kolom 15 = piksel asli kolom 0.
        for (y in 0 until 150) {
            for (x in 0 until 15) assertEquals(0f, net.data[(y * 150 + x) * 3], 0f)
            assertEquals(img.data[(y * 120) * 3], net.data[(y * 150 + 15) * 3], 0f)
            for (x in 135 until 150) assertEquals(0f, net.data[(y * 150 + x) * 3 + 2], 0f)
        }
    }
}
