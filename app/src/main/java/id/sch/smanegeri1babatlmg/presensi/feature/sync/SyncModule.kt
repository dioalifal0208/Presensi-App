package id.sch.smanegeri1babatlmg.presensi.feature.sync

import dagger.Module
import dagger.Provides
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.AttendanceStateRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SyncModule {

    @Provides
    @Singleton
    fun provideSyncCoordinator(
        stateRepository: AttendanceStateRepository,
        visibilityTracker: AppVisibilityTracker,
        backgroundRefresher: WorkManagerStateRefresher
    ): SyncCoordinator = SyncCoordinator(
        stateRepository = stateRepository,
        visibility = visibilityTracker,
        backgroundRefresher = backgroundRefresher,
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    )
}

/** Akses dari Composable (efek refresh layar Izin/Profil) tanpa mengubah konstruktor ViewModel. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SyncEntryPoint {
    val syncCoordinator: SyncCoordinator
    val attendanceStateRepository: AttendanceStateRepository
    val webSyncRequester: WebSyncRequester
}
