package id.sch.smanegeri1babatlmg.presensi.core.network

import retrofit2.HttpException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/** Penyebab gagal koneksi yang dibedakan untuk pengguna (diagnosis di [NetworkDiagnosticsInterceptor]). */
enum class NetworkProblem(val message: String) {
    NO_CONNECTION("Tidak ada koneksi internet. Nyalakan WiFi atau data seluler, lalu coba lagi."),
    NO_INTERNET_ACCESS("HP terhubung ke jaringan, tetapi jaringan itu tidak memiliki akses internet. Periksa WiFi atau kuota data."),
    PRIVATE_DNS_BROKEN("DNS Pribadi di HP bermasalah sehingga server tidak ditemukan. Ubah DNS Pribadi ke \"Otomatis\" di pengaturan HP."),
    SERVER_NOT_FOUND("Alamat server tidak ditemukan. Periksa koneksi internet lalu coba lagi."),
    TIMEOUT("Waktu koneksi habis. Coba lagi."),
    SERVER_UNREACHABLE("Server tidak dapat dihubungi. Coba lagi beberapa saat lagi."),
    SECURE_CONNECTION("Koneksi aman ke server gagal. Pastikan tanggal dan jam HP sudah benar."),
    INTERRUPTED("Koneksi terputus saat menghubungi server. Coba lagi.")
}

/** IOException yang penyebabnya sudah didiagnosis; tetap IOException agar logika retry tidak berubah. */
class NetworkProblemException(val problem: NetworkProblem, cause: IOException) : IOException(problem.message, cause)

/** Satu sumber pesan error koneksi/HTTP untuk seluruh aplikasi. */
object NetworkErrors {
    const val DEFAULT = "Tidak dapat terhubung ke server."

    /** Pesan untuk kegagalan jaringan (tanpa respons HTTP). */
    fun message(e: IOException): String = when (e) {
        is NetworkProblemException -> e.problem.message
        else -> classify(e)?.message ?: DEFAULT
    }

    /** Diagnosis dari jenis exception saja (tanpa info jaringan HP). */
    internal fun classify(e: IOException): NetworkProblem? = when (e) {
        is SocketTimeoutException -> NetworkProblem.TIMEOUT
        is UnknownHostException -> NetworkProblem.SERVER_NOT_FOUND
        is SSLException -> NetworkProblem.SECURE_CONNECTION
        is ConnectException -> NetworkProblem.SERVER_UNREACHABLE
        else -> null
    }

    /** Pesan umum per kode HTTP; [fallback] untuk kode yang tidak punya arti khusus. */
    fun httpMessage(code: Int, fallback: String): String = when {
        code == 503 -> "Server sedang dalam pemeliharaan. Coba lagi beberapa menit lagi."
        code == 429 -> "Terlalu banyak permintaan. Tunggu sebentar lalu coba lagi."
        code == 404 -> "Layanan tidak ditemukan di server. Perbarui aplikasi atau hubungi admin."
        code in 500..599 -> "Server sedang mengalami gangguan (kode $code). Coba lagi nanti."
        else -> fallback
    }

    /** Error HTTP atau jaringan; selain itu (mis. respons tidak terbaca) memakai [fallback]. */
    fun describe(e: Throwable, fallback: String): String = when (e) {
        is HttpException -> httpMessage(e.code(), fallback)
        is IOException -> message(e)
        else -> fallback
    }
}
