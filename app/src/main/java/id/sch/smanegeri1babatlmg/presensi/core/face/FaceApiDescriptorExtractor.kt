package id.sch.smanegeri1babatlmg.presensi.core.face

import android.graphics.Bitmap
import android.graphics.Rect

/** Hasil antara pipeline, dipakai untuk uji paritas. Jangan di-log (descriptor = data biometrik). */
class FaceExtractionResult(
    val detectionCrop: IntBox,
    val landmarksRelative: List<PointD>,
    val landmarks: List<PointD>,
    val refPoints: AlignmentRefPoints,
    val alignedRect: IntBox,
    val descriptor: FloatArray,
)

/**
 * Pipeline descriptor wajah yang setara web (face-api.js 0.22.2, jalur tensor):
 * kotak deteksi -> crop -> pad persegi + resize 112 -> landmark 68 -> crop gaya dlib (tanpa rotasi)
 * -> pad persegi + resize 150 -> descriptor 128 float mentah.
 *
 * Input harus frame **tegak** (sudah diputar sesuai rotationDegrees) dan **tidak dicerminkan**,
 * dengan kotak deteksi pada ruang koordinat yang sama.
 */
class FaceApiDescriptorExtractor(private val nets: FaceApiNets) {

    /** Descriptor 128 float mentah, atau null bila kotak wajah kosong setelah dipotong di tepi gambar. */
    fun extract(uprightUnmirroredArgbBitmap: Bitmap, detectionBox: Rect): FloatArray? {
        val image = bitmapToRgb(uprightUnmirroredArgbBitmap)
        return extract(
            image,
            detectionBox.left.toDouble(),
            detectionBox.top.toDouble(),
            detectionBox.width().toDouble(),
            detectionBox.height().toDouble(),
        )?.descriptor
    }

    /**
     * Versi murni (tanpa Bitmap). Kotak dipotong di tepi gambar dulu, lalu crop itu juga dipakai
     * sebagai pergeseran landmark. Pada face-api, pergeseran memakai kotak sebelum dipotong; untuk
     * kotak yang seluruhnya di dalam gambar (dijaga quality gate di layar kamera) hasilnya identik.
     */
    fun extract(image: RgbImage, boxX: Double, boxY: Double, boxWidth: Double, boxHeight: Double): FaceExtractionResult? {
        val (detBox, faceCrop) = ImageOps.cropClip(image, boxX, boxY, boxWidth, boxHeight) ?: return null

        val landmarkInput = ImageOps.toNetInput(faceCrop, FaceApiModels.LANDMARK_SIZE)
        val rawLandmarks = nets.landmarks(landmarkInput.data)
        val relative = FaceAlignment.postProcessRelative(rawLandmarks, faceCrop.width, faceCrop.height)
        val landmarks = FaceAlignment.toImagePixels(relative, faceCrop.width, faceCrop.height, detBox.x.toDouble(), detBox.y.toDouble())

        val ref = FaceAlignment.refPoints(landmarks)
        val aligned = FaceAlignment.alignedCropBox(ref, image.width, image.height)
        if (aligned.isEmpty) return null

        val recognitionInput = ImageOps.toNetInput(ImageOps.crop(image, aligned), FaceApiModels.RECOGNITION_SIZE)
        val descriptor = nets.descriptor(recognitionInput.data)
        check(descriptor.size == FaceApiModels.DESCRIPTOR_SIZE) { "Descriptor harus 128 dimensi" }
        if (descriptor.any { it.isNaN() || it.isInfinite() }) return null

        return FaceExtractionResult(detBox, relative, landmarks, ref, aligned, descriptor)
    }

    companion object {
        fun bitmapToRgb(bitmap: Bitmap): RgbImage {
            val argb = if (bitmap.config == Bitmap.Config.ARGB_8888) bitmap else bitmap.copy(Bitmap.Config.ARGB_8888, false)
            val pixels = IntArray(argb.width * argb.height)
            argb.getPixels(pixels, 0, argb.width, 0, 0, argb.width, argb.height)
            if (argb !== bitmap) argb.recycle()
            return RgbImage.fromArgb(pixels, bitmap.width, bitmap.height)
        }
    }
}
