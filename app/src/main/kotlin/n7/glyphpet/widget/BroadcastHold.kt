package n7.glyphpet.widget

import android.content.BroadcastReceiver
import android.os.Handler
import android.os.Looper

/**
 * Keeps a broadcast open, and so our process awake, until what it came for is on the widget. Let go exactly once: then, or
 * after [MAX_MS] whatever happens (Android allows ten seconds). Main thread.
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
