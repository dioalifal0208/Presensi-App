package id.sch.smanegeri1babatlmg.presensi.core.face

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Gambar RGB float (HWC, baris dari atas, nilai 0..255) tanpa ketergantungan Android,
 * supaya seluruh preprocessing bisa diuji di JVM.
 */
class RgbImage(val width: Int, val height: Int, val data: FloatArray) {
    init {
        require(width >= 0 && height >= 0) { "Ukuran gambar tidak valid: ${width}x$height" }
        require(data.size == width * height * 3) { "Panjang data ${data.size} != ${width}x${height}x3" }
    }

    companion object {
        /** Dari piksel ARGB (format `Bitmap.getPixels`). Alpha diabaikan. */
        fun fromArgb(pixels: IntArray, width: Int, height: Int): RgbImage {
            require(pixels.size == width * height) { "Jumlah piksel tidak sesuai ukuran" }
            val out = FloatArray(width * height * 3)
            var o = 0
            for (p in pixels) {
                out[o++] = ((p shr 16) and 0xFF).toFloat()
                out[o++] = ((p shr 8) and 0xFF).toFloat()
                out[o++] = (p and 0xFF).toFloat()
            }
            return RgbImage(width, height, out)
        }

        /** Dari RGB uint8 HWC mentah (format `inputs/` *.rgb di paket paritas). */
        fun fromRgbBytes(bytes: ByteArray, width: Int, height: Int): RgbImage {
            require(bytes.size == width * height * 3) { "Jumlah byte tidak sesuai ukuran" }
            return RgbImage(width, height, FloatArray(bytes.size) { (bytes[it].toInt() and 0xFF).toFloat() })
        }
    }
}

/** Kotak bilangan bulat (x, y, lebar, tinggi), origin kiri-atas. */
data class IntBox(val x: Int, val y: Int, val width: Int, val height: Int) {
    val right: Int get() = x + width
    val bottom: Int get() = y + height
    val isEmpty: Boolean get() = width <= 0 || height <= 0
}

/**
 * Operasi gambar yang meniru jalur tensor face-api.js 0.22.2 / tfjs-core 1.7.0 (backend CPU)
 * sampai detail pembulatan. Acuan: `Box.clipAtImageBorders`, `ops/padToSquare`,
 * `NetInput.toBatchTensor`, `MathBackendCPU.resizeBilinear`.
 */
object ImageOps {

    /**
     * `Box.clipAtImageBorders`: x/y dijepit ke >= 0, lebar/tinggi dipotong di tepi kanan/bawah,
     * lalu keempat nilai dibulatkan ke bawah.
     */
    fun clipAtImageBorders(x: Double, y: Double, width: Double, height: Double, imageWidth: Int, imageHeight: Int): IntBox {
        val clippedX = max(x, 0.0)
        val clippedY = max(y, 0.0)
        val newWidth = (x + width) - clippedX
        val newHeight = (y + height) - clippedY
        val clippedWidth = min(newWidth, imageWidth - clippedX)
        val clippedHeight = min(newHeight, imageHeight - clippedY)
        return IntBox(
            floor(clippedX).toInt(),
            floor(clippedY).toInt(),
            floor(clippedWidth).toInt(),
            floor(clippedHeight).toInt(),
        )
    }

    /** Potong kotak yang sudah berada di dalam gambar (`tf.slice3d`). */
    fun crop(image: RgbImage, box: IntBox): RgbImage {
        require(!box.isEmpty) { "Kotak crop kosong: $box" }
        require(box.x >= 0 && box.y >= 0 && box.right <= image.width && box.bottom <= image.height) {
            "Kotak crop $box di luar gambar ${image.width}x${image.height}"
        }
        val out = FloatArray(box.width * box.height * 3)
        val rowLen = box.width * 3
        for (r in 0 until box.height) {
            System.arraycopy(image.data, ((box.y + r) * image.width + box.x) * 3, out, r * rowLen, rowLen)
        }
        return RgbImage(box.width, box.height, out)
    }

    /** `clipAtImageBorders` lalu crop. Mengembalikan null bila kotak kosong setelah dipotong. */
    fun cropClip(image: RgbImage, x: Double, y: Double, width: Double, height: Double): Pair<IntBox, RgbImage>? {
        val box = clipAtImageBorders(x, y, width, height, image.width, image.height)
        if (box.isEmpty) return null
        return box to crop(image, box)
    }

    /**
     * `padToSquare(img, isCenterImage = true)`: sisi pendek ditambah piksel 0, gambar di tengah.
     * Pad akhir (kanan/bawah) = Math.round(d * 0.5), pad awal = d - akhir.
     */
    fun padToSquare(image: RgbImage): RgbImage {
        val w = image.width
        val h = image.height
        if (w == h) return image
        val diff = abs(h - w)
        val endPad = jsRound(diff * 0.5)
        val startPad = diff - endPad
        val size = max(w, h)
        val out = FloatArray(size * size * 3)
        val offX = if (h > w) startPad else 0
        val offY = if (h > w) 0 else startPad
        val rowLen = w * 3
        for (r in 0 until h) {
            System.arraycopy(image.data, r * rowLen, out, ((r + offY) * size + offX) * 3, rowLen)
        }
        return RgbImage(size, size, out)
    }

    /**
     * `tf.image.resizeBilinear(alignCorners = false)` tfjs-core 1.7.0 CPU, tanpa half-pixel centers:
     * src = dst * (in / out), floor, interpolasi linear, indeks atas dijepit ke tepi.
     * Aritmetika double, hasil disimpan float32 (sama seperti Float32Array di JS).
     */
    fun resizeBilinear(image: RgbImage, newHeight: Int, newWidth: Int): RgbImage {
        val oldH = image.height
        val oldW = image.width
        val src = image.data
        val out = FloatArray(newHeight * newWidth * 3)
        val rowRatio = oldH.toDouble() / newHeight.toDouble()
        val colRatio = oldW.toDouble() / newWidth.toDouble()
        var o = 0
        for (r in 0 until newHeight) {
            val srcRow = rowRatio * r
            val rowFloor = floor(srcRow).toInt()
            val rowFrac = srcRow - rowFloor
            val rowCeil = min(oldH - 1, ceil(srcRow).toInt())
            val topOff = rowFloor * oldW * 3
            val botOff = rowCeil * oldW * 3
            for (c in 0 until newWidth) {
                val srcCol = colRatio * c
                val colFloor = floor(srcCol).toInt()
                val colFrac = srcCol - colFloor
                val colCeil = min(oldW - 1, ceil(srcCol).toInt())
                val tl = topOff + colFloor * 3
                val tr = topOff + colCeil * 3
                val bl = botOff + colFloor * 3
                val br = botOff + colCeil * 3
                for (d in 0 until 3) {
                    val topLeft = src[tl + d].toDouble()
                    val topRight = src[tr + d].toDouble()
                    val bottomLeft = src[bl + d].toDouble()
                    val bottomRight = src[br + d].toDouble()
                    val top = topLeft + (topRight - topLeft) * colFrac
                    val bottom = bottomLeft + (bottomRight - bottomLeft) * colFrac
                    out[o++] = (top + (bottom - top) * rowFrac).toFloat()
                }
            }
        }
        return RgbImage(newWidth, newHeight, out)
    }

    /** `NetInput.toBatchTensor(size, true)`: pad ke persegi, lalu resize bila belum `size`. */
    fun toNetInput(image: RgbImage, size: Int): RgbImage {
        val square = padToSquare(image)
        return if (square.width == size && square.height == size) square else resizeBilinear(square, size, size)
    }

    /** Math.round JS untuk bilangan non-negatif: .5 dibulatkan ke atas. */
    internal fun jsRound(value: Double): Int = floor(value + 0.5).toInt()
}
