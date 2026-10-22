package id.sch.smanegeri1babatlmg.presensi.feature.profile

import coil.ImageLoader
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.feature.auth.AuthRepositoryImpl
import id.sch.smanegeri1babatlmg.presensi.feature.auth.FakeAuthApi
import id.sch.smanegeri1babatlmg.presensi.feature.auth.FakeSecureTokenStorage
import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.FakeFcmRegistrationRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var api: FakeAuthApi
    private lateinit var viewModel: ProfileViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        api = FakeAuthApi()
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun start() {
        val storage = FakeSecureTokenStorage()
        storage.saveToken("session")
        val provider = AuthTokenProvider()
        // The ViewModel only exposes this reference; image loading is a UI concern.
        val loader = Proxy.newProxyInstance(
            ImageLoader::class.java.classLoader, arrayOf(ImageLoader::class.java)
        ) { _, _, _ -> null } as ImageLoader
        api.photoResult = Result.success(Json.parseToJsonElement("""
            {"data":{"photo_url":"/active.jpg","face_status":"approved",
            "photo_change_request":null,"has_pending_photo_change":false}}
        """.trimIndent()))
        viewModel = ProfileViewModel(
            AuthRepositoryImpl(api, storage, provider, FakeFcmRegistrationRepository()),
            ProfileRepository(api, storage, provider), loader
        )
        dispatcher.scheduler.advanceUntilIdle()
    }

    @Test
    fun successfulReceipt_staysPendingWhenFollowupGetFails_andPreventsDuplicate() = runTest {
        start()
        api.photoChangeResult = Result.success(Response.success(Json.parseToJsonElement("""
            {"data":{"photo_change_request":{"status":"pending"},"has_pending_photo_change":true}}
        """.trimIndent())))
        api.photoResult = Result.failure(IOException())
        val upload = PhotoUpload(byteArrayOf(1, 2, 3), "photo.jpg", "image/jpeg")
        viewModel.submitPhotoChange(upload)
        viewModel.submitPhotoChange(PhotoUpload(byteArrayOf(4), "duplicate.jpg", "image/jpeg"))
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, api.photoChangeCalls)
        assertEquals("approved", viewModel.photoState?.faceStatus)
        assertEquals("pending", viewModel.photoState?.requestStatus)
        assertTrue(viewModel.photoState?.hasPendingRequest == true)
        assertTrue(viewModel.photoState?.activePhotoUrl?.endsWith("/active.jpg") == true)
        assertTrue(upload.bytes.all { it == 0.toByte() })
        assertFalse(viewModel.isSubmittingPhoto)
    }

    @Test
    fun failedPost_erasesPhotoWithoutRetryOrChangingActiveStatus() = runTest {
        start()
        api.photoChangeResult = Result.failure(IOException())
        val upload = PhotoUpload(byteArrayOf(1, 2, 3), "photo.jpg", "image/jpeg")
        viewModel.submitPhotoChange(upload)
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(1, api.photoChangeCalls)
        assertFalse(viewModel.isSubmittingPhoto)
        assertTrue(upload.bytes.all { it == 0.toByte() })
        assertFalse(viewModel.photoState?.hasPendingRequest == true)
        assertEquals("approved", viewModel.photoState?.faceStatus)
    }

    @Test
    fun adminDecision_refreshesRequestStatusWithoutOverwritingActivePhotoOnRejection() = runTest {
        start()
        for (status in listOf("pending", "rejected", "approved")) {
            api.photoResult = Result.success(Json.parseToJsonElement("""
                {"data":{"photo_url":"/active.jpg","face_status":"approved",
                "photo_change_request":{"status":"$status"},"has_pending_photo_change":${status == "pending"}}}
            """.trimIndent()))
            viewModel.loadProfile(forceRefresh = true)
            dispatcher.scheduler.advanceUntilIdle()
            assertEquals(status, viewModel.photoState?.requestStatus)
            assertEquals(status == "pending", viewModel.photoState?.hasPendingRequest)
            assertEquals("approved", viewModel.photoState?.faceStatus)
            assertTrue(viewModel.photoState?.activePhotoUrl?.endsWith("/active.jpg") == true)
        }
    }
}
