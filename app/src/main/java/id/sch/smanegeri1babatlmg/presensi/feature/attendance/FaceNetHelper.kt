package id.sch.smanegeri1babatlmg.presensi.core.ml

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import kotlin.math.sqrt

class FaceNetHelper(context: Context) {

    private var interpreter: Interpreter? = null

    // Variabel ukuran akan menyesuaikan otomatis dengan model Anda!
    private var imageSizeX = 112
    private var imageSizeY = 112
    private var outputSize = 128

    init {
        try {
            val fileDescriptor = context.assets.openFd("facenet.tflite")
            val inputStream = FileInputStream(fileDescriptor.fileDescriptor)
            val fileChannel = inputStream.channel
            val modelFile = fileChannel.map(
                FileChannel.MapMode.READ_ONLY,
                fileDescriptor.startOffset,
                fileDescriptor.declaredLength
            )

            val options = Interpreter.Options().apply {
                numThreads = 4
            }
            interpreter = Interpreter(modelFile, options)

            // 🌟 KUNCI PERBAIKAN: Baca otomatis ukuran yang diminta oleh model TFLite Anda!
            val inputShape = interpreter?.getInputTensor(0)?.shape()
            if (inputShape != null && inputShape.size >= 3) {
                imageSizeY = inputShape[1] // Tinggi
                imageSizeX = inputShape[2] // Lebar
                Log.d("FaceNet", "Auto-Set Input Shape: $imageSizeX x$imageSizeY")
            }

            val outputShape = interpreter?.getOutputTensor(0)?.shape()
            if (outputShape != null && outputShape.size >= 2) {
                outputSize = outputShape[1]
                Log.d("FaceNet", "Auto-Set Output Size: $outputSize Dimensi")
            }

        } catch (e: Exception) {
            Log.e("FaceNet", "Gagal load model TFLite: ${e.message}")
        }
    }

    fun getFaceDescriptor(bitmap: Bitmap): FloatArray? {
        if (interpreter == null) {
            Log.e("FaceNet", "Interpreter NULL! Model TFLite tidak terbaca.")
            return null
        }

        return try {
            // Gambar dipotong secara otomatis mengikuti ukuran persis permintaan TFLite
            val resizedBitmap = Bitmap.createScaledBitmap(bitmap, imageSizeX, imageSizeY, true)
            val byteBuffer = convertBitmapToByteBuffer(resizedBitmap)
            val output = Array(1) { FloatArray(outputSize) }

            interpreter?.run(byteBuffer, output)

            val rawDescriptor = output[0]

            // Terapkan L2 Normalization agar cocok dengan Laravel
            normalizeL2(rawDescriptor)
        } catch (e: Exception) {
            Log.e("FaceNet", "Crash saat mengekstrak (Inference Error): ${e.message}")
            e.printStackTrace()
            null
        }
    }

    private fun normalizeL2(embeddings: FloatArray): FloatArray {
        var sum = 0f
        for (value in embeddings) {
            sum += value * value
        }
        val norm = sqrt(sum.toDouble()).toFloat()

        if (norm > 0) {
            for (i in embeddings.indices) {
                embeddings[i] = embeddings[i] / norm
            }
        }
        return embeddings
    }

    private fun convertBitmapToByteBuffer(bitmap: Bitmap): ByteBuffer {
        // Alokasi: 4 bytes (Float) * Lebar * Tinggi * 3 Channel RGB
        val byteBuffer = ByteBuffer.allocateDirect(4 * imageSizeX * imageSizeY * 3)
        byteBuffer.order(ByteOrder.nativeOrder())

        val intValues = IntArray(imageSizeX * imageSizeY)
        bitmap.getPixels(intValues, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)

        var pixel = 0
        for (i in 0 until imageSizeX) {
            for (j in 0 until imageSizeY) {
                val `val` = intValues[pixel++]

                // Normalisasi nilai piksel ke rentang [-1, 1]
                byteBuffer.putFloat((((`val` shr 16) and 0xFF) - 127.5f) / 127.5f)
                byteBuffer.putFloat((((`val` shr 8) and 0xFF) - 127.5f) / 127.5f)
                byteBuffer.putFloat(((`val` and 0xFF) - 127.5f) / 127.5f)
            }
        }
        return byteBuffer
    }

    fun close() {
        interpreter?.close()
        interpreter = null
    }
}