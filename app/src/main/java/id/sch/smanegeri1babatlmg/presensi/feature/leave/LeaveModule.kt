package id.sch.smanegeri1babatlmg.presensi.feature.leave

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class LeaveModule {

    @Binds
    @Singleton
    abstract fun bindLeaveRepository(
        implementation: LeaveRepositoryImpl
    ): LeaveRepository
}
