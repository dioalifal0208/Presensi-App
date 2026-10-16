package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import dagger.hilt.android.AndroidEntryPoint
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

    override fun onMessageReceived(message: com.google.firebase.messaging.RemoteMessage) {
        if (message.data.isNotEmpty()) {
            WorkcodeUpdateSignal.notifyChanged()
        }
    }

    override fun onNewToken(token: String) {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                fcmRegistrationRepository.registerToken(token)
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                Log.w(TAG, "Unable to register refreshed FCM token; it will retry when the app opens.", exception)
            }
        }
    }

    private companion object {
        const val TAG = "WorkcodeFCM"
    }
}
