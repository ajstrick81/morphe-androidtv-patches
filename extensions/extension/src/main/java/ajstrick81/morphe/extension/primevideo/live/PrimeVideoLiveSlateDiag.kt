package ajstrick81.morphe.extension.primevideo.live

import android.os.SystemClock
import android.util.Log
import java.nio.Buffer
import java.nio.ByteBuffer

/**
 * Diagnostics for the Prime Video live slate (#381), for testers to capture.
 *
 * WHY: on 2026-12-18 (NBA, TiVo Stream 4K, 6.24.15) 4 of 10 breaks ended with
 * one or two ads after the slate lifted. The log showed every frame after the
 * lift at 60 fps spacing, so those trailing ads reach the player at the game's
 * cadence and the 60/30 detector can't see them. This build logs what else the
 * player sees, to find a second signal for the real end of a break:
 *
 *   SEC   one line per second around each break: frame counts by spacing,
 *         the mean spacing to 0.01 us (59.94 fps is 16683.33, 60.00 is
 *         16666.67, so a converted ad may differ from the game), min/max,
 *         buffer flags, sample counts, decode-only buffers and format changes.
 *   FMT   the video Format (media3 Format.toString(): ids, codecs, bitrate,
 *         size, declared frame rate, colour) each time the player switches to
 *         a new Format object.
 *   PROP  MediaPipelineBackendEngine.setProperty(key, value) calls from the
 *         native pipeline: each new key, and each change of value.
 *
 * diag-1 (2026-12-23, 10 breaks) ruled those out: a trailing ad has the game's
 * exact 60.00 fps spacing, flags and Format. diag-2 adds the compressed frames,
 * read as they are queued to the decoder ([input], [LiveFrameStats]):
 *
 *   INPUT the first three frames: codec, layout, encrypted or not.
 *   SZ    per 60 frames around a break: every frame's size, near-empty counts,
 *         SEI/NAL types. An ad converted from 24/30 to 60 fps repeats pictures,
 *         and a repeated picture compresses to almost nothing.
 *   DUP30 all game long: near-empty frames per 60, to show how often live play
 *         looks like that by itself.
 *   PS    the parameter sets changed (a different encoder setup).
 *
 * diag-2 (2026-12-23, 4 breaks) settled it: both trailing ads had near-empty frames
 * all the way through and normal play had almost none, so the slate now waits for
 * them to stop ([LiveBreakEnd]). Parameter sets don't help: they change at the
 * 30 to 60 fps switch, to the same values with or without an ad after it. diag-3
 * keeps the lines, to check that rule on more games.
 *
 * SEC and SZ both carry pts, the stream clock, so the two can be lined up: the
 * decoder is fed ahead of the picture.
 *
 * Volume is bounded: SEC and SZ lines are kept in a history of about [RING_S]
 * seconds that is written out at each break=on, return to full rate and break=off,
 * then logged live for [AFTER_ON_S] seconds after break=on and [AFTER_OFF_S] seconds
 * after the other two.
 * FMT and PROP lines are capped outside those windows. Everything uses the slate's own
 * tag, so `adb logcat -s MORPHE-PV-SLATE` captures it. Logging only: nothing
 * here changes what the slate does.
 */
object PrimeVideoLiveSlateDiag {

    private const val TAG = "MORPHE-PV-SLATE"
    const val BUILD = "diag-3 (#381)"

    private const val RING_S = 15
    private const val RING_LINES = 2 * RING_S    // one SEC and one SZ line a second at 60 fps
    private const val AFTER_ON_S = 20
    private const val AFTER_OFF_S = 120
    private const val FMT_CAP = 200          // FMT lines outside the windows, per session
    private const val PROP_KEY_CAP = 40      // PROP lines per key outside the windows
    private const val MAX_TEXT = 400

    private val FAST = 15_000L..21_500L      // 60/59.94 and 50 fps spacing
    private val SLOW = 30_000L..43_000L      // 30/29.97 and 25 fps spacing

    // ── playback-thread state (frame) ──────────────────────────────────────────
    private var lastPts = Long.MIN_VALUE
    private var secStartMs = 0L
    private var nFast = 0
    private var sumFast = 0L
    private var nSlow = 0
    private var sumSlow = 0L
    private var nOther = 0
    private var minD = Long.MAX_VALUE
    private var maxD = Long.MIN_VALUE
    private var flagsOr = 0
    private var sampleMin = Int.MAX_VALUE
    private var sampleMax = Int.MIN_VALUE
    private var decodeOnly = 0
    private var lastBuffers = 0
    private var fmtChangesSec = 0
    private var lastFormat: Any? = null
    private var fmtLogged = 0
    private val ring = ArrayDeque<String>(RING_LINES)

    // ── compressed frames (input) ──────────────────────────────────────────────
    private const val FLAG_KEY_FRAME = 0x1
    private const val FLAG_ENCRYPTED = 0x40000000
    private const val MAX_FRAME = 8 * 1024 * 1024
    private const val MAX_INPUT_ERRORS = 5
    private val stats = LiveFrameStats { text, detail -> if (detail) detailLine(text) else Log.i(TAG, text) }
    private var bytes = ByteArray(256 * 1024)
    private var inputFrames = 0L
    private var inputErrors = 0

    @Volatile private var liveUntilMs = 0L
    @Volatile private var inBreak = false

    // ── PROP state (any thread) ────────────────────────────────────────────────
    private val propLast = HashMap<String, String>()
    private val propCount = HashMap<String, Int>()

    private fun windowOpen(now: Long) = now < liveUntilMs

    /** Once per activity start, so a log shows which build produced it. */
    @JvmStatic
    fun banner() {
        Log.i(TAG, "DIAG build $BUILD: SEC/FMT/PROP/SZ/DUP30/PS lines on; the slate waits for repeated frames to stop")
    }

    /** A new playback session: start fresh. Called from the playback thread. */
    fun reset() {
        lastPts = Long.MIN_VALUE
        clearSecond(SystemClock.uptimeMillis())
        lastFormat = null
        fmtLogged = 0
        synchronized(ring) { ring.clear() }
        synchronized(stats) { stats.reset(); inputFrames = 0 }
    }

    /** break=on (true) / break=off (false), from the detector on the playback thread. */
    fun transition(on: Boolean) {
        inBreak = on
        window(if (on) "break=on" else "break=off", if (on) AFTER_ON_S else AFTER_OFF_S)
    }

    /** Full-rate video is back but the slate is still up: log the whole wait. */
    fun fullRateBack() = window("full rate back", AFTER_OFF_S)

    private fun window(what: String, seconds: Int) {
        val history = synchronized(ring) { ring.toList().also { ring.clear() } }
        Log.i(TAG, "DIAG $what at pts=$lastPts inputFrames=$inputFrames: " +
            "the last ${history.size} lines before it follow")
        history.forEach { Log.i(TAG, it) }
        liveUntilMs = SystemClock.uptimeMillis() + seconds * 1000L
    }

    /**
     * Every compressed video frame, just before it is queued to the decoder
     * (media3 onQueueInputBuffer; the buffer is already flipped). The data is
     * copied through a duplicate, so the player's buffer is not touched.
     */
    fun input(data: ByteBuffer?, ptsUs: Long, flags: Int) {
        if (data == null || inputErrors >= MAX_INPUT_ERRORS) return
        try {
            synchronized(stats) {
                val src = data.duplicate()
                (src as Buffer).position(0)     // ByteBuffer's own override is missing before Android 9
                val n = src.remaining()
                if (n <= 0 || n > MAX_FRAME) return
                if (bytes.size < n) bytes = ByteArray(n + n / 2)
                src.get(bytes, 0, n)
                inputFrames++
                stats.frame(bytes, n, ptsUs, flags and FLAG_KEY_FRAME != 0, flags and FLAG_ENCRYPTED != 0)
            }
        } catch (t: Throwable) {
            inputErrors++
            Log.w(TAG, "diag input failed ($inputErrors of $MAX_INPUT_ERRORS before it stops): $t")
        }
    }

    /** Something that explains a missing slate (#381: none came up after an app switch). */
    fun note(text: String) {
        Log.i(TAG, "DIAG $text")
    }

    /** Every decoded video buffer (processOutputBuffer). Keep it cheap. */
    fun frame(ptsUs: Long, flags: Int, samples: Int, isDecodeOnly: Boolean, format: Any?) {
        val now = SystemClock.uptimeMillis()
        if (secStartMs == 0L) secStartMs = now
        if (now - secStartMs >= 1000L) flushSecond(now)

        if (format !== lastFormat) {
            lastFormat = format
            fmtChangesSec++
            if (format != null && (windowOpen(now) || fmtLogged < FMT_CAP)) {
                fmtLogged++
                Log.i(TAG, "FMT ${clip(safeString(format))}")
            }
        }

        flagsOr = flagsOr or flags
        if (samples < sampleMin) sampleMin = samples
        if (samples > sampleMax) sampleMax = samples
        if (isDecodeOnly) decodeOnly++
        lastBuffers++

        val prev = lastPts
        if (ptsUs == prev) return
        lastPts = ptsUs
        if (prev == Long.MIN_VALUE) return
        val d = ptsUs - prev
        if (d <= 0 || d > 250_000L) { nOther++; return }
        if (d < minD) minD = d
        if (d > maxD) maxD = d
        when (d) {
            in FAST -> { nFast++; sumFast += d }
            in SLOW -> { nSlow++; sumSlow += d }
            else -> nOther++
        }
    }

    /** MediaPipelineBackendEngine.setProperty, before the slate's own filter. */
    fun property(key: String?, value: String?) {
        if (key == null) return
        val v = value ?: "null"
        val line: String
        synchronized(propLast) {
            val old = propLast[key]
            if (old == v) return
            propLast[key] = v
            val c = (propCount[key] ?: 0) + 1
            propCount[key] = c
            if (c > PROP_KEY_CAP && !windowOpen(SystemClock.uptimeMillis())) return
            line = "PROP ${if (old == null) "new" else "set"} $key=${clip(v)} (#$c, inBreak=$inBreak)"
        }
        Log.i(TAG, line)
    }

    private fun flushSecond(now: Long) {
        val line = "SEC buf=$lastBuffers fast=$nFast mean=${mean(sumFast, nFast)} " +
            "slow=$nSlow mean=${mean(sumSlow, nSlow)} other=$nOther " +
            "d=${if (minD == Long.MAX_VALUE) "-" else "$minD..$maxD"} " +
            "flags=0x${Integer.toHexString(flagsOr)} " +
            "samples=${if (sampleMin == Int.MAX_VALUE) "-" else if (sampleMin == sampleMax) "$sampleMin" else "$sampleMin..$sampleMax"} " +
            "decodeOnly=$decodeOnly fmtChanges=$fmtChangesSec inBreak=$inBreak pts=$lastPts"
        detailLine(line)
        clearSecond(now)
    }

    /** Logged at once inside a window, otherwise kept in the history. */
    private fun detailLine(line: String) {
        if (windowOpen(SystemClock.uptimeMillis())) {
            Log.i(TAG, line)
        } else synchronized(ring) {
            if (ring.size >= RING_LINES) ring.removeFirst()
            ring.addLast(line)
        }
    }

    private fun clearSecond(now: Long) {
        secStartMs = now
        nFast = 0; sumFast = 0; nSlow = 0; sumSlow = 0; nOther = 0
        minD = Long.MAX_VALUE; maxD = Long.MIN_VALUE
        flagsOr = 0; sampleMin = Int.MAX_VALUE; sampleMax = Int.MIN_VALUE
        decodeOnly = 0; lastBuffers = 0; fmtChangesSec = 0
    }

    private fun mean(sum: Long, n: Int): String =
        if (n == 0) "-" else String.format(java.util.Locale.US, "%.2f", sum.toDouble() / n)

    private fun safeString(o: Any): String =
        try { o.toString() } catch (t: Throwable) { "${o.javaClass.name} (toString failed: $t)" }

    private fun clip(s: String): String = if (s.length <= MAX_TEXT) s else s.substring(0, MAX_TEXT) + "…"
}
