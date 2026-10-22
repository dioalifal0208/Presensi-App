package id.sch.smanegeri1babatlmg.presensi.core.network

import okhttp3.*
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.*
import org.junit.Assert.*
import org.junit.Test

class SafeLoggingInterceptorTest {
    @Test fun logsNeverContainCredentialUrlOrBiometricPayloadEvenInDebug() {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setBody("""{"token":"response-secret","descriptors":[1,2]}"""))
            val messages = mutableListOf<String>()
            val client = OkHttpClient.Builder().addInterceptor(SafeLoggingInterceptor(true) { messages += it }).build()
            val request = Request.Builder().url(server.url("/me/face-enrollment?signature=private-signature"))
                .header("Authorization", "Bearer private-token")
                .post("""{"descriptors":[1,2],"photo":"private-photo","token":"private-fcm"}""".toRequestBody()).build()
            client.newCall(request).execute().use { it.body!!.string() }
            assertEquals(listOf("HTTP POST: 200"), messages)
        } finally { server.shutdown() }
    }
    @Test fun releaseLoggingIsEmpty() {
        val server = MockWebServer(); server.start()
        try {
            server.enqueue(MockResponse())
            val messages = mutableListOf<String>()
            val client = OkHttpClient.Builder().addInterceptor(SafeLoggingInterceptor(false) { messages += it }).build()
            client.newCall(Request.Builder().url(server.url("/")).build()).execute().close()
            assertTrue(messages.isEmpty())
        } finally { server.shutdown() }
    }
}
