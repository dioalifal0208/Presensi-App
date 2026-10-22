package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class WorkcodeModule {

    @Binds
    @Singleton
    abstract fun bindWorkcodeRepository(
        impl: WorkcodeRepositoryImpl
    ): WorkcodeRepository

    @Binds
    @Singleton
    abstract fun bindAttendanceStateRepository(
        impl: AttendanceStateRepositoryImpl
    ): AttendanceStateRepository

    @Binds
    @Singleton
    abstract fun bindFcmRegistrationRepository(
        impl: FcmRegistrationRepositoryImpl
    ): FcmRegistrationRepository
}
