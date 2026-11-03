package id.sch.smanegeri1babatlmg.presensi.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import javax.inject.Inject

/**
 * Saat permintaan gagal tanpa respons, periksa kondisi jaringan HP agar pesan error menyebut
 * penyebabnya (tidak ada koneksi, WiFi tanpa internet, DNS Pribadi rusak, dll.), bukan sekadar
 * "tidak dapat terhubung". Hanya membaca status jaringan; permintaan tidak diubah.
 */
class NetworkDiagnosticsInterceptor @Inject constructor(
    @ApplicationContext private val context: Context
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response =
        try {
            chain.proceed(chain.request())
        } catch (e: IOException) {
            // Pembatalan (coroutine dibatalkan) bukan masalah jaringan: teruskan apa adanya.
            if (e is NetworkProblemException || chain.call().isCanceled()) throw e
            throw NetworkProblemException(diagnose(e), e)
        }

    private fun diagnose(e: IOException): NetworkProblem {
        val fromException = NetworkErrors.classify(e)
        val fallback = fromException ?: NetworkProblem.INTERRUPTED
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return fallback
        val (caps, strictPrivateDns) = runCatching {
            val network = cm.activeNetwork
            val capabilities = network?.let(cm::getNetworkCapabilities)
            // DNS Pribadi mode "nama host" (mis. dns.adguard.com): bila jaringan memblokirnya, semua
            // nama domain gagal di-resolve walaupun internet via IP tetap jalan.
            val strict = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                network?.let(cm::getLinkProperties)?.privateDnsServerName != null
            capabilities to strict
        }.getOrElse { return fallback }

        val validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        return when {
            caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) -> NetworkProblem.NO_CONNECTION
            strictPrivateDns && (!validated || fromException == NetworkProblem.SERVER_NOT_FOUND) -> NetworkProblem.PRIVATE_DNS_BROKEN
            !validated -> NetworkProblem.NO_INTERNET_ACCESS
            else -> fallback
        }
    }
}
