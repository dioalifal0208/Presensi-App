package id.sch.smanegeri1babatlmg.presensi.feature.attendance

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import id.sch.smanegeri1babatlmg.presensi.core.ml.FaceNetHelper
import java.util.concurrent.Executors

@Composable
fun FaceRecognitionScreen(
    onBackClick: () -> Unit,
    onFaceDetected: (FloatArray) -> Unit
) {
    val context = LocalContext.current
    var hasCameraPermission by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var isFaceValid by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasCameraPermission = granted }
    )

    LaunchedEffect(Unit) { if (!hasCameraPermission) permissionLauncher.launch(Manifest.permission.CAMERA) }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (hasCameraPermission) {
            CameraScannerView(
                onFaceFound = { isFaceValid = true },
                onFaceLost = { isFaceValid = false },
                onFaceExtracted = onFaceDetected
            )

            ScannerOverlayBox(isFaceValid = isFaceValid)

            Column(
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(top = 64.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Verifikasi Wajah", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Posisikan wajah Anda tepat di dalam kotak.", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
                Spacer(modifier = Modifier.height(16.dp))

                val statusColor = if (isFaceValid) Color(0xFF16A34A) else Color(0xFFDC2626)
                val statusText = if (isFaceValid) "Mengekstrak Data Wajah..." else "Arahkan Wajah ke Kotak"

                Surface(color = statusColor.copy(alpha = 0.2f), shape = RoundedCornerShape(50)) {
                    Text(statusText, color = statusColor, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                }
            }
        }

        Button(
            onClick = onBackClick, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 48.dp).fillMaxWidth(0.5f).height(50.dp)
        ) {
            Text("Batal", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ScannerOverlayBox(isFaceValid: Boolean) {
    val boxColor = if (isFaceValid) Color(0xFF16A34A) else Color(0xFFDC2626)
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

@OptIn(ExperimentalGetImage::class)
@Composable
fun CameraScannerView(
    onFaceFound: () -> Unit,
    onFaceLost: () -> Unit,
    onFaceExtracted: (FloatArray) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val mainExecutor = remember { ContextCompat.getMainExecutor(context) }

    val faceNetHelper = remember { FaceNetHelper(context) }
    val faceDetectorOptions = FaceDetectorOptions.Builder().setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST).build()
    val faceDetector = remember { FaceDetection.getClient(faceDetectorOptions) }

    DisposableEffect(Unit) {
        onDispose {
            cameraExecutor.shutdown()
            faceDetector.close()
            faceNetHelper.close()
        }
    }

    AndroidView(
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                layoutParams = android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
            }

            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }

                // KUNCI PERBAIKAN 1: Hapus OUTPUT_IMAGE_FORMAT_RGBA_8888 agar ML Kit tidak menolak MediaImage
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                var isProcessingExtraction = false

                imageAnalysis.setAnalyzer(cameraExecutor) { imageProxy ->
                    if (isProcessingExtraction) {
                        imageProxy.close()
                        return@setAnalyzer
                    }

                    val mediaImage = imageProxy.image
                    if (mediaImage == null) {
                        imageProxy.close()
                        return@setAnalyzer
                    }

                    val rotation = imageProxy.imageInfo.rotationDegrees
                    val image = InputImage.fromMediaImage(mediaImage, rotation)
                    val isPortrait = rotation == 90 || rotation == 270
                    val imgWidth = if (isPortrait) mediaImage.height else mediaImage.width
                    val imgHeight = if (isPortrait) mediaImage.width else mediaImage.height

                    faceDetector.process(image)
                        .addOnSuccessListener { faces ->
                            if (faces.isNotEmpty()) {
                                val face = faces.first()
                                val bounds = face.boundingBox
                                val centerX = bounds.exactCenterX()
                                val centerY = bounds.exactCenterY()

                                val isCenteredX = centerX > imgWidth * 0.3f && centerX < imgWidth * 0.7f
                                val isCenteredY = centerY > imgHeight * 0.3f && centerY < imgHeight * 0.7f
                                val isBigEnough = bounds.width() > imgWidth * 0.35f

                                if (isCenteredX && isCenteredY && isBigEnough) {
                                    mainExecutor.execute { onFaceFound() }
                                    isProcessingExtraction = true

                                    cameraExecutor.execute {
                                        try {
                                            // KUNCI PERBAIKAN 2: Gunakan toBitmap() bawaan yang sudah mendukung YUV pada CameraX 1.3+
                                            val originalBitmap = imageProxy.toBitmap()
                                            val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                                            val rotatedBitmap = Bitmap.createBitmap(originalBitmap, 0, 0, originalBitmap.width, originalBitmap.height, matrix, true)

                                            // KUNCI PERBAIKAN 3: Perhitungan bounding box absolut (anti minus dan anti 0)
                                            val left = maxOf(0, bounds.left)
                                            val top = maxOf(0, bounds.top)
                                            val right = minOf(rotatedBitmap.width, bounds.right)
                                            val bottom = minOf(rotatedBitmap.height, bounds.bottom)

                                            val width = right - left
                                            val height = bottom - top

                                            if (width > 0 && height > 0) {
                                                val faceBitmap = Bitmap.createBitmap(rotatedBitmap, left, top, width, height)
                                                val descriptor = faceNetHelper.getFaceDescriptor(faceBitmap)

                                                if (descriptor != null) {
                                                    mainExecutor.execute { onFaceExtracted(descriptor) }
                                                } else {
                                                    mainExecutor.execute {
                                                        Toast.makeText(context, "Gagal Ekstrak Data Wajah", Toast.LENGTH_SHORT).show()
                                                        isProcessingExtraction = false
                                                    }
                                                }
                                            } else {
                                                mainExecutor.execute { isProcessingExtraction = false }
                                            }
                                        } catch (e: Exception) {
                                            Log.e("FaceNet", "Error crop wajah: ${e.message}")
                                            mainExecutor.execute { isProcessingExtraction = false }
                                        } finally {
                                            imageProxy.close()
                                        }
                                    }
                                } else {
                                    mainExecutor.execute { onFaceLost() }
                                    imageProxy.close()
                                }
                            } else {
                                mainExecutor.execute { onFaceLost() }
                                imageProxy.close()
                            }
                        }
                        .addOnFailureListener {
                            mainExecutor.execute { onFaceLost() }
                            imageProxy.close()
                        }
                }

                val cameraSelector = try { if (cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA } catch (e: Exception) { CameraSelector.DEFAULT_BACK_CAMERA }
                try {
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(lifecycleOwner, cameraSelector, preview, imageAnalysis)
                } catch (e: Exception) { Log.e("Camera", "Error", e) }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        },
        modifier = Modifier.fillMaxSize()
    )
}