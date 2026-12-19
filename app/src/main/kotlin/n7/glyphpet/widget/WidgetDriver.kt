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
import n7.glyphpet.pet.GrowResult
import n7.glyphpet.pet.Mood
import n7.glyphpet.pet.Nursery
import n7.glyphpet.pet.PetEngine
import n7.glyphpet.pet.PetRules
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
 *
 * Android freezes our process ten seconds after it is done with our last broadcast or screen, so a picture is sent to stand
 * for half an hour: nothing of ours comes back in a minute to change it. A worn-out pet, which wakes up in a minute or two, is
 * shown rested already ([shown]), and a battery saver turned on or off meanwhile is seen at whatever wakes us next.
 *
 * Everything runs on the main thread in small pieces; only the cutting of a loop and its bitmaps have a thread of their own.
 */
object WidgetDriver {
    /** A reaction lasts at most this long after the last press: with [WAIT_MS] it is over before Android freezes us. */
    const val REACTION_MS = 6_800L

    /** Its next loop is begun this long after the last press (more may come), and waited for at most this long at the end. */
    private const val MAKE_AFTER_MS = 400L
    private const val WAIT_MS = 1_500L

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

    /** The toy on the matrix reads the save every couple of seconds: silent for this long, it is gone. */
    private const val TOY_GAP_MS = 6_000L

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

        init {
            if (!views.linked) keys.doubt()
        }
    }

    /** One widget on the home screen. */
    private class Placed(val id: Int, val wide: Boolean)

    private var setup: Setup? = null
    private var placed: List<Placed> = emptyList()
    private var watching = false
    private val holds = ArrayList<BroadcastHold>()

    /** The app's own screens in front: the home screen cannot be seen behind them. A new one comes before the old one leaves. */
    private val covers = HashSet<Any>()
    private var noticedAt = Long.MIN_VALUE / 2
    private var toySays: String? = null
    private var toyAt = Long.MIN_VALUE / 2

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
        count(s)
        if (placed.isEmpty()) return finish()
        // A reaction brings the widgets up to date when it ends.
        if (playing == null) show(s) else finish()
    }

    /** The time the pet has lived on the home screen since the last look ([PetStore.atHome]). */
    private fun count(s: Setup) {
        // None of them has shown anything yet: the first one is just being placed, and its time starts now.
        if (placed.none { s.keys.known(it.id) }) s.store.atHome(placed = false)
        s.store.atHome(placed.isNotEmpty())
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
        toyAt = SystemClock.uptimeMillis()
        val st = state(nursery)
        val says = st.picture + st.words + party(nursery)
        if (says == toySays) return
        toySays = says
        happened(context)
    }

    /** The toy or the notification listener is gone, and with it what kept our process going: the widgets are on their own. */
    fun leftAlone(context: Context) {
        toyAt = Long.MIN_VALUE / 2
        if (!nonePlaced()) refresh(context)
    }

    /**
     * A [screen] of the app came in front ([on]) or went away: then the widgets show what was done there. One that is only
     * built anew for a turned phone ([turning]) has not gone anywhere.
     */
    fun coveredBy(screen: Context, on: Boolean, turning: Boolean = false) {
        if (on) covers += screen else covers -= screen
        if (turning || covers.isNotEmpty()) return
        val s = start(screen)
        // A hatch or an evolution the owner has just watched in the app is not news.
        if (placed.isNotEmpty()) party(s.store.nursery())?.let { s.keys.party = it }
        refresh(screen)
    }

    /** A notification that would alert the owner: the pet looks up. */
    fun notice(context: Context) {
        if (nonePlaced()) return
        val now = SystemClock.uptimeMillis()
        if (playing != null || now - noticedAt < NOTICE_GAP_MS) return
        val s = start(context)
        if (placed.isEmpty() || s.power.isPowerSaveMode || !seen(s)) return
        noticedAt = now
        val st = shown(s.store.nursery())
        if (st.hasPet && !st.egg) react(s, st, st, st) { it.notice() }
    }

    /** The phone starts or stops ringing. */
    fun ringing(context: Context, on: Boolean) {
        if (nonePlaced()) return
        val s = start(context)
        if (!on) { playing?.let { it.state = state(s.store.nursery()) }; return }
        if (placed.isEmpty() || s.power.isPowerSaveMode || !seen(s)) return
        val n = s.store.nursery()
        if (n.active != null && n.eggOnMatrix == null) react(s, shown(n), state(n, ringing = true), shown(n)) { }
    }

    /** A press on a widget. */
    fun press(context: Context, press: Press, hold: BroadcastHold) {
        holds += hold
        val s = start(context)
        if (placed.isEmpty()) return finish()
        // First the time that has passed, with the pet as it left it: a meal now does not count for the hours before it.
        count(s)
        val before = s.store.nursery()
        val act = state(before).act(press)
        // What it was pressed for is gone by now: only show how things are.
        if (act == Act.NOTHING) return if (playing == null) show(s) else finish()
        val play = carryOut(s.store, act)
        val after = s.store.nursery()
        val party = celebrate(s, after)
        react(s, shown(before), state(after), shown(after)) { play(it); party?.invoke(it) }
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
            if (ate) store.caredFor()
            ({ it.feed(ate) })
        }
        Act.STROKE -> {
            store.stroke()
            store.caredFor()
            ({ it.pet() })
        }
        Act.GROW -> {
            // The last one plays as the evolution itself ([celebrate]).
            val shook = store.growShake() == GrowResult.SHOOK
            ({ if (shook) it.surge() })
        }
        Act.PEEK -> ({ it.pet() })
        Act.SPARK -> ({ it.signatureNow() })
        Act.REFUSE -> ({ it.feed(false) })
        Act.NOTHING -> ({ })
    }

    fun forget(context: Context, ids: IntArray) {
        val s = start(context)
        ids.forEach(s.keys::forget)
        if (placed.isNotEmpty()) return
        ready = null
        s.store.atHome(placed = false)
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

    /** How things are now. */
    private fun state(n: Nursery, ringing: Boolean = false) = WidgetState(n, PetAlerts.missedCalls > 0, ringing)

    /** Something keeps the process going, so it sees the pet change by itself. */
    private fun keptGoing() = PetAlerts.listening || SystemClock.uptimeMillis() - toyAt < TOY_GAP_MS

    /**
     * How the calm widget shows [n]: as it is, or, with nobody here to see a worn-out pet wake up, rested already. It is
     * asleep or tired for a minute or two; the picture stands for half an hour. A press still finds it as it is.
     */
    private fun shown(n: Nursery) = state(if (keptGoing()) n else n.copy(stats = PetRules.rested(n.stats, grown = n.grown)))

    /** Whether the owner can see the home screen now, as far as we can tell. */
    private fun seen(s: Setup) = covers.isEmpty() && s.power.isInteractive && !s.keyguard.isKeyguardLocked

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
        val st = shown(n)
        if (seen(s)) celebrate(s, n)?.let { return react(s, st, st, st, it) }
        main.removeCallbacks(wake)
        if (st.mood == Mood.SLEEPING && !st.egg && keptGoing()) main.postDelayed(wake, SLEEP_CHECK_MS)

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
        if (stale.isNotEmpty()) {
            val made = ready?.takeIf { it.key == st.picture }
            if (made == null) {
                // A new widget has nothing yet: it gets a picture at once, while the loop is made.
                val bare = stale.filter { s.keys.picture(it.id) == null }
                if (bare.isNotEmpty()) {
                    val first = bitmaps.kept(WidgetPet().tick(st.scene))
                    for (w in bare) s.manager.updateAppWidget(w.id, s.views.still(w.wide, st, rooms.getValue(w), first))
                }
                return make(s, st)
            }
            val loop = made.loop.startingNear(lastLive)
            for (w in stale) {
                // The battery saver is on: one picture, and nothing moves.
                val views = if (saver) s.views.still(w.wide, st, rooms.getValue(w), made.pictures[made.loop.typical])
                else s.views.living(w.wide, st, rooms.getValue(w), loop, made.pictures)
                s.manager.updateAppWidget(w.id, views)
            }
        }
        for (w in stale) s.keys.shown(w.id, picture, words(w))
        lastLive = null
        finish()
    }

    /** The loop being made now; another one, or a new press, drops it. */
    private class Making(val key: String, val recorder: CalmRecorder)
    private var making: Making? = null

    /** Makes the loop of [st] a piece at a time, then [show]s it; in the middle of a reaction it only lies [ready]. */
    private fun make(s: Setup, st: WidgetState) {
        if (making?.key == st.picture || ready?.key == st.picture) return
        Making(st.picture, CalmRecorder(st.scene)).let { making = it; piece(s, it) }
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
                    else -> { making = null; ready = Ready(m.key, loop, pictures); if (playing == null) show(s) }
                }
            }
        }
    }

    // --- live ---------------------------------------------------------------------------------------------------------

    /** A reaction on the widgets now: a pet of its own, living the next few seconds frame by frame. */
    private class Playing(val setup: Setup, val before: Scene, var state: WidgetState, var next: WidgetState, var until: Long) {
        val pet = WidgetPet(SystemClock.uptimeMillis().toInt())
        val waiting = ArrayList<(PetEngine) -> Unit>()
        var warm = WARM_UP
        var startedAt = 0L

        /** When the next frame is due (uptime): frames keep an even beat however long each takes. */
        var due = 0L
        var sent: IntArray? = null

        /** The words have changed since they were last sent. */
        var words = true

        /** Frames in a row with nothing going on: one alone may be the last before a dissolve. */
        var calm = 0

        /** The reaction is over, and the pet lives on as it will in its loop ([next]) until that is ready. */
        var resting = false
    }

    private var playing: Playing? = null
    private val beat = Runnable { playing?.let(::frame) }
    private val begin = Runnable { playing?.let { make(it.setup, it.next) } }

    /**
     * Plays [what] on the widgets, from how things were [before] to how they are [now] and then on to the calm of [next];
     * joins the reaction already playing.
     */
    private fun react(s: Setup, before: WidgetState, now: WidgetState, next: WidgetState, what: (PetEngine) -> Unit) {
        val until = SystemClock.uptimeMillis() + REACTION_MS
        making = null
        main.removeCallbacks(begin)
        main.postDelayed(begin, MAKE_AFTER_MS)
        playing?.let { p ->
            p.state = now
            p.next = next
            p.words = true
            p.until = until
            p.calm = 0
            p.resting = false
            if (p.warm > 0) p.waiting += what else what(p.pet.engine)
            return finish()
        }
        main.removeCallbacks(wake)
        // If we die in the middle, the next update finds widgets that show nothing it knows, and puts them right.
        for (w in placed) s.keys.reacting(w.id)
        val p = Playing(s, before.scene, now, next, until)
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
        p.calm = if (p.pet.engine.settled) p.calm + 1 else 0
        val still = p.calm > 1
        if (p.resting && (now >= p.until + WAIT_MS || still && ready?.key == p.next.picture)) {
            playing = null
            lastLive = out
            return show(p.setup)
        }
        if (!p.resting && (now >= p.until || still && now - p.startedAt >= SHORTEST_MS)) rest(p)
        main.postAtTime(beat, p.due)
    }

    /** The reaction is over: the pet goes on to [Playing.next] before the eyes, and its loop is begun if it is not yet. */
    private fun rest(p: Playing) {
        p.resting = true
        p.calm = 0
        p.words = true
        p.state = p.next
        main.removeCallbacks(begin)
        begin.run()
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
        // Android brings the next press only when this one is let go, so it is let go as soon as it is answered. The process is
        // not frozen before ten seconds after that, and the reaction and its loop are done by then.
        if (first) finish()
    }
}
