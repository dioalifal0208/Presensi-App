package id.sch.smanegeri1babatlmg.presensi.core.network

import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException

class NetworkErrorsTest {
    private fun http(code: Int) = HttpException(Response.error<Any>(code, "".toResponseBody()))

    @Test
    fun `diagnosed problem keeps its own message`() {
        val e = NetworkProblemException(NetworkProblem.NO_CONNECTION, IOException())
        assertEquals(NetworkProblem.NO_CONNECTION.message, NetworkErrors.message(e))
        val dns = NetworkProblemException(NetworkProblem.PRIVATE_DNS_BROKEN, UnknownHostException())
        assertEquals(NetworkProblem.PRIVATE_DNS_BROKEN.message, NetworkErrors.describe(dns, "fallback"))
    }

    @Test
    fun `raw exceptions are classified by type`() {
        assertEquals(NetworkProblem.TIMEOUT.message, NetworkErrors.message(SocketTimeoutException()))
        assertEquals(NetworkProblem.SERVER_NOT_FOUND.message, NetworkErrors.message(UnknownHostException()))
        assertEquals(NetworkProblem.SERVER_UNREACHABLE.message, NetworkErrors.message(ConnectException()))
        assertEquals(NetworkProblem.SECURE_CONNECTION.message, NetworkErrors.message(SSLHandshakeException("x")))
        assertEquals(NetworkErrors.DEFAULT, NetworkErrors.message(IOException()))
    }

    @Test
    fun `http codes get specific messages`() {
        assertEquals("Server sedang dalam pemeliharaan. Coba lagi beberapa menit lagi.", NetworkErrors.describe(http(503), "f"))
        assertEquals("Server sedang mengalami gangguan (kode 500). Coba lagi nanti.", NetworkErrors.describe(http(500), "f"))
        assertEquals("Terlalu banyak permintaan. Tunggu sebentar lalu coba lagi.", NetworkErrors.describe(http(429), "f"))
        assertEquals("f", NetworkErrors.describe(http(400), "f"))
        assertEquals("f", NetworkErrors.describe(IllegalStateException(), "f"))
    }
}
