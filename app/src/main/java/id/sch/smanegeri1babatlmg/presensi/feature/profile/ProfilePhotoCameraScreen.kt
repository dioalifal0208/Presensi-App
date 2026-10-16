package id.sch.smanegeri1babatlmg.presensi.feature.profile

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import id.sch.smanegeri1babatlmg.presensi.core.ml.FaceNetHelper
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.min

private const val MAX_PROFILE_PHOTO_BYTES = 5 * 1024 * 1024

@Composable
fun ProfilePhotoCameraScreen(
    onCancel: () -> Unit,
    onCaptured: (PhotoUpload) -> Unit
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var faceReady by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    var captureRequested by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { hasCameraPermission = it }
    )

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (hasCameraPermission) {
            ProfileCameraPreview(
                captureRequested = captureRequested,
                onFaceReady = { faceReady = it },
                onCaptureStarted = {
                    captureRequested = false
                    isCapturing = true
                },
                onCaptured = onCaptured,
                onError = {
                    captureRequested = false
                    isCapturing = false
                    cameraError = it
                }
            )
            CameraFaceGuide(valid = faceReady)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(top = 56.dp, start = 24.dp, end = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Foto Wajah Baru",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Posisikan wajah di dalam bingkai, lalu ambil foto.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    color = (if (faceReady) Color(0xFF16A34A) else Color(0xFFD97706))
                        .copy(alpha = 0.22f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = if (faceReady) "Wajah terdeteksi" else "Arahkan wajah ke bingkai",
                        color = if (faceReady) Color(0xFF86EFAC) else Color(0xFFFCD34D),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Izin kamera diperlukan untuk mengambil foto wajah.",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                    Text("Izinkan Kamera")
                }
            }
        }

        cameraError?.let {
            Text(
                text = it,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 124.dp, start = 24.dp, end = 24.dp),
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = {
                    cameraError = null
                    captureRequested = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                enabled = hasCameraPermission && faceReady && !isCapturing,
                shape = RoundedCornerShape(16.dp)
            ) {
                if (isCapturing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(21.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Text("  Memproses foto...")
                } else {
                    Text("Ambil Foto Wajah", fontWeight = FontWeight.Bold)
                }
            }
            Button(
                onClick = onCancel,
                modifier = Modifier
                    .padding(top = 10.dp)
                    .fillMaxWidth()
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White.copy(alpha = 0.18f),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Batal")
            }
        }
    }
}

@Composable
private fun CameraFaceGuide(valid: Boolean) {
    val guideColor = if (valid) Color(0xFF16A34A) else Color.White
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    ) {
        val frameWidth = size.width * 0.76f
        val frameHeight = frameWidth * 1.2f
        val frameLeft = (size.width - frameWidth) / 2f
        val frameTop = (size.height - frameHeight) / 2f
        drawRoundRect(
            color = guideColor,
            topLeft = Offset(frameLeft, frameTop),
            size = ComposeSize(frameWidth, frameHeight),
            cornerRadius = CornerRadius(34f, 34f),
            style = Stroke(width = 6f)
        )
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun ProfileCameraPreview(
    captureRequested: Boolean,
    onFaceReady: (Boolean) -> Unit,
    onCaptureStarted: () -> Unit,
    onCaptured: (PhotoUpload) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestCaptureRequested by rememberUpdatedState(captureRequested)
    val latestFaceReady by rememberUpdatedState(onFaceReady)
    val latestCaptureStarted by rememberUpdatedState(onCaptureStarted)
    val latestCaptured by rememberUpdatedState(onCaptured)
    val latestError by rememberUpdatedState(onError)
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val mainExecutor = remember { ContextCompat.getMainExecutor(context) }
    val captureInProgress = remember { AtomicBoolean(false) }
    val faceNet = remember { FaceNetHelper(context) }
    val faceDetector = remember {
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .build()
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            cameraExecutor.shutdown()
            faceDetector.close()
            faceNet.close()
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { viewContext ->
            val previewView = PreviewView(viewContext).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                layoutParams = android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            val providerFuture = ProcessCameraProvider.getInstance(viewContext)
            providerFuture.addListener({
                val cameraProvider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val analysis = ImageAnalysis.Builder()
                    .setTargetResolution(Size(1280, 960))
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                analysis.setAnalyzer(cameraExecutor) { proxy ->
                    val mediaImage = proxy.image
                    if (mediaImage == null || captureInProgress.get()) {
                        proxy.close()
                        return@setAnalyzer
                    }
                    val rotation = proxy.imageInfo.rotationDegrees
                    val inputImage = InputImage.fromMediaImage(mediaImage, rotation)
                    val isPortrait = rotation == 90 || rotation == 270
                    val imageWidth = if (isPortrait) mediaImage.height else mediaImage.width
                    val imageHeight = if (isPortrait) mediaImage.width else mediaImage.height

                    faceDetector.process(inputImage)
                        .addOnSuccessListener { faces ->
                            val face = faces.firstOrNull()
                            val bounds = face?.boundingBox
                            val valid = bounds != null &&
                                bounds.exactCenterX() in (imageWidth * 0.2f)..(imageWidth * 0.8f) &&
                                bounds.exactCenterY() in (imageHeight * 0.15f)..(imageHeight * 0.85f) &&
                                bounds.width() > imageWidth * 0.25f
                            mainExecutor.execute { latestFaceReady(valid) }

                            if (valid && latestCaptureRequested &&
                                captureInProgress.compareAndSet(false, true)
                            ) {
                                mainExecutor.execute(latestCaptureStarted)
                                cameraExecutor.execute {
                                    try {
                                        val originalBitmap = proxy.toBitmap()
                                        val rotationMatrix = Matrix().apply {
                                            postRotate(rotation.toFloat())
                                        }
                                        val rotatedBitmap = Bitmap.createBitmap(
                                            originalBitmap,
                                            0,
                                            0,
                                            originalBitmap.width,
                                            originalBitmap.height,
                                            rotationMatrix,
                                            true
                                        )
                                        val faceBounds = bounds ?: error("Wajah tidak ditemukan.")
                                        val left = faceBounds.left.coerceIn(0, rotatedBitmap.width)
                                        val top = faceBounds.top.coerceIn(0, rotatedBitmap.height)
                                        val right = faceBounds.right.coerceIn(0, rotatedBitmap.width)
                                        val bottom = faceBounds.bottom.coerceIn(0, rotatedBitmap.height)
                                        require(right > left && bottom > top) {
                                            "Area wajah tidak valid. Silakan coba lagi."
                                        }

                                        val faceBitmap = Bitmap.createBitmap(
                                            rotatedBitmap,
                                            left,
                                            top,
                                            right - left,
                                            bottom - top
                                        )
                                        val descriptor = faceNet.getFaceDescriptor(faceBitmap)
                                            ?: error("Data wajah gagal diproses. Silakan coba lagi.")
                                        val photoBytes = compressWithinLimit(rotatedBitmap)
                                        mainExecutor.execute {
                                            latestCaptured(
                                                PhotoUpload(
                                                    bytes = photoBytes,
                                                    fileName = "profile_photo.jpg",
                                                    mimeType = "image/jpeg",
                                                    faceDescriptor = descriptor.toList()
                                                )
                                            )
                                        }
                                    } catch (exception: Exception) {
                                        mainExecutor.execute {
                                            latestError(
                                                exception.message
                                                    ?: "Foto gagal diproses. Silakan coba lagi."
                                            )
                                        }
                                    } finally {
                                        proxy.close()
                                        captureInProgress.set(false)
                                    }
                                }
                            } else {
                                proxy.close()
                            }
                        }
                        .addOnFailureListener {
                            mainExecutor.execute { latestFaceReady(false) }
                            proxy.close()
                        }
                }

                try {
                    cameraProvider.unbindAll()
                    val selector = if (cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                } catch (exception: Exception) {
                    mainExecutor.execute {
                        latestError("Kamera tidak dapat dibuka. Periksa izin kamera lalu coba lagi.")
                    }
                }
            }, mainExecutor)
            previewView
        }
    )
}

private fun compressWithinLimit(bitmap: Bitmap): ByteArray {
    var quality = 92
    while (quality >= 50) {
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
        val bytes = output.toByteArray()
        if (bytes.size <= MAX_PROFILE_PHOTO_BYTES) return bytes
        quality -= 8
    }
    error("Ukuran foto terlalu besar. Dekatkan wajah dan ambil ulang.")
}
