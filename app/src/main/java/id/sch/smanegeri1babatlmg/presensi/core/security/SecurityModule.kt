package id.sch.smanegeri1babatlmg.presensi.core.security

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SecurityModule {

    @Binds
    @Singleton
    abstract fun bindSecureTokenStorage(
        encryptedTokenStorage: EncryptedTokenStorage
    ): SecureTokenStorage

    @Binds
    @Singleton
    abstract fun bindSecureDeviceStorage(
        encryptedDeviceStorage: EncryptedDeviceStorage
    ): SecureDeviceStorage
}
