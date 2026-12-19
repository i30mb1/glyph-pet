package n7.glyphpet.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import n7.glyphpet.MainActivity

/**
 * Opens the app from the menu a long press on a placed widget brings. A launcher has no item of an app's own there, only the
 * one for a widget's settings, under its own name: the widgets name this screen as theirs. It shows nothing and tells the
 * launcher the widget is settled, so it stays where it is.
 */
class OpenAppActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
}
