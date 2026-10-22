package id.sch.smanegeri1babatlmg.presensi.feature.sync

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.EntryPoints
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import id.sch.smanegeri1babatlmg.presensi.feature.auth.AuthRepository
import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.AttendanceStateRepository
import id.sch.smanegeri1babatlmg.presensi.feature.dashboard.AttendanceStateResult
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mengambil ulang /me/state saat pesan FCM datang ketika aplikasi di latar belakang, sehingga
 * status sudah segar ketika aplikasi dibuka. Snapshot hanya disimpan di memori proses.
 */
class StateRefreshWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val dependencies = EntryPoints.get(applicationContext, StateRefreshDependencies::class.java)
        if (!dependencies.authRepository.hasToken()) return Result.success()

        return when (val result = dependencies.attendanceStateRepository.refresh()) {
            is AttendanceStateResult.Success -> Result.success()
            is AttendanceStateResult.Error ->
                if (result.isUnauthorized || result.isForbidden || runAttemptCount >= MAX_ATTEMPTS) {
                    Result.success()
                } else {
                    Result.retry()
                }
        }
    }

    // Wajib untuk expedited work di Android < 12 (dijalankan sebagai foreground service singkat).
    override suspend fun getForegroundInfo(): ForegroundInfo {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        if (manager != null && manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Sinkronisasi presensi", NotificationManager.IMPORTANCE_MIN)
            )
        }
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("Memperbarui status presensi")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .build()
        return ForegroundInfo(NOTIFICATION_ID, notification)
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "attendance-state-refresh"
        private const val LEGACY_PERIODIC_WORK_NAME = "workcode-background-refresh"
        private const val CHANNEL_ID = "attendance_sync"
        private const val NOTIFICATION_ID = 4107
        private const val MAX_ATTEMPTS = 3

        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<StateRefreshWorker>()
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                )
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                request
            )
        }

        /** Job periodik lama hanya mengisi cache memori yang tidak pernah dibaca; hentikan. */
        fun cancelLegacyPeriodicWork(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(LEGACY_PERIODIC_WORK_NAME)
        }
    }
}

@Singleton
class WorkManagerStateRefresher @Inject constructor(
    @ApplicationContext private val context: Context
) : BackgroundStateRefresher {
    override fun enqueueRefresh() {
        StateRefreshWorker.enqueue(context)
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface StateRefreshDependencies {
    val authRepository: AuthRepository
    val attendanceStateRepository: AttendanceStateRepository
}
