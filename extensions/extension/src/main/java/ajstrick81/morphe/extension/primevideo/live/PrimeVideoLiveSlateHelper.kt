package ajstrick81.morphe.extension.primevideo.live

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.io.File
import java.lang.ref.WeakReference
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import org.json.JSONObject

/**
 * Prime Video Android TV: "We'll Be Right Back" slate + mute over LIVE sports
 * commercial breaks, lifted when the game returns.
 *
 * WHY A MASK (learned on-device 2026-12-11, NBA on coffey, PV 6.24.15):
 * live games play through Amazon's Sye player as ONE UDP flow with the ads
 * stitched in server-side. There is no ad manifest, no cue list and no Java
 * break event, and the v16 chapteringAdBreak kill was active yet every break
 * played. Nothing can be removed client-side, so the ceiling is to cover the
 * break, as the ESPN (#150) and Paramount+ live slates do.
 *
 * TRIGGER: frame cadence. The game is 60 fps (50 fps in 50 Hz regions) and the
 * stitched ads are 30 (25) fps. On 7/7 measured breaks the decoder's frame
 * duration flipped 16.7 ms -> 33.3 ms at the first ad frame and back at the
 * last. Live frames go through PV's media3 1.3.1 MediaCodecVideoRenderer
 * (non-tunneled, one ExoPlayer for the whole game), so [onFrame] is fed the
 * presentation time of every decoded output buffer, dropped frames included,
 * from processOutputBuffer. A stream only "arms" after [ARM_US] of fast frames,
 * so 24/30 fps VOD can never trigger.
 *
 * TRAILING ADS (#381): some breaks end with one or two 15 s ads that already run
 * at 60 fps. They were converted from 24/30 fps, so they repeat pictures, and a
 * repeated picture is a near-empty compressed frame. The slate therefore stays up
 * until 1.25 s pass without one, for 35 s at most ([LiveBreakEnd]).
 *
 * MUTE: MediaPipelineBackendEngine.setProperty("audioVolume", v) is the
 * player's own volume (native calls it by name, so the name is stable).
 * [filterProperty] rewrites the value to 0 while the slate is up, so the app
 * can't un-mute mid-break, and records the app's last value to restore.
 *
 * MODES (D-pad on the slate opens a picker; choice persists in `slate_mode`):
 *   stadium  - animated stadium-lights page in a WebView (default). The page
 *              ships in the APK (assets/morphe/pv_slate.html, copied from
 *              docs/slates/primevideo_overlay/index.html at build time); a
 *              files/pv_overlay/index.html overrides it. Falls back to graphic
 *              if neither loads or the TV has no WebView.
 *   graphic  - the classic built-in "We'll Be Right Back" card, drawn natively
 *   scores   - in-progress games from ESPN's public scoreboard API
 *              (the only mode that makes a network call; not project-owned)
 *   blank    - plain black
 *
 * START-UP: the first WebView in the process takes about a second to create, and
 * its page a moment more to draw (#381: ads kept playing, then a black screen, on
 * the first break). So once a stream arms, the stadium page is built ahead of the
 * first break and kept hidden ([preloadSlate]). Later breaks build it on demand,
 * which takes a fraction of a second, so no page is held for the whole game.
 *
 * Markers in /sdcard/Android/data/<pkg>/files/ (nothing is bundled):
 *   slate_off          disable the slate (ads play normally)
 *   slate_mode         stadium | graphic | scores | blank
 *   slate_preview      show the slate for 15 s when the app starts (to check
 *                      the look without a live game); built ahead, as in a game
 *   slate_hold_ms      how long 30 fps must last before the slate shows
 *                      (default 500)
 *   slate_leagues      scores mode leagues, e.g. "basketball/nba,football/nfl"
 *   pv_slate_bg.png    optional background art for the graphic mode
 *   pv_slate_logo.png  optional logo art (replaces the text wordmark)
 *   pv_overlay/index.html  optional replacement page for the stadium mode
 */
object PrimeVideoLiveSlateHelper {

    private const val TAG = "MORPHE-PV-SLATE"

    // ── cadence detector tuning (content time, microseconds) ──────────────────
    private const val ARM_US = 10_000_000L          // 10 s of fast frames arms a stream
    private const val DEFAULT_ON_HOLD_US = 500_000L    // 0.5 s of 30 fps raises the slate
    private const val DISCONTINUITY_US = 250_000L   // gaps beyond this reset the runs
    private const val SPLICE_WINDOW_US = 1_500_000L  // a jump back primes the fast path this long
    private const val SPLICE_HOLD_US = 150_000L      // ~5 frames of 30 fps after a jump back
    private val FAM60_FAST = 15_000L..18_500L       // 59.94/60 fps (16.7 ms)
    private val FAM60_SLOW = 30_000L..37_000L       // 29.97/30 fps ads (33.4 ms)
    private val FAM50_FAST = 18_501L..21_500L       // 50 fps (20 ms)
    private val FAM50_SLOW = 37_001L..43_000L       // 25 fps ads (40 ms)
    private const val DIAG_EVERY_US = 30_000_000L

    private const val FAILSAFE_HIDE_MS = 480_000L   // never mask longer than 8 min
    private const val STALL_HIDE_MS = 15_000L       // frames stopped (playback ended)
    private const val PREVIEW_MS = 15_000L
    private const val PREVIEW_PRELOAD_MS = 1_000L
    private const val PREVIEW_START_MS = 5_000L
    private const val RESUME_PRELOAD_MS = 1_500L
    private const val TICK_MS = 1_000L
    private const val ENTER_FADE_MS = 160L
    private const val EXIT_FADE_MS = 220L

    private const val DISABLE_MARKER = "slate_off"
    private const val MODE_MARKER = "slate_mode"
    private const val PREVIEW_MARKER = "slate_preview"
    private const val HOLD_MARKER = "slate_hold_ms"
    private const val LEAGUES_MARKER = "slate_leagues"
    private const val BG_FILE = "pv_slate_bg"
    private const val LOGO_FILE = "pv_slate_logo"

    private enum class Mode(val token: String, val label: String) {
        STADIUM("stadium", "Prime Video slate"),
        GRAPHIC("graphic", "Classic slate"),
        SCORES("scores", "Live scores"),
        BLANK("blank", "Blank"),
    }

    private val PICKER_MODES = listOf(Mode.STADIUM, Mode.GRAPHIC, Mode.SCORES, Mode.BLANK)

    private const val PAGE_DIR = "pv_overlay"              // files/pv_overlay/index.html overrides
    private const val PAGE_ASSET = "morphe/pv_slate.html"  // bundled by the patch
    private const val SMILE_CACHE = "pv_slate_smile.png"   // app smile, written for the page

    private val mainHandler = Handler(Looper.getMainLooper())
    private val netExecutor = Executors.newSingleThreadExecutor()

    // ── state touched only on the playback thread (onFrame) ───────────────────
    private var lastPtsUs = Long.MIN_VALUE
    private var spliceArmedUs = 0L
    private var family = -1                         // -1 unknown, 0 = 60/30, 1 = 50/25
    private var fam60Us = 0L
    private var fam50Us = 0L
    private var fastRunUs = 0L
    private var slowRunUs = 0L
    private var armed = false
    private var inBreak = false
    private var diagAccUs = 0L
    private var diagFast = 0
    private var diagSlow = 0
    private var diagOther = 0
    private val diagHist = IntArray(64)              // frame spacing, 1 ms buckets
    private var onHoldUs = DEFAULT_ON_HOLD_US
    private val breakEnd = LiveBreakEnd()            // when to lift; also fed by onInput

    @Volatile private var lastFrameAt = 0L
    @Volatile private var resetRequested = false

    // ── main-thread state ──────────────────────────────────────────────────────
    private var activityRef: WeakReference<Activity> = WeakReference(null)
    private var overlay: FrameLayout? = null
    private var previousFocus: WeakReference<View> = WeakReference(null)
    private var shownAt = 0L
    private var shown = false
    private var previewing = false
    private var currentMode = Mode.STADIUM
    private var pageView: android.webkit.WebView? = null
    private var preloadWanted = false               // a stream armed and no slate has shown in it yet
    private var preloaded: FrameLayout? = null      // stadium layer built ahead, hidden in the content root
    private var preloadedPage: android.webkit.WebView? = null
    private var retireOld: (() -> Unit)? = null     // removes the slate a style switch replaced
    private var pickerView: LinearLayout? = null
    private var pickerIndex = 0
    private var fadeViews: Pair<TextView, TextView>? = null
    private var fadeShowingFirst = true

    // ── engine (mute) ──────────────────────────────────────────────────────────
    private var engineRef: WeakReference<Any> = WeakReference(null)
    @Volatile private var muted = false
    @Volatile private var appVolume = "1.0"

    // ═══════════════════════ entry points (injected smali) ═════════════════════

    /** MainActivity.onStart: the slate's host is this activity's content root. */
    @JvmStatic
    fun registerActivity(activity: Activity) {
        activityRef = WeakReference(activity)
        mainHandler.removeCallbacks(tick)
        mainHandler.postDelayed(tick, TICK_MS)
        onHoldUs = readHoldUs(activity)
        // Decode the smile off the main thread now so the first slate isn't delayed.
        val app = activity.applicationContext
        netExecutor.execute { appSmile(app) }
        Log.i(TAG, "registered ${activity.javaClass.simpleName} (onHold=${onHoldUs / 1000} ms)")
        PrimeVideoLiveSlateDiag.banner()
        if (preloadWanted) mainHandler.postDelayed({ preloadSlate() }, RESUME_PRELOAD_MS)
        if (markerExists(activity, PREVIEW_MARKER)) {
            mainHandler.postDelayed({ preloadWanted = true; preloadSlate() }, PREVIEW_PRELOAD_MS)
            mainHandler.postDelayed({
                Log.i(TAG, "preview: showing slate for ${PREVIEW_MS / 1000} s")
                previewing = true
                showSlate("preview")
                mainHandler.postDelayed({ if (previewing) { previewing = false; hideSlate("preview end") } }, PREVIEW_MS)
            }, PREVIEW_START_MS)
        }
    }

    /** MainActivity.onStop. */
    @JvmStatic
    fun unregisterActivity(activity: Activity) {
        PrimeVideoLiveSlateDiag.note("activity stopped (current=${activityRef.get() === activity}, shown=$shown, armed=$armed, inBreak=$inBreak)")
        if (activityRef.get() === activity) {
            hideSlate("activity stopped")
            releasePreload()                         // it belongs to this activity; onStart builds it again
            mainHandler.removeCallbacks(tick)
            activityRef = WeakReference(null)
        }
    }

    /** MediaPipelineBackendEngine.init: a new playback session. */
    @JvmStatic
    fun onEngine(engine: Any?) {
        if (engine == null) return
        engineRef = WeakReference(engine)
        resetRequested = true
        Log.i(TAG, "engine captured (${engine.javaClass.simpleName}@${Integer.toHexString(System.identityHashCode(engine))})")
    }

    /** MediaPipelineBackendEngine.shutdown/destroy: the session is ending. */
    @JvmStatic
    fun onEngineGone(engine: Any?) {
        if (engine != null && engineRef.get() === engine) {
            resetRequested = true
            mainHandler.post { if (!previewing) { hideSlate("engine shutdown"); dropPreload() } }
        }
    }

    /**
     * MediaPipelineBackendEngine.setProperty(key, value): returns the value to
     * use. While muted, audioVolume becomes 0 so nothing un-mutes the break.
     */
    @JvmStatic
    fun filterProperty(engine: Any?, key: String?, value: String?): String? {
        try { PrimeVideoLiveSlateDiag.property(key, value) } catch (t: Throwable) { Log.w(TAG, "diag property failed: $t") }
        if (key != "audioVolume" || value == null) return value
        if (!muted) {
            appVolume = value
            return value
        }
        if (value != "0.0") appVolume = value   // remember the app's wish for the restore
        return "0.0"
    }

    /**
     * MediaCodecVideoRenderer.processOutputBuffer: presentation time of each
     * decoded video buffer. Runs on the playback thread ~60x/s, so keep it cheap.
     */
    @JvmStatic
    fun onFrame(ptsUs: Long) {
        try {
            frame(ptsUs)
        } catch (t: Throwable) {
            Log.w(TAG, "onFrame failed: $t")
        }
    }

    /**
     * Diagnostic build (#381): processOutputBuffer's bufferFlags, sampleCount,
     * bufferPresentationTimeUs, isDecodeOnlyBuffer, isLastBuffer and Format
     * (p8..p14). Runs the detector exactly as [onFrame] does, then logs.
     */
    @JvmStatic
    fun onFrameEx(flags: Int, samples: Int, ptsUs: Long, isDecodeOnly: Boolean, isLast: Boolean, format: Any?) {
        onFrame(ptsUs)
        try {
            PrimeVideoLiveSlateDiag.frame(ptsUs, flags, samples, isDecodeOnly, format)
        } catch (t: Throwable) {
            Log.w(TAG, "diag frame failed: $t")
        }
    }

    /**
     * media3's onQueueInputBuffer, once per compressed video frame. The detector
     * only needs its size ([LiveBreakEnd]); the diagnostics read the rest.
     */
    @JvmStatic
    fun onInput(data: java.nio.ByteBuffer?, ptsUs: Long, flags: Int) {
        if (data != null) breakEnd.queued(ptsUs, data.limit())
        PrimeVideoLiveSlateDiag.input(data, ptsUs, flags)
    }

    // ═══════════════════════════ cadence detector ══════════════════════════════

    private fun frame(ptsUs: Long) {
        if (resetRequested) {
            resetRequested = false
            resetCadence()
        }
        lastFrameAt = SystemClock.uptimeMillis()
        val prev = lastPtsUs
        if (ptsUs == prev) return                    // same buffer offered again
        lastPtsUs = ptsUs
        if (prev == Long.MIN_VALUE) return
        val d = ptsUs - prev
        if (d <= 0 || d > DISCONTINUITY_US) {        // seek, splice, time jump back
            if (d < 0 && armed && !inBreak) {
                // Every measured break (7/7, 2026-12-11) opened with the stream
                // clock jumping backwards at the first ad frame. Remember it so a
                // short run of 30 fps right after can raise the slate early.
                spliceArmedUs = SPLICE_WINDOW_US
                Log.i(TAG, "splice: stream clock jumped back ${-d / 1000} ms")
            }
            fastRunUs = 0; slowRunUs = 0
            breakEnd.jumped(ptsUs)
            return
        }
        if (spliceArmedUs > 0) spliceArmedUs -= d

        // Classify against the two broadcast families: 59.94/60 fps games with
        // 29.97/30 fps ads, and 50 fps games with 25 fps ads. Fixed windows, not
        // a learned baseline: on the first live test (2026-12-11) a learned
        // baseline locked onto one 11.6 ms start-up gap and never armed.
        // Before arming we count both families; the first to reach ARM_US of
        // fast frames decides the stream's family for the session.
        var fam = family
        if (fam < 0) {
            if (d in FAM60_FAST) fam60Us += d
            else if (d in FAM50_FAST) fam50Us += d
            if (fam60Us >= ARM_US) fam = 0 else if (fam50Us >= ARM_US) fam = 1
            if (fam >= 0) {
                family = fam
                armed = true
                fastRunUs = 0; slowRunUs = 0
                Log.i(TAG, "cadence armed: ${if (fam == 0) "60/30" else "50/25"} fps stream")
                mainHandler.post { preloadWanted = true; preloadSlate() }
            }
        }
        val fastWin = if (fam == 1) FAM50_FAST else FAM60_FAST
        val slowWin = if (fam == 1) FAM50_SLOW else FAM60_SLOW
        val base = if (fam == 1) 20_000L else 16_683L
        diagHist[(d / 1000L).toInt().coerceIn(0, diagHist.size - 1)]++
        when {
            d in fastWin -> { fastRunUs += d; slowRunUs = 0; diagFast++ }
            d in slowWin -> { slowRunUs += d; fastRunUs = 0; diagSlow++ }
            else -> { diagOther++ }
        }
        breakEnd.shown(ptsUs, d, slowRunUs)

        val spliceHit = spliceArmedUs > 0 && slowRunUs >= SPLICE_HOLD_US
        if (armed && !inBreak && (slowRunUs >= onHoldUs || spliceHit)) {
            spliceArmedUs = 0
            inBreak = true
            Log.i(TAG, "PVLIVE break=on (slow ${slowRunUs / 1000} ms at ~${fps(d)} fps, base ~${fps(base)} fps${if (spliceHit) ", after splice" else ""})")
            PrimeVideoLiveSlateDiag.transition(true)
            mainHandler.post { showSlate("cadence") }
        } else if (inBreak) {
            when (breakEnd.step(d, fastRunUs, slowRunUs, onHoldUs)) {
                LiveBreakEnd.Step.FULL_RATE_BACK -> {
                    Log.i(TAG, "PVLIVE full rate back (fast ${fastRunUs / 1000} ms): checking for a trailing ad")
                    PrimeVideoLiveSlateDiag.fullRateBack()
                }
                LiveBreakEnd.Step.SLOW_AGAIN ->
                    Log.i(TAG, "PVLIVE 30 fps again after ${breakEnd.waitedMs()} ms: the break goes on")
                LiveBreakEnd.Step.LIFT -> {
                    inBreak = false
                    Log.i(TAG, "PVLIVE break=off (${breakEnd.summary()})")
                    PrimeVideoLiveSlateDiag.transition(false)
                    mainHandler.post { if (!previewing) hideSlate("cadence") }
                }
                else -> {}
            }
        }

        diagAccUs += d
        if (diagAccUs >= DIAG_EVERY_US) {
            val top = diagHist.indices.sortedByDescending { diagHist[it] }.take(3)
                .filter { diagHist[it] > 0 }.joinToString(" ") { "${it}ms:${diagHist[it]}" }
            Log.i(TAG, "cadence: fast=$diagFast slow=$diagSlow other=$diagOther spacing[$top] armed=$armed inBreak=$inBreak")
            java.util.Arrays.fill(diagHist, 0)
            diagAccUs = 0; diagFast = 0; diagSlow = 0; diagOther = 0
        }
    }

    private fun resetCadence() {
        breakEnd.reset()
        PrimeVideoLiveSlateDiag.reset()
        lastPtsUs = Long.MIN_VALUE
        family = -1; fam60Us = 0; fam50Us = 0; fastRunUs = 0; slowRunUs = 0
        armed = false
        mainHandler.post { if (!previewing) dropPreload() }
        diagAccUs = 0; diagFast = 0; diagSlow = 0; diagOther = 0
        if (inBreak) {
            inBreak = false
            mainHandler.post { if (!previewing) hideSlate("new session") }
        }
    }

    private fun fps(deltaUs: Long): Long = if (deltaUs > 0) Math.round(1_000_000.0 / deltaUs) else 0

    // Main-thread watchdog: stalled frames, failsafe and mute re-assert.
    private val tick = object : Runnable {
        override fun run() {
            if (shown && !previewing) {
                val now = SystemClock.uptimeMillis()
                if (now - lastFrameAt > STALL_HIDE_MS) hideSlate("frames stopped")
                else if (now - shownAt > FAILSAFE_HIDE_MS) hideSlate("failsafe")
            }
            if (activityRef.get() != null) mainHandler.postDelayed(this, TICK_MS)
        }
    }

    // ═══════════════════════════════ show / hide ═══════════════════════════════

    private fun showSlate(reason: String) {
        if (shown) {
            PrimeVideoLiveSlateDiag.note("show($reason) ignored: a slate is already marked as shown")
            return
        }
        val activity = activityRef.get() ?: run { Log.w(TAG, "no activity; slate skipped"); return }
        val root = activity.findViewById<ViewGroup>(android.R.id.content) ?: run {
            PrimeVideoLiveSlateDiag.note("show($reason) skipped: the activity has no content view")
            return
        }
        if (markerExists(activity, DISABLE_MARKER)) {
            Log.i(TAG, "slate_off present; break left alone")
            return
        }
        setMuted(true)                               // first: building the slate can take a moment
        currentMode = readMode(activity)
        previousFocus = WeakReference(activity.currentFocus)
        val early = preloaded
        attach(root, currentMode)
        dropPreload()                                // used, or not needed for this style
        shown = true
        shownAt = SystemClock.uptimeMillis()
        Log.i(TAG, "slate shown mode=${currentMode.token} reason=$reason slate=${if (early != null && overlay === early) "built ahead" else "built now"}")
    }

    private fun hideSlate(reason: String) {
        if (!shown) return
        teardownLayer(animated = true)
        setMuted(false)
        shown = false
        previewing = false
        previousFocus.get()?.let { v -> if (v.isAttachedToWindow) v.requestFocus() }
        previousFocus = WeakReference(null)
        Log.i(TAG, "slate hidden ($reason) after ${(SystemClock.uptimeMillis() - shownAt) / 1000} s")
    }

    private fun attach(root: ViewGroup, mode: Mode, onShown: (() -> Unit)? = null) {
        val ctx = root.context
        val layer = when (mode) {
            Mode.STADIUM -> takePreload(root) ?: buildStadium(ctx) ?: buildGraphic(ctx)
            Mode.GRAPHIC -> buildGraphic(ctx)
            Mode.SCORES -> buildScores(ctx)
            Mode.BLANK -> FrameLayout(ctx).apply { setBackgroundColor(Color.BLACK) }
        }
        layer.isClickable = true
        layer.isFocusable = true
        layer.isFocusableInTouchMode = true
        layer.setOnKeyListener { _, keyCode, event -> onKey(root, keyCode, event) }
        layer.alpha = 0f
        if (layer.parent == null) root.addView(layer, fullSize()) else layer.visibility = View.VISIBLE
        layer.bringToFront()
        layer.requestFocus()
        layer.animate().alpha(1f).setDuration(ENTER_FADE_MS).withEndAction { onShown?.invoke() }.start()
        overlay = layer
    }

    private fun fullSize() =
        ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)

    // ── stadium page built ahead of the first break ────────────────────────────

    /**
     * Build the stadium slate now and keep it in the content root as INVISIBLE:
     * laid out at full size with its page loaded, but not drawn and not focusable.
     * The WebView is marked INVISIBLE too, not just the layer around it, so that a
     * WebView that checks only its own visibility also pauses the page's animation.
     */
    private fun preloadSlate() {
        if (!preloadWanted || shown || preloaded != null) return
        val activity = activityRef.get() ?: return
        val root = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        if (markerExists(activity, DISABLE_MARKER) || readMode(activity) != Mode.STADIUM) return
        val t0 = SystemClock.uptimeMillis()
        val layer = buildStadium(root.context) ?: return
        preloadedPage = pageView
        pageView = null
        preloadedPage?.visibility = View.INVISIBLE
        layer.visibility = View.INVISIBLE
        root.addView(layer, fullSize())
        preloaded = layer
        Log.i(TAG, "slate page built ahead in ${SystemClock.uptimeMillis() - t0} ms")
    }

    /** The slate built ahead, if it is still in this content root. */
    private fun takePreload(root: ViewGroup): FrameLayout? {
        val layer = preloaded ?: return null
        if (layer.parent !== root) { releasePreload(); return null }
        pageView = preloadedPage
        pageView?.visibility = View.VISIBLE
        preloaded = null
        preloadedPage = null
        return layer
    }

    private fun releasePreload() {
        val layer = preloaded
        val page = preloadedPage
        preloaded = null
        preloadedPage = null
        (layer?.parent as? ViewGroup)?.removeView(layer)
        releasePage(page)
    }

    /** Release it and don't build another until the next stream arms. */
    private fun dropPreload() {
        preloadWanted = false
        releasePreload()
    }

    private fun runRetireOld() {
        val retire = retireOld
        retireOld = null
        retire?.invoke()
    }

    private fun teardownLayer(animated: Boolean = false) {
        closePicker()
        stopFade()
        stopScores()
        runRetireOld()                               // a style switch was still fading in
        val page = pageView
        pageView = null
        val v = overlay ?: run { releasePage(page); return }
        overlay = null
        v.isFocusable = false
        v.setOnKeyListener(null)
        if (animated) {
            // Short fade so the game comes back without a hard cut.
            v.animate().alpha(0f).setDuration(EXIT_FADE_MS).withEndAction {
                (v.parent as? ViewGroup)?.removeView(v); releasePage(page)
            }.start()
        } else {
            (v.parent as? ViewGroup)?.removeView(v)
            releasePage(page)
        }
    }

    // ═══════════════════════════ stadium mode (WebView) ════════════════════════

    /**
     * The animated stadium page in a WebView, or null (caller falls back to the
     * classic card) if there is no page or no WebView on this TV. The page is
     * local; it fetches nothing. The WebView is not focusable, so the remote
     * still reaches the layer's picker.
     */
    private fun buildStadium(ctx: Context): FrameLayout? {
        val dir = filesDir(ctx)
        val override = dir?.let { File(File(it, PAGE_DIR), "index.html") }?.takeIf { it.exists() }
        val base = when {
            override != null -> "file://${override.absolutePath}"
            assetExists(ctx, PAGE_ASSET) -> "file:///android_asset/$PAGE_ASSET"
            else -> { Log.w(TAG, "stadium: no page (asset or $PAGE_DIR/index.html); classic card"); return null }
        }
        val params = ArrayList<String>()
        params += "fps=30"   // ~30 fps, as the native card, to spare the CPU for video
        if (android.text.format.DateFormat.is24HourFormat(ctx)) params += "h24=1"
        val logo = imageFile(ctx, LOGO_FILE)
        if (logo != null) params += "logo=" + enc("file://${logo.absolutePath}")
        else smileFile(ctx)?.let { params += "smile=" + enc("file://${it.absolutePath}") }
        val url = base + "?" + params.joinToString("&")

        val wv = try {
            android.webkit.WebView(ctx).apply {
                setBackgroundColor(Color.parseColor("#03070D"))
                settings.javaScriptEnabled = true
                settings.allowFileAccess = true
                @Suppress("DEPRECATION") settings.allowFileAccessFromFileURLs = true
                isFocusable = false; isFocusableInTouchMode = false
            }
        } catch (t: Throwable) {
            Log.w(TAG, "stadium: WebView unavailable ($t); classic card")
            return null
        }
        pageView = wv
        wv.loadUrl(url)
        Log.i(TAG, "stadium page loading $url")
        return FrameLayout(ctx).apply {
            setBackgroundColor(Color.parseColor("#03070D"))
            addView(wv, matchParent())
        }
    }

    // Stop the page's animation and free the renderer.
    private fun releasePage(wv: android.webkit.WebView?) {
        wv ?: return
        try {
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.stopLoading()
            wv.loadUrl("about:blank")
            wv.onPause()
            wv.destroy()
        } catch (_: Throwable) {}
    }

    private fun assetExists(ctx: Context, path: String): Boolean =
        try { ctx.assets.open(path).close(); true } catch (_: Throwable) { false }

    // The app's own smile as a PNG in the files folder, so the page can show it.
    private fun smileFile(ctx: Context): File? {
        val dir = filesDir(ctx) ?: return null
        val f = File(dir, SMILE_CACHE)
        if (f.exists() && f.length() > 0) return f
        val bmp = appSmile(ctx) ?: return null
        return try {
            f.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            f
        } catch (t: Throwable) {
            Log.w(TAG, "smile cache write failed: $t"); null
        }
    }

    private fun enc(s: String): String = java.net.URLEncoder.encode(s, "UTF-8")

    private fun setMuted(on: Boolean) {
        muted = on
        val engine = engineRef.get() ?: return
        try {
            // Our own call passes through filterProperty, which turns it into 0
            // while muted and lets the app's last volume through when not.
            engine.javaClass.getMethod("setProperty", String::class.java, String::class.java)
                .invoke(engine, "audioVolume", appVolume)
            Log.i(TAG, if (on) "player muted" else "player volume restored to $appVolume")
        } catch (t: Throwable) {
            Log.w(TAG, "setMuted($on) failed: $t")
        }
    }

    // ═══════════════════════════ picker (D-pad) ════════════════════════════════

    private fun onKey(root: ViewGroup, keyCode: Int, event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) {
            return pickerView != null && keyCode != KeyEvent.KEYCODE_BACK
        }
        if (pickerView == null) {
            return when (keyCode) {
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> { openPicker(); true }
                else -> false
            }
        }
        return when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> { movePicker(-1); true }
            KeyEvent.KEYCODE_DPAD_DOWN -> { movePicker(1); true }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> { applyPicker(root); true }
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> { closePicker(); true }
            else -> true
        }
    }

    private fun openPicker() {
        val layer = overlay ?: return
        val ctx = layer.context
        pickerIndex = PICKER_MODES.indexOf(currentMode).coerceAtLeast(0)
        val menu = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = dp(ctx, 14f).toFloat()
                setColor(Color.parseColor("#FA0B1726"))
                setStroke(dp(ctx, 1f), Color.parseColor("#3A4B60"))
            }
            setPadding(dp(ctx, 28f), dp(ctx, 18f), dp(ctx, 28f), dp(ctx, 18f))
        }
        menu.addView(TextView(ctx).apply {
            text = "SELECT SLATE"
            setTextColor(Color.parseColor("#9FB0C3"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            letterSpacing = 0.18f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(ctx, 10f))
        })
        PICKER_MODES.forEach { m ->
            menu.addView(
                TextView(ctx).apply {
                    text = m.label
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    setPadding(dp(ctx, 24f), dp(ctx, 8f), dp(ctx, 24f), dp(ctx, 8f))
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
            )
        }
        layer.addView(menu, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        menu.bringToFront()
        pickerView = menu
        renderPicker()
    }

    private fun renderPicker() {
        val menu = pickerView ?: return
        val ctx = menu.context
        for (i in PICKER_MODES.indices) {
            val tv = menu.getChildAt(i + 1) as? TextView ?: continue
            if (i == pickerIndex) {
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(ctx, 8f).toFloat(); setColor(Color.parseColor("#1A98FF"))
                }
                tv.setTextColor(Color.WHITE)
            } else {
                tv.background = null
                tv.setTextColor(Color.parseColor("#C9D3DE"))
            }
        }
    }

    private fun movePicker(delta: Int) {
        pickerIndex = (pickerIndex + delta + PICKER_MODES.size) % PICKER_MODES.size
        renderPicker()
    }

    private fun closePicker() {
        pickerView?.let { (it.parent as? ViewGroup)?.removeView(it) }
        pickerView = null
    }

    private fun applyPicker(root: ViewGroup) {
        val chosen = PICKER_MODES[pickerIndex]
        persistMode(root.context, chosen)
        if (chosen == currentMode) { closePicker(); return }
        // Fade the new slate in over the old one, then remove the old one, so the
        // ad underneath never shows through (#381).
        closePicker()
        stopFade()
        stopScores()
        runRetireOld()
        val oldLayer = overlay
        val oldPage = pageView
        oldLayer?.animate()?.cancel()                // still fading in after a quick second pick
        oldLayer?.alpha = 1f
        overlay = null
        pageView = null
        currentMode = chosen
        retireOld = {
            (oldLayer?.parent as? ViewGroup)?.removeView(oldLayer)
            releasePage(oldPage)
        }
        attach(root, chosen) { runRetireOld() }
        oldLayer?.isFocusable = false
        oldLayer?.setOnKeyListener(null)
        Log.i(TAG, "slate swapped -> ${chosen.token}")
    }

    // ═══════════════════════════ graphic mode ══════════════════════════════════

    private fun buildGraphic(ctx: Context): FrameLayout {
        val frame = FrameLayout(ctx)
        val bg = loadImage(ctx, BG_FILE)
        if (bg != null) {
            frame.setBackgroundColor(Color.BLACK)
            frame.addView(ImageView(ctx).apply {
                setImageBitmap(bg); scaleType = ImageView.ScaleType.CENTER_CROP
            }, matchParent())
        } else {
            frame.background = GradientDrawable().apply {
                gradientType = GradientDrawable.RADIAL_GRADIENT
                gradientRadius = ctx.resources.displayMetrics.widthPixels * 0.75f
                setGradientCenter(0.5f, 0.42f)
                colors = intArrayOf(Color.parseColor("#13304D"), Color.parseColor("#0A1B2E"), Color.parseColor("#040A13"))
            }
            frame.addView(MotionBackdropView(ctx), matchParent())
        }

        // Top-right pill: the current time, in the TV's own timezone and
        // 12/24-hour setting (TextClock follows both and ticks by itself).
        frame.addView(android.widget.TextClock(ctx).apply {
            format12Hour = "h:mm a"
            format24Hour = "HH:mm"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                cornerRadius = dp(ctx, 20f).toFloat()
                setColor(Color.parseColor("#8C1B2633"))
                setStroke(dp(ctx, 1f), Color.parseColor("#5F7084"))
            }
            setPadding(dp(ctx, 18f), dp(ctx, 7f), dp(ctx, 18f), dp(ctx, 7f))
        }, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END,
        ).apply { topMargin = dp(ctx, 22f); marginEnd = dp(ctx, 26f) })

        // Centre column: wordmark, title, glow line, cross-fading subtitle.
        val column = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        val logo = loadImage(ctx, LOGO_FILE)
        if (logo != null) {
            column.addView(ImageView(ctx).apply {
                setImageBitmap(logo); adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(ctx, 74f)).apply { bottomMargin = dp(ctx, 26f) })
        } else {
            // Plain text wordmark; no logo art is bundled (same rule as the ESPN card).
            column.addView(TextView(ctx).apply {
                text = "prime video"
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 54f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setShadowLayer(18f, 0f, 3f, Color.parseColor("#AA000000"))
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            // The smile comes from the app's own splash image at runtime.
            val smile = appSmile(ctx)
            if (smile != null) {
                // Sized to the wordmark as in the reference artwork, set clear of
                // the letters, and nudged left so the arc (not the arrowhead)
                // sits under the centre of the wordmark.
                val sw = dp(ctx, 150f)
                column.addView(SmileView(ctx, smile).apply { translationX = -dp(ctx, 6f).toFloat() },
                    LinearLayout.LayoutParams(sw, sw * smile.height / smile.width).apply {
                        topMargin = dp(ctx, 4f); bottomMargin = dp(ctx, 26f)
                    })
            } else {
                column.addView(View(ctx), LinearLayout.LayoutParams(1, dp(ctx, 26f)))
            }
        }
        column.addView(TextView(ctx).apply {
            text = "We’ll Be Right Back"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 38f)
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(22f, 0f, 4f, Color.parseColor("#B0000000"))
        }, wrap())
        column.addView(GlowLineView(ctx), LinearLayout.LayoutParams(dp(ctx, 420f), dp(ctx, 8f)).apply {
            topMargin = dp(ctx, 13f); bottomMargin = dp(ctx, 13f)
        })
        val line1 = subtitle(ctx, "LIVE SPORTS BROADCAST").apply { alpha = 1f }
        val line2 = subtitle(ctx, "COMMERCIAL BREAK IN PROGRESS").apply { alpha = 0f }
        column.addView(FrameLayout(ctx).apply {
            addView(line1, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
            addView(line2, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        }, wrap())
        frame.addView(column, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))

        // Footer.
        frame.addView(TextView(ctx).apply {
            text = "PRIME VIDEO SPORTS"
            setTextColor(Color.parseColor("#8090A2"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            letterSpacing = 0.08f
        }, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
        ).apply { bottomMargin = dp(ctx, 18f) })

        // Entrance: the centre block rises and settles while the layer fades in.
        column.translationY = dp(ctx, 14f).toFloat()
        column.scaleX = 0.97f; column.scaleY = 0.97f
        column.animate().translationY(0f).scaleX(1f).scaleY(1f).setDuration(520)
            .setInterpolator(android.view.animation.DecelerateInterpolator(2f)).start()

        startFade(line1, line2)
        return frame
    }

    // The Prime Video smile from the app's OWN splash screen
    // (assets/ignite-assets.tar -> images/splash_HD.png, a blue smile on
    // black), cropped and keyed to transparent. Nothing is bundled.
    @Volatile private var smileCache: android.graphics.Bitmap? = null
    private var smileTried = false

    @Synchronized
    private fun appSmile(ctx: Context): android.graphics.Bitmap? {
        smileCache?.let { return it }
        if (smileTried) return null
        smileTried = true
        try {
            // The asset is named .tar but is gzip-compressed (1f 8b) on 6.24.15.
            val png = ctx.assets.open("ignite-assets.tar").use { raw ->
                val buf = java.io.BufferedInputStream(raw)
                buf.mark(2)
                val gz = buf.read() == 0x1f && buf.read() == 0x8b
                buf.reset()
                tarEntry(if (gz) java.util.zip.GZIPInputStream(buf, 65536) else buf, "images/splash_HD.png")
            } ?: run {
                Log.i(TAG, "app smile: splash_HD.png not found in ignite-assets.tar"); return null
            }
            val src = android.graphics.BitmapFactory.decodeByteArray(png, 0, png.size) ?: return null
            val w = src.width; val h = src.height
            val px = IntArray(w * h)
            src.getPixels(px, 0, w, 0, 0, w, h)
            var x0 = w; var y0 = h; var x1 = -1; var y1 = -1
            for (y in 0 until h) for (x in 0 until w) {
                val c = px[y * w + x]
                val m = maxOf((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)
                if (m > 24) { if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y }
            }
            if (x1 < 0) return null
            val cw = x1 - x0 + 1; val ch = y1 - y0 + 1
            val out = IntArray(cw * ch)
            for (y in 0 until ch) for (x in 0 until cw) {
                val c = px[(y + y0) * w + (x + x0)]
                val r = (c shr 16) and 0xFF; val g = (c shr 8) and 0xFF; val b = c and 0xFF
                val a = maxOf(r, g, b)
                out[y * cw + x] = if (a == 0) 0 else
                    (a shl 24) or ((r * 255 / a) shl 16) or ((g * 255 / a) shl 8) or (b * 255 / a)
            }
            val bmp = android.graphics.Bitmap.createBitmap(out, cw, ch, android.graphics.Bitmap.Config.ARGB_8888)
            smileCache = bmp
            Log.i(TAG, "app smile loaded from splash (${cw}x${ch})")
            return bmp
        } catch (t: Throwable) {
            Log.w(TAG, "app smile failed: $t")
            return null
        }
    }

    // Minimal ustar reader: returns the bytes of [name], or null.
    private fun tarEntry(input: java.io.InputStream, name: String): ByteArray? {
        val ins = java.io.BufferedInputStream(input)
        val hdr = ByteArray(512)
        while (true) {
            if (!readFully(ins, hdr)) return null
            if (hdr.all { it.toInt() == 0 }) return null
            val entry = String(hdr, 0, 100, Charsets.US_ASCII).trimEnd('\u0000').trim()
            val ustar = String(hdr, 257, 5, Charsets.US_ASCII) == "ustar"
            val prefix = if (ustar) String(hdr, 345, 155, Charsets.US_ASCII).trimEnd('\u0000').trim() else ""
            val full = if (prefix.isNotEmpty()) "$prefix/$entry" else entry
            val size = String(hdr, 124, 12, Charsets.US_ASCII).trim('\u0000', ' ').toLongOrNull(8) ?: return null
            val padded = (size + 511) / 512 * 512
            if (full == name || full == "./$name") {
                val data = ByteArray(size.toInt())
                if (!readFully(ins, data)) return null
                return data
            }
            var skip = padded
            val scratch = ByteArray(8192)
            while (skip > 0) {
                val n = ins.read(scratch, 0, minOf(skip, scratch.size.toLong()).toInt())
                if (n < 0) return null
                skip -= n
            }
        }
    }

    private fun readFully(ins: java.io.InputStream, buf: ByteArray): Boolean {
        var off = 0
        while (off < buf.size) { val n = ins.read(buf, off, buf.size - off); if (n < 0) return false; off += n }
        return true
    }

    private fun subtitle(ctx: Context, s: String) = TextView(ctx).apply {
        text = s
        setTextColor(Color.parseColor("#DCE4EE"))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        letterSpacing = 0.06f
        gravity = Gravity.CENTER
    }

    // Slow fade between the two subtitle lines: hold ~4 s, 0.8 s out, 0.8 s in.
    private const val FADE_HOLD_MS = 4_000L
    private const val FADE_MS = 1_600L

    private val fadeStep = object : Runnable {
        override fun run() {
            val (a, b) = fadeViews ?: return
            val out = if (fadeShowingFirst) a else b
            val inn = if (fadeShowingFirst) b else a
            // Fade the current line fully out, then the next one in, so the two
            // phrases never overlap on screen.
            out.animate().alpha(0f).setDuration(FADE_MS / 2).withEndAction {
                inn.animate().alpha(1f).setDuration(FADE_MS / 2).start()
            }.start()
            fadeShowingFirst = !fadeShowingFirst
            mainHandler.postDelayed(this, FADE_HOLD_MS + FADE_MS)
        }
    }

    private fun startFade(a: TextView, b: TextView) {
        stopFade()
        fadeViews = a to b
        fadeShowingFirst = true
        mainHandler.postDelayed(fadeStep, FADE_HOLD_MS)
    }

    private fun stopFade() {
        mainHandler.removeCallbacks(fadeStep)
        fadeViews?.let { (a, b) -> a.animate().cancel(); b.animate().cancel() }
        fadeViews = null
    }

    /**
     * Animated backdrop: navy radial base and corner hex grid (drawn once into a
     * bitmap), plus a drifting glow, hex cells that light up and fade, light
     * streaks gliding across, and slow rising particles. Redrawn at ~30 fps.
     */
    private class MotionBackdropView(ctx: Context) : View(ctx) {
        private val density = ctx.resources.displayMetrics.density
        private var base: android.graphics.Bitmap? = null
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val path = Path()
        private val rnd = java.util.Random(7)
        private val start = SystemClock.uptimeMillis()
        private var lastDraw = 0L

        // Hex grid geometry (shared by base and highlights).
        private var r = 0f; private var dx = 0f; private var dy = 0f
        private class Cell(val x: Float, val y: Float, val k: Float)
        private val cells = ArrayList<Cell>()
        private class Lit(var cell: Int, var t0: Long, var dur: Long)
        private val lit = ArrayList<Lit>()
        private class Dot(var x: Float, var y: Float, val v: Float, val size: Float, val ph: Float)
        private val dots = ArrayList<Dot>()

        override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
            if (w == 0 || h == 0) return
            r = h / 13f; dx = r * Math.sqrt(3.0).toFloat(); dy = r * 1.5f
            cells.clear()
            var row = 0; var y = 0f
            while (y < h + r) {
                var x = if (row % 2 == 0) 0f else dx / 2
                while (x < w + dx) {
                    val tr = hyp(x - w, y) / (w * 0.45f)
                    val bl = hyp(x, y - h) / (w * 0.40f)
                    val k = (1f - minOf(tr, bl)).coerceIn(0f, 1f)
                    if (k > 0.02f) cells.add(Cell(x, y, k))
                    x += dx
                }
                y += dy; row++
            }
            base?.recycle()
            base = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888).also { bmp ->
                val c = Canvas(bmp)
                fill.shader = android.graphics.RadialGradient(w * 0.5f, h * 0.42f, w * 0.75f,
                    intArrayOf(Color.parseColor("#13304D"), Color.parseColor("#0A1B2E"), Color.parseColor("#040A13")),
                    floatArrayOf(0f, 0.5f, 1f), android.graphics.Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), fill)
                fill.shader = null
                stroke.strokeWidth = density; stroke.color = Color.parseColor("#2EA8FF")
                for (cell in cells) { stroke.alpha = (cell.k * cell.k * 70).toInt(); hex(c, cell.x, cell.y, r * 0.96f, stroke) }
            }
            lit.clear()
            val now = SystemClock.uptimeMillis()
            repeat(7) { lit.add(Lit(pickCell(), now - rnd.nextInt(3000), 2200L + rnd.nextInt(2200))) }
            dots.clear()
            repeat(46) {
                dots.add(Dot(rnd.nextFloat() * w, rnd.nextFloat() * h, (6f + rnd.nextFloat() * 14f) * density,
                    (0.8f + rnd.nextFloat() * 1.6f) * density, rnd.nextFloat() * 6.28f))
            }
        }

        private fun pickCell(): Int {
            if (cells.isEmpty()) return 0
            // Prefer the brighter corner cells.
            repeat(6) { val i = rnd.nextInt(cells.size); if (cells[i].k > 0.35f) return i }
            return rnd.nextInt(cells.size)
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            val bmp = base ?: return
            val now = SystemClock.uptimeMillis()
            val t = (now - start) / 1000f
            canvas.drawBitmap(bmp, 0f, 0f, null)

            // Drifting glow behind the title.
            val gx = w * (0.5f + 0.06f * Math.sin(t * 0.21).toFloat())
            val gy = h * (0.42f + 0.04f * Math.cos(t * 0.17).toFloat())
            fill.shader = android.graphics.RadialGradient(gx, gy, w * 0.32f,
                intArrayOf(Color.argb(46, 46, 140, 255), Color.argb(0, 46, 140, 255)), null, android.graphics.Shader.TileMode.CLAMP)
            canvas.drawCircle(gx, gy, w * 0.32f, fill)
            fill.shader = null

            // Hex cells lighting up and fading.
            if (cells.isNotEmpty()) for (l in lit) {
                var p = (now - l.t0).toFloat() / l.dur
                if (p >= 1f) { l.cell = pickCell(); l.t0 = now; l.dur = 2200L + rnd.nextInt(2200); p = 0f }
                val a = Math.sin(p * Math.PI).toFloat()
                val c = cells[l.cell.coerceIn(0, cells.size - 1)]
                fill.color = Color.parseColor("#2EA8FF"); fill.alpha = (a * 38 * c.k + 6 * a).toInt()
                hex(canvas, c.x, c.y, r * 0.90f, fill)
                stroke.strokeWidth = 1.6f * density; stroke.color = Color.parseColor("#7CC8FF"); stroke.alpha = (a * 150 * c.k).toInt()
                hex(canvas, c.x, c.y, r * 0.96f, stroke)
            }

            // Light streaks gliding across (top right and bottom left).
            streak(canvas, w, h * 0.125f, t, 9.0f, 0.0f, true)
            streak(canvas, w, h * 0.885f, t, 11.0f, 0.45f, false)

            // Rising particles.
            for (d in dots) {
                d.y -= d.v / 30f
                if (d.y < -4f) { d.y = h + 4f; d.x = rnd.nextFloat() * w }
                val tw = 0.55f + 0.45f * Math.sin(t * 1.7 + d.ph).toFloat()
                fill.color = Color.parseColor("#9FD3FF"); fill.alpha = (tw * 120).toInt()
                canvas.drawCircle(d.x, d.y, d.size, fill)
            }

            // ~30 fps is plenty for slow motion and keeps the CPU free for video.
            val next = maxOf(0L, 33L - (now - lastDraw))
            lastDraw = now
            postInvalidateDelayed(next)
        }

        private fun streak(c: Canvas, w: Float, y: Float, t: Float, period: Float, offset: Float, rightSide: Boolean) {
            val p = ((t / period) + offset) % 1f
            val len = w * 0.38f
            val x = -len + p * (w + 2 * len)
            val edge = if (rightSide) (x / w).coerceIn(0f, 1f) else (1f - x / w).coerceIn(0f, 1f)
            val a = (Math.sin(p * Math.PI).toFloat() * (0.35f + 0.65f * edge) * 150).toInt()
            fill.shader = android.graphics.LinearGradient(x, y, x + len, y,
                intArrayOf(Color.argb(0, 80, 170, 255), Color.argb(a, 140, 205, 255), Color.argb(0, 80, 170, 255)),
                null, android.graphics.Shader.TileMode.CLAMP)
            c.drawRect(x, y - density, x + len, y + density, fill)
            fill.shader = null
        }

        private fun hex(c: Canvas, cx: Float, cy: Float, rr: Float, p: Paint) {
            path.reset()
            for (i in 0..5) {
                val a = Math.toRadians((60.0 * i) - 30.0)
                val px = cx + rr * Math.cos(a).toFloat(); val py = cy + rr * Math.sin(a).toFloat()
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            c.drawPath(path, p)
        }

        private fun hyp(a: Float, b: Float) = Math.sqrt((a * a + b * b).toDouble()).toFloat()

        override fun onDetachedFromWindow() {
            super.onDetachedFromWindow()
            base?.recycle(); base = null
        }
    }

    /** The glow line under the title, with a highlight sweeping along it. */
    private class GlowLineView(ctx: Context) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val start = SystemClock.uptimeMillis()
        private val d = ctx.resources.displayMetrics.density

        override fun onDraw(c: Canvas) {
            val w = width.toFloat(); val h = height.toFloat(); val cy = h / 2
            p.shader = android.graphics.LinearGradient(0f, 0f, w, 0f,
                intArrayOf(Color.TRANSPARENT, Color.parseColor("#2EA8FF"), Color.parseColor("#7CC8FF"), Color.parseColor("#2EA8FF"), Color.TRANSPARENT),
                null, android.graphics.Shader.TileMode.CLAMP)
            c.drawRect(0f, cy - d, w, cy + d, p)
            // Soft halo.
            p.shader = android.graphics.LinearGradient(0f, 0f, w, 0f,
                intArrayOf(Color.TRANSPARENT, Color.argb(60, 46, 168, 255), Color.TRANSPARENT), null, android.graphics.Shader.TileMode.CLAMP)
            c.drawRect(0f, cy - 3 * d, w, cy + 3 * d, p)
            // Sweep every 3.2 s.
            val t = ((SystemClock.uptimeMillis() - start) % 3200L) / 3200f
            val x = -w * 0.2f + t * w * 1.4f
            p.shader = android.graphics.LinearGradient(x - w * 0.12f, 0f, x + w * 0.12f, 0f,
                intArrayOf(Color.TRANSPARENT, Color.WHITE, Color.TRANSPARENT), null, android.graphics.Shader.TileMode.CLAMP)
            c.drawRect(maxOf(0f, x - w * 0.12f), cy - d, minOf(w, x + w * 0.12f), cy + d, p)
            p.shader = null
            postInvalidateDelayed(33)
        }
    }

    /** The app's smile, with a glint passing over it every few seconds. */
    private class SmileView(ctx: Context, private val bmp: android.graphics.Bitmap) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val glint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_ATOP)
        }
        private val dst = android.graphics.RectF()
        private val start = SystemClock.uptimeMillis()

        override fun onDraw(c: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            dst.set(0f, 0f, w, h)
            val save = c.saveLayer(0f, 0f, w, h, null)
            c.drawBitmap(bmp, null, dst, p)
            val t = ((SystemClock.uptimeMillis() - start) % 4500L) / 4500f
            if (t < 0.35f) {
                val x = -w * 0.3f + (t / 0.35f) * w * 1.6f
                glint.shader = android.graphics.LinearGradient(x - w * 0.15f, 0f, x + w * 0.15f, h,
                    intArrayOf(Color.TRANSPARENT, Color.argb(170, 255, 255, 255), Color.TRANSPARENT), null,
                    android.graphics.Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w, h, glint)
            }
            c.restoreToCount(save)
            postInvalidateDelayed(33)
        }
    }

    // ═══════════════════════════ scores mode ═══════════════════════════════════
    // In-progress games from ESPN's public site API (no auth). PV gives us no
    // event id for the game being watched, so this rotates through every live
    // game in the chosen leagues. Endpoint shape as used by the ESPN slate.

    private val DEFAULT_LEAGUES = listOf("basketball/nba", "football/nfl")
    private const val SCORE_ROTATE_MS = 8_000L
    private var scoreCard: LinearLayout? = null
    @Volatile private var scoreGames: List<JSONObject> = emptyList()
    private var scoreIndex = 0
    private var scoreTicks = 0
    private var scoreLeagues: List<String> = DEFAULT_LEAGUES

    private val scoreStep = object : Runnable {
        override fun run() {
            if (scoreCard == null) return
            if (scoreTicks % 2 == 0) fetchScores()
            renderScore()
            scoreIndex++; scoreTicks++
            mainHandler.postDelayed(this, SCORE_ROTATE_MS)
        }
    }

    private fun buildScores(ctx: Context): FrameLayout {
        scoreLeagues = readLeagues(ctx)
        val frame = FrameLayout(ctx).apply {
            background = GradientDrawable().apply {
                gradientType = GradientDrawable.RADIAL_GRADIENT
                gradientRadius = ctx.resources.displayMetrics.widthPixels * 0.75f
                colors = intArrayOf(Color.parseColor("#102740"), Color.parseColor("#040A13"))
            }
        }
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable().apply {
                cornerRadius = dp(ctx, 18f).toFloat()
                setColor(Color.parseColor("#E6101B29"))
                setStroke(dp(ctx, 1f), Color.parseColor("#26384D"))
            }
            setPadding(dp(ctx, 40f), dp(ctx, 26f), dp(ctx, 40f), dp(ctx, 26f))
            minimumWidth = dp(ctx, 520f)
        }
        frame.addView(card, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        scoreCard = card
        scoreGames = emptyList(); scoreIndex = 0; scoreTicks = 0
        renderMessage("Loading scores…")
        mainHandler.post(scoreStep)
        Log.i(TAG, "scores mode leagues=$scoreLeagues")
        return frame
    }

    private fun stopScores() {
        mainHandler.removeCallbacks(scoreStep)
        scoreCard = null
        scoreGames = emptyList()
    }

    private fun fetchScores() {
        val leagues = scoreLeagues
        netExecutor.execute {
            val games = ArrayList<JSONObject>()
            for (lg in leagues) {
                val body = httpGet("https://site.api.espn.com/apis/site/v2/sports/$lg/scoreboard") ?: continue
                val events = try { JSONObject(body).optJSONArray("events") } catch (_: Throwable) { null } ?: continue
                for (i in 0 until events.length()) {
                    val comp = events.optJSONObject(i)?.optJSONArray("competitions")?.optJSONObject(0) ?: continue
                    if (comp.optJSONObject("status")?.optJSONObject("type")?.optString("state") == "in") games.add(comp)
                }
            }
            mainHandler.post {
                if (scoreCard == null) return@post
                val first = scoreGames.isEmpty()
                scoreGames = games
                if (games.isEmpty()) renderMessage("No live games right now.")
                else if (first) { scoreIndex = 0; renderScore() }
            }
        }
    }

    private fun renderMessage(msg: String) {
        val card = scoreCard ?: return
        val ctx = card.context
        card.removeAllViews()
        card.addView(eyebrow(ctx, "COMMERCIAL BREAK"))
        card.addView(TextView(ctx).apply {
            text = msg; setTextColor(Color.parseColor("#C9D3DE"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f); gravity = Gravity.CENTER
            setPadding(0, dp(ctx, 18f), 0, dp(ctx, 6f))
        }, wrap())
    }

    private fun renderScore() {
        val card = scoreCard ?: return
        val games = scoreGames
        if (games.isEmpty()) return
        val ctx = card.context
        val idx = scoreIndex % games.size
        val comp = games[idx]
        val detail = comp.optJSONObject("status")?.optJSONObject("type")?.let {
            it.optString("detail").ifBlank { it.optString("shortDetail") }
        }.orEmpty()
        var home: JSONObject? = null; var away: JSONObject? = null
        val cs = comp.optJSONArray("competitors")
        if (cs != null) for (j in 0 until cs.length()) {
            val c = cs.optJSONObject(j) ?: continue
            if (c.optString("homeAway") == "home") home = c else away = c
        }
        if (home == null || away == null) return
        val hs = home.optString("score", "0").toIntOrNull() ?: 0
        val aws = away.optString("score", "0").toIntOrNull() ?: 0

        card.removeAllViews()
        card.addView(eyebrow(ctx, "● LIVE  ·  COMMERCIAL BREAK"))
        if (detail.isNotBlank()) card.addView(TextView(ctx).apply {
            text = detail; setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f); typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER; setPadding(0, dp(ctx, 4f), 0, dp(ctx, 16f))
        }, wrap())
        card.addView(teamRow(ctx, away, aws, aws > hs))
        card.addView(teamRow(ctx, home, hs, hs > aws))
        if (games.size > 1) card.addView(TextView(ctx).apply {
            text = (0 until games.size).joinToString("  ") { if (it == idx) "●" else "○" }
            setTextColor(Color.parseColor("#1A98FF")); setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            gravity = Gravity.CENTER; setPadding(0, dp(ctx, 14f), 0, 0)
        }, wrap())
    }

    private fun teamRow(ctx: Context, c: JSONObject, score: Int, lead: Boolean): LinearLayout {
        val team = c.optJSONObject("team")
        val name = team?.optString("shortDisplayName").orEmpty().ifBlank { team?.optString("abbreviation").orEmpty() }
        val record = c.optJSONArray("records")?.optJSONObject(0)?.optString("summary").orEmpty()
        val color = if (lead) Color.WHITE else Color.parseColor("#9AA6B5")
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(ctx, 6f), 0, dp(ctx, 6f))
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                addView(TextView(ctx).apply {
                    text = name; setTextColor(color)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f); typeface = Typeface.DEFAULT_BOLD
                })
                if (record.isNotBlank()) addView(TextView(ctx).apply {
                    text = record; setTextColor(Color.parseColor("#7F8C9C"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                })
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(TextView(ctx).apply {
                text = score.toString(); setTextColor(color)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 34f); typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(ctx, 40f), 0, 0, 0)
            })
        }.also { it.layoutParams = LinearLayout.LayoutParams(dp(ctx, 440f), ViewGroup.LayoutParams.WRAP_CONTENT) }
    }

    private fun eyebrow(ctx: Context, s: String) = TextView(ctx).apply {
        text = s; setTextColor(Color.parseColor("#8FA0B4"))
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f); letterSpacing = 0.2f; gravity = Gravity.CENTER
    }

    private fun httpGet(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 4000; readTimeout = 4000; requestMethod = "GET"
                // ESPN's site API refuses browser and default-Java user agents.
                setRequestProperty("User-Agent", "okhttp/4.9.0")
            }
            if (conn.responseCode != 200) {
                Log.w(TAG, "scores: HTTP ${conn.responseCode} for $urlStr"); null
            } else conn.inputStream.bufferedReader().use { it.readText() }
        } catch (t: Throwable) {
            Log.w(TAG, "scores: fetch failed for $urlStr: $t"); null
        } finally {
            conn?.disconnect()
        }
    }

    // ═══════════════════════════════ helpers ═══════════════════════════════════

    private fun filesDir(ctx: Context): File? = try { ctx.getExternalFilesDir(null) } catch (_: Throwable) { null }

    private fun markerExists(ctx: Context, name: String): Boolean =
        filesDir(ctx)?.let { File(it, name).exists() } == true

    private fun readMarker(ctx: Context, name: String): String? = try {
        filesDir(ctx)?.let { File(it, name) }?.takeIf { it.exists() }?.readText()?.trim()
    } catch (_: Throwable) { null }

    private fun readMode(ctx: Context): Mode {
        val t = readMarker(ctx, MODE_MARKER)?.lowercase() ?: return Mode.STADIUM
        return Mode.values().firstOrNull { it.token == t } ?: Mode.STADIUM
    }

    private fun persistMode(ctx: Context, mode: Mode) {
        try {
            val f = File(filesDir(ctx) ?: return, MODE_MARKER)
            // A marker pushed with adb is owned by shell and not writable by the
            // app; the app owns the directory, so replace the file.
            if (f.exists() && !f.canWrite()) f.delete()
            f.writeText(mode.token)
            Log.i(TAG, "slate mode persisted -> ${mode.token}")
        } catch (t: Throwable) {
            Log.w(TAG, "persistMode failed: $t")
        }
    }

    private fun readHoldUs(ctx: Context): Long =
        readMarker(ctx, HOLD_MARKER)?.toLongOrNull()?.coerceIn(500L, 10_000L)?.times(1000L) ?: DEFAULT_ON_HOLD_US

    private fun readLeagues(ctx: Context): List<String> =
        readMarker(ctx, LEAGUES_MARKER)?.split(',', '\n')?.map { it.trim() }
            ?.filter { it.matches(Regex("[a-z0-9-]+/[a-z0-9.-]+")) }?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_LEAGUES

    private fun imageFile(ctx: Context, base: String): File? {
        val dir = filesDir(ctx) ?: return null
        return listOf("png", "jpg", "jpeg", "webp").map { File(dir, "$base.$it") }.firstOrNull { it.exists() }
    }

    private fun loadImage(ctx: Context, base: String): android.graphics.Bitmap? {
        val f = imageFile(ctx, base) ?: return null
        return try { android.graphics.BitmapFactory.decodeFile(f.absolutePath) } catch (_: Throwable) { null }
    }

    private fun dp(ctx: Context, v: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.resources.displayMetrics).toInt()

    private fun matchParent() = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)

    private fun wrap() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
}
