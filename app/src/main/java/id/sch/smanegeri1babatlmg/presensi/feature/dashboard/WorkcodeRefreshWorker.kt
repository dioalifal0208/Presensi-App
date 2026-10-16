package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.EntryPoints
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.hilt.android.qualifiers.ApplicationContext
import id.sch.smanegeri1babatlmg.presensi.feature.auth.AuthRepository
import java.util.concurrent.TimeUnit

class WorkcodeRefreshWorker(
    @ApplicationContext context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val dependencies = EntryPoints.get(
            applicationContext,
            WorkcodeRefreshDependencies::class.java
        )
        if (!dependencies.authRepository.hasToken()) return Result.success()

        return when (val result = dependencies.workcodeRepository.getActiveWorkcode(forceRefresh = true)) {
            is WorkcodeResult.Success -> Result.success()
            is WorkcodeResult.Error -> if (result.isUnauthorized || result.isForbidden) {
                Result.success()
            } else {
                Result.retry()
            }
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "workcode-background-refresh"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<WorkcodeRefreshWorker>(
                repeatInterval = 15,
                repeatIntervalTimeUnit = TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WorkcodeRefreshDependencies {
    val authRepository: AuthRepository
    val workcodeRepository: WorkcodeRepository
}
