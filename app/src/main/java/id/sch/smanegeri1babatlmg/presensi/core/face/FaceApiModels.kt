package id.sch.smanegeri1babatlmg.presensi.core.face

import android.content.Context
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import java.io.Closeable
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

/**
 * Dua jaringan face-api.js yang dipakai pipeline. Dipisah sebagai interface supaya alur
 * ekstraksi bisa diuji di JVM dengan jaringan palsu.
 */
interface FaceApiNets {
    /** Input RGB 0..255 HWC 112x112. Output 136 float relatif terhadap persegi 112. */
    fun landmarks(input112: FloatArray): FloatArray

    /** Input RGB 0..255 HWC 150x150. Output 128 float mentah (tanpa L2). */
    fun descriptor(input150: FloatArray): FloatArray
}

/**
 * Model TFLite hasil konversi face-api.js 0.22.2 (lihat `docs/android/face-parity` di repo backend):
 * - `face/face_landmark_68.tflite`  : [1,112,112,3] -> [1,136]
 * - `face/face_recognition.tflite`  : [1,150,150,3] -> [1,128]
 *
 * Normalisasi piksel ada di dalam model; input harus RGB float32 0..255 (bukan BGR, bukan [-1,1]).
 * Hanya CPU bawaan TFLite, tanpa GPU/NNAPI delegate (konfigurasi yang lolos uji paritas).
 * Thread-safe: inferensi dan [close] dikunci bersama, jadi interpreter tidak pernah ditutup
 * di tengah inferensi.
 */
class FaceApiModels(
    context: Context,
    numThreads: Int = 1,
    /** XNNPACK dimatikan bawaan sampai paritasnya terbukti di perangkat (FaceParityInstrumentedTest). */
    useXnnpack: Boolean = false,
) : FaceApiNets, Closeable {

    private val lock = Any()
    private var landmarkNet: Interpreter? = null
    private var recognitionNet: Interpreter? = null

    private val landmarkInput = directBuffer(LANDMARK_SIZE * LANDMARK_SIZE * 3)
    private val recognitionInput = directBuffer(RECOGNITION_SIZE * RECOGNITION_SIZE * 3)

    init {
        val appContext = context.applicationContext
        val landmark = createInterpreter(appContext, LANDMARK_ASSET, numThreads, useXnnpack)
        try {
            checkShapes(landmark, LANDMARK_ASSET, intArrayOf(1, LANDMARK_SIZE, LANDMARK_SIZE, 3), intArrayOf(1, LANDMARK_OUTPUT))
            val recognition = createInterpreter(appContext, RECOGNITION_ASSET, numThreads, useXnnpack)
            try {
                checkShapes(recognition, RECOGNITION_ASSET, intArrayOf(1, RECOGNITION_SIZE, RECOGNITION_SIZE, 3), intArrayOf(1, DESCRIPTOR_SIZE))
            } catch (e: Throwable) {
                recognition.close()
                throw e
            }
            landmarkNet = landmark
            recognitionNet = recognition
        } catch (e: Throwable) {
            landmark.close()
            throw e
        }
    }

    override fun landmarks(input112: FloatArray): FloatArray =
        infer(input112, LANDMARK_SIZE, LANDMARK_OUTPUT, landmarkInput) { landmarkNet }

    override fun descriptor(input150: FloatArray): FloatArray =
        infer(input150, RECOGNITION_SIZE, DESCRIPTOR_SIZE, recognitionInput) { recognitionNet }

    override fun close() {
        synchronized(lock) {
            landmarkNet?.close()
            recognitionNet?.close()
            landmarkNet = null
            recognitionNet = null
        }
    }

    private inline fun infer(
        input: FloatArray,
        size: Int,
        outputSize: Int,
        buffer: ByteBuffer,
        interpreter: () -> Interpreter?,
    ): FloatArray {
        require(input.size == size * size * 3) { "Input harus ${size}x${size}x3, dapat ${input.size}" }
        synchronized(lock) {
            val net = interpreter() ?: throw IllegalStateException("Model wajah sudah ditutup")
            buffer.rewind()
            buffer.asFloatBuffer().put(input)
            buffer.rewind()
            val output = Array(1) { FloatArray(outputSize) }
            net.run(buffer, output)
            return output[0]
        }
    }

    companion object {
        const val LANDMARK_ASSET = "face/face_landmark_68.tflite"
        const val RECOGNITION_ASSET = "face/face_recognition.tflite"
        const val LANDMARK_SIZE = 112
        const val RECOGNITION_SIZE = 150
        const val LANDMARK_OUTPUT = 136
        const val DESCRIPTOR_SIZE = 128

        private fun directBuffer(floats: Int): ByteBuffer =
            ByteBuffer.allocateDirect(floats * 4).order(ByteOrder.nativeOrder())

        private fun createInterpreter(context: Context, asset: String, numThreads: Int, useXnnpack: Boolean): Interpreter {
            val options = Interpreter.Options()
                .setNumThreads(numThreads)
                .setUseNNAPI(false)
                .setUseXNNPACK(useXnnpack)
            return Interpreter(loadModel(context, asset), options)
        }

        /** Memory-map model dari assets; butuh `noCompress "tflite"` di build.gradle. */
        private fun loadModel(context: Context, asset: String): MappedByteBuffer =
            context.assets.openFd(asset).use { fd ->
                FileInputStream(fd.fileDescriptor).use { stream ->
                    stream.channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
                }
            }

        private fun checkShapes(interpreter: Interpreter, asset: String, input: IntArray, output: IntArray) {
            check(interpreter.inputTensorCount == 1 && interpreter.outputTensorCount == 1) {
                "$asset: jumlah tensor input/output tidak sesuai"
            }
            val inTensor = interpreter.getInputTensor(0)
            val outTensor = interpreter.getOutputTensor(0)
            check(inTensor.dataType() == DataType.FLOAT32 && inTensor.shape().contentEquals(input)) {
                "$asset: input ${inTensor.shape().contentToString()} ${inTensor.dataType()}, diharapkan ${input.contentToString()} FLOAT32"
            }
            check(outTensor.dataType() == DataType.FLOAT32 && outTensor.shape().contentEquals(output)) {
                "$asset: output ${outTensor.shape().contentToString()} ${outTensor.dataType()}, diharapkan ${output.contentToString()} FLOAT32"
            }
        }
    }
}
