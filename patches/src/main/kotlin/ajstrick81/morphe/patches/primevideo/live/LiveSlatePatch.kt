package ajstrick81.morphe.patches.primevideo.live

import ajstrick81.morphe.patches.primevideo.misc.extension.primeVideoExtensionPatch
import ajstrick81.morphe.patches.primevideo.shared.Constants
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

// ─────────────────────────────────────────────────────────────────────────────
// Prime Video live commercial-break SLATE (mask for server-stitched live ads).
//
// Live sports on PV ATV play through Amazon's Sye player as one stream with the
// ads stitched in server-side (capture 2026-12-11, docs/analysis/primevideo/
// live-nba-2026-12-11.md). The ad strip and the v16 chapteringAdBreak kill
// don't reach them, and there is no client-side break list to empty. The
// ceiling is to cover the break, as the ESPN (#150) and Paramount+ live slates
// do.
//
// Trigger: the ads run at 30 fps inside a 60 fps game (25 in 50). The extension
// reads each decoded frame's presentation time in media3's
// processOutputBuffer and raises the slate after 0.5 s of half-rate frames on
// a stream that has shown 10 s of full-rate frames first, so 24/30 fps VOD never
// triggers. Mute is the player's own volume (engine audioVolume property).
//
// Opt-in and experimental: verified statically on 6.24.15 only (hook points,
// non-tunneled live path, one ExoPlayer per game). Not yet run during a live
// game. The diagnostic lines (MORPHE-PV-SLATE: "cadence armed", "PVLIVE
// break=on/off", 30 s cadence counters) are there so the first live test shows
// whether the edges line up with the breaks.
// ─────────────────────────────────────────────────────────────────────────────
private const val HELPER = "Lajstrick81/morphe/extension/primevideo/live/PrimeVideoLiveSlateHelper;"

// Ships the animated stadium page the slate shows by default (WebView, Mode
// "stadium"). Its single source is docs/slates/primevideo_overlay/index.html;
// patches/build.gradle.kts copies it onto the classpath as
// primevideo/slate/pv_slate.html. The page is local and fetches nothing.
private val bundleSlatePagePatch = resourcePatch {
    execute {
        val page = object {}.javaClass.getResourceAsStream("/primevideo/slate/pv_slate.html")
            ?.use { it.readBytes() }
            ?: error("Prime Video live slate: pv_slate.html is missing from the patch bundle " +
                "(copied from docs/slates/primevideo_overlay/index.html by processResources)")
        get("assets/morphe/pv_slate.html").apply {
            parentFile?.mkdirs()
            writeBytes(page)
        }
    }
}

/**
 * Hook L4 — media3 MediaCodecVideoRenderer.onQueueInputBuffer(DecoderInputBuffer),
 * called once per compressed video frame, after the buffer is flipped and before
 * it is queued to the decoder. On 6.24.15 it is Lj1/j;->e0(Lw0/h;)V.
 *
 * Everything here is R8-renamed and the method has no string of its own, so it is
 * found by shape, starting from the class that holds processOutputBuffer:
 *   - the buffer class is the one parameter type with exactly one ByteBuffer
 *     (data) and one long (timeUs) field, whose superclass has exactly one int
 *     (the flags);
 *   - of the void methods taking it (the other is handleInputBufferSupplementalData),
 *     only onQueueInputBuffer reads SystemClock.elapsedRealtime().
 * Anything but one match fails the patch, so a test build can't silently run without
 * it. (The slate itself copes: with no sizes it lifts on frame spacing alone.)
 */
private fun BytecodePatchContext.hookInputFrames() {
    val renderer = mutableClassDefBy(VideoProcessOutputBufferFingerprint.method.definingClass)

    fun ClassDef.only(type: String) = fields.filter { it.type == type && !AccessFlags.STATIC.isSet(it.accessFlags) }.singleOrNull()

    val matches = renderer.methods.mapNotNull { method ->
        val bufferType = method.parameterTypes.singleOrNull()?.toString() ?: return@mapNotNull null
        val implementation = method.implementation
        if (method.returnType != "V" || !bufferType.startsWith("L") || implementation == null) return@mapNotNull null
        val readsClock = implementation.instructions.any {
            val call = (it as? ReferenceInstruction)?.reference as? MethodReference
            call?.definingClass == "Landroid/os/SystemClock;" && call.name == "elapsedRealtime"
        }
        // p0, p1 are the last two registers; the hook needs four free ones below them.
        if (!readsClock || implementation.registerCount < 6) return@mapNotNull null
        val buffer = classDefByOrNull(bufferType) ?: return@mapNotNull null
        val data = buffer.only("Ljava/nio/ByteBuffer;") ?: return@mapNotNull null
        val time = buffer.only("J") ?: return@mapNotNull null
        val flags = buffer.superclass?.let { classDefByOrNull(it) }?.only("I") ?: return@mapNotNull null
        method to Triple(data, time, flags)
    }
    val (method, fields) = matches.singleOrNull()
        ?: error("Prime Video live slate diagnostics: expected one onQueueInputBuffer, found ${matches.size}")
    val (data, time, flags) = fields

    method.addInstructions(
        0,
        """
            iget-object v0, p1, ${data.definingClass}->${data.name}:Ljava/nio/ByteBuffer;
            iget-wide v1, p1, ${time.definingClass}->${time.name}:J
            iget v3, p1, ${flags.definingClass}->${flags.name}:I
            invoke-static { v0, v1, v2, v3 }, $HELPER->onInput(Ljava/nio/ByteBuffer;JI)V
        """,
    )
}

@Suppress("unused")
val primeVideoLiveSlatePatch = bytecodePatch(
    name = "Prime Video live commercial-break slate",
    description = "Covers LIVE sports commercial breaks (stitched into the stream, so they can't be " +
        "removed) with a full-screen \"We'll Be Right Back\" slate and mutes the player until the game " +
        "returns. Breaks are detected from the switch from 60 to 30 fps that the ads use. Press the " +
        "D-pad on the slate to pick a style: the animated Prime Video stadium slate, the classic " +
        "slate, live scores (fetched from ESPN's public scoreboard), or blank. VOD is not affected. Experimental; turn off at runtime with a " +
        "`slate_off` marker file.",
    default = false,
) {
    compatibleWith(Constants.LIVE_SLATE_COMPATIBILITY)
    dependsOn(primeVideoExtensionPatch, bundleSlatePagePatch)

    execute {
        // L1 — slate host lifecycle.
        MainActivityOnStartFingerprint.methodOrNull?.addInstructions(
            0, "invoke-static/range { p0 .. p0 }, $HELPER->registerActivity(Landroid/app/Activity;)V",
        )
        MainActivityOnStopFingerprint.methodOrNull?.addInstructions(
            0, "invoke-static/range { p0 .. p0 }, $HELPER->unregisterActivity(Landroid/app/Activity;)V",
        )

        // L2 — engine capture, mute filter, session end.
        EngineInitFingerprint.methodOrNull?.addInstructions(
            0, "invoke-static/range { p0 .. p0 }, $HELPER->onEngine(Ljava/lang/Object;)V",
        )
        EngineSetPropertyFingerprint.methodOrNull?.addInstructions(
            0,
            """
                invoke-static/range { p0 .. p2 }, $HELPER->filterProperty(Ljava/lang/Object;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
                move-result-object p2
            """,
        )
        EngineShutdownFingerprint.methodOrNull?.addInstructions(
            0, "invoke-static/range { p0 .. p0 }, $HELPER->onEngineGone(Ljava/lang/Object;)V",
        )
        EngineDestroyFingerprint.methodOrNull?.addInstructions(
            0, "invoke-static/range { p0 .. p0 }, $HELPER->onEngineGone(Ljava/lang/Object;)V",
        )

        // L3 — frame cadence. Diagnostic build (#381): p8..p14 = bufferFlags (I),
        // sampleCount (I), bufferPresentationTimeUs (J), isDecodeOnlyBuffer (Z),
        // isLastBuffer (Z), Format. onFrameEx runs the same detector as onFrame(J)
        // and also logs per-second spacing and Format changes.
        VideoProcessOutputBufferFingerprint.methodOrNull?.addInstructions(
            0, "invoke-static/range { p8 .. p14 }, $HELPER->onFrameEx(IIJZZLjava/lang/Object;)V",
        )

        // L4 — compressed frames: their sizes tell a trailing 60 fps ad from the game
        // (LiveBreakEnd, #381). The diagnostic lines read the rest.
        hookInputFrames()
    }
}
