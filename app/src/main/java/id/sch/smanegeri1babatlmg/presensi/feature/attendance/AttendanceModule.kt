package id.sch.smanegeri1babatlmg.presensi.feature.attendance

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AttendanceModule {
    @Binds
    abstract fun bindFaceEnrollmentRepository(
        impl: id.sch.smanegeri1babatlmg.presensi.feature.enrollment.FaceEnrollmentRepositoryImpl
    ): id.sch.smanegeri1babatlmg.presensi.feature.enrollment.FaceEnrollmentRepository

    @Binds
    @Singleton
    abstract fun bindAttendanceRepository(
        impl: AttendanceRepositoryImpl
    ): AttendanceRepository
}
