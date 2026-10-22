package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import android.location.Location
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Place
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import com.google.android.gms.maps.model.BitmapDescriptor
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import id.sch.smanegeri1babatlmg.presensi.core.ui.components.AppCard
import id.sch.smanegeri1babatlmg.presensi.core.ui.components.StatusPill
import id.sch.smanegeri1babatlmg.presensi.core.ui.components.StatusTone
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sinh
import kotlin.math.tan

/** Lokasi area presensi dan posisi pengguna (bila sudah diketahui). */
data class AttendanceArea(
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Double,
    val userLatitude: Double?,
    val userLongitude: Double?
) {
    /** Jarak pengguna ke titik pusat (meter), atau null bila lokasi belum ada. */
    val userDistanceMeters: Float?
        get() {
            if (userLatitude == null || userLongitude == null) return null
            val result = FloatArray(1)
            Location.distanceBetween(latitude, longitude, userLatitude, userLongitude, result)
            return result[0]
        }
}

/**
 * Kartu peta ringkas di beranda; diketuk untuk membuka peta layar penuh.
 * Peta mengisi sisa tinggi kartu, jadi tinggi kartu ditentukan oleh [modifier] (mis. weight di beranda).
 */
@Composable
fun AttendanceMapCard(area: AttendanceArea, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    val distance = area.userDistanceMeters

    AppCard(modifier = modifier, onClick = { expanded = true }, contentPadding = PaddingValues(0.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(6.dp)
                .clip(MaterialTheme.shapes.medium)
        ) {
            AttendanceMap(area, interactive = false, edgePaddingDp = 18f)
            // Kiri atas: logo Google di kiri bawah wajib tetap terlihat (ketentuan Maps Platform).
            MapLegend(Modifier.align(Alignment.TopStart).padding(8.dp))
            Surface(
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).size(32.dp),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.OpenInFull, contentDescription = "Perbesar peta", modifier = Modifier.size(16.dp))
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Area presensi", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Radius ${area.radiusMeters.toInt()} m" + (distance?.let { " · Jarak ${formatDistance(it)}" } ?: ""),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            when {
                distance == null -> StatusPill("Mencari lokasi", StatusTone.Neutral)
                distance <= area.radiusMeters -> StatusPill("Di dalam area", StatusTone.Success)
                else -> StatusPill("Di luar area", StatusTone.Warning)
            }
        }
    }

    if (expanded) {
        Dialog(onDismissRequest = { expanded = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize()) {
                AttendanceMap(area, interactive = true, edgePaddingDp = MAP_EDGE_PADDING_DP)
                MapLegend(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(16.dp))
                FilledTonalIconButton(
                    onClick = { expanded = false },
                    modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp)
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "Tutup peta")
                }
            }
        }
    }
}

/** Warna titik lokasi pengguna (biru gaya Google Maps) dan pin titik presensi. */
private val UserDotColor = Color(0xFF1A73E8)
private val AttendancePinColor = Color(0xFFEA4335)

private const val CAMERA_MIN_MOVE_METERS = 15f
private const val CAMERA_MIN_ZOOM_CHANGE = 0.25f

/** Keterangan ikon peta: titik biru = lokasi Anda, pin merah = titik presensi. */
@Composable
private fun MapLegend(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        shadowElevation = 2.dp
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(12.dp)
                    .background(Color.White, CircleShape)
                    .padding(2.dp)
                    .background(UserDotColor, CircleShape)
            )
            Spacer(Modifier.width(6.dp))
            Text("Lokasi Anda", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.width(12.dp))
            Icon(Icons.Filled.Place, contentDescription = null, tint = AttendancePinColor, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Titik presensi", style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Titik biru berbingkai putih dengan lingkaran lembut, seperti penanda lokasi di Google Maps. */
private fun userLocationDot(density: Float): BitmapDescriptor {
    val size = (28 * density).toInt()
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val c = size / 2f
    paint.color = UserDotColor.copy(alpha = 0.22f).toArgb()
    canvas.drawCircle(c, c, c, paint)
    paint.color = android.graphics.Color.WHITE
    canvas.drawCircle(c, c, 8 * density, paint)
    paint.color = UserDotColor.toArgb()
    canvas.drawCircle(c, c, 5.5f * density, paint)
    return BitmapDescriptorFactory.fromBitmap(bitmap)
}

private fun formatDistance(meters: Float): String =
    if (meters >= 1000) "%.1f km".format(meters / 1000) else "${meters.toInt()} m"

@Composable
private fun AttendanceMap(area: AttendanceArea, interactive: Boolean, edgePaddingDp: Float) {
    val center = LatLng(area.latitude, area.longitude)
    val cameraPositionState = rememberCameraPositionState()
    val primary = MaterialTheme.colorScheme.primary
    val density = LocalDensity.current.density

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Level zoom Google Maps didefinisikan dalam dp (dunia = 256 * 2^zoom dp), bukan piksel fisik.
        val widthDp = maxWidth.value
        val heightDp = maxHeight.value
        val camera = remember(area, widthDp, heightDp, edgePaddingDp) {
            attendanceMapCamera(
                latitude = area.latitude,
                longitude = area.longitude,
                radiusMeters = area.radiusMeters,
                viewportWidthDp = widthDp,
                viewportHeightDp = heightDp,
                occludedBottomDp = 0f,
                occludedTopDp = 0f,
                edgePaddingDp = edgePaddingDp,
                userLatitude = area.userLatitude,
                userLongitude = area.userLongitude
            )
        }

        // Posisi pertama langsung tepat (tanpa animasi dari tampilan dunia). Status disimpan
        // (rememberSaveable, seperti posisi kamera) sehingga kembali ke beranda tidak menggeser peta lagi.
        // Pergeseran GPS kecil diabaikan; kamera hanya dianimasikan bila perubahannya berarti.
        var hasPlacedCamera by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(camera) {
            val target = LatLng(camera.targetLatitude, camera.targetLongitude)
            val update = CameraUpdateFactory.newLatLngZoom(target, camera.zoom)
            if (!hasPlacedCamera) {
                cameraPositionState.move(update)
                hasPlacedCamera = true
                return@LaunchedEffect
            }
            val current = cameraPositionState.position
            val moved = FloatArray(1).also {
                Location.distanceBetween(current.target.latitude, current.target.longitude, target.latitude, target.longitude, it)
            }[0]
            if (moved > CAMERA_MIN_MOVE_METERS || kotlin.math.abs(current.zoom - camera.zoom) > CAMERA_MIN_ZOOM_CHANGE) {
                cameraPositionState.animate(update = update, durationMs = 600)
            }
        }

        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            uiSettings = MapUiSettings(
                zoomControlsEnabled = false,
                mapToolbarEnabled = false,
                compassEnabled = false,
                myLocationButtonEnabled = false,
                scrollGesturesEnabled = interactive,
                zoomGesturesEnabled = interactive,
                tiltGesturesEnabled = false,
                rotationGesturesEnabled = false
            )
        ) {
            Circle(
                center = center,
                radius = area.radiusMeters,
                fillColor = primary.copy(alpha = 0.14f),
                strokeColor = primary,
                strokeWidth = 3f
            )
            Marker(
                state = MarkerState(position = center),
                title = "Titik presensi",
                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)
            )
            if (area.userLatitude != null && area.userLongitude != null) {
                val userDot = remember(density) { userLocationDot(density) }
                Marker(
                    state = MarkerState(position = LatLng(area.userLatitude, area.userLongitude)),
                    title = "Lokasi Anda",
                    icon = userDot,
                    anchor = Offset(0.5f, 0.5f),
                    zIndex = 1f
                )
            }
        }
    }
}

internal data class AttendanceMapCamera(
    val targetLatitude: Double,
    val targetLongitude: Double,
    val zoom: Float
)

/** Jarak lingkaran radius presensi ke tepi area peta yang terlihat. */
internal const val MAP_EDGE_PADDING_DP = 24f

/**
 * Posisi kamera agar seluruh lingkaran radius presensi (dan lokasi pengguna) terlihat di area peta
 * yang tidak tertutup header/bottom sheet. Semua ukuran dalam dp, satuan yang dipakai level zoom Google Maps.
 */
internal fun attendanceMapCamera(
    latitude: Double,
    longitude: Double,
    radiusMeters: Double,
    viewportWidthDp: Float,
    viewportHeightDp: Float,
    occludedBottomDp: Float,
    occludedTopDp: Float = 0f,
    edgePaddingDp: Float = MAP_EDGE_PADDING_DP,
    userLatitude: Double? = null,
    userLongitude: Double? = null
): AttendanceMapCamera {
    val safeRadiusMeters = radiusMeters.coerceAtLeast(1.0)
    val safeWidth = viewportWidthDp.coerceAtLeast(1f)
    val safeHeight = viewportHeightDp.coerceAtLeast(1f)
    val padding = edgePaddingDp.coerceAtLeast(0f)
    val top = (occludedTopDp + padding).coerceIn(0f, safeHeight - 1f)
    val bottom = (occludedBottomDp + padding).coerceIn(0f, safeHeight - top - 1f)
    val availableWidth = (safeWidth - 2 * padding).coerceAtLeast(1f)
    val availableHeight = (safeHeight - top - bottom).coerceAtLeast(1f)

    val safeLatitude = latitude.coerceIn(-85.0, 85.0)
    val latitudeRadius = safeRadiusMeters / 111_320.0
    val longitudeRadius = safeRadiusMeters /
        (111_320.0 * cos(Math.toRadians(safeLatitude)).coerceAtLeast(0.01))
    val centerX = (longitude + 180.0) / 360.0
    val minX = centerX - longitudeRadius / 360.0
    val maxX = centerX + longitudeRadius / 360.0
    // Y Mercator mengecil saat lintang naik: batas utara memberi Y terkecil.
    var minY = mercatorY((safeLatitude + latitudeRadius).coerceIn(-85.0, 85.0))
    var maxY = mercatorY((safeLatitude - latitudeRadius).coerceIn(-85.0, 85.0))

    if (userLatitude != null && userLongitude != null &&
        userLatitude.isFinite() && userLongitude.isFinite()
    ) {
        val longitudeOffset = ((userLongitude - longitude + 540.0) % 360.0) - 180.0
        val userX = centerX + longitudeOffset / 360.0
        val userY = mercatorY(userLatitude.coerceIn(-85.0, 85.0))
        minY = minOf(minY, userY)
        maxY = maxOf(maxY, userY)
        val boundsMinX = minOf(minX, userX)
        val boundsMaxX = maxOf(maxX, userX)
        val spanX = (boundsMaxX - boundsMinX).coerceAtLeast(1e-9)
        val spanY = (maxY - minY).coerceAtLeast(1e-9)
        val zoom = minOf(
            ln(availableWidth / (256.0 * spanX)) / ln(2.0),
            ln(availableHeight / (256.0 * spanY)) / ln(2.0)
        ).toFloat().coerceIn(0f, 20f)
        val worldSize = 256.0 * 2.0.pow(zoom.toDouble())
        val boundsCenterX = (boundsMinX + boundsMaxX) / 2.0
        val boundsCenterY = (minY + maxY) / 2.0
        val visibleCenterY = (top + safeHeight - bottom) / 2.0
        val targetY = boundsCenterY - (visibleCenterY - safeHeight / 2.0) / worldSize
        val targetLongitude = ((boundsCenterX * 360.0 + 360.0) % 360.0) - 180.0
        return AttendanceMapCamera(
            targetLatitude = mercatorLatitude(targetY).coerceIn(-85.0, 85.0),
            targetLongitude = targetLongitude,
            zoom = zoom
        )
    }

    val spanX = (maxX - minX).coerceAtLeast(1e-9)
    val spanY = (maxY - minY).coerceAtLeast(1e-9)
    val zoom = minOf(
        ln(availableWidth / (256.0 * spanX)) / ln(2.0),
        ln(availableHeight / (256.0 * spanY)) / ln(2.0)
    ).toFloat().coerceIn(0f, 20f)
    val worldSize = 256.0 * 2.0.pow(zoom.toDouble())
    val boundsCenterY = (minY + maxY) / 2.0
    val visibleCenterY = (top + safeHeight - bottom) / 2.0
    val targetY = boundsCenterY - (visibleCenterY - safeHeight / 2.0) / worldSize
    return AttendanceMapCamera(
        targetLatitude = mercatorLatitude(targetY).coerceIn(-85.0, 85.0),
        targetLongitude = longitude,
        zoom = zoom
    )
}

private fun mercatorY(latitude: Double): Double {
    val radians = Math.toRadians(latitude.coerceIn(-85.0, 85.0))
    return (1.0 - ln(tan(radians) + 1.0 / cos(radians)) / Math.PI) / 2.0
}

private fun mercatorLatitude(y: Double): Double =
    Math.toDegrees(atan(sinh(Math.PI * (1.0 - 2.0 * y))))

