package id.sch.smanegeri1babatlmg.presensi.core.security

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthTokenProvider @Inject constructor() {
    private val listeners = java.util.concurrent.CopyOnWriteArrayList<() -> Unit>()
    private val revision = java.util.concurrent.atomic.AtomicLong()
    val generation: Long get() = revision.get()
    @Volatile
    var token: String? = null
        set(value) {
            synchronized(this) {
            if (field == value) return
            field = value
            revision.incrementAndGet()
            listeners.forEach { it() }
            }
        }

    fun onSessionChanged(listener: () -> Unit) { listeners += listener }
    fun publishIfCurrent(generation: Long, publish: () -> Unit): Boolean = synchronized(this) {
        if (revision.get() != generation) false else { publish(); true }
    }
}
