package n7.glyphpet.widget

import android.app.KeyguardManager
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import kotlin.concurrent.thread
import n7.glyphpet.alerts.PetAlerts
import n7.glyphpet.pet.Mood
import n7.glyphpet.pet.Nursery
import n7.glyphpet.pet.PetEngine
import n7.glyphpet.pet.PetStore
import n7.glyphpet.pet.PressResult
import n7.glyphpet.pet.Scene

/**
 * Keeps the home-screen widgets right. Calm, they live without us: the launcher turns over a [CalmLoop] drawn ahead, and no
 * frame is made here. Only something that happened (a press, a notification, a hatch) plays live for a few seconds, and then
 * the loop of the new state goes out.
 *
 * What each widget shows is remembered on disk ([WidgetKeys]), so when nothing changed nothing is sent, and a widget left in
 * the middle of a reaction by a process that died is put right by the next update. No service, no alarm, no sensor.
 * Everything runs on the main thread in small pieces; only the cutting of a loop and its bitmaps have a thread of their own.
 */
object WidgetDriver {
    /** A reaction lasts at most this long: with the loop made after it, it fits the time of a [BroadcastHold]. */
    const val REACTION_MS = 6_800L

    /** And at least this long. */
    const val SHORTEST_MS = 640L

    /** Frames a fresh pet lives before anyone sees it: its rain falls, its snow lies. */
    const val WARM_UP = 20

    /** Work on the main thread is done in pieces this long, with a breath between them. */
    private const val PIECE_MS = 5L
    private const val BREATH_MS = 3L

    /** A run of notifications is one look up, not twenty. */
    private const val NOTICE_GAP_MS = 15_000L

    /** A sleeper is rested in a minute or so: looked at again this soon, if the process is still there. */
    private const val SLEEP_CHECK_MS = 45_000L

    private val KINDS: List<Class<out PetWidgets>> = listOf(PetWidget::class.java, PetMatrixWidget::class.java)

    private val main = Handler(Looper.getMainLooper())
    private val bitmaps by lazy { MatrixBitmap() }

    /** What the driver works with, made on the first call ([start]). */
    private class Setup(val app: Context) {
        val store = PetStore(app)
        val manager: AppWidgetManager = AppWidgetManager.getInstance(app)
        val power: PowerManager = app.getSystemService(PowerManager::class.java)
        val keyguard: KeyguardManager = app.getSystemService(KeyguardManager::class.java)
        val views = WidgetViews(app)
        val keys = WidgetKeys(app)
    }

    /** One widget on the home screen. */
    private class Placed(val id: Int, val wide: Boolean)

    private var setup: Setup? = null
    private var placed: List<Placed> = emptyList()
    private var watching = false
    private val holds = ArrayList<BroadcastHold>()

    /** The app's own screen is in front: the home screen cannot be seen behind it. */
    private var covered = false
    private var noticedAt = Long.MIN_VALUE / 2
    private var toySays: String? = null

    /** The last loop made, for the next widget that shows the same. */
    private class Ready(val key: String, val loop: CalmLoop, val pictures: List<Bitmap>)
    private var ready: Ready? = null

    /** The frame a reaction ended on: the loop starts from the picture closest to it. */
    private var lastLive: IntArray? = null

    private val wake = Runnable { setup?.let { happened(it.app) } }

    private val watcher = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refresh(context)
    }

    // --- what calls it -------------------------------------------------------------------------------------------------

    /** The kinds the owner has on the home screen. */
    fun placedKinds(context: Context): Set<Class<*>> {
        val manager = AppWidgetManager.getInstance(context)
        return KINDS.filter { manager.getAppWidgetIds(ComponentName(context, it)).isNotEmpty() }.toSet()
    }

    /** Makes the widgets show what is true now; sends nothing when they do already. [hold] is let go when that is done. */
    fun refresh(context: Context, hold: BroadcastHold? = null) {
        hold?.let(holds::add)
        val s = start(context)
        if (placed.isEmpty()) return finish()
        // A reaction brings the widgets up to date when it ends.
        if (playing == null) show(s)
    }

    /**
     * Something may have changed while the process lives. Behind a lock or the app's own screen it waits: when either goes,
     * the widgets are refreshed anyway.
     */
    fun happened(context: Context) {
        if (nonePlaced()) return
        if (seen(start(context))) refresh(context)
    }

    /** The toy read the save, as it does every couple of seconds: looks whether the widgets still say the same. */
    fun toyRead(context: Context, nursery: Nursery) {
        if (nonePlaced()) return
        val st = state(nursery)
        val says = st.picture + st.words + party(nursery)
        if (says == toySays) return
        toySays = says
        happened(context)
    }

    /** The app's screen came in front ([on]) or went away: then the widgets show what was done there. */
    fun coveredByApp(context: Context, on: Boolean) {
        covered = on
        if (on) return
        val s = start(context)
        // A hatch or an evolution the owner has just watched in the app is not news.
        if (placed.isNotEmpty()) party(s.store.nursery())?.let { s.keys.party = it }
        refresh(context)
    }

    /** A notification that would alert the owner: the pet looks up. */
    fun notice(context: Context) {
        if (nonePlaced()) return
        val now = SystemClock.uptimeMillis()
        if (playing != null || now - noticedAt < NOTICE_GAP_MS) return
        val s = start(context)
        if (placed.isEmpty() || s.power.isPowerSaveMode || !seen(s)) return
        noticedAt = now
        val st = state(s.store.nursery())
        if (st.hasPet && !st.egg) react(s, st, st) { it.notice() }
    }

    /** The phone starts or stops ringing. */
    fun ringing(context: Context, on: Boolean) {
        if (nonePlaced()) return
        val s = start(context)
        if (!on) { playing?.let { it.state = state(s.store.nursery()) }; return }
        if (placed.isEmpty() || s.power.isPowerSaveMode || !seen(s)) return
        val n = s.store.nursery()
        if (n.active != null && n.eggOnMatrix == null) react(s, state(n), state(n, ringing = true)) { }
    }

    /** A press on a widget. */
    fun press(context: Context, press: Press, hold: BroadcastHold) {
        holds += hold
        val s = start(context)
        if (placed.isEmpty()) return finish()
        val before = state(s.store.nursery())
        val act = before.act(press)
        // What it was pressed for is gone by now: only show how things are.
        if (act == Act.NOTHING) { if (playing == null) show(s); return }
        val play = carryOut(s.store, act)
        val after = s.store.nursery()
        val party = celebrate(s, after)
        react(s, before, state(after)) { play(it); party?.invoke(it) }
    }

    /** Does [act] to the save, the same way the toy and the app do, and returns how it looks. */
    private fun carryOut(store: PetStore, act: Act): (PetEngine) -> Unit = when (act) {
        Act.CRACK -> {
            // The hatching press plays as the hatch itself ([celebrate]).
            val cracked = store.pressEgg() == PressResult.CRACKED
            ({ if (cracked) it.crack() })
        }
        Act.FEED -> {
            val ate = store.feed().ate
            ({ it.feed(ate) })
        }
        Act.STROKE -> {
            store.stroke()
            ({ it.pet() })
        }
        Act.PEEK -> ({ it.pet() })
        Act.SPARK -> ({ it.signatureNow() })
        Act.REFUSE -> ({ it.feed(false) })
        Act.NOTHING -> ({ })
    }

    fun forget(context: Context, ids: IntArray) {
        val s = start(context)
        ids.forEach(s.keys::forget)
        if (placed.isEmpty()) ready = null
    }

    // --- how things are -----------------------------------------------------------------------------------------------

    private fun start(context: Context): Setup {
        val s = setup ?: Setup(context.applicationContext).also { setup = it }
        placed = KINDS.flatMap { kind ->
            s.manager.getAppWidgetIds(ComponentName(s.app, kind)).map { Placed(it, wide = kind == PetWidget::class.java) }
        }
        if (placed.isNotEmpty() == watching) return s
        watching = !watching
        if (watching) {
            val filter = IntentFilter(Intent.ACTION_USER_PRESENT)
            filter.addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            // The language and the size of the letters.
            filter.addAction(Intent.ACTION_CONFIGURATION_CHANGED)
            s.app.registerReceiver(watcher, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            s.app.unregisterReceiver(watcher)
            main.removeCallbacks(wake)
        }
        return s
    }

    /** Already known, without asking the system: a widget that is added calls [refresh] itself. */
    private fun nonePlaced() = setup != null && placed.isEmpty()

    private fun state(n: Nursery, ringing: Boolean = false) = WidgetState(n, PetAlerts.missedCalls > 0, ringing)

    /** Whether the owner can see the home screen now, as far as we can tell. */
    private fun seen(s: Setup) = !covered && s.power.isInteractive && !s.keyguard.isKeyguardLocked

    /** The hatch or the evolution of the last few seconds, by name. */
    private fun party(n: Nursery): String? = n.justHatched?.let { "hatched ${it.id}" } ?: n.justEvolved?.let { "grew ${it.id}" }

    /** What plays for a hatch or an evolution that has not been shown yet; null when there is none. */
    private fun celebrate(s: Setup, n: Nursery): ((PetEngine) -> Unit)? {
        val party = party(n)?.takeIf { it != s.keys.party } ?: return null
        s.keys.party = party
        val hatched = n.justHatched
        return { e ->
            if (hatched != null) e.hatchOf(hatched, golden = n.supporter, shiny = hatched.id in n.shiny)
            else n.justEvolved?.let(e::evolveInto)
        }
    }

    private fun room(s: Setup, w: Placed) = s.views.room(s.manager.getAppWidgetOptions(w.id))

    private fun finish() {
        holds.forEach(BroadcastHold::letGo)
        holds.clear()
    }

    // --- calm ---------------------------------------------------------------------------------------------------------

    private fun show(s: Setup) {
        val n = s.store.nursery()
        val st = state(n)
        if (seen(s)) celebrate(s, n)?.let { return react(s, st, st, it) }
        main.removeCallbacks(wake)
        if (st.mood == Mood.SLEEPING && !st.egg) main.postDelayed(wake, SLEEP_CHECK_MS)

        val saver = s.power.isPowerSaveMode
        val picture = if (saver) "${st.picture} still" else st.picture
        val rooms = placed.associateWith { room(s, it) }
        val letters = s.app.resources.configuration.run { "$locales $fontScale" }
        fun words(w: Placed) = "${st.words} ${rooms[w]} $letters"

        val stale = placed.filter { s.keys.picture(it.id) != picture }
        for (w in placed - stale.toSet()) if (s.keys.words(w.id) != words(w)) {
            s.manager.partiallyUpdateAppWidget(w.id, s.views.words(w.wide, st, rooms.getValue(w)))
            s.keys.words(w.id, words(w))
        }
        val made = ready?.takeIf { it.key == picture }
        // A still picture: for the battery saver, and at once for a new widget, which has nothing while its loop is made.
        val bare = if (saver) stale else if (made == null) stale.filter { s.keys.picture(it.id) == null } else emptyList()
        if (bare.isNotEmpty()) {
            val still = bitmaps.kept(WidgetPet().still(st.scene))
            for (w in bare) s.manager.updateAppWidget(w.id, s.views.still(w.wide, st, rooms.getValue(w), still))
        }
        if (!saver && stale.isNotEmpty()) {
            if (made == null) return make(s, picture, st.scene)
            val loop = made.loop.startingNear(lastLive)
            for (w in stale) s.manager.updateAppWidget(w.id, s.views.living(w.wide, st, rooms.getValue(w), loop, made.pictures))
        }
        for (w in stale) s.keys.shown(w.id, picture, words(w))
        making = null
        lastLive = null
        finish()
    }

    /** The loop being made now; another one, or a reaction, drops it. */
    private class Making(val key: String, val recorder: CalmRecorder)
    private var making: Making? = null

    /** Makes the loop of [scene] a piece at a time, then [show]s it. */
    private fun make(s: Setup, key: String, scene: Scene) {
        if (making?.key == key) return
        Making(key, CalmRecorder(scene)).let { making = it; piece(s, it) }
    }

    private fun piece(s: Setup, m: Making) {
        if (making !== m) return
        val until = SystemClock.uptimeMillis() + PIECE_MS
        var more = true
        while (more && SystemClock.uptimeMillis() < until) more = m.recorder.tick()
        if (more) { main.postDelayed({ piece(s, m) }, BREATH_MS); return }
        thread(name = "widget loop") {
            val loop = m.recorder.cut()
            val pictures = loop?.frames?.map(MatrixBitmap()::kept)
            main.post {
                when {
                    making !== m -> Unit
                    // No good place to cut yet: it lives on a little.
                    loop == null || pictures == null -> piece(s, m)
                    else -> { making = null; ready = Ready(m.key, loop, pictures); show(s) }
                }
            }
        }
    }

    // --- live ---------------------------------------------------------------------------------------------------------

    /** A reaction on the widgets now: a pet of its own, living the next few seconds frame by frame. */
    private class Playing(val setup: Setup, val before: Scene, var state: WidgetState, var until: Long) {
        val pet = WidgetPet(SystemClock.uptimeMillis().toInt())
        val waiting = ArrayList<(PetEngine) -> Unit>()
        var warm = WARM_UP
        var startedAt = 0L

        /** When the next frame is due (uptime): frames keep an even beat however long each takes. */
        var due = 0L
        var sent: IntArray? = null

        /** The words have changed since they were last sent. */
        var words = true
    }

    private var playing: Playing? = null
    private val beat = Runnable { playing?.let(::frame) }

    /** Plays [what] on the widgets, from how things were [before] to how they are [now]; joins the reaction already playing. */
    private fun react(s: Setup, before: WidgetState, now: WidgetState, what: (PetEngine) -> Unit) {
        val until = SystemClock.uptimeMillis() + REACTION_MS
        playing?.let { p ->
            p.state = now
            p.words = true
            p.until = until
            if (p.warm > 0) p.waiting += what else what(p.pet.engine)
            letGoEarly()
            return
        }
        making = null
        main.removeCallbacks(wake)
        // If we die in the middle, the next update finds widgets that show nothing it knows, and puts them right.
        for (w in placed) s.keys.reacting(w.id)
        val p = Playing(s, before.scene, now, until)
        p.waiting += what
        playing = p
        frame(p)
    }

    private fun frame(p: Playing) {
        val now = SystemClock.uptimeMillis()
        if (p.warm > 0) {
            while (p.warm > 0 && SystemClock.uptimeMillis() < now + PIECE_MS) { p.pet.tick(p.before); p.warm-- }
            if (p.warm > 0) { main.postDelayed(beat, 1); return }
            p.waiting.forEach { it(p.pet.engine) }
            p.startedAt = now
            p.due = now
        }
        // Late: what was missed is lived through unseen, so the reaction keeps its length.
        val steps = 1 + ((now - p.due) / WidgetPet.TICK_MS).coerceIn(0, 3).toInt()
        var out = p.pet.tick(p.state.scene)
        repeat(steps - 1) { out = p.pet.tick(p.state.scene) }
        send(p, out)
        p.due += steps * WidgetPet.TICK_MS
        if (now >= p.until || (p.pet.engine.settled && now - p.startedAt >= SHORTEST_MS)) {
            playing = null
            lastLive = out
            show(p.setup)
        } else {
            main.postAtTime(beat, p.due)
        }
    }

    private fun send(p: Playing, out: IntArray) {
        val s = p.setup
        val first = p.sent == null
        if (!p.words && out.contentEquals(p.sent)) return
        val picture = bitmaps.live(out)
        for (w in placed) when {
            first -> s.manager.updateAppWidget(w.id, s.views.still(w.wide, p.state, room(s, w), picture))
            p.words -> s.manager.partiallyUpdateAppWidget(w.id, s.views.still(w.wide, p.state, room(s, w), picture))
            else -> s.manager.partiallyUpdateAppWidget(w.id, s.views.frame(w.wide, picture))
        }
        p.words = false
        p.sent = out
        if (first) letGoEarly()
    }

    /**
     * While the notification listener keeps the process going anyway, a press is let go as soon as it is answered, and the
     * next one comes in at once. Otherwise it is held to the end, or Android could freeze us halfway; the next press waits.
     */
    private fun letGoEarly() {
        if (PetAlerts.listening) finish()
    }
}
