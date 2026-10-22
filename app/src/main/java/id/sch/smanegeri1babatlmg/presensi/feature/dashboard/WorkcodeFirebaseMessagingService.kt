package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import id.sch.smanegeri1babatlmg.presensi.feature.sync.SyncCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class WorkcodeFirebaseMessagingService : FirebaseMessagingService() {

    @Inject
    lateinit var fcmRegistrationRepository: FcmRegistrationRepository

    @Inject
    lateinit var syncCoordinator: SyncCoordinator

    override fun onMessageReceived(message: RemoteMessage) {
        // Pesan data apa pun (state_changed per-user maupun workcode_sync topik) berarti
        // "ambil ulang /me/state". Payload tidak dicatat ke log.
        if (message.data.isNotEmpty()) {
            syncCoordinator.onRemoteMessage(
                data = message.data,
                fromTopic = message.from?.startsWith("/topics/") == true
            )
        }
    }

    override fun onNewToken(token: String) {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                fcmRegistrationRepository.registerToken(token)
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                Log.w(TAG, "Unable to register refreshed FCM token; it will retry when the app opens.")
            }
        }
    }

    private companion object {
        const val TAG = "WorkcodeFCM"
    }
}
