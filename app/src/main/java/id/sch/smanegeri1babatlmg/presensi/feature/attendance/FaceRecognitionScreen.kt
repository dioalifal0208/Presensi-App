package id.sch.smanegeri1babatlmg.presensi.feature.attendance

import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.OverlayError
import id.sch.smanegeri1babatlmg.presensi.core.ui.theme.OverlaySuccess
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Rect
import android.os.SystemClock
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import id.sch.smanegeri1babatlmg.presensi.core.face.EnrollmentCollector
import id.sch.smanegeri1babatlmg.presensi.core.face.FaceApiDescriptorExtractor
import id.sch.smanegeri1babatlmg.presensi.core.face.FaceApiModels
import id.sch.smanegeri1babatlmg.presensi.core.face.FaceObservation
import id.sch.smanegeri1babatlmg.presensi.core.face.FaceQuality
import id.sch.smanegeri1babatlmg.presensi.core.face.FaceQualityGate
import id.sch.smanegeri1babatlmg.presensi.core.face.FaceStabilityTracker
import id.sch.smanegeri1babatlmg.presensi.core.face.FaceVectors
import id.sch.smanegeri1babatlmg.presensi.core.face.IntBox
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executor
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max
import kotlin.math.roundToInt
import id.sch.smanegeri1babatlmg.presensi.core.ui.openAppSettings

private const val TAG = "FaceCapture"

/**
 * Layar kamera wajah. Descriptor dihitung dengan model yang sama seperti web
 * ([FACE_MODEL_ID]); keputusan cocok/tidak tetap di server.
 *
 * - [FaceCaptureMode.Attendance]: [onFaceDetected] dipanggil **sekali** dengan rata-rata beberapa descriptor
 *   konsisten (128 float mentah) + foto JPEG dari frame sampel terakhir.
 * - [FaceCaptureMode.Enrollment]: [onEnrollmentCaptured] dipanggil sekali dengan N sampel + foto.
 */
@Composable
fun FaceRecognitionScreen(
    onBackClick: () -> Unit,
    onFaceDetected: (FloatArray, ByteArray?) -> Unit = { _, _ -> },
    mode: FaceCaptureMode = FaceCaptureMode.Attendance,
    onEnrollmentCaptured: (FaceEnrollmentCapture) -> Unit = {},
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var status by remember { mutableStateOf(FaceCaptureStatus(FaceQuality.NO_FACE.message, ok = false)) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasCameraPermission = granted }
    )

    LaunchedEffect(Unit) { if (!hasCameraPermission) permissionLauncher.launch(Manifest.permission.CAMERA) }

    val isEnrollment = mode is FaceCaptureMode.Enrollment
    val title = if (isEnrollment) "Pendaftaran Wajah" else "Verifikasi Wajah"
    val hint = if (isEnrollment) {
        "Posisikan wajah di dalam kotak, tatap lurus ke kamera, lalu tahan beberapa detik."
    } else {
        "Posisikan wajah di dalam kotak, tatap lurus ke kamera, lalu tahan hingga pemindaian selesai."
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (hasCameraPermission) {
            FaceCameraView(
                mode = mode,
                onStatus = { status = it },
                onFaceDetected = onFaceDetected,
                onEnrollmentCaptured = onEnrollmentCaptured,
            )

            ScannerOverlayBox(isFaceValid = status.ok)

            Column(
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(top = 64.dp, start = 24.dp, end = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(title, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                Spacer(modifier = Modifier.height(8.dp))
                Text(hint, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f), textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(16.dp))

                val statusColor = if (status.ok) OverlaySuccess else OverlayError
                Surface(color = statusColor.copy(alpha = 0.2f), shape = RoundedCornerShape(50)) {
                    Text(
                        status.message,
                        color = statusColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
                status.progress?.let { progress ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(progress, color = Color.White, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                }
            }
        } else {
            Column(Modifier.align(Alignment.Center).padding(24.dp)) {
                Text("Izin kamera dibutuhkan untuk verifikasi wajah.", color = Color.White)
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) { Text("Izinkan Kamera") }
                Button(onClick = { context.openAppSettings() }) { Text("Buka App Settings") }
            }
        }

        Button(
            onClick = onBackClick, colors = ButtonDefaults.buttonColors(containerColor = OverlayError),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 48.dp).fillMaxWidth(0.5f).height(50.dp)
        ) {
            Text("Batal", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Status yang ditampilkan di layar. */
private data class FaceCaptureStatus(val message: String, val ok: Boolean, val progress: String? = null)

@Composable
fun ScannerOverlayBox(isFaceValid: Boolean) {
    val boxColor = if (isFaceValid) OverlaySuccess else OverlayError
    Canvas(modifier = Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        val cutoutWidth = size.width * 0.85f
        val cutoutHeight = cutoutWidth * 1.25f
        val cutoutLeft = (size.width - cutoutWidth) / 2f
        val cutoutTop = (size.height - cutoutHeight) / 2.2f

        drawRect(color = Color.Black.copy(alpha = 0.8f))
        drawRoundRect(color = Color.Transparent, topLeft = Offset(cutoutLeft, cutoutTop), size = Size(cutoutWidth, cutoutHeight), cornerRadius = CornerRadius(x = 32f, y = 32f), blendMode = BlendMode.Clear)
        drawRoundRect(color = boxColor, topLeft = Offset(cutoutLeft, cutoutTop), size = Size(cutoutWidth, cutoutHeight), cornerRadius = CornerRadius(x = 32f, y = 32f), style = Stroke(width = 8f))
    }
}

@Composable
private fun FaceCameraView(
    mode: FaceCaptureMode,
    onStatus: (FaceCaptureStatus) -> Unit,
    onFaceDetected: (FloatArray, ByteArray?) -> Unit,
    onEnrollmentCaptured: (FaceEnrollmentCapture) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnStatus by rememberUpdatedState(onStatus)
    val currentOnFaceDetected by rememberUpdatedState(onFaceDetected)
    val currentOnEnrollment by rememberUpdatedState(onEnrollmentCaptured)

    val controller = remember(mode) {
        FaceCaptureController(
            context = context.applicationContext,
            mode = mode,
            onStatus = { currentOnStatus(it) },
            onFaceDetected = { vector, photo -> currentOnFaceDetected(vector, photo) },
            onEnrollmentCaptured = { currentOnEnrollment(it) },
        )
    }

    DisposableEffect(controller) {
        onDispose { controller.release() }
    }

    AndroidView(
        factory = { ctx ->
            PreviewView(ctx).apply {
                // Preview kamera depan boleh tercermin; frame inferensi tidak pernah dicerminkan.
                scaleType = PreviewView.ScaleType.FILL_CENTER
                layoutParams = android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                )
                controller.bind(this, lifecycleOwner)
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

/**
 * Mengatur kamera, ML Kit, dan inferensi TFLite.
 *
 * Thread:
 * - [analysisExecutor]: analyzer CameraX dan listener ML Kit. Frame (ImageProxy) yang sama dengan
 *   yang dideteksi ML Kit diubah menjadi bitmap tegak di sini, sebelum di-close.
 * - [inferenceExecutor]: satu-satunya thread yang memuat, memakai, dan menutup model TFLite,
 *   sehingga interpreter tidak pernah ditutup saat inferensi berjalan.
 */
private class FaceCaptureController(
    private val context: Context,
    mode: FaceCaptureMode,
    private val onStatus: (FaceCaptureStatus) -> Unit,
    private val onFaceDetected: (FloatArray, ByteArray?) -> Unit,
    private val onEnrollmentCaptured: (FaceEnrollmentCapture) -> Unit,
) {
    private val mainExecutor: Executor = ContextCompat.getMainExecutor(context)
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val inferenceExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    /** Listener ML Kit dijalankan di thread analisis; setelah dirilis tetap dijalankan agar frame di-close. */
    private val listenerExecutor = Executor { task ->
        try {
            analysisExecutor.execute(task)
        } catch (_: RejectedExecutionException) {
            task.run()
        }
    }

    private val detector: FaceDetector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .setMinFaceSize(0.25f)
            .build()
    )

    private val released = AtomicBoolean(false)
    private val finished = AtomicBoolean(false)
    private val busy = AtomicBoolean(false)
    private val modelsFailed = AtomicBoolean(false)

    private val isAttendance = mode is FaceCaptureMode.Attendance

    // Hanya diakses di analysisExecutor.
    private val stability = FaceStabilityTracker()
    private var firstFrameAt: Long = Long.MIN_VALUE
    private var stableSince: Long = Long.MIN_VALUE

    @Volatile private var lastQuality: FaceQuality? = null
    @Volatile private var lastSampleAt: Long = Long.MIN_VALUE

    /** Naik setiap kali wajah lepas dari syarat kualitas; sampel presensi lama tidak lagi dipakai. */
    @Volatile private var sessionGeneration = 0

    // Hanya diakses di inferenceExecutor.
    private var models: FaceApiModels? = null
    private var extractor: FaceApiDescriptorExtractor? = null
    private var collectorGeneration = 0

    /**
     * Presensi juga mengumpulkan beberapa sampel (bukan satu frame) agar descriptor yang dikirim
     * berasal dari wajah yang stabil dan konsisten, lalu dirata-rata.
     */
    private val collector = when (mode) {
        is FaceCaptureMode.Enrollment -> EnrollmentCollector(mode.samples, SAMPLE_INTERVAL_MS)
        FaceCaptureMode.Attendance -> EnrollmentCollector(ATTENDANCE_SAMPLES, SAMPLE_INTERVAL_MS, FaceVectors.MAX_ATTENDANCE_SPREAD)
    }

    // Hanya diakses di main thread.
    private var cameraProvider: ProcessCameraProvider? = null
    private var preview: Preview? = null
    private var imageAnalysis: ImageAnalysis? = null

    init {
        inferenceExecutor.execute {
            try {
                val loaded = FaceApiModels(context)
                models = loaded
                extractor = FaceApiDescriptorExtractor(loaded)
            } catch (e: Throwable) {
                Log.e(TAG, "Model wajah gagal dimuat", e)
                modelsFailed.set(true)
                postStatus(FaceCaptureStatus("Model wajah gagal dimuat. Tutup lalu buka kembali aplikasi.", ok = false))
            }
        }
        postStatus(FaceCaptureStatus(FaceQuality.WARMING_UP.message, ok = false, progress = progressText(0, collector.target)))
    }

    fun bind(previewView: PreviewView, lifecycleOwner: LifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(previewView.context)
        future.addListener({
            if (released.get()) return@addListener
            try {
                val provider = future.get()
                val previewUseCase = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                // Format YUV bawaan dipertahankan agar ML Kit bisa memakai MediaImage langsung.
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(analysisExecutor) { proxy -> analyze(proxy) }

                if (!provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                    postStatus(FaceCaptureStatus("Kamera depan tidak tersedia pada perangkat ini.", ok = false))
                    return@addListener
                }
                val selector = CameraSelector.DEFAULT_FRONT_CAMERA
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, selector, previewUseCase, analysis)
                cameraProvider = provider
                preview = previewUseCase
                imageAnalysis = analysis
            } catch (e: Exception) {
                Log.e(TAG, "Kamera gagal dibuka", e)
                postStatus(FaceCaptureStatus("Kamera tidak dapat dibuka", ok = false))
            }
        }, mainExecutor)
    }

    fun release() {
        if (!released.compareAndSet(false, true)) return
        imageAnalysis?.clearAnalyzer()
        try {
            val provider = cameraProvider
            val useCases = listOfNotNull(preview, imageAnalysis)
            if (provider != null && useCases.isNotEmpty()) provider.unbind(*useCases.toTypedArray())
        } catch (e: Exception) {
            Log.w(TAG, "Gagal melepas kamera", e)
        }
        detector.close()
        // Masuk antrean thread inferensi: dijalankan setelah inferensi yang sedang berjalan selesai.
        inferenceExecutor.execute {
            collector.reset()
            models?.close()
            models = null
            extractor = null
        }
        inferenceExecutor.shutdown()
        analysisExecutor.shutdown()
    }

    @OptIn(ExperimentalGetImage::class)
    private fun analyze(proxy: ImageProxy) {
        val mediaImage = proxy.image
        if (released.get() || finished.get() || modelsFailed.get() || busy.get() || mediaImage == null) {
            proxy.close()
            return
        }
        val rotation = proxy.imageInfo.rotationDegrees
        // Dengan rotasi, kotak ML Kit berada di ruang frame tegak (sama dengan bitmap yang diputar).
        val input = InputImage.fromMediaImage(mediaImage, rotation)
        val portrait = rotation == 90 || rotation == 270
        val uprightW = if (portrait) proxy.height else proxy.width
        val uprightH = if (portrait) proxy.width else proxy.height

        try {
            detector.process(input).addOnCompleteListener(listenerExecutor) { task ->
                try {
                    if (!released.get() && !finished.get()) {
                        val faces = if (task.isSuccessful) task.result.orEmpty() else emptyList()
                        onFaces(proxy, faces, uprightW, uprightH)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Analisis frame gagal: ${e.javaClass.simpleName}")
                    busy.set(false)
                } finally {
                    proxy.close()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Deteksi wajah gagal: ${e.javaClass.simpleName}")
            proxy.close()
        }
    }

    /** Dipanggil di thread analisis selagi [proxy] masih terbuka. */
    private fun onFaces(proxy: ImageProxy, faces: List<Face>, width: Int, height: Int) {
        val now = SystemClock.elapsedRealtime()
        if (firstFrameAt == Long.MIN_VALUE) firstFrameAt = now
        // Frame awal kamera belum layak: eksposur dan fokus masih menyesuaikan.
        if (now - firstFrameAt < WARMUP_MS) {
            reportQuality(FaceQuality.WARMING_UP)
            return
        }

        val observations = faces.map { it.toObservation() }
        val quality = FaceQualityGate.evaluate(observations, width, height)
        if (quality != FaceQuality.OK) {
            interruptSession()
            reportQuality(quality)
            return
        }
        reportQuality(FaceQuality.OK)
        if (!stability.update(observations[0].box)) {
            stableSince = Long.MIN_VALUE
            return
        }
        // Wajah harus tetap memenuhi syarat dan diam selama HOLD_MS sebelum sampel pertama diambil.
        if (stableSince == Long.MIN_VALUE) stableSince = now
        if (now - stableSince < HOLD_MS) return

        if (lastSampleAt != Long.MIN_VALUE && now - lastSampleAt < SAMPLE_INTERVAL_MS) return
        if (!busy.compareAndSet(false, true)) return

        val frame = try {
            proxy.toUprightBitmap()
        } catch (e: Exception) {
            busy.set(false)
            throw e
        }
        if (frame.width != width || frame.height != height) {
            frame.recycle()
            busy.set(false)
            return
        }
        val box = Rect(faces[0].boundingBox)
        val generation = sessionGeneration
        try {
            inferenceExecutor.execute { extract(frame, box, now, generation) }
        } catch (_: RejectedExecutionException) {
            frame.recycle()
            busy.set(false)
        }
    }

    /**
     * Presensi: wajah lepas dari syarat kualitas (bergerak, keluar kotak, berganti wajah), maka
     * sampel yang sudah terkumpul dibuang dan pemindaian diulang dari awal.
     */
    private fun interruptSession() {
        stability.reset()
        stableSince = Long.MIN_VALUE
        if (isAttendance) {
            sessionGeneration++
            lastSampleAt = Long.MIN_VALUE
        }
    }

    /** Dipanggil di thread inferensi. [frame] selalu di-recycle di sini. */
    private fun extract(frame: Bitmap, box: Rect, capturedAt: Long, generation: Int) {
        try {
            val ex = extractor ?: return
            if (released.get() || finished.get()) return
            val enrollment = collector
            if (isAttendance) {
                // Frame diambil sebelum sesi terputus: abaikan.
                if (generation != sessionGeneration) return
                if (generation != collectorGeneration) {
                    enrollment.reset()
                    collectorGeneration = generation
                }
            }
            val descriptor = ex.extract(frame, box)
            if (descriptor == null) {
                postStatus(FaceCaptureStatus("Wajah belum terbaca jelas, tahan posisi", ok = false, progress = currentProgress()))
                return
            }
            if (!enrollment.canAccept(capturedAt)) return
            lastSampleAt = capturedAt
            when (val outcome = enrollment.add(descriptor, capturedAt)) {
                is EnrollmentCollector.Outcome.Accepted -> postStatus(
                    FaceCaptureStatus(
                        if (isAttendance) "Memindai wajah, tahan posisi..." else "Sampel wajah diambil, tahan posisi",
                        ok = true,
                        progress = progressText(outcome.collected, outcome.target)
                    )
                )
                is EnrollmentCollector.Outcome.Discarded -> postStatus(
                    FaceCaptureStatus("Sampel kurang konsisten, tahan wajah tetap lurus", ok = false, progress = progressText(outcome.collected, outcome.target))
                )
                EnrollmentCollector.Outcome.Restarted -> postStatus(
                    FaceCaptureStatus(
                        if (isAttendance) "Wajah tidak konsisten. Pastikan hanya wajah Anda di kamera, pemindaian diulang."
                        else "Data wajah tidak konsisten. Pastikan hanya wajah Anda di kamera, pendaftaran diulang.",
                        ok = false,
                        progress = progressText(0, enrollment.target)
                    )
                )
                is EnrollmentCollector.Outcome.Complete -> if (isAttendance) {
                    completeAttendance(outcome.descriptors, frame)
                } else {
                    // Encode can fail; do not latch completion until a complete result exists.
                    val capture = FaceEnrollmentCapture(outcome.descriptors, encodeJpeg(frame))
                    if (finished.compareAndSet(false, true)) {
                        enrollment.reset()
                        postStatus(FaceCaptureStatus("Pendaftaran wajah selesai, menyimpan...", ok = true, progress = progressText(enrollment.target, enrollment.target)))
                        mainExecutor.execute {
                            if (!released.get()) onEnrollmentCaptured(capture) else {
                                capture.descriptors.forEach { it.fill(0f) }; capture.photoJpeg.fill(0)
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // Jangan sertakan descriptor/foto di log.
            collector.reset()
            finished.set(false)
            Log.e(TAG, "Ekstraksi wajah gagal: ${e.javaClass.simpleName}")
            postStatus(FaceCaptureStatus("Gagal membaca data wajah, coba lagi", ok = false, progress = currentProgress()))
        } finally {
            frame.recycle()
            busy.set(false)
        }
    }

    /** Kirim rata-rata sampel yang konsisten beserta foto bukti dari frame sampel terakhir. */
    private fun completeAttendance(samples: List<FloatArray>, frame: Bitmap) {
        val mean = FaceVectors.mean(samples)
        val descriptor = FloatArray(mean.size) { mean[it].toFloat() }
        samples.forEach { it.fill(0f) }
        if (!finished.compareAndSet(false, true)) {
            descriptor.fill(0f)
            return
        }
        // Gagal encode foto tidak menggagalkan presensi.
        val photo = try {
            encodeJpeg(frame)
        } catch (e: Exception) {
            Log.w(TAG, "Foto presensi gagal di-encode: ${e.javaClass.simpleName}")
            null
        }
        postStatus(FaceCaptureStatus("Wajah terbaca, memproses presensi...", ok = true, progress = progressText(collector.target, collector.target)))
        mainExecutor.execute {
            if (!released.get()) onFaceDetected(descriptor, photo) else {
                descriptor.fill(0f); photo?.fill(0)
            }
        }
    }

    private fun reportQuality(quality: FaceQuality) {
        if (quality == lastQuality) return
        lastQuality = quality
        postStatus(FaceCaptureStatus(quality.message, ok = quality == FaceQuality.OK, progress = currentProgress()), fromGate = true)
    }

    private fun currentProgress(): String = progressText(collector.collected, collector.target)

    private fun progressText(collected: Int, target: Int) =
        if (isAttendance) "Memindai wajah $collected/$target" else "Sampel wajah $collected/$target"

    private fun postStatus(status: FaceCaptureStatus, fromGate: Boolean = false) {
        // Pesan dari inferensi menimpa pesan gate; paksa gate menulis ulang pada frame berikutnya.
        if (!fromGate) lastQuality = null
        mainExecutor.execute { if (!released.get()) onStatus(status) }
    }

    private companion object {
        /** Frame awal kamera diabaikan selama ini (eksposur & fokus menyesuaikan). */
        const val WARMUP_MS = 1_000L
        /** Lama wajah harus diam dan memenuhi syarat sebelum sampel pertama. */
        const val HOLD_MS = 1_000L
        const val SAMPLE_INTERVAL_MS = 300L
        const val ATTENDANCE_SAMPLES = 5
        const val JPEG_QUALITY = 85
        const val JPEG_MAX_SIDE = 640

        fun Face.toObservation() = FaceObservation(
            box = IntBox(boundingBox.left, boundingBox.top, boundingBox.width(), boundingBox.height()),
            eulerY = headEulerAngleY,
            eulerZ = headEulerAngleZ,
            leftEyeOpen = leftEyeOpenProbability,
            rightEyeOpen = rightEyeOpenProbability,
        )

        /** Frame tegak (diputar sesuai rotationDegrees), **tidak** dicerminkan. */
        fun ImageProxy.toUprightBitmap(): Bitmap {
            val source = toBitmap()
            val degrees = imageInfo.rotationDegrees
            if (degrees == 0) return source
            val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
            val rotated = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, false)
            if (rotated !== source) source.recycle()
            return rotated
        }

        fun encodeJpeg(frame: Bitmap): ByteArray {
            val longest = max(frame.width, frame.height)
            val scaled = if (longest > JPEG_MAX_SIDE) {
                val scale = JPEG_MAX_SIDE.toFloat() / longest
                Bitmap.createScaledBitmap(frame, (frame.width * scale).roundToInt(), (frame.height * scale).roundToInt(), true)
            } else {
                frame
            }
            return ByteArrayOutputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                if (scaled !== frame) scaled.recycle()
                out.toByteArray()
            }
        }
    }
}
