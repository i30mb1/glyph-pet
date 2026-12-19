package n7.glyphpet.toy

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.util.Log
import n7.glyphpet.MainActivity
import n7.glyphpet.R

/**
 * Lets the pet on the matrix hear while the app is closed. Android opens the microphone only to a process whose work the
 * owner can see, so the toy's own service goes to the foreground with a silent notification. It may do that without the app
 * on screen because the system itself (Nothing's toy host) has bound it.
 *
 * The notification belongs to the toy's service and to nothing else: once the pet leaves the matrix it is gone. It records
 * nothing; [Mic] only reads loudness. A setting turns it on and off ([n7.glyphpet.pet.PetStore.micInBackground]).
 */
class Hearing(private val service: Service) {

    private companion object {
        const val TAG = "Hearing"
        const val CHANNEL = "listening"
        const val ID = 7
    }

    private var on = false

    /** Android said no: not asked again until the setting is turned off and on, or the toy is started anew. */
    private var refused = false

    /** Cheap when nothing changed: called about once a second, so the switch in the app works at once. */
    fun keep(wanted: Boolean) {
        if (!wanted) {
            refused = false
            if (on) service.stopForeground(Service.STOP_FOREGROUND_REMOVE)
            on = false
            return
        }
        if (on || refused || !Mic.allowed(service)) return
        try {
            service.startForeground(ID, note(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            on = true
            Log.i(TAG, "hears with the app closed")
        } catch (e: Exception) {
            // The pet lives on, and hears while the app is on screen.
            refused = true
            Log.w(TAG, "not allowed", e)
        }
    }

    private fun note(): Notification {
        service.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, service.getString(R.string.mic_keeper_channel), NotificationManager.IMPORTANCE_MIN).apply {
                setShowBadge(false)
            },
        )
        val open = PendingIntent.getActivity(service, 0, Intent(service, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(service, CHANNEL)
            .setSmallIcon(R.drawable.toy_preview)
            .setContentTitle(service.getString(R.string.mic_keeper_title))
            .setContentText(service.getString(R.string.mic_keeper_text))
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }
}
