package id.sch.smanegeri1babatlmg.presensi.feature.sync

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppVisibilityTracker @Inject constructor() : AppVisibility, DefaultLifecycleObserver {
    @Volatile override var isForeground: Boolean = false; private set
    private var onForeground: (() -> Unit)? = null
    private var onBackground: (() -> Unit)? = null
    fun setOnForegroundListener(listener: () -> Unit) { onForeground = listener }
    fun setOnBackgroundListener(listener: () -> Unit) { onBackground = listener }
    override fun onStart(owner: LifecycleOwner) { isForeground = true; onForeground?.invoke() }
    override fun onStop(owner: LifecycleOwner) { isForeground = false; onBackground?.invoke() }
}
