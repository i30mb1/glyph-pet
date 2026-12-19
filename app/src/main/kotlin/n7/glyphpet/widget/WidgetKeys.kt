package n7.glyphpet.widget

import android.content.Context
import android.provider.Settings
import androidx.core.content.edit

/**
 * What each widget shows, on disk: it outlives our process, as the widgets do. After a restart of the phone or an update of
 * the app the launcher starts from nothing, so whatever was written before either does not count ([stamp]).
 */
internal class WidgetKeys(app: Context) {
    private val prefs = app.getSharedPreferences("widget", Context.MODE_PRIVATE)
    private val stamp = "${Settings.Global.getInt(app.contentResolver, Settings.Global.BOOT_COUNT, 0)}." +
        "${app.packageManager.getPackageInfo(app.packageName, 0).lastUpdateTime} "

    /** The last hatch or evolution played. */
    var party: String?
        get() = prefs.getString("party", null)
        set(v) = prefs.edit { putString("party", v) }

    /** The picture widget [id] shows ([WidgetState.picture]), [REACTING] in the middle of a reaction, or null: none yet. */
    fun picture(id: Int): String? = read("p$id")

    /** The words widget [id] shows. */
    fun words(id: Int): String? = read("w$id")

    fun words(id: Int, words: String) = prefs.edit { putString("w$id", stamp + words) }

    fun shown(id: Int, picture: String, words: String) = prefs.edit { putString("p$id", stamp + picture).putString("w$id", stamp + words) }

    fun reacting(id: Int) = prefs.edit { putString("p$id", stamp + REACTING).remove("w$id") }

    fun forget(id: Int) = prefs.edit { remove("p$id").remove("w$id") }

    /** Whether widget [id] has ever shown anything. */
    fun known(id: Int): Boolean = prefs.contains("p$id")

    /** Nothing written here counts any more: every widget is sent anew at the next update. */
    fun doubt() = prefs.edit { for (key in prefs.all.keys) if (WIDGET matches key) putString(key, "") }

    private fun read(key: String): String? = prefs.getString(key, null)?.takeIf { it.startsWith(stamp) }?.removePrefix(stamp)

    private companion object {
        const val REACTING = "reacting"
        val WIDGET = Regex("[pw]\\d+")
    }
}
