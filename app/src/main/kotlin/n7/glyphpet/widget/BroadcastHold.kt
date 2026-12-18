package n7.glyphpet.widget

import android.content.BroadcastReceiver
import android.os.Handler
import android.os.Looper

/**
 * Keeps a broadcast open, and so our process awake, while the widget is still being drawn. Let go exactly once: when the work
 * is done, or after [MAX_MS] whatever happens (Android allows ten seconds). Main thread.
 */
class BroadcastHold(pending: BroadcastReceiver.PendingResult?) {
    private var held = pending
    private val late = Runnable(::letGo)

    init {
        main.postDelayed(late, MAX_MS)
    }

    fun letGo() {
        main.removeCallbacks(late)
        held?.finish()
        held = null
    }

    private companion object {
        const val MAX_MS = 8_000L
        val main = Handler(Looper.getMainLooper())
    }
}
