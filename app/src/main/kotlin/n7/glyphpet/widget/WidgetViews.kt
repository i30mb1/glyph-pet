package n7.glyphpet.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Paint
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import n7.glyphpet.MainActivity
import n7.glyphpet.R
import n7.glyphpet.pet.Mood
import n7.glyphpet.pet.NeedDots

/** Puts a [WidgetState] and its pictures into the widgets' layouts. */
internal class WidgetViews(private val app: Context) {
    private val openApp = PendingIntent.getActivity(
        app, 0, Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE,
    )

    /** In the foreground queue: a press is answered at once. */
    private val presses = Press.entries.associateWith {
        val i = Intent(app, WidgetPresses::class.java).setAction(it.name).addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        PendingIntent.getBroadcast(app, 1 + it.ordinal, i, PendingIntent.FLAG_IMMUTABLE)
    }

    private fun blank(wide: Boolean) = RemoteViews(app.packageName, if (wide) R.layout.widget_pet else R.layout.widget_matrix)

    /** Only the next live picture, to put over what the widget shows. */
    fun frame(wide: Boolean, picture: Bitmap) = blank(wide).apply { setImageViewBitmap(R.id.widget_frame, picture) }

    /** Only the words, the needs and the buttons, to put over what the widget shows. */
    fun words(wide: Boolean, st: WidgetState, room: WidgetRoom) = blank(wide).apply { say(this, wide, st, room) }

    /** The whole widget with one [picture] that stands still. */
    fun still(wide: Boolean, st: WidgetState, room: WidgetRoom, picture: Bitmap) = words(wide, st, room).apply {
        removeAllViews(R.id.widget_life)
        setImageViewBitmap(R.id.widget_frame, picture)
        setViewVisibility(R.id.widget_frame, View.VISIBLE)
    }

    /** The whole widget with the calm loop, [order] of [pictures], turning over by itself. */
    fun living(wide: Boolean, st: WidgetState, room: WidgetRoom, loop: CalmLoop, pictures: List<Bitmap>): RemoteViews {
        if (pictures.size == 1) return still(wide, st, room, pictures[0])
        val flipper = RemoteViews(app.packageName, R.layout.widget_loop)
        flipper.setInt(R.id.widget_loop, "setFlipInterval", loop.stepMs)
        for (i in loop.order) {
            val step = RemoteViews(app.packageName, if (wide) R.layout.widget_step_start else R.layout.widget_step)
            step.setImageViewBitmap(R.id.widget_step, pictures[i])
            flipper.addView(R.id.widget_loop, step)
        }
        return words(wide, st, room).apply {
            removeAllViews(R.id.widget_life)
            addView(R.id.widget_life, flipper)
            setViewVisibility(R.id.widget_frame, View.INVISIBLE)
        }
    }

    private fun say(v: RemoteViews, wide: Boolean, st: WidgetState, room: WidgetRoom) {
        val tap = if (st.act(Press.TAP) == Act.NOTHING) openApp else presses.getValue(Press.TAP)
        // In the small widget the matrix is all there is: the whole of it is one button.
        val matrix = if (wide) R.id.widget_matrix else R.id.widget_root
        v.setOnClickPendingIntent(matrix, tap)
        v.setContentDescription(matrix, whatATapDoes(st))
        if (!wide) return
        v.setOnClickPendingIntent(R.id.widget_root, openApp)
        v.setContentDescription(R.id.widget_root, app.getString(R.string.widget_tap_open))
        v.setTextViewText(R.id.widget_title, if (st.egg) app.getString(R.string.egg_title) else st.name ?: app.getString(R.string.app_name))
        // The egg's presses stand where the needs do; with no room for them they take the mood's line.
        val mood = if (st.egg && !room.needs) listOf(pressesLeft(st)) else mood(st)
        v.setTextViewText(R.id.widget_mood, room.fitting(mood, ::width))
        v.setViewVisibility(R.id.widget_mood, if (room.moodLines > 0) View.VISIBLE else View.INVISIBLE)
        v.setInt(R.id.widget_mood, "setMaxLines", room.moodLines.coerceAtLeast(1))
        v.setViewVisibility(R.id.widget_needs_box, if (room.needs) View.VISIBLE else View.GONE)
        v.setViewVisibility(R.id.widget_needs, if (!st.egg && st.hasPet) View.VISIBLE else View.INVISIBLE)
        v.setViewVisibility(R.id.widget_presses, if (st.egg) View.VISIBLE else View.INVISIBLE)
        v.setTextViewText(R.id.widget_presses, pressesLeft(st))
        need(v, R.id.widget_food, R.id.widget_food_dots, R.string.need_food, st.food)
        need(v, R.id.widget_joy, R.id.widget_joy_dots, R.string.need_joy, st.joy)
        need(v, R.id.widget_sleep, R.id.widget_sleep_dots, R.string.need_sleep, st.sleep)
        // With an egg on the matrix the pet is away: there is nobody to feed or stroke.
        v.setViewVisibility(R.id.widget_buttons, if (!st.egg && st.hasPet) View.VISIBLE else View.INVISIBLE)
        for ((i, button) in BUTTONS.withIndex()) {
            v.setOnClickPendingIntent(button.first, presses.getValue(button.second))
            v.setViewVisibility(button.first, if (i < room.buttons) View.VISIBLE else View.GONE)
        }
    }

    private fun need(v: RemoteViews, box: Int, dots: Int, label: Int, value: Int) {
        v.setImageViewResource(dots, R.drawable.widget_meter)
        v.setInt(dots, "setImageLevel", meterLevel(value))
        v.setContentDescription(box, app.getString(R.string.widget_need, app.getString(label), value, NeedDots.MAX))
    }

    private fun pressesLeft(st: WidgetState) = app.getString(R.string.widget_presses, st.pressesLeft)

    /** How things are, in full and, for a narrow widget, in a word. */
    private fun mood(st: WidgetState): List<String> = when {
        st.egg && st.name != null -> listOf(app.getString(R.string.now_egg_on_matrix, st.name))
        st.egg -> listOf(app.getString(R.string.now_egg_first))
        st.name == null -> listOf(app.getString(R.string.main_hint))
        else -> when (st.mood) {
            Mood.SLEEPING -> listOf(R.string.mood_sleeping, R.string.state_asleep)
            Mood.HUNGRY -> listOf(R.string.widget_mood_hungry, R.string.state_hungry)
            Mood.TIRED -> listOf(R.string.state_tired)
            Mood.SAD -> listOf(R.string.widget_mood_sad, R.string.state_sad)
            Mood.HAPPY -> listOf(R.string.mood_happy)
            Mood.CONTENT -> listOf(R.string.mood_content)
        }.map(app::getString)
    }

    /** The mood line's letters, to know what fits. */
    private val letters by lazy { Paint().apply { typeface = app.resources.getFont(n7.glyph.ui.R.font.geist) } }

    /** How wide [text] is as the mood line, in dp. */
    private fun width(text: String): Float {
        letters.textSize = MOOD_SP
        return letters.measureText(text) * line(MOOD_SP) / (MOOD_SP * LINE)
    }

    private fun whatATapDoes(st: WidgetState): String = when (st.act(Press.TAP)) {
        Act.CRACK -> app.getString(R.string.widget_tap_crack)
        Act.FEED -> app.getString(R.string.widget_tap_feed, st.name)
        Act.PEEK -> app.getString(R.string.widget_tap_peek, st.name)
        Act.NOTHING -> app.getString(R.string.widget_tap_open)
        else -> app.getString(R.string.widget_tap_stroke, st.name)
    }

    /** What fits in a widget of this size ([options] from the launcher) with the owner's font. */
    fun room(options: Bundle): WidgetRoom {
        val flat = app.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val w = options.getInt(if (flat) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val h = options.getInt(if (flat) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        return WidgetRoom.of(if (w > 0) w.toFloat() else 250f, if (h > 0) h.toFloat() else 110f, line(TITLE_SP), line(MOOD_SP))
    }

    /** One line of text of [sp] in the owner's font size, in dp. */
    private fun line(sp: Float): Float {
        val m = app.resources.displayMetrics
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, m) / m.density * LINE
    }

    private companion object {
        /** The level of widget_meter for [value] dots: it cuts in the middle of the gap after the last of them. */
        fun meterLevel(value: Int) = if (value == 0) 0 else value * 10_000 / NeedDots.MAX - 333

        val BUTTONS = listOf(R.id.widget_feed to Press.FEED, R.id.widget_stroke to Press.STROKE, R.id.widget_spark to Press.SPARK)

        /** The sizes in widget_pet.xml, and the height of a line of Geist to its size. */
        const val TITLE_SP = 17f
        const val MOOD_SP = 13f
        const val LINE = 1.32f
    }
}
