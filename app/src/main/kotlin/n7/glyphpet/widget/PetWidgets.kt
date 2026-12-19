package n7.glyphpet.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle

/** The wide home-screen widget, 4x2: the matrix, and beside it how the pet is, its needs and the buttons. See [WidgetDriver]. */
class PetWidget : PetWidgets()

/** The small home-screen widget, 2x2: only the matrix. */
class PetMatrixWidget : PetWidgets()

/**
 * What both widgets do with the system's calls: hand them to [WidgetDriver], and hold the broadcast until it has sent what
 * there is to send. An update comes when a widget is placed, after a restart of the phone, after the app is updated, and
 * every half an hour.
 */
abstract class PetWidgets : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = WidgetDriver.refresh(context, hold())

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        WidgetDriver.refresh(context, hold())

    override fun onDeleted(context: Context, ids: IntArray) = WidgetDriver.forget(context, ids)

    private fun hold() = BroadcastHold(goAsync())
}

/** A press on a widget: [Intent.getAction] is the name of the [Press]. */
class WidgetPresses : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val press = Press.entries.firstOrNull { it.name == intent.action } ?: return
        WidgetDriver.press(context, press, BroadcastHold(goAsync()))
    }
}
