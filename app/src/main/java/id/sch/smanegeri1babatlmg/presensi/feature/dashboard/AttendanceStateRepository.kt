package id.sch.smanegeri1babatlmg.presensi.feature.dashboard

import id.sch.smanegeri1babatlmg.presensi.core.network.NetworkErrors
import id.sch.smanegeri1babatlmg.presensi.core.network.api.WorkcodeApi
import id.sch.smanegeri1babatlmg.presensi.core.security.AuthTokenProvider
import id.sch.smanegeri1babatlmg.presensi.core.security.SecureDeviceStorage
import id.sch.smanegeri1babatlmg.presensi.core.security.getOrCreateInstallationId
import id.sch.smanegeri1babatlmg.presensi.core.security.SecureTokenStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

sealed class AttendanceStateResult {
    data class Success(val state: AttendanceState, val notModified: Boolean = false) : AttendanceStateResult()
    data class Error(val message: String, val isUnauthorized: Boolean = false, val isForbidden: Boolean = false,
        val retryAfterSeconds: Int? = null) : AttendanceStateResult()
}

interface AttendanceStateRepository {
    val state: StateFlow<AttendanceState?>
    val error: StateFlow<AttendanceStateResult.Error?>
    suspend fun refresh(minIntervalMillis: Long = 0L): AttendanceStateResult
    fun clear()
}

/** Only /me/state can publish a dashboard snapshot. No biometrics or tokens are persisted here. */
@Singleton
class AttendanceStateRepositoryImpl internal constructor(
    private val workcodeApi: WorkcodeApi,
    private val tokenStorage: SecureTokenStorage,
    private val tokenProvider: AuthTokenProvider,
    private val deviceStorage: SecureDeviceStorage? = null,
    private val clock: () -> Long = System::currentTimeMillis
) : AttendanceStateRepository {
    @Inject constructor(api: WorkcodeApi, storage: SecureTokenStorage, provider: AuthTokenProvider, device: SecureDeviceStorage) :
        this(api, storage, provider, device, System::currentTimeMillis)

    private val mutex = Mutex()
    private val _state = MutableStateFlow<AttendanceState?>(null)
    override val state = _state.asStateFlow()
    private val _error = MutableStateFlow<AttendanceStateResult.Error?>(null)
    override val error = _error.asStateFlow()
    private var etag: String? = null
    @Volatile private var cooldownUntil = 0L

    init { tokenProvider.onSessionChanged(::clear) }

    override suspend fun refresh(minIntervalMillis: Long): AttendanceStateResult = mutex.withLock {
        if (tokenProvider.token.isNullOrBlank()) {
            val beforeRead = tokenProvider.generation
            val stored = tokenStorage.getToken().firstOrNull()
            if (!stored.isNullOrBlank()) tokenProvider.publishIfCurrent(beforeRead) { tokenProvider.token = stored }
        }
        if (tokenProvider.token.isNullOrBlank()) {
            clear()
            return@withLock AttendanceStateResult.Error("Silakan masuk kembali.", isUnauthorized = true)
        }
        val generation = tokenProvider.generation
        if (System.nanoTime() / 1_000_000 < cooldownUntil) {
            return@withLock _error.value ?: AttendanceStateResult.Error("Tunggu sebelum memperbarui status.")
        }
        val current = _state.value
        if (current != null && _error.value == null && minIntervalMillis > 0 &&
            clock() - current.fetchedAtMillis in 0 until minIntervalMillis) {
            return@withLock AttendanceStateResult.Success(current, true)
        }
        try {
            val installationId = deviceStorage?.getOrCreateInstallationId()
            var tag = etag?.takeIf { current != null }
            var response = workcodeApi.getMeState(tag, installationId)
            if (response.code() == 304 && (current == null || tag == null)) {
                tag = null
                response = workcodeApi.getMeState(null, installationId)
            }
            // A response from before logout/account switch must never publish or clear the new session.
            if (tokenProvider.generation != generation) {
                return@withLock AttendanceStateResult.Error("Sesi berubah. Muat ulang status.")
            }
            val result = when {
                response.code() == 304 && current != null && tag != null -> {
                    val fresh = current.copy(fetchedAtMillis = clock())
                    if (!tokenProvider.publishIfCurrent(generation) { _state.value = fresh }) {
                        return@withLock AttendanceStateResult.Error("Sesi berubah.")
                    }
                    AttendanceStateResult.Success(fresh, true)
                }
                !response.isSuccessful -> throw HttpException(response)
                else -> {
                    val body = response.body()
                    if (body?.status != "success") throw SerializationException("Invalid state response")
                    val data = body.data ?: throw SerializationException("Missing state")
                    val fresh = data.toAttendanceState(clock())
                    val newTag = response.headers()["ETag"]?.takeIf(String::isNotBlank)
                        ?: data.state_version?.takeIf(String::isNotBlank)?.let { "\"$it\"" }
                    if (!tokenProvider.publishIfCurrent(generation) { etag = newTag; _state.value = fresh }) {
                        return@withLock AttendanceStateResult.Error("Sesi berubah.")
                    }
                    AttendanceStateResult.Success(fresh)
                }
            }
            _error.value = null
            result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (generation != tokenProvider.generation) return@withLock AttendanceStateResult.Error("Sesi berubah.")
            val code = (e as? HttpException)?.code()
            val wait = if (code == 429) id.sch.smanegeri1babatlmg.presensi.core.network.ApiErrorParser.parse(e as HttpException).retryAfterSeconds ?: 60 else null
            if (wait != null) cooldownUntil = System.nanoTime() / 1_000_000 + wait * 1000L
            val failure = AttendanceStateResult.Error(
                when {
                    code == 401 -> "Sesi berakhir. Silakan masuk kembali."
                    code == 403 -> "Akun Anda tidak memiliki akses status presensi."
                    code == 404 -> "Endpoint status presensi belum tersedia pada server."
                    code == 429 -> "Terlalu banyak permintaan. Coba lagi dalam $wait detik."
                    e is IOException -> NetworkErrors.message(e)
                    code != null -> NetworkErrors.httpMessage(code, "Respons status presensi tidak dapat diproses.")
                    else -> "Respons status presensi tidak dapat diproses."
                }, isUnauthorized = code == 401, isForbidden = code == 403, retryAfterSeconds = wait
            )
            if (code == 401) {
                tokenProvider.token = null
                kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { tokenStorage.clearToken() }
                clear()
            }
            _error.value = failure
            failure
        }
    }

    override fun clear() {
        _state.value = null
        _error.value = null
        etag = null
        cooldownUntil = 0
    }
}
