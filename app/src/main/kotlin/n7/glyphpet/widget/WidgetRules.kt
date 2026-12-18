package n7.glyphpet.widget

import n7.glyphpet.pet.ButtonAction
import n7.glyphpet.pet.ButtonRules
import n7.glyphpet.pet.Mood

/** What can be pressed on a widget. */
enum class Press { TAP, FEED, STROKE, SPARK }

/** What a press does. Never a game: a game needs the lean of the phone. */
enum class Act { CRACK, FEED, STROKE, PEEK, SPARK, REFUSE, NOTHING }

/** What each press of a widget does now, pure, on top of the Glyph button's own rules ([ButtonRules]). */
object PressRules {
    /**
     * A tap on the matrix does what is right now: cracks the egg on it, feeds a hungry pet, strokes any other; a sleeper only
     * opens one eye. The buttons do what they say; a sleeper peeks at any of them, and a pet that is hungry, tired or sad is
     * in no mood for its spark.
     */
    fun decide(press: Press, hasPet: Boolean, mood: Mood, eggOnMatrix: Boolean): Act =
        when (ButtonRules.decide(hasPet, mood, eggOnMatrix)) {
            ButtonAction.CRACK_EGG -> if (press == Press.TAP) Act.CRACK else Act.NOTHING
            ButtonAction.NOTHING -> Act.NOTHING
            ButtonAction.STIR -> Act.PEEK
            ButtonAction.FEED -> when (press) {
                Press.TAP -> if (mood == Mood.HUNGRY) Act.FEED else Act.STROKE
                Press.FEED -> Act.FEED
                Press.STROKE -> Act.STROKE
                Press.SPARK -> if (mood == Mood.CONTENT || mood == Mood.HAPPY) Act.SPARK else Act.REFUSE
            }
        }
}

/**
 * What fits beside the matrix of the wide widget, [across] dp wide: lines of the mood, whether the needs show, how many
 * buttons. The name is always there. What does not fit is left out whole, never cut.
 */
data class WidgetRoom(val moodLines: Int, val needs: Boolean, val buttons: Int, val across: Float) {
    /**
     * The first of [texts], the fullest first, that fits the mood's lines, [width] telling how wide one is in dp; nothing
     * when none does.
     */
    fun fitting(texts: List<String>, width: (String) -> Float): String {
        // Words go over to the next line whole, so two lines hold less than twice one.
        val room = if (moodLines == 2) across * TWO_LINES else across * moodLines
        return texts.firstOrNull { width(it) <= room } ?: ""
    }

    companion object {
        const val PAD = 12f
        const val GAP = 12f

        /** A button, and the space after it. */
        const val BUTTON = 40f
        const val BUTTON_GAP = 4f

        /** The needs (or the egg's presses) with the space over them. */
        const val NEEDS = 36f

        /** The matrix takes two parts of the width, the rest three. */
        const val MATRIX_PART = 2f
        const val REST_PART = 3f
        private const val TWO_LINES = 1.6f

        /** [nameLine] and [moodLine]: the height of one line of each in the owner's font size. All in dp. */
        fun of(width: Float, height: Float, nameLine: Float, moodLine: Float): WidgetRoom {
            val across = (width - 2 * PAD - GAP) * REST_PART / (MATRIX_PART + REST_PART)
            val buttons = ((across + BUTTON_GAP) / (BUTTON + BUTTON_GAP)).toInt().coerceIn(1, 3)
            var left = height - 2 * PAD - nameLine - BUTTON - BUTTON_GAP
            fun take(h: Float): Boolean = (left >= h).also { if (it) left -= h }
            val first = take(moodLine)
            val needs = take(NEEDS)
            val second = first && take(moodLine)
            return WidgetRoom(if (second) 2 else if (first) 1 else 0, needs, buttons, across)
        }
    }
}
