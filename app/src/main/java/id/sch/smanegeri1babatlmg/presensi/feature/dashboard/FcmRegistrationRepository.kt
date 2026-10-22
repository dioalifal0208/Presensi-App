package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import com.google.firebase.messaging.FirebaseMessaging
import id.sch.smanegeri1babatlmg.presensi.core.network.api.FcmApi
import id.sch.smanegeri1babatlmg.presensi.core.network.dto.FcmTokenRequest
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.core.security.SecureTokenStorage
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.tasks.await
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

interface FcmRegistrationRepository {
    suspend fun registerToken(token: String? = null): Boolean
    suspend fun unregisterCurrentToken()
}

@Singleton
class FcmRegistrationRepositoryImpl @Inject constructor(
    private val fcmApi: FcmApi,
    private val tokenStorage: SecureTokenStorage,
    private val tokenProvider: AuthTokenProvider,
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context
) : FcmRegistrationRepository {

    override suspend fun registerToken(token: String?): Boolean {
        if (com.google.firebase.FirebaseApp.getApps(context).isEmpty()) return false
        val authToken = tokenProvider.token?.takeIf { it.isNotBlank() }
            ?: tokenStorage.getToken().firstOrNull()?.takeIf { it.isNotBlank() }
            ?: return false
        tokenProvider.token = authToken

        val generation = tokenProvider.generation
        val fcmToken = token ?: FirebaseMessaging.getInstance().token.await()
        if (generation != tokenProvider.generation) return false
        ensureSuccessful(fcmApi.registerToken(FcmTokenRequest(fcmToken)))
        FirebaseMessaging.getInstance()
            .subscribeToTopic(WORKCODE_UPDATES_TOPIC)
            .await()
        return true
    }

    override suspend fun unregisterCurrentToken() {
        try { ensureSuccessful(fcmApi.unregisterToken()) } finally {
            if (com.google.firebase.FirebaseApp.getApps(context).isNotEmpty()) {
        FirebaseMessaging.getInstance()
            .unsubscribeFromTopic(WORKCODE_UPDATES_TOPIC)
            .await()
            }
        }
    }

    private fun ensureSuccessful(response: retrofit2.Response<*>) {
        (response.body() as? java.io.Closeable)?.close()
        if (!response.isSuccessful) throw HttpException(response)
    }

    private companion object {
        const val WORKCODE_UPDATES_TOPIC = "workcode-updates"
    }
}
