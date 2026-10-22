package id.sch.smanegeri1babatlmg.presensi.core.face

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class PointD(val x: Double, val y: Double)

/** Titik acuan alignment: pusat mata kiri (36–41), mata kanan (42–47), mulut (48–67). */
data class AlignmentRefPoints(val leftEye: PointD, val rightEye: PointD, val mouth: PointD)

/**
 * Port `FaceLandmark68NetBase.postProcess`, `FaceLandmarks68.getRefPointsForAlignment` dan
 * `FaceLandmarks.alignDlib` (face-api.js 0.22.2).
 */
object FaceAlignment {
    const val LANDMARK_COUNT = 68
    const val LANDMARK_INPUT_SIZE = 112

    private const val REL_X = 0.5
    private const val REL_Y = 0.43
    private const val REL_SCALE = 0.45

    /**
     * Output model landmark (136 float, x/y berselang-seling, relatif terhadap persegi 112 yang
     * sudah dipad) -> posisi relatif terhadap crop (0..1). Dihitung float32 seperti tensor tfjs.
     */
    fun postProcessRelative(output: FloatArray, cropWidth: Int, cropHeight: Int, inputSize: Int = LANDMARK_INPUT_SIZE): List<PointD> {
        require(output.size == LANDMARK_COUNT * 2) { "Output landmark harus 136 nilai, dapat ${output.size}" }
        require(cropWidth > 0 && cropHeight > 0) { "Ukuran crop tidak valid" }
        val scale = inputSize.toDouble() / max(cropHeight, cropWidth).toDouble()
        val scaledW = cropWidth * scale
        val scaledH = cropHeight * scale
        val padX = if (scaledW < scaledH) abs(scaledW - scaledH) / 2 else 0.0
        val padY = if (scaledH < scaledW) abs(scaledW - scaledH) / 2 else 0.0
        val size = inputSize.toFloat()
        return List(LANDMARK_COUNT) { i ->
            val x = (output[2 * i] * size - padX.toFloat()) / scaledW.toFloat()
            val y = (output[2 * i + 1] * size - padY.toFloat()) / scaledH.toFloat()
            PointD(x.toDouble(), y.toDouble())
        }
    }

    /** Posisi relatif crop -> piksel gambar: `rel * (lebarCrop, tinggiCrop) + (box.x, box.y)`. */
    fun toImagePixels(relative: List<PointD>, cropWidth: Int, cropHeight: Int, shiftX: Double, shiftY: Double): List<PointD> =
        relative.map { PointD(it.x * cropWidth + shiftX, it.y * cropHeight + shiftY) }

    fun refPoints(landmarks: List<PointD>): AlignmentRefPoints {
        require(landmarks.size == LANDMARK_COUNT) { "Butuh 68 landmark, dapat ${landmarks.size}" }
        return AlignmentRefPoints(
            leftEye = center(landmarks.subList(36, 42)),
            rightEye = center(landmarks.subList(42, 48)),
            mouth = center(landmarks.subList(48, 68)),
        )
    }

    /**
     * `alignDlib` tanpa rotasi. Lebar/tinggi belum dipotong di tepi gambar (sama seperti face-api);
     * pemotongan dilakukan saat crop lewat [ImageOps.clipAtImageBorders].
     */
    fun dlibRect(ref: AlignmentRefPoints, imageWidth: Int, imageHeight: Int): IntBox {
        val distToMouth = { p: PointD -> magnitude(ref.mouth.x - p.x, ref.mouth.y - p.y) }
        val eyeToMouth = (distToMouth(ref.leftEye) + distToMouth(ref.rightEye)) / 2
        val size = floor(eyeToMouth / REL_SCALE).toInt()
        val cx = (ref.leftEye.x + ref.rightEye.x + ref.mouth.x) / 3
        val cy = (ref.leftEye.y + ref.rightEye.y + ref.mouth.y) / 3
        val x = floor(max(0.0, cx - REL_X * size)).toInt()
        val y = floor(max(0.0, cy - REL_Y * size)).toInt()
        return IntBox(x, y, min(size, imageWidth + x), min(size, imageHeight + y))
    }

    /** Kotak alignment yang sudah dipotong di batas gambar, siap di-crop. */
    fun alignedCropBox(ref: AlignmentRefPoints, imageWidth: Int, imageHeight: Int): IntBox {
        val rect = dlibRect(ref, imageWidth, imageHeight)
        return ImageOps.clipAtImageBorders(
            rect.x.toDouble(), rect.y.toDouble(), rect.width.toDouble(), rect.height.toDouble(),
            imageWidth, imageHeight,
        )
    }

    private fun center(points: List<PointD>): PointD {
        var sx = 0.0
        var sy = 0.0
        for (p in points) {
            sx += p.x
            sy += p.y
        }
        return PointD(sx / points.size, sy / points.size)
    }

    private fun magnitude(x: Double, y: Double): Double = sqrt(x * x + y * y)
}
