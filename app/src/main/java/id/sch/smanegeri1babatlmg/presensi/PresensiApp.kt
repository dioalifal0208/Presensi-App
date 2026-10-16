package id.sch.smanegeri1babatlmg.presensi

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.WorkcodeRefreshWorker

@HiltAndroidApp
class PresensiApp : Application() {
    override fun onCreate() {
        super.onCreate()
        WorkcodeRefreshWorker.schedule(this)
    }
}
