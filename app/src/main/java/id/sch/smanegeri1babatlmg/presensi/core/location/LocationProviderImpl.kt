package id.sch.smanegeri1babatlmg.presensi.core.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class LocationProviderImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val fusedLocationClient: FusedLocationProviderClient
) : LocationProvider {

    @SuppressLint("MissingPermission")
    override suspend fun getCurrentLocation(): LocationResult {
        if (!hasLocationPermission()) {
            return LocationResult.Error("Izin lokasi diperlukan untuk presensi.")
        }

        if (!isGpsEnabled()) {
            return LocationResult.Error("GPS tidak aktif. Silakan nyalakan GPS Anda.")
        }

        return try {
            val location = withTimeoutOrNull(15_000L) {
                awaitCurrentLocation()
            }

            if (location == null) {
                LocationResult.Error("Waktu pengambilan lokasi habis. Coba lagi.")
            } else if (isLocationMocked(location)) {
                LocationResult.Error("Lokasi palsu terdeteksi. Harap matikan aplikasi Fake GPS!")
            } else if (location.accuracy > MAX_LOCATION_ACCURACY_METERS) {
                LocationResult.Error("Akurasi GPS terlalu rendah. Pindah ke area terbuka lalu coba lagi.")
            } else {
                LocationResult.Success(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    accuracy = location.accuracy
                )
            }
        } catch (e: Exception) {
            LocationResult.Error(e.message ?: "Gagal mengambil lokasi.")
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun awaitCurrentLocation(): Location? = suspendCancellableCoroutine { continuation ->
        val cancellationTokenSource = CancellationTokenSource()

        fusedLocationClient.getCurrentLocation(
            Priority.PRIORITY_HIGH_ACCURACY,
            cancellationTokenSource.token
        ).addOnSuccessListener { location ->
            if (continuation.isActive) {
                continuation.resume(location)
            }
        }.addOnFailureListener {
            if (continuation.isActive) {
                continuation.resume(null)
            }
        }

        continuation.invokeOnCancellation {
            cancellationTokenSource.cancel()
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fineLocation = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarseLocation = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fineLocation || coarseLocation
    }

    private fun isGpsEnabled(): Boolean {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }

    private fun isLocationMocked(location: Location): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            location.isMock
        } else {
            @Suppress("DEPRECATION")
            location.isFromMockProvider
        }
    }

    private companion object {
        const val MAX_LOCATION_ACCURACY_METERS = 120f
    }
}