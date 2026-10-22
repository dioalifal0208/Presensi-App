package id.sch.smanegeri1babatlmg.presensi.core.network

import id.sch.smanegeri1babatlmg.presensi.core.update.AppUpdateRequirement
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class AppVersionInterceptorTest {
    private val server = MockWebServer()
    private val required = mutableListOf<AppUpdateRequirement>()
    private val client = OkHttpClient.Builder()
        .addInterceptor(AppVersionInterceptor(7, "1.4.0") { required += it })
        .build()

    @Before fun setUp() = server.start()
    @After fun tearDown() = server.shutdown()

    private fun call(): String? = client.newCall(Request.Builder().url(server.url("/api/v1/me/state")).build())
        .execute().use { it.body?.string() }

    @Test
    fun sendsVersionHeadersOnEveryRequest() {
        server.enqueue(MockResponse().setBody("{}"))

        call()

        val request = server.takeRequest()
        assertEquals("7", request.getHeader("X-App-Version-Code"))
        assertEquals("1.4.0", request.getHeader("X-App-Version-Name"))
        assertEquals(emptyList<AppUpdateRequirement>(), required)
    }

    @Test
    fun updateRequiredResponseOpensTheGateAndKeepsTheBodyReadable() {
        val body = """{"status":"error","code":"app_update_required","message":"Perbarui dulu.","data":{"update_url":"https://example.test/app.apk"}}"""
        server.enqueue(MockResponse().setResponseCode(426).setBody(body))

        assertEquals(body, call())
        assertEquals(listOf(AppUpdateRequirement("Perbarui dulu.", "https://example.test/app.apk")), required)
    }

    @Test
    fun otherUpgradeResponsesDoNotOpenTheGate() {
        server.enqueue(MockResponse().setResponseCode(426).setBody("""{"status":"face_model_mismatch","message":"Model beda."}"""))

        call()

        assertNull(required.firstOrNull())
    }
}
