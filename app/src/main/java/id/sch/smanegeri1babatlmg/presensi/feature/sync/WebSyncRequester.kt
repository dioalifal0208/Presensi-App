package id.sch.smanegeri1babatlmg.presensi.feature.sync

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import dagger.hilt.android.EntryPointAccessors
import id.sch.smanegeri1babatlmg.presensi.core.network.api.SyncApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sinkronisasi Android -> web: setiap tarik ke bawah memberi tahu server, lalu halaman admin web yang
 * sedang terbuka memuat ulang datanya. Fire-and-forget: kegagalan tidak ditampilkan karena data aplikasi
 * sendiri tetap dimuat ulang, dan perubahan data dari aplikasi sudah memicu sinyal yang sama di server.
 */
@Singleton
class WebSyncRequester internal constructor(
    private val api: SyncApi,
    private val scope: CoroutineScope,
    private val clock: () -> Long
) {
    @Inject constructor(api: SyncApi) :
        this(api, CoroutineScope(SupervisorJob() + Dispatchers.IO), { System.nanoTime() / 1_000_000 })

    @Volatile private var lastRequestAt = Long.MIN_VALUE / 2

    fun request() {
        val now = clock()
        // Tarik berulang dalam beberapa detik tidak perlu dikirim lagi: web memantau sinyal tiap ±5 detik.
        if (now - lastRequestAt < COOLDOWN_MILLIS) return
        lastRequestAt = now
        scope.launch {
            try {
                api.requestWebSync()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
        }
    }

    companion object {
        const val COOLDOWN_MILLIS = 5_000L
    }
}

/** Pemicu sinkronisasi web untuk onRefresh pull-to-refresh di layar mana pun. */
@Composable
fun rememberWebSync(): () -> Unit {
    val context: Context = LocalContext.current
    return remember(context) {
        val requester = EntryPointAccessors.fromApplication(context.applicationContext, SyncEntryPoint::class.java).webSyncRequester
        requester::request
    }
}
