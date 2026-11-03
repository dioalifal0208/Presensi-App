package id.sch.smanegeri1babatlmg.presensi.core.network

import android.content.Context
import coil.ImageLoader
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import id.sch.smanegeri1babatlmg.presensi.BuildConfig
import id.sch.smanegeri1babatlmg.presensi.core.network.api.AuthApi
import id.sch.smanegeri1babatlmg.presensi.core.network.api.HistoryApi
import id.sch.smanegeri1babatlmg.presensi.core.network.api.LeaveApi
import id.sch.smanegeri1babatlmg.presensi.core.network.api.WorkcodeApi
import id.sch.smanegeri1babatlmg.presensi.core.network.api.AttendanceApi
import id.sch.smanegeri1babatlmg.presensi.core.network.api.FcmApi
import id.sch.smanegeri1babatlmg.presensi.core.network.api.FaceEnrollmentApi
import id.sch.smanegeri1babatlmg.presensi.core.network.api.SyncApi
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import javax.inject.Singleton
import java.util.concurrent.TimeUnit

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideImageLoader(
        @ApplicationContext context: Context,
        okHttpClient: OkHttpClient
    ): ImageLoader = ImageLoader.Builder(context)
        .okHttpClient(OkHttpClient.Builder().build())
        .build()

    @Provides
    @Singleton
    fun provideJson(): Json {
        return Json {
            ignoreUnknownKeys = true
            isLenient = true
        }
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(
        authInterceptor: AuthInterceptor,
        idempotencyKeyInterceptor: IdempotencyKeyInterceptor,
        appVersionInterceptor: AppVersionInterceptor,
        networkDiagnosticsInterceptor: NetworkDiagnosticsInterceptor
    ): OkHttpClient {
        // Payload memuat kredensial, vektor wajah, lokasi presisi, dan dokumen. Logging hanya aktif
        // di build debug, dan endpoint sensitif hanya dicatat header-nya (Authorization disamarkan).
        val loggingInterceptor = SafeLoggingInterceptor(debug = BuildConfig.DEBUG)

        return OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            // Paling luar: membungkus semua kegagalan jaringan dengan diagnosis penyebabnya.
            .addInterceptor(networkDiagnosticsInterceptor)
            .addInterceptor(appVersionInterceptor)
            .addInterceptor(authInterceptor)
            .addInterceptor(idempotencyKeyInterceptor)
            .addInterceptor(loggingInterceptor)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient, json: Json): Retrofit {
        val contentType = "application/json".toMediaType()
        return Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory(contentType))
            .build()
    }

    @Provides
    @Singleton
    fun provideAuthApi(retrofit: Retrofit): AuthApi {
        return retrofit.create(AuthApi::class.java)
    }

    @Provides
    @Singleton
    fun provideWorkcodeApi(retrofit: Retrofit): WorkcodeApi {
        return retrofit.create(WorkcodeApi::class.java)
    }

    @Provides
    @Singleton
    fun provideSyncApi(retrofit: Retrofit): SyncApi {
        return retrofit.create(SyncApi::class.java)
    }

    @Provides
    @Singleton
    fun provideHistoryApi(retrofit: Retrofit): HistoryApi {
        return retrofit.create(HistoryApi::class.java)
    }

    @Provides
    @Singleton
    fun provideLeaveApi(retrofit: Retrofit): LeaveApi {
        return retrofit.create(LeaveApi::class.java)
    }

    @Provides
    @Singleton
    fun provideAttendanceApi(retrofit: Retrofit): AttendanceApi {
        return retrofit.create(AttendanceApi::class.java)
    }

    @Provides
    @Singleton
    fun provideFaceEnrollmentApi(retrofit: Retrofit): FaceEnrollmentApi {
        return retrofit.create(FaceEnrollmentApi::class.java)
    }

    @Provides
    @Singleton
    fun provideFcmApi(retrofit: Retrofit): FcmApi {
        return retrofit.create(FcmApi::class.java)
    }

}
