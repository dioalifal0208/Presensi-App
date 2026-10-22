package id.sch.smanegeri1babatlmg.presensi

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import id.sch.smanegeri1babatlmg.presensi.feature.sync.AppVisibilityTracker
import id.sch.smanegeri1babatlmg.presensi.feature.sync.StateRefreshWorker
import id.sch.smanegeri1babatlmg.presensi.feature.sync.SyncCoordinator
import javax.inject.Inject

@HiltAndroidApp
class PresensiApp : Application() {

    @Inject lateinit var visibilityTracker: AppVisibilityTracker
    @Inject lateinit var syncCoordinator: SyncCoordinator
    @Inject lateinit var tokenProvider: id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider

    override fun onCreate() {
        super.onCreate()
        // Setiap kali aplikasi kembali ke depan, ambil ulang /me/state (ETag membuatnya murah).
        visibilityTracker.setOnForegroundListener { syncCoordinator.onAppForeground() }
        androidx.lifecycle.ProcessLifecycleOwner.get().lifecycle.addObserver(visibilityTracker)
        StateRefreshWorker.cancelLegacyPeriodicWork(this)
        tokenProvider.onSessionChanged {
            if (tokenProvider.token == null) {
                syncCoordinator.cancel()
                androidx.work.WorkManager.getInstance(this).cancelUniqueWork("attendance-state-refresh")
            }
        }
    }
}
